package com.nothing.music.playback

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.nothing.music.data.db.SongDao
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.prefs.UserPreferences
import com.nothing.music.domain.SmartShuffleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RepeatState { OFF, ALL, ONE }

data class PlaybackUiState(
    val currentSong: SongEntity? = null,
    val queue: List<SongEntity> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val normalShuffle: Boolean = false,
    val smartShuffle: Boolean = false,
    val repeatState: RepeatState = RepeatState.OFF,
    val playbackSpeed: Float = 1.0f,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val sleepTimerRemainingSec: Int? = null,
    val audioSessionId: Int = 0,
    val isSpatialAudioHardwareSupported: Boolean = false,
    val isAutoMixing: Boolean = false
)

class PlayerController(
    private val context: Context,
    private val songDao: SongDao,
    private val prefs: UserPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var songLookup: Map<Long, SongEntity> = emptyMap()
    private var sleepJob: Job? = null
    private var restoredOnce = false

    init {
        connect()
        startPositionTicker()
    }

    private fun connect() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val ctrl = future.get()
                controller = ctrl
                ctrl.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) = syncFromController()
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = syncFromController()
                    override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = syncFromController()
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        syncFromController()
                        if (playbackState == Player.STATE_ENDED) {
                            scope.launch { triggerAutoPlayIfEnabled() }
                        }
                    }
                    override fun onRepeatModeChanged(repeatMode: Int) = syncFromController()
                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = syncFromController()
                })
                scope.launch {
                    restoreLastSessionIfNeeded(ctrl)
                    syncFromController()
                    fetchAudioSessionId()
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private suspend fun restoreLastSessionIfNeeded(ctrl: MediaController) {
        if (restoredOnce) return
        restoredOnce = true
        if (ctrl.mediaItemCount > 0) return

        val settings = prefs.getSettingsOnce()
        ctrl.setPlaybackSpeed(settings.defaultPlaybackSpeed)
        ctrl.repeatMode = when (settings.repeatMode) {
            1 -> Player.REPEAT_MODE_ALL
            2 -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        ctrl.shuffleModeEnabled = settings.normalShuffleEnabled

        val resume = prefs.getResumeState()
        if (resume.lastQueueIds.isNotEmpty()) {
            val songs = songDao.getSongsByIds(resume.lastQueueIds)
            val byId = songs.associateBy { it.id }
            val ordered = resume.lastQueueIds.mapNotNull { byId[it] }
            if (ordered.isNotEmpty()) {
                songLookup = songLookup + byId
                val startIdx = ordered.indexOfFirst { it.id == resume.lastSongId }.coerceAtLeast(0)
                ctrl.setMediaItems(ordered.map { it.toMediaItem() }, startIdx, resume.lastPositionMs)
                ctrl.prepare()
                ctrl.pause()
            }
        }
    }

    private fun startPositionTicker() {
        scope.launch {
            while (isActive) {
                val ctrl = controller
                if (ctrl != null) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.coerceAtLeast(0L)
                    val abStart = _state.value.abLoopStartMs
                    val abEnd = _state.value.abLoopEndMs
                    if (abStart != null && abEnd != null && abEnd > abStart && pos >= abEnd) {
                        ctrl.seekTo(abStart)
                    }
                    _state.value = _state.value.copy(
                        positionMs = pos,
                        durationMs = if (dur > 0L) dur else (_state.value.currentSong?.durationMs ?: 0L),
                        isPlaying = ctrl.isPlaying
                    )
                    if (ctrl.isPlaying) {
                        val amFuture = ctrl.sendCustomCommand(
                            SessionCommand(PlaybackService.CMD_GET_AUTOMIX_STATE, Bundle.EMPTY),
                            Bundle.EMPTY
                        )
                        amFuture.addListener({
                            runCatching {
                                val res = amFuture.get().extras
                                val mixing = res.getBoolean("isAutoMixing", false)
                                val crossed = res.getBoolean("midpointCrossed", false)
                                val activeId = res.getLong("activeSongId", -1L)
                                val activePos = res.getLong("activePositionMs", pos)
                                val activeDur = res.getLong("activeDurationMs", dur)
                                val activeSong = if (crossed && activeId > 0L) songLookup[activeId] else _state.value.currentSong
                                _state.value = _state.value.copy(
                                    isAutoMixing = mixing,
                                    currentSong = activeSong ?: _state.value.currentSong,
                                    positionMs = if (crossed) activePos else _state.value.positionMs,
                                    durationMs = if (crossed && activeDur > 0L) activeDur else _state.value.durationMs
                                )
                            }
                        }, ContextCompat.getMainExecutor(context))
                    } else if (_state.value.isAutoMixing) {
                        _state.value = _state.value.copy(isAutoMixing = false)
                    }
                }
                delay(200L)
            }
        }
    }

    private fun syncFromController() {
        val ctrl = controller ?: return
        val items = (0 until ctrl.mediaItemCount).mapNotNull { idx ->
            val id = ctrl.getMediaItemAt(idx).mediaId.toLongOrNull() ?: return@mapNotNull null
            songLookup[id]
        }
        val currentId = ctrl.currentMediaItem?.mediaId?.toLongOrNull()
        val currentSong = currentId?.let { songLookup[it] } ?: items.getOrNull(ctrl.currentMediaItemIndex)
        val repeat = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatState.ALL
            Player.REPEAT_MODE_ONE -> RepeatState.ONE
            else -> RepeatState.OFF
        }
        _state.value = _state.value.copy(
            currentSong = currentSong,
            queue = items,
            currentIndex = ctrl.currentMediaItemIndex,
            isPlaying = ctrl.isPlaying,
            repeatState = repeat,
            normalShuffle = ctrl.shuffleModeEnabled && !_state.value.smartShuffle,
            playbackSpeed = ctrl.playbackParameters.speed
        )
    }

    fun updateSongCache(songs: List<SongEntity>) {
        if (songs.isNotEmpty()) {
            songLookup = songLookup + songs.associateBy { it.id }
            syncFromController()
        }
    }

    fun playQueue(songs: List<SongEntity>, startIndex: Int = 0, shuffle: Boolean = false, isAlbumPlayback: Boolean = false) {
        val ctrl = controller ?: return
        if (songs.isEmpty()) return
        songLookup = songLookup + songs.associateBy { it.id }
        val finalQueue = if (shuffle) songs.shuffled() else songs
        val idx = if (shuffle) 0 else startIndex.coerceIn(0, finalQueue.lastIndex)
        ctrl.setMediaItems(finalQueue.map { it.toMediaItem() }, idx, 0L)
        ctrl.prepare()
        ctrl.play()
        val albumBundle = Bundle().apply { putBoolean("isAlbum", isAlbumPlayback) }
        ctrl.sendCustomCommand(SessionCommand(PlaybackService.CMD_SET_ALBUM_MODE, Bundle.EMPTY), albumBundle)
        syncFromController()
    }

    fun playNext(song: SongEntity) {
        val ctrl = controller ?: return
        songLookup = songLookup + (song.id to song)
        if (ctrl.mediaItemCount == 0) {
            playQueue(listOf(song), 0)
        } else {
            val insertIdx = (ctrl.currentMediaItemIndex + 1).coerceAtMost(ctrl.mediaItemCount)
            ctrl.addMediaItem(insertIdx, song.toMediaItem())
            syncFromController()
        }
    }

    fun addToQueue(song: SongEntity) {
        val ctrl = controller ?: return
        songLookup = songLookup + (song.id to song)
        if (ctrl.mediaItemCount == 0) {
            playQueue(listOf(song), 0)
        } else {
            ctrl.addMediaItem(song.toMediaItem())
            syncFromController()
        }
    }

    fun removeFromQueue(index: Int) {
        val ctrl = controller ?: return
        if (index in 0 until ctrl.mediaItemCount) {
            ctrl.removeMediaItem(index)
            syncFromController()
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        val ctrl = controller ?: return
        if (from in 0 until ctrl.mediaItemCount && to in 0 until ctrl.mediaItemCount && from != to) {
            ctrl.moveMediaItem(from, to)
            syncFromController()
        }
    }

    fun clearQueueExceptCurrent() {
        val ctrl = controller ?: return
        val cur = ctrl.currentMediaItemIndex
        for (i in ctrl.mediaItemCount - 1 downTo 0) {
            if (i != cur) ctrl.removeMediaItem(i)
        }
        syncFromController()
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying) ctrl.pause() else {
            if (ctrl.playbackState == Player.STATE_IDLE) ctrl.prepare()
            ctrl.play()
        }
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms.coerceAtLeast(0L))
    }

    fun next() {
        val ctrl = controller ?: return
        if (ctrl.hasNextMediaItem()) ctrl.seekToNextMediaItem()
    }

    fun previous() {
        val ctrl = controller ?: return
        if (ctrl.currentPosition > 3000L) {
            ctrl.seekTo(0L)
        } else if (ctrl.hasPreviousMediaItem()) {
            ctrl.seekToPreviousMediaItem()
        }
    }

    fun toggleNormalShuffle() {
        val ctrl = controller ?: return
        val newVal = !ctrl.shuffleModeEnabled
        ctrl.shuffleModeEnabled = newVal
        _state.value = _state.value.copy(normalShuffle = newVal, smartShuffle = false)
        scope.launch { prefs.setShuffleModes(normal = newVal, smart = false) }
    }

    fun toggleSmartShuffle(library: List<SongEntity>, listenedMsBySong: Map<Long, Long> = emptyMap()) {
        val ctrl = controller ?: return
        val enable = !_state.value.smartShuffle
        if (enable) {
            ctrl.shuffleModeEnabled = false
            val current = _state.value.currentSong
            val smartList = SmartShuffleEngine.buildSmartQueue(library, current, listenedMsBySong)
            if (smartList.isNotEmpty()) {
                songLookup = songLookup + smartList.associateBy { it.id }
                val pos = ctrl.currentPosition
                val wasPlaying = ctrl.isPlaying
                ctrl.setMediaItems(smartList.map { it.toMediaItem() }, 0, if (current != null) pos else 0L)
                ctrl.prepare()
                if (wasPlaying) ctrl.play()
            }
            _state.value = _state.value.copy(smartShuffle = true, normalShuffle = false)
            scope.launch { prefs.setShuffleModes(normal = false, smart = true) }
        } else {
            _state.value = _state.value.copy(smartShuffle = false)
            scope.launch { prefs.setShuffleModes(normal = false, smart = false) }
        }
    }

    fun cycleRepeatMode() {
        val ctrl = controller ?: return
        val nextMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        ctrl.repeatMode = nextMode
        val prefVal = when (nextMode) {
            Player.REPEAT_MODE_ALL -> 1
            Player.REPEAT_MODE_ONE -> 2
            else -> 0
        }
        scope.launch { prefs.setRepeatMode(prefVal) }
        syncFromController()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        controller?.setPlaybackSpeed(clamped)
        _state.value = _state.value.copy(playbackSpeed = clamped)
        scope.launch { prefs.setPlaybackSpeed(clamped) }
    }

    fun toggleAbLoopPoint() {
        val cur = _state.value
        val pos = cur.positionMs
        when {
            cur.abLoopStartMs == null -> _state.value = cur.copy(abLoopStartMs = pos, abLoopEndMs = null)
            cur.abLoopEndMs == null -> {
                if (pos > cur.abLoopStartMs + 500L) {
                    _state.value = cur.copy(abLoopEndMs = pos)
                } else {
                    _state.value = cur.copy(abLoopStartMs = null, abLoopEndMs = null)
                }
            }
            else -> _state.value = cur.copy(abLoopStartMs = null, abLoopEndMs = null)
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _state.value = _state.value.copy(sleepTimerRemainingSec = null)
            return
        }
        var remaining = minutes * 60
        _state.value = _state.value.copy(sleepTimerRemainingSec = remaining)
        sleepJob = scope.launch {
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.value = _state.value.copy(sleepTimerRemainingSec = remaining)
            }
            if (remaining <= 0) {
                controller?.pause()
                _state.value = _state.value.copy(sleepTimerRemainingSec = null)
            }
        }
    }

    fun applyEqualizer(enabled: Boolean, bands: List<Int>) {
        val ctrl = controller ?: return
        val args = Bundle().apply {
            putBoolean("enabled", enabled)
            putIntArray("bands", bands.toIntArray())
        }
        ctrl.sendCustomCommand(SessionCommand(PlaybackService.CMD_APPLY_EQ, Bundle.EMPTY), args)
        scope.launch { prefs.setEq(enabled, bands) }
    }

    private suspend fun triggerAutoPlayIfEnabled() {
        val ctrl = controller ?: return
        val settings = prefs.getSettingsOnce()
        if (!settings.autoPlayEnabled || ctrl.repeatMode != Player.REPEAT_MODE_OFF) return
        val current = _state.value.currentSong ?: return
        val all = songDao.getAllSongsOnce()
        val recs = SmartShuffleEngine.buildSmartQueue(all, current).drop(1).take(12)
        if (recs.isNotEmpty()) {
            songLookup = songLookup + recs.associateBy { it.id }
            val startIdx = ctrl.mediaItemCount
            ctrl.addMediaItems(recs.map { it.toMediaItem() })
            ctrl.seekToDefaultPosition(startIdx)
            ctrl.play()
            syncFromController()
        }
    }

    fun startStation(seed: SongEntity, allSongs: List<SongEntity>) {
        val stationQueue = SmartShuffleEngine.buildSmartQueue(allSongs, seed)
        playQueue(stationQueue, 0, shuffle = false, isAlbumPlayback = false)
    }

    fun refreshAudioFx() {
        controller?.sendCustomCommand(SessionCommand(PlaybackService.CMD_REFRESH_AUDIO_FX, Bundle.EMPTY), Bundle.EMPTY)
    }

    private fun fetchAudioSessionId() {
        val ctrl = controller ?: return
        val future = ctrl.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_GET_AUDIO_SESSION, Bundle.EMPTY),
            Bundle.EMPTY
        )
        future.addListener({
            runCatching {
                val res = future.get()
                val sid = res.extras.getInt("audioSessionId", 0)
                val spatialSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    am?.spatializer?.isAvailable == true
                } else false
                _state.value = _state.value.copy(audioSessionId = sid, isSpatialAudioHardwareSupported = spatialSupported)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun jumpToQueueIndex(index: Int) {
        val ctrl = controller ?: return
        if (index in 0 until ctrl.mediaItemCount) {
            ctrl.seekToDefaultPosition(index)
            ctrl.play()
        }
    }

    private fun SongEntity.toMediaItem(): MediaItem {
        val artUri = if (albumId > 0L) {
            Uri.parse("content://media/external/audio/albumart/$albumId")
        } else null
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
}
