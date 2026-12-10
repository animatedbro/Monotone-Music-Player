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
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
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
import com.nothing.music.domain.AutoMixPlanner
import com.nothing.music.domain.PlannedTransition
import android.net.Uri
import com.nothing.music.data.db.SongEntity
import com.nothing.music.widget.WidgetUpdater
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mixDeckPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null
    private var deckBEqualizer: Equalizer? = null
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null
    private var listeningTracker: ListeningTracker? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var monitorJob: Job? = null
    private var hapticsJob: Job? = null

    @Volatile private var isAlbumPlayback: Boolean = false
    @Volatile private var currentPlan: PlannedTransition? = null
    @Volatile private var plannedForCurId: Long = -1L
    @Volatile private var plannedForNextId: Long = -1L
    @Volatile private var currentBpm: Float = 118f

    @Volatile private var mixDeckPrepared: Boolean = false
    @Volatile private var mixDeckActive: Boolean = false
    @Volatile private var mixDeckTargetIndex: Int = C.INDEX_UNSET
    @Volatile private var midpointCrossed: Boolean = false
    @Volatile private var handoffInProgress: Boolean = false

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

        val deckB = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, false)
            .build()
        mixDeckPlayer = deckB

        deckB.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachDeckBEqualizer(audioSessionId)
            }
        })
        attachDeckBEqualizer(deckB.audioSessionId)

        val tracker = ListeningTracker(exo, app.container.database, serviceScope)
        listeningTracker = tracker
        exo.addListener(tracker)

        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    if (mixDeckActive && !deckB.isPlaying) {
                        deckB.play()
                    }
                } else {
                    if (mixDeckActive && deckB.isPlaying) {
                        deckB.pause()
                    }
                    saveResumeSnapshot(exo, app)
                    serviceScope.launch { app.container.backupManager.autoSaveSnapshotToDocuments() }
                }
                pushWidgetState(exo)
                if (!isPlaying) WidgetUpdater.pushStatsChanged(this@PlaybackService)
                updateMusicHaptics(exo, app)
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (!handoffInProgress && (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_REMOVE)) {
                    cancelActiveBlend(exo, app)
                }
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    pushWidgetState(exo)
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                pushWidgetState(exo)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                pushWidgetState(exo)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val expectedHandoff = handoffInProgress && exo.currentMediaItemIndex == mixDeckTargetIndex
                handoffInProgress = false
                if (!expectedHandoff) {
                    stopMixDeck()
                }
                exo.volume = 1f
                serviceScope.launch {
                    val settings = app.container.preferences.getSettingsOnce()
                    exo.playbackParameters = PlaybackParameters(settings.defaultPlaybackSpeed, 1.0f)
                }
                currentPlan = null
                plannedForCurId = -1L
                plannedForNextId = -1L
                pushWidgetState(exo)
                prepareAutoMixPlan(exo, app)
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                prepareAutoMixPlan(exo, app)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachAudioEffects(audioSessionId, app)
            }
        })

        player = exo
        attachAudioEffects(exo.audioSessionId, app)

        val sessionPlayer = object : ForwardingPlayer(exo) {
            override fun getCurrentMediaItem(): MediaItem? {
                return if (midpointCrossed && mixDeckActive) {
                    deckB.currentMediaItem ?: super.getCurrentMediaItem()
                } else {
                    super.getCurrentMediaItem()
                }
            }

            override fun getMediaMetadata(): MediaMetadata {
                return if (midpointCrossed && mixDeckActive) {
                    deckB.mediaMetadata
                } else {
                    super.getMediaMetadata()
                }
            }

            override fun getCurrentMediaItemIndex(): Int {
                return if (midpointCrossed && mixDeckActive && mixDeckTargetIndex != C.INDEX_UNSET) {
                    mixDeckTargetIndex
                } else {
                    super.getCurrentMediaItemIndex()
                }
            }

            override fun getCurrentPosition(): Long {
                return if (midpointCrossed && mixDeckActive) {
                    deckB.currentPosition.coerceAtLeast(0L)
                } else {
                    super.getCurrentPosition()
                }
            }

            override fun getDuration(): Long {
                return if (midpointCrossed && mixDeckActive && deckB.duration > 0L) {
                    deckB.duration
                } else {
                    super.getDuration()
                }
            }
        }

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, sessionPlayer)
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
                            currentPlan = null
                            plannedForCurId = -1L
                            plannedForNextId = -1L
                            prepareAutoMixPlan(exo, app)
                        }
                        CMD_REFRESH_AUDIO_FX -> {
                            serviceScope.launch {
                                val settings = app.container.preferences.getSettingsOnce()
                                applySpatialSettings(settings.spatialAudioEnabled)
                                updateMusicHaptics(exo, app)
                            }
                        }
                        CMD_GET_AUTOMIX_STATE -> {
                            val activeItem = if (midpointCrossed && mixDeckActive) deckB.currentMediaItem else exo.currentMediaItem
                            val activePos = if (midpointCrossed && mixDeckActive) deckB.currentPosition.coerceAtLeast(0L) else exo.currentPosition.coerceAtLeast(0L)
                            val activeDur = if (midpointCrossed && mixDeckActive && deckB.duration > 0L) deckB.duration else exo.duration.coerceAtLeast(0L)
                            val resultBundle = Bundle().apply {
                                putBoolean("isAutoMixing", mixDeckActive)
                                putBoolean("midpointCrossed", midpointCrossed)
                                putLong("activeSongId", activeItem?.mediaId?.toLongOrNull() ?: -1L)
                                putLong("activePositionMs", activePos)
                                putLong("activeDurationMs", activeDur)
                            }
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, resultBundle))
                        }
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
            .build()

        // Dual-Deck Ping-Pong AutoMix & Crossfade Monitor
        monitorJob = serviceScope.launch {
            var lastSave = 0L
            while (isActive) {
                delay(80L)
                val settings = app.container.preferences.getSettingsOnce()
                val effectiveMode = when {
                    settings.transitionMode == TransitionMode.AUTOMIX && (!settings.autoMixEnabled || isAlbumPlayback) -> TransitionMode.STANDARD
                    else -> settings.transitionMode
                }

                if (effectiveMode == TransitionMode.STANDARD || !exo.hasNextMediaItem() || exo.duration <= 5000L) {
                    if (mixDeckActive || mixDeckPrepared) {
                        cancelActiveBlend(exo, app)
                    }
                } else {
                    val plan = currentPlan
                    val startMs: Long
                    val durMs: Long
                    val entryMs: Long
                    val outTargetSpeed: Float
                    val inInitSpeed: Float
                    val useBassSwap: Boolean

                    if (effectiveMode == TransitionMode.AUTOMIX && plan != null) {
                        startMs = plan.outgoingStartMs
                        durMs = plan.durationMs
                        entryMs = plan.incomingEntryMs
                        outTargetSpeed = plan.outgoingTargetSpeed
                        inInitSpeed = plan.incomingInitialSpeed
                        useBassSwap = plan.useBassSwap
                    } else if (effectiveMode == TransitionMode.CROSSFADE) {
                        durMs = settings.crossfadeMs.toLong().coerceIn(1000L, 12_000L)
                        startMs = (exo.duration - durMs).coerceAtLeast(exo.duration / 2L)
                        entryMs = 0L
                        outTargetSpeed = 1.0f
                        inInitSpeed = 1.0f
                        useBassSwap = false
                    } else {
                        durMs = 0L
                        startMs = Long.MAX_VALUE
                        entryMs = 0L
                        outTargetSpeed = 1.0f
                        inInitSpeed = 1.0f
                        useBassSwap = false
                    }

                    if (durMs > 0L) {
                        val pos = exo.currentPosition
                        val endMs = (startMs + durMs).coerceAtMost(exo.duration)
                        val actualDur = (endMs - startMs).coerceAtLeast(500L)
                        val nextIdx = exo.nextMediaItemIndex

                        // Pre-prepare deckB up to 3 seconds before blend starts so entry is instantaneous
                        if (!mixDeckPrepared && nextIdx != C.INDEX_UNSET && pos >= (startMs - 3000L) && pos < endMs) {
                            val nextItem = exo.getMediaItemAt(nextIdx)
                            mixDeckTargetIndex = nextIdx
                            mixDeckPrepared = true
                            deckB.setMediaItem(nextItem, entryMs)
                            deckB.volume = 0f
                            deckB.playbackParameters = PlaybackParameters(
                                (settings.defaultPlaybackSpeed * inInitSpeed).coerceIn(0.5f, 2.0f),
                                1.0f
                            )
                            deckB.prepare()
                            deckB.pause()
                            applyDeckBBassCut(if (useBassSwap) 1.0f else 0f)
                        }

                        if (exo.isPlaying && pos >= startMs && pos < endMs && nextIdx != C.INDEX_UNSET) {
                            if (!mixDeckActive) {
                                mixDeckActive = true
                                midpointCrossed = false
                                if (!mixDeckPrepared) {
                                    val nextItem = exo.getMediaItemAt(nextIdx)
                                    mixDeckTargetIndex = nextIdx
                                    mixDeckPrepared = true
                                    deckB.setMediaItem(nextItem, entryMs)
                                    deckB.prepare()
                                }
                                deckB.volume = 0.01f
                                deckB.playbackParameters = PlaybackParameters(
                                    (settings.defaultPlaybackSpeed * inInitSpeed).coerceIn(0.5f, 2.0f),
                                    1.0f
                                )
                                applyDeckBBassCut(if (useBassSwap) 1.0f else 0f)
                                deckB.play()
                            }

                            val progress = ((pos - startMs).toFloat() / actualDur.toFloat()).coerceIn(0f, 1f)
                            val theta = (progress * PI / 2.0)
                            val outVol = cos(theta).toFloat().coerceIn(0.0f, 1f)
                            val inVol = sin(theta).toFloat().coerceIn(0.0f, 1f)

                            exo.volume = outVol
                            deckB.volume = inVol

                            // Smooth pitch-preserving tempo ramp
                            if (outTargetSpeed != 1.0f || inInitSpeed != 1.0f) {
                                if (progress < 0.5f) {
                                    val p1 = (progress * 2f).coerceIn(0f, 1f)
                                    val outSpd = settings.defaultPlaybackSpeed * (1f + (outTargetSpeed - 1f) * p1)
                                    exo.playbackParameters = PlaybackParameters(outSpd.coerceIn(0.5f, 2.0f), 1.0f)
                                    deckB.playbackParameters = PlaybackParameters((settings.defaultPlaybackSpeed * inInitSpeed).coerceIn(0.5f, 2.0f), 1.0f)
                                } else {
                                    val p2 = ((progress - 0.5f) * 2f).coerceIn(0f, 1f)
                                    val inSpd = settings.defaultPlaybackSpeed * (inInitSpeed + (1f - inInitSpeed) * p2)
                                    deckB.playbackParameters = PlaybackParameters(inSpd.coerceIn(0.5f, 2.0f), 1.0f)
                                }
                            }

                            // Bass swap: cut incoming bass until midpoint, then bring bass in smoothly
                            if (useBassSwap) {
                                val cutAmount = when {
                                    progress < 0.42f -> 1.0f
                                    progress < 0.62f -> 1.0f - ((progress - 0.42f) / 0.20f)
                                    else -> 0f
                                }
                                applyDeckBBassCut(cutAmount)
                            }

                            // Midpoint metadata, notification, lyrics, widget & ListeningTracker switch
                            if (progress >= 0.50f && !midpointCrossed) {
                                midpointCrossed = true
                                val nextItem = deckB.currentMediaItem
                                listeningTracker?.onAutoMixMidpointHandoff(nextItem)
                                pushWidgetStateForItem(nextItem, exo.isPlaying, app)
                            }
                        } else if (exo.isPlaying && pos >= endMs && mixDeckActive) {
                            // Complete seamless handoff to main player
                            val handoffPos = deckB.currentPosition.coerceAtLeast(entryMs)
                            val targetIdx = mixDeckTargetIndex
                            handoffInProgress = true
                            stopMixDeck()
                            exo.volume = 1f
                            exo.playbackParameters = PlaybackParameters(settings.defaultPlaybackSpeed, 1.0f)
                            if (targetIdx != C.INDEX_UNSET && targetIdx < exo.mediaItemCount) {
                                exo.seekTo(targetIdx, handoffPos)
                            } else if (exo.hasNextMediaItem()) {
                                exo.seekToNextMediaItem()
                            }
                        }
                    }
                }

                if (exo.isPlaying && exo.duration > 0L) {
                    val pos = if (midpointCrossed && mixDeckActive) deckB.currentPosition.coerceAtLeast(0L) else exo.currentPosition.coerceAtLeast(0L)
                    val dur = if (midpointCrossed && mixDeckActive && deckB.duration > 0L) deckB.duration else exo.duration.coerceAtLeast(0L)
                    WidgetUpdater.pushProgressIfInteractive(this@PlaybackService, pos, dur)
                }
                val now = System.currentTimeMillis()
                if (exo.isPlaying && now - lastSave > 5000L) {
                    lastSave = now
                    saveResumeSnapshot(exo, app)
                }
            }
        }
    }

    private fun cancelActiveBlend(exo: ExoPlayer, app: NothingMusicApp) {
        stopMixDeck()
        exo.volume = 1f
        serviceScope.launch {
            val settings = app.container.preferences.getSettingsOnce()
            exo.playbackParameters = PlaybackParameters(settings.defaultPlaybackSpeed, 1.0f)
        }
    }

    private fun stopMixDeck() {
        mixDeckActive = false
        mixDeckPrepared = false
        midpointCrossed = false
        mixDeckTargetIndex = C.INDEX_UNSET
        applyDeckBBassCut(0f)
        runCatching {
            mixDeckPlayer?.pause()
            mixDeckPlayer?.clearMediaItems()
        }
    }

    private fun prepareAutoMixPlan(exo: ExoPlayer, app: NothingMusicApp) {
        val curItem = exo.currentMediaItem ?: return
        val curId = curItem.mediaId.toLongOrNull() ?: return
        val nextIdx = exo.nextMediaItemIndex
        val nextId = if (nextIdx != C.INDEX_UNSET) exo.getMediaItemAt(nextIdx).mediaId.toLongOrNull() ?: -1L else -1L

        if (curId == plannedForCurId && nextId == plannedForNextId && currentPlan != null) return

        serviceScope.launch(Dispatchers.IO) {
            val db = app.container.database
            val outSong = db.songDao().getSongById(curId) ?: return@launch
            val outAnalysis = db.songAnalysisDao().getAnalysis(curId)
            if (outAnalysis != null && outAnalysis.bpm > 40f) {
                currentBpm = outAnalysis.bpm
            }
            if (nextId <= 0L) {
                currentPlan = null
                plannedForCurId = curId
                plannedForNextId = -1L
                return@launch
            }
            val inSong = db.songDao().getSongById(nextId) ?: return@launch
            val inAnalysis = db.songAnalysisDao().getAnalysis(nextId)
            val settings = app.container.preferences.getSettingsOnce()

            val plan = AutoMixPlanner.plan(
                outgoing = outSong,
                incoming = inSong,
                outAnalysis = outAnalysis,
                inAnalysis = inAnalysis,
                lengthPref = settings.autoMixLength,
                autoMixEnabled = settings.autoMixEnabled && settings.transitionMode == TransitionMode.AUTOMIX,
                isAlbumPlayback = isAlbumPlayback
            )
            currentPlan = plan
            plannedForCurId = curId
            plannedForNextId = nextId
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val act = intent?.action
        if (act != null) {
            val exo = player
            val app = application as NothingMusicApp
            when (act) {
                ACTION_WIDGET_PLAY_PAUSE -> {
                    if (exo != null) {
                        if (exo.mediaItemCount == 0) {
                            restoreQueueAndPlay(exo, app, startPlaying = true)
                        } else if (exo.isPlaying) {
                            exo.pause()
                        } else {
                            if (exo.playbackState == Player.STATE_IDLE) exo.prepare()
                            exo.play()
                        }
                    }
                }
                ACTION_WIDGET_NEXT -> exo?.let {
                    if (it.mediaItemCount == 0) restoreQueueAndPlay(it, app, startPlaying = true)
                    else if (it.hasNextMediaItem()) it.seekToNextMediaItem()
                }
                ACTION_WIDGET_PREV -> exo?.let {
                    if (it.mediaItemCount == 0) restoreQueueAndPlay(it, app, startPlaying = true)
                    else if (it.currentPosition > 3000L) it.seekTo(0L)
                    else if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem()
                }
                ACTION_WIDGET_TOGGLE_SHUFFLE -> exo?.let {
                    it.shuffleModeEnabled = !it.shuffleModeEnabled
                    pushWidgetState(it)
                }
                ACTION_WIDGET_CYCLE_REPEAT -> exo?.let {
                    it.repeatMode = when (it.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    pushWidgetState(it)
                }
                ACTION_WIDGET_PLAY_SONG -> {
                    val songId = intent.getLongExtra(EXTRA_SONG_ID, -1L)
                    if (exo != null && songId > 0L) {
                        serviceScope.launch {
                            val all = app.container.database.songDao().getAllSongsOnce()
                            val idx = all.indexOfFirst { it.id == songId }
                            if (idx >= 0) {
                                exo.setMediaItems(all.map { it.toMediaItem() }, idx, 0L)
                                exo.prepare()
                                exo.play()
                            }
                        }
                    }
                }
                ACTION_WIDGET_PLAY_FAVORITES -> {
                    if (exo != null) {
                        serviceScope.launch {
                            val favs = app.container.database.songDao().observeFavorites().first()
                            val list = if (favs.isNotEmpty()) favs.shuffled() else app.container.database.songDao().getAllSongsOnce().shuffled()
                            if (list.isNotEmpty()) {
                                isAlbumPlayback = false
                                exo.setMediaItems(list.map { it.toMediaItem() }, 0, 0L)
                                exo.prepare()
                                exo.play()
                            }
                        }
                    }
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun restoreQueueAndPlay(exo: ExoPlayer, app: NothingMusicApp, startPlaying: Boolean) {
        serviceScope.launch {
            val resume = app.container.preferences.getResumeState()
            val songs = if (resume.lastQueueIds.isNotEmpty()) {
                val byId = app.container.database.songDao().getSongsByIds(resume.lastQueueIds).associateBy { it.id }
                resume.lastQueueIds.mapNotNull { byId[it] }
            } else {
                app.container.database.songDao().getAllSongsOnce()
            }
            if (songs.isNotEmpty()) {
                val startIdx = songs.indexOfFirst { it.id == resume.lastSongId }.coerceAtLeast(0)
                exo.setMediaItems(songs.map { it.toMediaItem() }, startIdx, resume.lastPositionMs)
                exo.prepare()
                if (startPlaying) exo.play()
            }
        }
    }

    private fun SongEntity.toMediaItem(): MediaItem {
        val artUri = if (albumId > 0L) Uri.parse("content://media/external/audio/albumart/$albumId") else null
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setAlbumArtist(albumArtist)
            .setArtworkUri(artUri)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun pushWidgetState(exo: ExoPlayer) {
        val item = if (midpointCrossed && mixDeckActive) mixDeckPlayer?.currentMediaItem else exo.currentMediaItem
        pushWidgetStateForItem(item, exo.isPlaying, application as NothingMusicApp)
    }

    private fun pushWidgetStateForItem(item: MediaItem?, isPlaying: Boolean, app: NothingMusicApp) {
        val exo = player ?: return
        val meta = item?.mediaMetadata
        val title = meta?.title?.toString() ?: ""
        val artist = meta?.artist?.toString() ?: ""
        val songId = item?.mediaId?.toLongOrNull() ?: -1L
        val pos = if (midpointCrossed && mixDeckActive) mixDeckPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L else exo.currentPosition.coerceAtLeast(0L)
        val dur = if (midpointCrossed && mixDeckActive && (mixDeckPlayer?.duration ?: 0L) > 0L) mixDeckPlayer?.duration ?: 0L else exo.duration.coerceAtLeast(0L)
        val nextIdx = exo.nextMediaItemIndex
        val nextMeta = if (nextIdx != C.INDEX_UNSET && nextIdx < exo.mediaItemCount) exo.getMediaItemAt(nextIdx).mediaMetadata else null
        val nextTitle = nextMeta?.title?.toString() ?: ""
        val nextArtist = nextMeta?.artist?.toString() ?: ""
        val shuf = exo.shuffleModeEnabled
        val rep = exo.repeatMode
        serviceScope.launch {
            val albumId = if (songId > 0L) app.container.database.songDao().getSongById(songId)?.albumId ?: 0L else 0L
            WidgetUpdater.pushPlaybackState(
                context = this@PlaybackService,
                songId = songId,
                title = title,
                artist = artist,
                albumId = albumId,
                isPlaying = isPlaying,
                positionMs = pos,
                durationMs = dur,
                shuffleEnabled = shuf,
                repeatMode = rep,
                nextTitle = nextTitle,
                nextArtist = nextArtist
            )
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

    private fun attachDeckBEqualizer(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        runCatching {
            deckBEqualizer?.release()
            deckBEqualizer = Equalizer(0, sessionId).apply { enabled = false }
        }
    }

    private fun applyDeckBBassCut(cutAmount: Float) {
        runCatching {
            val eq = deckBEqualizer ?: return
            if (cutAmount <= 0.02f) {
                eq.enabled = false
                return
            }
            eq.enabled = true
            val minLv = eq.bandLevelRange[0].toInt()
            val numBands = eq.numberOfBands.toInt()
            if (numBands >= 1) {
                eq.setBandLevel(0.toShort(), (minLv * cutAmount).toInt().toShort())
            }
            if (numBands >= 4) {
                eq.setBandLevel(1.toShort(), (minLv * cutAmount * 0.65f).toInt().toShort())
            }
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
        runCatching { deckBEqualizer?.release() }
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
        const val CMD_GET_AUTOMIX_STATE = "com.nothing.music.GET_AUTOMIX_STATE"
        const val ACTION_WIDGET_PLAY_PAUSE = "com.nothing.music.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.nothing.music.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "com.nothing.music.WIDGET_PREV"
        const val ACTION_WIDGET_TOGGLE_SHUFFLE = "com.nothing.music.WIDGET_TOGGLE_SHUFFLE"
        const val ACTION_WIDGET_CYCLE_REPEAT = "com.nothing.music.WIDGET_CYCLE_REPEAT"
        const val ACTION_WIDGET_PLAY_SONG = "com.nothing.music.WIDGET_PLAY_SONG"
        const val ACTION_WIDGET_PLAY_FAVORITES = "com.nothing.music.WIDGET_PLAY_FAVORITES"
        const val EXTRA_SONG_ID = "extra_song_id"
    }
}
