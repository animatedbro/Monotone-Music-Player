package com.nothing.music.playback

import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.nothing.music.data.db.AppDatabase
import com.nothing.music.data.db.ListeningEventEntity
import com.nothing.music.data.db.PlayHistoryEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ListeningTracker(
    private val player: Player,
    private val db: AppDatabase,
    private val scope: CoroutineScope
) : Player.Listener {

    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    private var tickerJob: Job? = null
    private var lastElapsedMs: Long = 0L
    private var lastFlushElapsedMs: Long = 0L

    private var currentRowId: Long = 0L
    private var currentSongId: Long = -1L
    private var startTimestamp: Long = 0L
    private var listenedMs: Long = 0L
    private var mediaTimeMs: Long = 0L
    private var playCounted: Boolean = false
    private var songDurationMs: Long = 0L
    @Volatile private var autoMixHandoffSongId: Long = -1L

    private var titleSnapshot: String = ""
    private var artistSnapshot: String = ""
    private var albumSnapshot: String = ""
    private var genreSnapshot: String = "Unknown"
    private var albumIdSnapshot: Long = 0L

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
            if (currentSongId <= 0L) {
                startNewSession(player.currentMediaItem)
            }
            lastElapsedMs = SystemClock.elapsedRealtime()
            lastFlushElapsedMs = lastElapsedMs
            startTicker()
        } else {
            accumulateDelta()
            stopTicker()
            flushCurrentSession(force = true)
        }
    }

    fun onAutoMixMidpointHandoff(nextItem: MediaItem?) {
        val nextId = nextItem?.mediaId?.toLongOrNull() ?: -1L
        if (nextId <= 0L || nextId == currentSongId) return
        accumulateDelta()
        val prevSongId = currentSongId
        val prevListened = listenedMs
        flushCurrentSession(force = true)
        if (prevSongId > 0L && prevListened > 0L) {
            scope.launch(Dispatchers.IO) {
                db.historyDao().insert(
                    PlayHistoryEntity(
                        songId = prevSongId,
                        playedAt = System.currentTimeMillis(),
                        durationPlayedMs = prevListened,
                        completed = true,
                        skipped = false
                    )
                )
            }
        }
        autoMixHandoffSongId = nextId
        startNewSession(nextItem)
        if (player.isPlaying) {
            lastElapsedMs = SystemClock.elapsedRealtime()
            lastFlushElapsedMs = lastElapsedMs
            startTicker()
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val incomingId = mediaItem?.mediaId?.toLongOrNull() ?: -1L
        if (incomingId > 0L && incomingId == autoMixHandoffSongId) {
            autoMixHandoffSongId = -1L
            return
        }
        autoMixHandoffSongId = -1L
        accumulateDelta()
        val prevSongId = currentSongId
        val prevListened = listenedMs
        val wasAuto = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO

        // Flush completed/previous song
        flushCurrentSession(force = true)

        if (prevSongId > 0L && prevListened > 0L) {
            val skipped = !wasAuto && prevListened < 10_000L
            scope.launch(Dispatchers.IO) {
                if (skipped) {
                    db.songDao().incrementSkipCount(prevSongId, System.currentTimeMillis())
                }
                db.historyDao().insert(
                    PlayHistoryEntity(
                        songId = prevSongId,
                        playedAt = System.currentTimeMillis(),
                        durationPlayedMs = prevListened,
                        completed = wasAuto,
                        skipped = skipped
                    )
                )
            }
        }

        startNewSession(mediaItem)
        if (player.isPlaying) {
            lastElapsedMs = SystemClock.elapsedRealtime()
            lastFlushElapsedMs = lastElapsedMs
            startTicker()
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
    ) {
        if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
            // Handles Repeat One (looping same song) & Repeat All transitions!
            // Only start a fresh loop session if mediaItem didn't change (Repeat One),
            // because onMediaItemTransition handles item changes.
            if (oldPosition.mediaItemIndex == newPosition.mediaItemIndex && currentSongId > 0L) {
                accumulateDelta()
                flushCurrentSession(force = true)
                startNewSession(player.currentMediaItem)
                if (player.isPlaying) {
                    lastElapsedMs = SystemClock.elapsedRealtime()
                    lastFlushElapsedMs = lastElapsedMs
                }
            }
        } else if (reason == Player.DISCONTINUITY_REASON_SEEK) {
            // Seeking forward or backward must NOT add or remove listening time
            lastElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    private fun startNewSession(mediaItem: MediaItem?) {
        val songId = mediaItem?.mediaId?.toLongOrNull() ?: -1L
        currentRowId = 0L
        currentSongId = songId
        startTimestamp = System.currentTimeMillis()
        listenedMs = 0L
        mediaTimeMs = 0L
        playCounted = false

        val meta = mediaItem?.mediaMetadata
        titleSnapshot = meta?.title?.toString() ?: "Unknown"
        artistSnapshot = meta?.artist?.toString() ?: "Unknown Artist"
        albumSnapshot = meta?.albumTitle?.toString() ?: "Unknown Album"
        genreSnapshot = "Unknown"
        albumIdSnapshot = 0L
        songDurationMs = player.duration.coerceAtLeast(0L)

        if (songId != -1L) {
            scope.launch(Dispatchers.IO) {
                db.songDao().getSongById(songId)?.let { s ->
                    if (currentSongId == songId) {
                        titleSnapshot = s.title
                        artistSnapshot = s.artist
                        albumSnapshot = s.album
                        genreSnapshot = s.genre
                        albumIdSnapshot = s.albumId
                        if (s.durationMs > 0L) songDurationMs = s.durationMs
                    }
                }
            }
        }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive && player.isPlaying) {
                delay(1000L)
                if (!player.isPlaying) break
                accumulateDelta()
                val nowElapsed = SystemClock.elapsedRealtime()
                if (nowElapsed - lastFlushElapsedMs >= 5000L) {
                    lastFlushElapsedMs = nowElapsed
                    flushCurrentSession(force = false)
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun accumulateDelta() {
        if (!player.isPlaying || currentSongId == -1L) {
            lastElapsedMs = SystemClock.elapsedRealtime()
            return
        }
        val now = SystemClock.elapsedRealtime()
        val rawDelta = (now - lastElapsedMs).coerceIn(0L, 2500L)
        lastElapsedMs = now
        if (rawDelta <= 0L) return

        listenedMs += rawDelta
        val speed = player.playbackParameters.speed.coerceIn(0.25f, 3.0f)
        mediaTimeMs += (rawDelta * speed).toLong()

        if (!playCounted) {
            val dur = if (songDurationMs > 0L) songDurationMs else player.duration.coerceAtLeast(0L)
            val threshold = if (dur > 0L) minOf(30_000L, dur / 2L) else 30_000L
            if (listenedMs >= threshold) {
                playCounted = true
                val sid = currentSongId
                scope.launch(Dispatchers.IO) {
                    db.songDao().incrementPlayCount(sid, System.currentTimeMillis())
                }
            }
        }
    }

    fun flushCurrentSession(force: Boolean = true) {
        val sid = currentSongId
        if (sid == -1L || listenedMs < 1000L) return
        val endTs = System.currentTimeMillis()
        val startTs = startTimestamp
        val mKey = Instant.ofEpochMilli(startTs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(monthFormatter)

        val entity = ListeningEventEntity(
            id = currentRowId,
            songId = sid,
            startTimestamp = startTs,
            endTimestamp = endTs,
            listenedMs = listenedMs,
            mediaTimeMs = mediaTimeMs,
            playCounted = if (playCounted) 1 else 0,
            titleSnapshot = titleSnapshot.ifBlank { "Unknown" },
            artistSnapshot = artistSnapshot.ifBlank { "Unknown Artist" },
            albumSnapshot = albumSnapshot.ifBlank { "Unknown Album" },
            genreSnapshot = genreSnapshot.ifBlank { "Unknown" },
            albumIdSnapshot = albumIdSnapshot,
            monthKey = mKey
        )

        scope.launch(Dispatchers.IO) {
            val insertedId = db.listeningEventDao().upsert(entity)
            if (currentRowId == 0L && currentSongId == sid && startTimestamp == startTs) {
                currentRowId = insertedId
            }
        }
    }

    fun release() {
        accumulateDelta()
        stopTicker()
        flushCurrentSession(force = true)
    }
}
