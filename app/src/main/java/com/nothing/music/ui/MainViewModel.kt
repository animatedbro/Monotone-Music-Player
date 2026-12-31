package com.nothing.music.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.nothing.music.NothingMusicApp
import com.nothing.music.data.db.DailyMixEntity
import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.PlaylistEntity
import com.nothing.music.data.db.PlaylistSongCrossRef
import com.nothing.music.data.db.PlaylistWithCount
import com.nothing.music.data.db.SearchHistoryEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.backup.BackupPreview
import com.nothing.music.data.backup.BackupSection
import com.nothing.music.data.backup.RecentBackupInfo
import com.nothing.music.data.canvas.CanvasRepository
import com.nothing.music.data.update.UpdateState
import java.io.File
import com.nothing.music.data.lyrics.LrcLibResponse
import com.nothing.music.data.prefs.AppSettings
import com.nothing.music.data.prefs.SortField
import com.nothing.music.data.prefs.HapticIntensity
import com.nothing.music.data.prefs.HapticMode
import com.nothing.music.data.prefs.PinAction
import com.nothing.music.data.prefs.ThemeMode
import com.nothing.music.data.prefs.AlbumScreenStyle
import com.nothing.music.data.prefs.LyricsStyle
import com.nothing.music.data.prefs.HomeScreenStyle
import com.nothing.music.data.prefs.NowPlayingStyle
import com.nothing.music.data.prefs.AutoMixLength
import com.nothing.music.data.prefs.TransitionMode
import com.nothing.music.data.tags.TagEditRequest
import com.nothing.music.data.tags.TagEditResult
import com.nothing.music.domain.SearchEngine
import com.nothing.music.domain.SearchResults
import com.nothing.music.data.db.ListeningEventEntity
import com.nothing.music.data.db.PinnedItemEntity
import com.nothing.music.worker.AutoMixAnalysisWorker
import com.nothing.music.worker.BulkLyricsWorker
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as NothingMusicApp
    private val c = app.container
    private val db = c.database
    private val canvasRepo = CanvasRepository(application, db.canvasMappingDao())
    val canvasMatchedCount = canvasRepo.observeMatchedCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val settings: StateFlow<AppSettings> = c.preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val playbackState = c.playerController.state

    val currentSongId: StateFlow<Long?> = playbackState
        .map { it.currentSong?.id }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val currentSongFlow: StateFlow<SongEntity?> = playbackState
        .map { it.currentSong }
        .distinctUntilChanged { old, new -> old?.id == new?.id && old?.isFavorite == new?.isFavorite }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val isPlayingFlow: StateFlow<Boolean> = playbackState
        .map { it.isPlaying }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val allSongs: StateFlow<List<SongEntity>> = db.songDao().observeAllSongs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val analyzedSongCount: StateFlow<Int> = db.songAnalysisDao().observeAnalyzedCount()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val sortedSongs: StateFlow<List<SongEntity>> = combine(allSongs, settings) { songs, s ->
        val cmp: Comparator<SongEntity> = when (s.sortField) {
            SortField.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.ARTIST -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist }
            SortField.YEAR -> compareBy { it.year }
            SortField.DATE_ADDED -> compareBy { it.dateAddedSec }
            SortField.DURATION -> compareBy { it.durationMs }
            SortField.PLAY_COUNT -> compareBy { it.playCount }
        }
        val sorted = songs.sortedWith(cmp)
        if (s.sortAscending) sorted else sorted.reversed()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favorites: StateFlow<List<SongEntity>> = db.songDao().observeFavorites()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyPlayed: StateFlow<List<SongEntity>> = db.songDao().observeRecentlyPlayed()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val mostPlayed: StateFlow<List<SongEntity>> = db.songDao().observeMostPlayed()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyAdded: StateFlow<List<SongEntity>> = db.songDao().observeRecentlyAdded()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playlists: StateFlow<List<PlaylistWithCount>> = db.playlistDao().observePlaylistsWithCounts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pinnedItems: StateFlow<List<PinnedItemEntity>> = db.pinnedItemDao().observePins()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dailyMixes: StateFlow<List<DailyMixEntity>> = db.dailyMixDao().observeDailyMixes()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = db.searchHistoryDao().observeHistory()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val allCachedLyrics = db.lyricsDao().observeAllLyrics()

    val searchResults: StateFlow<SearchResults> = combine(
        _searchQuery.debounce(120L),
        allSongs,
        playlists,
        allCachedLyrics,
        settings
    ) { q, songs, pls, lyr, st ->
        SearchEngine.search(q, songs, pls, lyr, st.multiArtistParsing)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Lazily, SearchResults())

    val currentLyrics: StateFlow<LyricsCacheEntity?> = playbackState.flatMapLatest { state ->
        val song = state.currentSong
        if (song == null) flowOf(null) else c.lyricsRepository.observeLyrics(song.id)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    val currentSongBpm: StateFlow<Float> = currentSongId.flatMapLatest { id ->
        if (id == null) flowOf(110f)
        else flow {
            emit(db.songAnalysisDao().getAnalysis(id)?.bpm?.takeIf { it in 55f..210f } ?: 110f)
        }.flowOn(Dispatchers.IO)
    }.stateIn(viewModelScope, SharingStarted.Lazily, 110f)

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _bulkLyricsProgress = MutableStateFlow<String?>(null)
    val bulkLyricsProgress: StateFlow<String?> = _bulkLyricsProgress.asStateFlow()

    private val _selectedStatsMonth = MutableStateFlow(YearMonth.now().toString())
    val selectedStatsMonth: StateFlow<String> = _selectedStatsMonth.asStateFlow()

    val availableStatsMonths: StateFlow<List<String>> = db.listeningEventDao().observeAvailableMonths()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val selectedMonthEvents: StateFlow<List<ListeningEventEntity>> = _selectedStatsMonth.flatMapLatest { month ->
        db.listeningEventDao().observeEventsForMonth(month)
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            allSongs.collect { list ->
                c.playerController.updateSongCache(list)
            }
        }
        viewModelScope.launch {
            currentSongId.collect { id ->
                if (id == null) return@collect
                val song = playbackState.value.currentSong?.takeIf { it.id == id }
                    ?: allSongs.value.firstOrNull { it.id == id }
                    ?: return@collect
                val allowNet = settings.value.autoFetchLyrics
                c.lyricsRepository.loadLyrics(song, allowNetwork = allowNet)
            }
        }
        c.mediaScanner.registerContentObserver(viewModelScope) {
            viewModelScope.launch { c.dailyMixGenerator.generateIfNeeded(force = false) }
        }
    }

    fun selectStatsMonth(monthKey: String) {
        _selectedStatsMonth.value = monthKey
    }

    fun resetStats() {
        viewModelScope.launch {
            db.listeningEventDao().clearAll()
            db.historyDao().clearAll()
            _statusMessage.value = "LISTENING STATS RESET"
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun scanLibrary() {
        viewModelScope.launch {
            _isScanning.value = true
            val count = c.mediaScanner.scanLibrary()
            val restored = c.backupManager.autoRestoreFromDocumentsIfFresh()
            c.dailyMixGenerator.generateIfNeeded(force = false)
            if (restored) _statusMessage.value = "RESTORED STATS & SETTINGS FROM BACKUP"

            AutoMixAnalysisWorker.enqueue(app, replace = false)
            _isScanning.value = false
            _statusMessage.value = "SCANNED $count TRACKS"
        }
    }

    fun refreshDailyMixesNow() {
        viewModelScope.launch {
            c.dailyMixGenerator.generateIfNeeded(force = true)
            _statusMessage.value = "DAILY MIXES REFRESHED"
        }
    }

    // Playback controls
    fun playSongs(songs: List<SongEntity>, startIndex: Int = 0, shuffle: Boolean = false, isAlbumPlayback: Boolean = false) {
        c.playerController.playQueue(songs, startIndex, shuffle, isAlbumPlayback)
    }

    suspend fun loadArtistImage(artistName: String): String? =
        c.artworkRepository.getArtistImagePath(artistName, allowNetwork = settings.value.autoFetchArtistArt)

    suspend fun loadAlbumImage(artistName: String, albumName: String): String? =
        c.artworkRepository.getAlbumImagePath(artistName, albumName, allowNetwork = settings.value.autoFetchArtistArt)

    suspend fun loadSongImage(artistName: String, title: String): String? =
        c.artworkRepository.getSongImagePath(artistName, title, allowNetwork = settings.value.autoFetchArtistArt)

    val updateState: StateFlow<UpdateState> = c.appUpdateManager.state

    fun checkForUpdates() = viewModelScope.launch {
        c.appUpdateManager.checkForUpdates()
    }

    fun downloadAndInstallUpdate(url: String) = viewModelScope.launch {
        c.appUpdateManager.downloadAndInstall(url)
    }

    fun installDownloadedUpdate(file: java.io.File) {
        c.appUpdateManager.launchInstaller(file)
    }

    fun startStation(seed: SongEntity) {
        c.playerController.startStation(seed, allSongs.value)
        _statusMessage.value = "STATION STARTED: ${seed.title.uppercase()}"
    }

    fun pinItem(pinKey: String, itemType: String, itemId: Long, title: String, subtitle: String, albumId: Long) {
        viewModelScope.launch {
            val count = db.pinnedItemDao().getPinCount()
            if (count >= 6) {
                _statusMessage.value = "MAX 6 PINNED ITEMS REACHED"
                return@launch
            }
            db.pinnedItemDao().upsert(PinnedItemEntity(pinKey, itemType, itemId, title, subtitle, albumId))
            _statusMessage.value = "PINNED: ${title.uppercase()}"
        }
    }

    fun unpinItem(pinKey: String) {
        viewModelScope.launch {
            db.pinnedItemDao().delete(pinKey)
        }
    }

    suspend fun getAllListeningEvents(): List<ListeningEventEntity> = db.listeningEventDao().getAllEventsOnce()

    fun playDailyMix(mix: DailyMixEntity, shuffle: Boolean = false) {
        val ids = mix.songIdsCsv.split(",").mapNotNull { it.toLongOrNull() }
        val byId = allSongs.value.associateBy { it.id }
        val list = ids.mapNotNull { byId[it] }
        if (list.isNotEmpty()) playSongs(list, 0, shuffle)
    }

    fun togglePlayPause() = c.playerController.togglePlayPause()
    fun seekTo(ms: Long) = c.playerController.seekTo(ms)
    fun next() = c.playerController.next()
    fun previous() = c.playerController.previous()
    fun toggleNormalShuffle() = c.playerController.toggleNormalShuffle()
    fun toggleSmartShuffle() {
        viewModelScope.launch {
            val map = db.listeningEventDao().getSongListeningSummaries()
                .associate { it.songId to it.totalListenedMs }
            c.playerController.toggleSmartShuffle(allSongs.value, map)
        }
    }
    fun cycleRepeatMode() = c.playerController.cycleRepeatMode()
    fun toggleAbLoop() = c.playerController.toggleAbLoopPoint()
    fun setPlaybackSpeed(speed: Float) = c.playerController.setPlaybackSpeed(speed)
    fun setSleepTimer(minutes: Int?) = c.playerController.setSleepTimer(minutes)
    fun playNext(song: SongEntity) {
        c.playerController.playNext(song)
        _statusMessage.value = "QUEUED NEXT: ${song.title.uppercase()}"
    }
    fun addToQueue(song: SongEntity) {
        c.playerController.addToQueue(song)
        _statusMessage.value = "ADDED TO QUEUE"
    }
    fun removeFromQueue(idx: Int) = c.playerController.removeFromQueue(idx)
    fun moveQueueItem(from: Int, to: Int) = c.playerController.moveQueueItem(from, to)
    fun jumpToQueueIndex(idx: Int) = c.playerController.jumpToQueueIndex(idx)
    fun clearQueueExceptCurrent() = c.playerController.clearQueueExceptCurrent()

    fun toggleFavorite(song: SongEntity) {
        viewModelScope.launch {
            db.songDao().setFavorite(song.id, !song.isFavorite)
        }
    }

    // Playlists
    fun observePlaylist(id: Long) = db.playlistDao().observePlaylist(id)
    fun observePlaylistSongs(id: Long) = db.playlistDao().observePlaylistSongs(id)

    fun createPlaylist(name: String, coverUri: String? = null, initialSongs: List<SongEntity> = emptyList()) {
        viewModelScope.launch {
            val id = db.playlistDao().insertPlaylist(
                PlaylistEntity(
                    name = name.trim().ifBlank { "UNTITLED" },
                    coverUri = coverUri,
                    patternSeed = (name.hashCode() xor System.currentTimeMillis().toInt())
                )
            )
            initialSongs.forEachIndexed { idx, song ->
                db.playlistDao().insertCrossRef(
                    PlaylistSongCrossRef(playlistId = id, songId = song.id, position = idx)
                )
            }
        }
    }

    fun renamePlaylist(playlist: PlaylistEntity, newName: String) {
        viewModelScope.launch {
            db.playlistDao().updatePlaylist(playlist.copy(name = newName.trim().ifBlank { playlist.name }))
        }
    }

    fun updatePlaylistCover(playlist: PlaylistEntity, coverUri: String?) {
        viewModelScope.launch {
            db.playlistDao().updatePlaylist(playlist.copy(coverUri = coverUri))
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            db.playlistDao().deletePlaylist(playlist)
        }
    }

    fun reorderPlaylists(reordered: List<PlaylistEntity>) {
        viewModelScope.launch {
            val updated = reordered.mapIndexed { idx, pl -> pl.copy(sortOrder = idx) }
            db.playlistDao().updatePlaylists(updated)
        }
    }

    fun addSongsToPlaylist(playlistId: Long, songs: List<SongEntity>) {
        viewModelScope.launch {
            var pos = db.playlistDao().getMaxPosition(playlistId) + 1
            songs.forEach { s ->
                db.playlistDao().insertCrossRef(
                    PlaylistSongCrossRef(playlistId = playlistId, songId = s.id, position = pos++)
                )
            }
            _statusMessage.value = "ADDED ${songs.size} TRACK(S)"
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            db.playlistDao().removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun reorderPlaylistSongs(playlistId: Long, reorderedSongs: List<SongEntity>) {
        viewModelScope.launch {
            db.playlistDao().clearPlaylistSongs(playlistId)
            val refs = reorderedSongs.mapIndexed { idx, s ->
                PlaylistSongCrossRef(playlistId = playlistId, songId = s.id, position = idx)
            }
            db.playlistDao().upsertCrossRefs(refs)
        }
    }

    // Search
    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun commitSearchHistory(q: String) {
        val trimmed = q.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            db.searchHistoryDao().insert(SearchHistoryEntity(query = trimmed))
        }
    }

    fun deleteSearchHistoryItem(q: String) {
        viewModelScope.launch { db.searchHistoryDao().delete(q) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { db.searchHistoryDao().clearAll() }
    }

    // Lyrics
    fun fetchLyricsForCurrent(onDone: (Boolean) -> Unit = {}) {
        val song = playbackState.value.currentSong ?: return
        viewModelScope.launch {
            val res = c.lyricsRepository.fetchFromLrcLib(song)
            onDone(res != null)
        }
    }

    suspend fun searchLrcLib(query: String): List<LrcLibResponse> =
        c.lyricsRepository.searchLrcLibMatches(query)

    fun applyLrcLibMatch(songId: Long, match: LrcLibResponse) {
        viewModelScope.launch {
            c.lyricsRepository.applyLrcLibMatch(songId, match)
            _statusMessage.value = "LYRICS UPDATED"
        }
    }

    fun saveManualLyrics(songId: Long, text: String) {
        viewModelScope.launch {
            c.lyricsRepository.saveManualLyrics(songId, text)
            _statusMessage.value = "LYRICS SAVED"
        }
    }

    fun deleteLyrics(songId: Long) {
        viewModelScope.launch {
            c.lyricsRepository.deleteLyrics(songId)
            _statusMessage.value = "LYRICS REMOVED"
        }
    }

    fun startBulkLyricsFetch() {
        BulkLyricsWorker.enqueue(app)
        WorkManager.getInstance(app)
            .getWorkInfosForUniqueWorkLiveData(BulkLyricsWorker.WORK_NAME)
            .observeForever { infos ->
                val info = infos?.firstOrNull() ?: return@observeForever
                when (info.state) {
                    WorkInfo.State.RUNNING -> {
                        val done = info.progress.getInt("done", 0)
                        val total = info.progress.getInt("total", 0)
                        _bulkLyricsProgress.value = if (total > 0) "FETCHING $done / $total" else "FETCHING..."
                    }
                    WorkInfo.State.SUCCEEDED -> {
                        val total = info.outputData.getInt("total", 0)
                        _bulkLyricsProgress.value = "COMPLETE ($total PROCESSED)"
                    }
                    WorkInfo.State.FAILED -> _bulkLyricsProgress.value = "FAILED"
                    else -> Unit
                }
            }
    }

    // Tag Editor (TagLib)
    suspend fun readEmbeddedLyrics(song: SongEntity): String = c.tagEditor.readEmbeddedLyrics(song)

    suspend fun readTagMetadata(song: SongEntity): com.nothing.music.data.tags.TagMetadataSnapshot =
        c.tagEditor.readMetadata(song)

    suspend fun exportCoverArt(song: SongEntity): Result<String> =
        c.tagEditor.exportCoverArt(song)

    suspend fun applyTagEdits(songs: List<SongEntity>, req: TagEditRequest): TagEditResult =
        c.tagEditor.applyEdits(songs, req)

    // Settings
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { c.preferences.setThemeMode(mode) }
    fun setGenreCoverAlbumId(genreName: String, albumId: Long?) = viewModelScope.launch { c.preferences.setGenreCoverAlbumId(genreName, albumId) }
    fun setNowPlayingStyle(style: NowPlayingStyle) = viewModelScope.launch {
        c.preferences.setNowPlayingStyle(style)
        showMessage("NOW PLAYING: ${style.name}")
    }
    fun setAlbumScreenStyle(style: AlbumScreenStyle) = viewModelScope.launch {
        c.preferences.setAlbumScreenStyle(style)
        showMessage("ALBUM SCREEN: ${style.name}")
    }
    fun setLyricsStyle(style: LyricsStyle) = viewModelScope.launch {
        c.preferences.setLyricsStyle(style)
        showMessage("LYRICS STYLE: ${style.name}")
    }
    fun setHomeScreenStyle(style: HomeScreenStyle) = viewModelScope.launch {
        c.preferences.setHomeScreenStyle(style)
        showMessage("HOME SCREEN: ${style.name}")
    }
    fun setDynamicColor(v: Boolean) = viewModelScope.launch { c.preferences.setDynamicColor(v) }
    fun setMusicHaptics(v: Boolean) = viewModelScope.launch { c.preferences.setMusicHapticsEnabled(v); c.playerController.refreshAudioFx() }
    fun setHapticMode(m: HapticMode) = viewModelScope.launch { c.preferences.setHapticMode(m) }
    fun setHapticIntensity(i: HapticIntensity) = viewModelScope.launch { c.preferences.setHapticIntensity(i) }
    fun setTransitionMode(m: TransitionMode) = viewModelScope.launch { c.preferences.setTransitionMode(m) }
    fun setAutoMixEnabled(v: Boolean) = viewModelScope.launch { c.preferences.setAutoMixEnabled(v) }
    fun setAutoMixLength(l: AutoMixLength) = viewModelScope.launch { c.preferences.setAutoMixLength(l) }
    fun triggerAutoMixReanalysis() {
        AutoMixAnalysisWorker.enqueue(app, replace = true)
        _statusMessage.value = "AUTOMIX ANALYSIS STARTED IN BACKGROUND"
    }
    fun setAutoMixEffects(v: Boolean) = viewModelScope.launch { c.preferences.setAutoMixEffects(v) }
    fun setAutoPlay(v: Boolean) = viewModelScope.launch { c.preferences.setAutoPlayEnabled(v) }
    fun setSpatialAudio(v: Boolean) = viewModelScope.launch { c.preferences.setSpatialAudioEnabled(v); c.playerController.refreshAudioFx() }
    fun setShowPronunciation(v: Boolean) = viewModelScope.launch { c.preferences.setShowPronunciation(v) }
    fun setShowTranslation(v: Boolean) = viewModelScope.launch { c.preferences.setShowTranslation(v) }
    fun setShowCanvasVisuals(v: Boolean) = viewModelScope.launch { c.preferences.setShowCanvasVisuals(v) }
    fun setCanvasEnabled(v: Boolean) = viewModelScope.launch { c.preferences.setCanvasEnabled(v) }
    fun observeCanvasVideoUri(songId: Long) = canvasRepo.observeVideoUri(songId)

    fun setCanvasFolderUri(uri: String?) {
        viewModelScope.launch {
            c.preferences.setCanvasFolderUri(uri)
            if (!uri.isNullOrBlank()) {
                val count = canvasRepo.rescanFolder(uri, allSongs.value)
                _statusMessage.value = "MATCHED $count CANVAS VIDEOS"
            } else {
                canvasRepo.rescanFolder(null, emptyList())
                _statusMessage.value = "CANVAS FOLDER CLEARED"
            }
        }
    }

    fun rescanCanvasFolder() {
        viewModelScope.launch {
            val uri = settings.value.canvasFolderUri
            val count = canvasRepo.rescanFolder(uri, allSongs.value)
            _statusMessage.value = "MATCHED $count CANVAS VIDEOS"
        }
    }

    fun attachCanvasVideo(songId: Long, videoUri: Uri) {
        viewModelScope.launch {
            canvasRepo.attachManualVideo(songId, videoUri)
            _statusMessage.value = "CANVAS VIDEO ATTACHED"
        }
    }

    fun removeCanvasVideo(songId: Long) {
        viewModelScope.launch {
            canvasRepo.removeVideo(songId)
            _statusMessage.value = "CANVAS VIDEO REMOVED"
        }
    }

    fun clearCanvasMappings() {
        viewModelScope.launch {
            canvasRepo.clearAll()
            _statusMessage.value = "CANVAS VIDEOS CLEARED"
        }
    }
    fun setMultiArtistParsing(v: Boolean) = viewModelScope.launch { c.preferences.setMultiArtistParsing(v) }
    fun setLibraryTabsOrder(tabs: List<String>) = viewModelScope.launch { c.preferences.setLibraryTabsOrder(tabs) }
    fun setPinDefaultAction(a: PinAction) = viewModelScope.launch { c.preferences.setPinDefaultAction(a) }
    fun setGrayscaleArtwork(v: Boolean) = viewModelScope.launch { c.preferences.setGrayscaleArtwork(v) }
    fun setAutoFetchArtistArt(v: Boolean) = viewModelScope.launch { c.preferences.setAutoFetchArtistArt(v) }
    fun setArtDrivenBackdrop(v: Boolean) = viewModelScope.launch { c.preferences.setArtDrivenBackdrop(v) }
    fun clearArtistArtCache() = viewModelScope.launch {
        c.artworkRepository.clearCache()
        _statusMessage.value = "ARTIST ARTWORK CACHE CLEARED"
    }
    fun setHaptics(v: Boolean) = viewModelScope.launch { c.preferences.setHapticsEnabled(v) }
    fun setClickSound(v: Boolean) = viewModelScope.launch { c.preferences.setClickSoundEnabled(v) }
    fun setCrossfadeMs(ms: Int) = viewModelScope.launch { c.preferences.setCrossfadeMs(ms) }
    fun setGapless(v: Boolean) = viewModelScope.launch { c.preferences.setGaplessEnabled(v) }
    fun setDefaultSpeed(speed: Float) = setPlaybackSpeed(speed)
    fun setAutoFetchLyrics(v: Boolean) = viewModelScope.launch { c.preferences.setAutoFetchLyrics(v) }
    fun setLyricsFontSize(sp: Float) = viewModelScope.launch { c.preferences.setLyricsFontSizeSp(sp) }
    fun setSort(field: SortField, asc: Boolean) = viewModelScope.launch { c.preferences.setSort(field, asc) }
    fun addScanFolder(uri: Uri) = viewModelScope.launch {
        c.preferences.addScanFolder(uri.toString())
        scanLibrary()
    }
    fun removeScanFolder(uriStr: String) = viewModelScope.launch {
        c.preferences.removeScanFolder(uriStr)
        scanLibrary()
    }
    fun addExcludedFolder(path: String) = viewModelScope.launch {
        c.preferences.addExcludedFolder(path)
        scanLibrary()
    }
    fun removeExcludedFolder(path: String) = viewModelScope.launch {
        c.preferences.removeExcludedFolder(path)
        scanLibrary()
    }
    fun applyEq(enabled: Boolean, bands: List<Int>) = c.playerController.applyEqualizer(enabled, bands)

    private val _recentBackups = MutableStateFlow<List<RecentBackupInfo>>(emptyList())
    val recentBackups: StateFlow<List<RecentBackupInfo>> = _recentBackups.asStateFlow()

    fun suggestedBackupFileName(): String = c.backupManager.suggestedBackupFileName()

    fun refreshRecentBackups() {
        viewModelScope.launch {
            _recentBackups.value = c.backupManager.listRecentBackups()
        }
    }

    fun deleteRecentBackup(file: File) {
        viewModelScope.launch {
            c.backupManager.deleteRecentBackup(file)
            _recentBackups.value = c.backupManager.listRecentBackups()
            _statusMessage.value = "DELETED BACKUP"
        }
    }

    fun exportBackup(uri: Uri, sections: Set<BackupSection> = BackupSection.entries.toSet(), onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            c.backupManager.exportBackup(uri, sections)
                .onSuccess { count ->
                    _recentBackups.value = c.backupManager.listRecentBackups()
                    _statusMessage.value = "EXPORTED $count SECTIONS TO .MNTN"
                    onDone?.invoke()
                }
                .onFailure { _statusMessage.value = "EXPORT FAILED: ${it.message}" }
        }
    }

    fun inspectBackupUri(uri: Uri, onResult: (BackupPreview?) -> Unit) {
        viewModelScope.launch {
            c.backupManager.inspectBackup(uri)
                .onSuccess { onResult(it) }
                .onFailure {
                    _statusMessage.value = "INVALID BACKUP: ${it.message}"
                    onResult(null)
                }
        }
    }

    fun inspectLocalBackupFile(file: File, onResult: (BackupPreview?) -> Unit) {
        viewModelScope.launch {
            c.backupManager.inspectLocalBackup(file)
                .onSuccess { onResult(it) }
                .onFailure {
                    _statusMessage.value = "INVALID BACKUP: ${it.message}"
                    onResult(null)
                }
        }
    }

    fun restoreBackupPreview(preview: BackupPreview, sections: Set<BackupSection>, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            val result = when {
                preview.localFile != null -> c.backupManager.restoreLocalBackup(preview.localFile, sections)
                preview.sourceUri != null -> c.backupManager.restoreBackup(preview.sourceUri, sections)
                else -> Result.failure(IllegalStateException("Missing backup source"))
            }
            result
                .onSuccess { summary ->
                    _statusMessage.value = "RESTORED ${summary.restoredSections} SECTIONS (${summary.restoredPlaylists} PLAYLISTS)"
                    onDone?.invoke()
                }
                .onFailure { _statusMessage.value = "RESTORE FAILED: ${it.message}" }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            c.backupManager.importBackup(uri)
                .onSuccess { count -> _statusMessage.value = "RESTORED $count PLAYLISTS" }
                .onFailure { _statusMessage.value = "IMPORT FAILED: ${it.message}" }
        }
    }

    override fun onCleared() {
        c.mediaScanner.unregisterContentObserver()
        super.onCleared()
    }
}
