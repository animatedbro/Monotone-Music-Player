package com.nothing.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.Equalizer
import android.os.Bundle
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
import com.nothing.music.data.db.PlayHistoryEntity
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
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var monitorJob: Job? = null
    private var lastTrackId: Long = -1L
    private var trackStartTimeMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        val app = application as NothingMusicApp

        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exo.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val prevId = lastTrackId
                val newId = mediaItem?.mediaId?.toLongOrNull() ?: -1L
                if (prevId > 0L && prevId != newId) {
                    val elapsed = System.currentTimeMillis() - trackStartTimeMs
                    val completed = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                    val skipped = !completed && elapsed < 25_000L
                    serviceScope.launch(Dispatchers.IO) {
                        val db = app.container.database
                        if (skipped) {
                            db.songDao().incrementSkipCount(prevId, System.currentTimeMillis())
                        } else {
                            db.songDao().incrementPlayCount(prevId, System.currentTimeMillis())
                        }
                        db.historyDao().insert(
                            PlayHistoryEntity(
                                songId = prevId,
                                playedAt = System.currentTimeMillis(),
                                durationPlayedMs = elapsed.coerceAtLeast(0L),
                                completed = completed,
                                skipped = skipped
                            )
                        )
                    }
                }
                lastTrackId = newId
                trackStartTimeMs = System.currentTimeMillis()
                saveResumeSnapshot(exo, app)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) {
                    saveResumeSnapshot(exo, app)
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachEqualizer(audioSessionId, app)
            }
        })

        player = exo
        attachEqualizer(exo.audioSessionId, app)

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
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
            .build()

        // Crossfade & periodic resume snapshot monitor
        monitorJob = serviceScope.launch {
            var lastSave = 0L
            while (isActive) {
                delay(250L)
                val settings = app.container.preferences.getSettingsOnce()
                if (exo.isPlaying && settings.crossfadeMs > 0 && exo.duration > 0L) {
                    val remaining = exo.duration - exo.currentPosition
                    if (remaining in 1L..settings.crossfadeMs.toLong() && exo.hasNextMediaItem()) {
                        val ratio = (remaining.toFloat() / settings.crossfadeMs.toFloat()).coerceIn(0.05f, 1f)
                        exo.volume = ratio
                    } else if (exo.volume < 1f) {
                        exo.volume = (exo.volume + 0.15f).coerceAtMost(1f)
                    }
                } else if (exo.volume != 1f) {
                    exo.volume = 1f
                }

                val now = System.currentTimeMillis()
                if (exo.isPlaying && now - lastSave > 5000L) {
                    lastSave = now
                    saveResumeSnapshot(exo, app)
                }
            }
        }
    }

    private fun saveResumeSnapshot(exo: ExoPlayer, app: NothingMusicApp) {
        val currentId = exo.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val pos = exo.currentPosition.coerceAtLeast(0L)
        val queueIds = (0 until exo.mediaItemCount).mapNotNull {
            exo.getMediaItemAt(it).mediaId.toLongOrNull()
        }
        serviceScope.launch(Dispatchers.IO) {
            app.container.preferences.saveResumeState(currentId, pos, queueIds)
        }
    }

    private fun attachEqualizer(sessionId: Int, app: NothingMusicApp) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        runCatching {
            equalizer?.release()
            equalizer = Equalizer(0, sessionId)
            serviceScope.launch {
                val settings = app.container.preferences.getSettingsOnce()
                applyEqBands(settings.eqEnabled, settings.eqBands.toIntArray())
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
                val level = bandsMb[i].coerceIn(minLv, maxLv).toShort()
                eq.setBandLevel(i.toShort(), level)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        runCatching { equalizer?.release() }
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
    }
}
