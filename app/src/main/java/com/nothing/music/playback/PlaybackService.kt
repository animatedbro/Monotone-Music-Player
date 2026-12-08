package com.nothing.music.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.nothing.music.MainActivity
import com.nothing.music.NothingMusicApp
import com.nothing.music.data.prefs.HapticIntensity
import com.nothing.music.data.prefs.HapticMode
import com.nothing.music.data.prefs.TransitionMode
import com.nothing.music.domain.AutoMixAnalyzer
import com.nothing.music.domain.AutoMixMove
import com.nothing.music.domain.AutoMixPlan
import com.nothing.music.widget.MonotoneWidgetProvider
import com.nothing.music.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mixDeckPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null
    private var listeningTracker: ListeningTracker? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var monitorJob: Job? = null
    private var hapticsJob: Job? = null
    @Volatile private var isAlbumPlayback: Boolean = false
    @Volatile private var currentMixPlan: AutoMixPlan? = null
    @Volatile private var currentBpm: Float = 118f
    @Volatile private var mixDeckActive: Boolean = false
    @Volatile private var mixDeckTargetIndex: Int = C.INDEX_UNSET

    override fun onCreate() {
        super.onCreate()
        val app = application as NothingMusicApp

        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setSpatializationBehavior(C.SPATIALIZATION_BEHAVIOR_AUTO)
            .build()

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        // Secondary deck for genuine overlapping DJ AutoMix & Crossfade blends (does not steal audio focus)
        val deckB = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, false)
            .build()
        mixDeckPlayer = deckB

        val tracker = ListeningTracker(exo, app.container.database, serviceScope)
        listeningTracker = tracker
        exo.addListener(tracker)

        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) {
                    stopMixDeck()
                    saveResumeSnapshot(exo, app)
                    serviceScope.launch { app.container.backupManager.autoSaveSnapshotToDocuments() }
                }
                pushWidgetState(exo)
                updateMusicHaptics(exo, app)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mixDeckActive && exo.currentMediaItemIndex == mixDeckTargetIndex) {
                    val handoffPos = deckB.currentPosition.coerceAtLeast(0L)
                    stopMixDeck()
                    if (handoffPos > 250L) {
                        exo.seekTo(handoffPos)
                    }
                } else {
                    stopMixDeck()
                }
                exo.volume = 1f
                pushWidgetState(exo)
                prepareAutoMixPlan(exo)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachAudioEffects(audioSessionId, app)
            }
        })

        player = exo
        attachAudioEffects(exo.audioSessionId, app)

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, exo)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(object : MediaSession.Callback {
                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    when (customCommand.customAction) {
                        CMD_APPLY_EQ -> {
                            val enabled = args.getBoolean("enabled", false)
                            val bands = args.getIntArray("bands") ?: intArrayOf(0, 0, 0, 0, 0)
                            applyEqBands(enabled, bands)
                        }
                        CMD_GET_AUDIO_SESSION -> {
                            val resultBundle = Bundle().apply {
                                putInt("audioSessionId", exo.audioSessionId)
                            }
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, resultBundle))
                        }
                        CMD_SET_ALBUM_MODE -> {
                            isAlbumPlayback = args.getBoolean("isAlbum", false)
                        }
                        CMD_REFRESH_AUDIO_FX -> {
                            serviceScope.launch {
                                val settings = app.container.preferences.getSettingsOnce()
                                applySpatialSettings(settings.spatialAudioEnabled)
                                updateMusicHaptics(exo, app)
                            }
                        }
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
            .build()

        // Dual-Deck Adaptive AutoMix / Crossfade / Resume Monitor
        monitorJob = serviceScope.launch {
            var lastSave = 0L
            while (isActive) {
                delay(120L)
                val settings = app.container.preferences.getSettingsOnce()
                val effectiveMode = if (settings.transitionMode == TransitionMode.AUTOMIX && isAlbumPlayback) {
                    TransitionMode.STANDARD
                } else settings.transitionMode

                if (exo.isPlaying && effectiveMode != TransitionMode.STANDARD && exo.duration > 5000L && exo.hasNextMediaItem()) {
                    val plan = currentMixPlan
                    val windowMs = if (effectiveMode == TransitionMode.AUTOMIX) {
                        plan?.transitionWindowMs ?: 6000L
                    } else {
                        settings.crossfadeMs.toLong()
                    }
                    val trimMs = if (effectiveMode == TransitionMode.AUTOMIX && plan != null) plan.outroTrimMs else 0L
                    val effectiveEnd = (exo.duration - trimMs).coerceAtLeast(exo.duration / 2L)
                    val remaining = effectiveEnd - exo.currentPosition

                    if (remaining <= 150L) {
                        // Complete handoff to next track seamlessly
                        val handoffPos = if (mixDeckActive) deckB.currentPosition.coerceAtLeast(0L) else 0L
                        val nextIdx = exo.nextMediaItemIndex
                        stopMixDeck()
                        exo.volume = 1f
                        exo.setPlaybackSpeed(settings.defaultPlaybackSpeed)
                        if (nextIdx != C.INDEX_UNSET) {
                            exo.seekTo(nextIdx, handoffPos)
                        } else {
                            exo.seekToNextMediaItem()
                        }
                    } else if (windowMs > 0L && remaining in 151L..windowMs) {
                        val nextIdx = exo.nextMediaItemIndex
                        if (!mixDeckActive && nextIdx != C.INDEX_UNSET) {
                            val nextItem = exo.getMediaItemAt(nextIdx)
                            mixDeckTargetIndex = nextIdx
                            mixDeckActive = true
                            deckB.setMediaItem(nextItem)
                            deckB.volume = 0.02f
                            if (effectiveMode == TransitionMode.AUTOMIX && plan?.move == AutoMixMove.BEAT_MATCH) {
                                deckB.setPlaybackSpeed((settings.defaultPlaybackSpeed / plan.targetSpeedRatio).coerceIn(0.85f, 1.18f))
                            } else {
                                deckB.setPlaybackSpeed(settings.defaultPlaybackSpeed)
                            }
                            deckB.prepare()
                            deckB.play()
                        }

                        val progress = (1f - (remaining.toFloat() / windowMs.toFloat())).coerceIn(0f, 1f)
                        exo.volume = (1f - progress).coerceIn(0.05f, 1f)
                        if (mixDeckActive) {
                            deckB.volume = progress.coerceIn(0.02f, 1f)
                        }

                        if (effectiveMode == TransitionMode.AUTOMIX && settings.autoMixEffectsEnabled) {
                            when (plan?.move) {
                                AutoMixMove.BEAT_MATCH -> {
                                    runCatching { presetReverb?.enabled = true }
                                    val targetSpeed = settings.defaultPlaybackSpeed * (1f + (plan.targetSpeedRatio - 1f) * progress)
                                    exo.setPlaybackSpeed(targetSpeed.coerceIn(0.5f, 2.0f))
                                    if (mixDeckActive) {
                                        val deckBSpeed = settings.defaultPlaybackSpeed * (1f + (1f / plan.targetSpeedRatio - 1f) * (1f - progress))
                                        deckB.setPlaybackSpeed(deckBSpeed.coerceIn(0.5f, 2.0f))
                                    }
                                }
                                AutoMixMove.FILTER_FADE -> {
                                    runCatching { presetReverb?.enabled = true }
                                }
                                else -> {
                                    runCatching { presetReverb?.enabled = false }
                                }
                            }
                        }
                    } else {
                        if (mixDeckActive) stopMixDeck()
                        if (exo.volume != 1f) exo.volume = 1f
                        runCatching { if (presetReverb?.enabled == true) presetReverb?.enabled = false }
                    }
                } else {
                    if (mixDeckActive) stopMixDeck()
                    if (exo.volume != 1f) exo.volume = 1f
                    runCatching { if (presetReverb?.enabled == true) presetReverb?.enabled = false }
                }

                val now = System.currentTimeMillis()
                if (exo.isPlaying && now - lastSave > 5000L) {
                    lastSave = now
                    saveResumeSnapshot(exo, app)
                }
            }
        }
    }

    private fun stopMixDeck() {
        mixDeckActive = false
        mixDeckTargetIndex = C.INDEX_UNSET
        runCatching {
            mixDeckPlayer?.pause()
            mixDeckPlayer?.clearMediaItems()
        }
    }

    private fun prepareAutoMixPlan(exo: ExoPlayer) {
        val curItem = exo.currentMediaItem ?: return
        val curUri = curItem.localConfiguration?.uri?.toString() ?: return
        val nextIdx = exo.nextMediaItemIndex
        val nextUri = if (nextIdx != C.INDEX_UNSET) exo.getMediaItemAt(nextIdx).localConfiguration?.uri?.toString() else null

        serviceScope.launch {
            val dur = if (exo.duration > 0L) exo.duration else 180_000L
            val curTraits = AutoMixAnalyzer.analyzeTrack(this@PlaybackService, curUri, dur)
            currentBpm = curTraits.bpm
            if (nextUri != null) {
                val nextTraits = AutoMixAnalyzer.analyzeTrack(this@PlaybackService, nextUri, 180_000L)
                currentMixPlan = AutoMixAnalyzer.planTransition(curTraits, nextTraits)
            } else {
                currentMixPlan = null
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            MonotoneWidgetProvider.ACTION_PLAY_PAUSE -> player?.let { if (it.isPlaying) it.pause() else it.play() }
            MonotoneWidgetProvider.ACTION_NEXT -> player?.seekToNextMediaItem()
            MonotoneWidgetProvider.ACTION_PREV -> player?.seekToPreviousMediaItem()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun pushWidgetState(exo: ExoPlayer) {
        val meta = exo.currentMediaItem?.mediaMetadata
        val title = meta?.title?.toString() ?: "MONOTONE"
        val artist = meta?.artist?.toString() ?: "OFFLINE AUDIO"
        val songId = exo.currentMediaItem?.mediaId?.toLongOrNull() ?: -1L
        val app = application as NothingMusicApp
        serviceScope.launch {
            val albumId = if (songId > 0L) app.container.database.songDao().getSongById(songId)?.albumId ?: 0L else 0L
            WidgetUpdater.pushAll(this@PlaybackService, title, artist, exo.isPlaying, albumId)
        }
    }

    private fun updateMusicHaptics(exo: ExoPlayer, app: NothingMusicApp) {
        hapticsJob?.cancel()
        if (!exo.isPlaying) return
        hapticsJob = serviceScope.launch {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return@launch

            var step = 0
            while (isActive && exo.isPlaying) {
                val settings = app.container.preferences.getSettingsOnce()
                val beatMs = (60_000f / currentBpm.coerceIn(70f, 175f) / exo.playbackParameters.speed.coerceIn(0.5f, 2.0f)).toLong()
                if (settings.musicHapticsEnabled && vibrator.hasVibrator()) {
                    val intensityScale = when (settings.hapticIntensity) {
                        HapticIntensity.LIGHT -> 0.45f
                        HapticIntensity.MEDIUM -> 0.80f
                        HapticIntensity.STRONG -> 1.0f
                    }
                    val (amp, dur) = if (settings.hapticMode == HapticMode.VOCALS_ONLY) {
                        val baseAmp = if (step % 2 == 0) 85 else 50
                        (baseAmp * intensityScale).toInt().coerceIn(20, 255) to 18L
                    } else {
                        val baseAmp = if (step % 4 == 0) 210 else if (step % 2 == 0) 130 else 65
                        val d = if (step % 4 == 0) 28L else 14L
                        (baseAmp * intensityScale).toInt().coerceIn(20, 255) to d
                    }
                    runCatching { vibrator.vibrate(VibrationEffect.createOneShot(dur, amp)) }
                    step++
                }
                delay((beatMs / 2L).coerceIn(160L, 450L))
            }
        }
    }

    private fun saveResumeSnapshot(exo: ExoPlayer, app: NothingMusicApp) {
        val currentId = exo.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val pos = exo.currentPosition.coerceAtLeast(0L)
        val queueIds = (0 until exo.mediaItemCount).mapNotNull { exo.getMediaItemAt(it).mediaId.toLongOrNull() }
        serviceScope.launch(Dispatchers.IO) {
            app.container.preferences.saveResumeState(currentId, pos, queueIds)
        }
    }

    private fun attachAudioEffects(sessionId: Int, app: NothingMusicApp) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        runCatching {
            equalizer?.release()
            equalizer = Equalizer(0, sessionId)
            virtualizer?.release()
            virtualizer = Virtualizer(0, sessionId)
            presetReverb?.release()
            presetReverb = PresetReverb(0, sessionId).apply {
                preset = PresetReverb.PRESET_SMALLROOM
                enabled = false
            }
            serviceScope.launch {
                val settings = app.container.preferences.getSettingsOnce()
                applyEqBands(settings.eqEnabled, settings.eqBands.toIntArray())
                applySpatialSettings(settings.spatialAudioEnabled)
            }
        }
    }

    private fun applySpatialSettings(enabled: Boolean) {
        runCatching {
            virtualizer?.let { v ->
                v.enabled = enabled
                if (enabled && v.strengthSupported) v.setStrength(650.toShort())
            }
        }
    }

    private fun applyEqBands(enabled: Boolean, bandsMb: IntArray) {
        runCatching {
            val eq = equalizer ?: return
            eq.enabled = enabled
            val numBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minLv = range[0].toInt()
            val maxLv = range[1].toInt()
            for (i in 0 until minOf(numBands, bandsMb.size)) {
                eq.setBandLevel(i.toShort(), bandsMb[i].coerceIn(minLv, maxLv).toShort())
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        listeningTracker?.flushCurrentSession(force = true)
        val app = application as NothingMusicApp
        player?.let { saveResumeSnapshot(it, app) }
        serviceScope.launch { app.container.backupManager.autoSaveSnapshotToDocuments() }
        super.onTaskRemoved(rootIntent)
    }

    override fun onTrimMemory(level: Int) {
        listeningTracker?.flushCurrentSession(force = true)
        super.onTrimMemory(level)
    }

    override fun onDestroy() {
        hapticsJob?.cancel()
        listeningTracker?.release()
        monitorJob?.cancel()
        serviceScope.cancel()
        runCatching { equalizer?.release() }
        runCatching { virtualizer?.release() }
        runCatching { presetReverb?.release() }
        runCatching { mixDeckPlayer?.release() }
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        const val CMD_APPLY_EQ = "com.nothing.music.APPLY_EQ"
        const val CMD_GET_AUDIO_SESSION = "com.nothing.music.GET_AUDIO_SESSION"
        const val CMD_SET_ALBUM_MODE = "com.nothing.music.SET_ALBUM_MODE"
        const val CMD_REFRESH_AUDIO_FX = "com.nothing.music.REFRESH_AUDIO_FX"
    }
}
