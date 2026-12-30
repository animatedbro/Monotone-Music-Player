package com.nothing.music.data.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.nothing.music.BuildConfig
import com.nothing.music.data.db.AppDatabase
import com.nothing.music.data.db.ArtistCacheEntity
import com.nothing.music.data.db.ListeningEventEntity
import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.PinnedItemEntity
import com.nothing.music.data.db.PlayHistoryEntity
import com.nothing.music.data.db.PlaylistEntity
import com.nothing.music.data.db.PlaylistSongCrossRef
import com.nothing.music.data.db.SearchHistoryEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.prefs.AppSettings
import com.nothing.music.data.prefs.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BackupSection(
    val key: String,
    val title: String,
    val description: String
) {
    PLAYLISTS(
        key = "playlists",
        title = "Playlists",
        description = "Your custom playlists, covers, and track ordering."
    ),
    SETTINGS(
        key = "settings",
        title = "Global Settings",
        description = "Themes, screen styles, haptics, playback, and app preferences."
    ),
    FAVORITES(
        key = "favorites",
        title = "Favorites",
        description = "Songs marked as favorite."
    ),
    SAVED_LYRICS(
        key = "saved_lyrics",
        title = "Saved Lyrics",
        description = "Synced and plain lyrics you've saved or edited."
    ),
    SEARCH_HISTORY(
        key = "search_history",
        title = "Search History",
        description = "Recent search terms in the app."
    ),
    ENGAGEMENT_STATS(
        key = "engagement_stats",
        title = "Engagement Stats",
        description = "Play count, skip count, and last played time per song."
    ),
    PLAYBACK_HISTORY(
        key = "playback_history",
        title = "Playback History",
        description = "Timeline-based listening history for Stats and Recap."
    ),
    ARTIST_IMAGES(
        key = "artist_images",
        title = "Artist Images",
        description = "Cached artist image URLs from Deezer."
    ),
    EQUALIZER(
        key = "equalizer",
        title = "Equalizer",
        description = "Your custom 5-band equalizer preset and audio profile."
    ),
    PINNED_ITEMS(
        key = "pinned_items",
        title = "Pinned Items",
        description = "Songs, albums, artists, and playlists pinned on Home."
    );

    companion object {
        fun fromKey(key: String): BackupSection? = entries.firstOrNull { it.key == key }
    }
}

data class BackupPayload(
    val version: Int = 5,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val exportedAt: Long = System.currentTimeMillis(),
    val sections: List<String> = emptyList(),
    val favoriteSongPaths: List<String> = emptyList(),
    val favoriteSongKeys: List<String> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
    val history: List<BackupHistoryItem> = emptyList(),
    val listeningEvents: List<BackupListeningEvent> = emptyList(),
    val savedLyrics: List<BackupLyricsItem> = emptyList(),
    val searchHistory: List<SearchHistoryEntity> = emptyList(),
    val engagementStats: List<BackupEngagementItem> = emptyList(),
    val artistCache: List<ArtistCacheEntity> = emptyList(),
    val pinnedItems: List<PinnedItemEntity> = emptyList(),
    val eqSettings: BackupEqSettings? = null,
    val settings: AppSettings? = null
)

data class BackupPlaylist(
    val name: String,
    val patternSeed: Int = 1,
    val coverUri: String? = null,
    val sortOrder: Int = 0,
    val songPaths: List<String> = emptyList(),
    val songKeys: List<String> = emptyList()
)

data class BackupHistoryItem(
    val songPath: String,
    val songKey: String = "",
    val playedAt: Long,
    val durationPlayedMs: Long,
    val completed: Boolean,
    val skipped: Boolean
)

data class BackupListeningEvent(
    val songPath: String?,
    val songKey: String = "",
    val songId: Long,
    val startTimestamp: Long,
    val endTimestamp: Long,
    val listenedMs: Long,
    val mediaTimeMs: Long,
    val playCounted: Int,
    val titleSnapshot: String,
    val artistSnapshot: String,
    val albumSnapshot: String,
    val genreSnapshot: String,
    val albumIdSnapshot: Long,
    val monthKey: String
)

data class BackupLyricsItem(
    val songPath: String,
    val songKey: String = "",
    val syncedLrc: String?,
    val plainLyrics: String?,
    val source: String,
    val fetchedAt: Long
)

data class BackupEngagementItem(
    val songPath: String,
    val songKey: String = "",
    val playCount: Int,
    val skipCount: Int,
    val lastPlayedAt: Long
)

data class BackupEqSettings(
    val enabled: Boolean = false,
    val bands: List<Int> = listOf(0, 0, 0, 0, 0)
)

data class BackupPreview(
    val displayName: String,
    val fileSizeBytes: Long,
    val exportedAt: Long,
    val appVersion: String,
    val schemaVersion: Int,
    val availableSections: Map<BackupSection, Int>,
    val sourceUri: Uri? = null,
    val localFile: File? = null
)

data class RecentBackupInfo(
    val file: File,
    val fileName: String,
    val sizeBytes: Long,
    val exportedAt: Long,
    val appVersion: String,
    val schemaVersion: Int,
    val moduleCount: Int
)

data class RestoreSummary(
    val restoredSections: Int,
    val restoredPlaylists: Int,
    val restoredFavorites: Int,
    val restoredTracksMatched: Int
)

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val prefs: UserPreferences
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val autoFileName = "monotone_auto_backup.json"

    private val backupsDir: File
        get() = File(context.filesDir, "backups").apply { mkdirs() }

    private fun songMatchKey(song: SongEntity): String =
        "${song.title.trim().lowercase(Locale.ROOT)}|${song.artist.trim().lowercase(Locale.ROOT)}"

    private fun buildSongKey(title: String, artist: String): String =
        "${title.trim().lowercase(Locale.ROOT)}|${artist.trim().lowercase(Locale.ROOT)}"

    private fun resolveSong(
        path: String?,
        key: String?,
        byPath: Map<String, SongEntity>,
        byKey: Map<String, SongEntity>
    ): SongEntity? {
        if (!path.isNullOrBlank()) {
            byPath[path]?.let { return it }
        }
        if (!key.isNullOrBlank()) {
            byKey[key]?.let { return it }
        }
        return null
    }

    private suspend fun buildPayload(
        selectedSections: Set<BackupSection> = BackupSection.entries.toSet()
    ): BackupPayload {
        val songs = db.songDao().getAllSongsOnce().associateBy { it.id }

        val favPaths = if (BackupSection.FAVORITES in selectedSections) {
            songs.values.filter { it.isFavorite }.map { it.path.ifBlank { it.uriString } }
        } else emptyList()
        val favKeys = if (BackupSection.FAVORITES in selectedSections) {
            songs.values.filter { it.isFavorite }.map { songMatchKey(it) }
        } else emptyList()

        val playlists = if (BackupSection.PLAYLISTS in selectedSections) {
            db.playlistDao().getAllPlaylistsOnce().map { pl ->
                val plSongs = db.playlistDao().getPlaylistSongsOnce(pl.id)
                BackupPlaylist(
                    name = pl.name,
                    patternSeed = pl.patternSeed,
                    coverUri = pl.coverUri,
                    sortOrder = pl.sortOrder,
                    songPaths = plSongs.map { it.path.ifBlank { it.uriString } },
                    songKeys = plSongs.map { songMatchKey(it) }
                )
            }
        } else emptyList()

        val history = if (BackupSection.PLAYBACK_HISTORY in selectedSections) {
            db.historyDao().getRecentHistory().mapNotNull { h ->
                val s = songs[h.songId] ?: return@mapNotNull null
                BackupHistoryItem(
                    songPath = s.path.ifBlank { s.uriString },
                    songKey = songMatchKey(s),
                    playedAt = h.playedAt,
                    durationPlayedMs = h.durationPlayedMs,
                    completed = h.completed,
                    skipped = h.skipped
                )
            }
        } else emptyList()

        val events = if (BackupSection.PLAYBACK_HISTORY in selectedSections) {
            db.listeningEventDao().getAllEventsOnce().map { ev ->
                val s = songs[ev.songId]
                BackupListeningEvent(
                    songPath = s?.let { it.path.ifBlank { it.uriString } },
                    songKey = s?.let { songMatchKey(it) } ?: buildSongKey(ev.titleSnapshot, ev.artistSnapshot),
                    songId = ev.songId,
                    startTimestamp = ev.startTimestamp,
                    endTimestamp = ev.endTimestamp,
                    listenedMs = ev.listenedMs,
                    mediaTimeMs = ev.mediaTimeMs,
                    playCounted = ev.playCounted,
                    titleSnapshot = ev.titleSnapshot,
                    artistSnapshot = ev.artistSnapshot,
                    albumSnapshot = ev.albumSnapshot,
                    genreSnapshot = ev.genreSnapshot,
                    albumIdSnapshot = ev.albumIdSnapshot,
                    monthKey = ev.monthKey
                )
            }
        } else emptyList()

        val savedLyrics = if (BackupSection.SAVED_LYRICS in selectedSections) {
            db.lyricsDao().getAllLyricsOnce().mapNotNull { l ->
                val s = songs[l.songId] ?: return@mapNotNull null
                BackupLyricsItem(
                    songPath = s.path.ifBlank { s.uriString },
                    songKey = songMatchKey(s),
                    syncedLrc = l.syncedLrc,
                    plainLyrics = l.plainLyrics,
                    source = l.source,
                    fetchedAt = l.fetchedAt
                )
            }
        } else emptyList()

        val searchHistory = if (BackupSection.SEARCH_HISTORY in selectedSections) {
            db.searchHistoryDao().getHistoryOnce()
        } else emptyList()

        val engagement = if (BackupSection.ENGAGEMENT_STATS in selectedSections) {
            songs.values
                .filter { it.playCount > 0 || it.skipCount > 0 || it.lastPlayedAt > 0L }
                .map { s ->
                    BackupEngagementItem(
                        songPath = s.path.ifBlank { s.uriString },
                        songKey = songMatchKey(s),
                        playCount = s.playCount,
                        skipCount = s.skipCount,
                        lastPlayedAt = s.lastPlayedAt
                    )
                }
        } else emptyList()

        val artistCache = if (BackupSection.ARTIST_IMAGES in selectedSections) {
            db.artistCacheDao().getAllArtistsOnce()
        } else emptyList()

        val pins = if (BackupSection.PINNED_ITEMS in selectedSections) {
            db.pinnedItemDao().getAllPinsOnce()
        } else emptyList()

        val currentSettings = prefs.getSettingsOnce()
        val settingsPayload = if (BackupSection.SETTINGS in selectedSections) currentSettings else null
        val eqPayload = if (BackupSection.EQUALIZER in selectedSections) {
            BackupEqSettings(enabled = currentSettings.eqEnabled, bands = currentSettings.eqBands)
        } else null

        return BackupPayload(
            version = 4,
            appVersion = BuildConfig.VERSION_NAME,
            exportedAt = System.currentTimeMillis(),
            sections = selectedSections.map { it.key },
            favoriteSongPaths = favPaths,
            favoriteSongKeys = favKeys,
            playlists = playlists,
            history = history,
            listeningEvents = events,
            savedLyrics = savedLyrics,
            searchHistory = searchHistory,
            engagementStats = engagement,
            artistCache = artistCache,
            pinnedItems = pins,
            eqSettings = eqPayload,
            settings = settingsPayload
        )
    }

    private fun extractAvailableSections(payload: BackupPayload): Map<BackupSection, Int> {
        val explicitKeys = payload.sections.toSet()
        val map = linkedMapOf<BackupSection, Int>()

        fun included(section: BackupSection, hasData: Boolean): Boolean =
            if (explicitKeys.isNotEmpty()) section.key in explicitKeys else hasData

        if (included(BackupSection.PLAYLISTS, payload.playlists.isNotEmpty())) {
            map[BackupSection.PLAYLISTS] = payload.playlists.size
        }
        if (included(BackupSection.SETTINGS, payload.settings != null)) {
            map[BackupSection.SETTINGS] = 1
        }
        if (included(BackupSection.FAVORITES, payload.favoriteSongPaths.isNotEmpty() || payload.favoriteSongKeys.isNotEmpty())) {
            map[BackupSection.FAVORITES] = maxOf(payload.favoriteSongPaths.size, payload.favoriteSongKeys.size)
        }
        if (included(BackupSection.SAVED_LYRICS, payload.savedLyrics.isNotEmpty())) {
            map[BackupSection.SAVED_LYRICS] = payload.savedLyrics.size
        }
        if (included(BackupSection.SEARCH_HISTORY, payload.searchHistory.isNotEmpty())) {
            map[BackupSection.SEARCH_HISTORY] = payload.searchHistory.size
        }
        if (included(BackupSection.ENGAGEMENT_STATS, payload.engagementStats.isNotEmpty())) {
            map[BackupSection.ENGAGEMENT_STATS] = payload.engagementStats.size
        }
        if (included(BackupSection.PLAYBACK_HISTORY, payload.history.isNotEmpty() || payload.listeningEvents.isNotEmpty())) {
            map[BackupSection.PLAYBACK_HISTORY] = payload.history.size + payload.listeningEvents.size
        }
        if (included(BackupSection.ARTIST_IMAGES, payload.artistCache.isNotEmpty())) {
            map[BackupSection.ARTIST_IMAGES] = payload.artistCache.size
        }
        if (included(BackupSection.EQUALIZER, payload.eqSettings != null)) {
            map[BackupSection.EQUALIZER] = 1
        }
        if (included(BackupSection.PINNED_ITEMS, payload.pinnedItems.isNotEmpty())) {
            map[BackupSection.PINNED_ITEMS] = payload.pinnedItems.size
        }
        return map
    }

    private suspend fun applyPayload(
        payload: BackupPayload,
        selectedSections: Set<BackupSection> = BackupSection.entries.toSet(),
        replaceSelected: Boolean = true
    ): RestoreSummary {
        val allSongs = db.songDao().getAllSongsOnce()
        val byPath = allSongs.associateBy { it.path.ifBlank { it.uriString } }
        val byKey = allSongs.associateBy { songMatchKey(it) }

        var restoredPlaylists = 0
        var restoredFavorites = 0
        var restoredMatched = 0
        var restoredSections = 0

        if (BackupSection.FAVORITES in selectedSections) {
            if (replaceSelected) db.songDao().clearAllFavorites()
            val matchedIds = linkedSetOf<Long>()
            payload.favoriteSongPaths.forEachIndexed { idx, path ->
                val key = payload.favoriteSongKeys.getOrNull(idx)
                resolveSong(path, key, byPath, byKey)?.let { matchedIds.add(it.id) }
            }
            payload.favoriteSongKeys.forEach { key ->
                byKey[key]?.let { matchedIds.add(it.id) }
            }
            matchedIds.forEach { id -> db.songDao().setFavorite(id, true) }
            restoredFavorites = matchedIds.size
            restoredMatched += matchedIds.size
            restoredSections++
        }

        if (BackupSection.PLAYLISTS in selectedSections) {
            if (replaceSelected) db.playlistDao().deleteAllPlaylists()
            val existingNames = db.playlistDao().getAllPlaylistsOnce().map { it.name.lowercase(Locale.ROOT) }.toMutableSet()
            payload.playlists.forEach { bp ->
                if (!replaceSelected && bp.name.lowercase(Locale.ROOT) in existingNames) return@forEach
                val id = db.playlistDao().insertPlaylist(
                    PlaylistEntity(
                        name = bp.name,
                        coverUri = bp.coverUri,
                        patternSeed = bp.patternSeed,
                        sortOrder = bp.sortOrder
                    )
                )
                existingNames.add(bp.name.lowercase(Locale.ROOT))
                val refs = bp.songPaths.mapIndexedNotNull { idx, p ->
                    val key = bp.songKeys.getOrNull(idx)
                    val s = resolveSong(p, key, byPath, byKey) ?: return@mapIndexedNotNull null
                    PlaylistSongCrossRef(playlistId = id, songId = s.id, position = idx)
                }.distinctBy { it.songId }
                if (refs.isNotEmpty()) {
                    db.playlistDao().upsertCrossRefs(refs)
                    restoredMatched += refs.size
                }
                restoredPlaylists++
            }
            restoredSections++
        }

        if (BackupSection.PLAYBACK_HISTORY in selectedSections) {
            if (replaceSelected) {
                db.historyDao().clearAll()
                db.listeningEventDao().clearAll()
            }
            val historyEntries = payload.history.mapNotNull { h ->
                val s = resolveSong(h.songPath, h.songKey, byPath, byKey) ?: return@mapNotNull null
                PlayHistoryEntity(
                    songId = s.id,
                    playedAt = h.playedAt,
                    durationPlayedMs = h.durationPlayedMs,
                    completed = h.completed,
                    skipped = h.skipped
                )
            }
            if (historyEntries.isNotEmpty()) {
                db.historyDao().insertAll(historyEntries)
                restoredMatched += historyEntries.size
            }
            val events = payload.listeningEvents.map { ev ->
                val matched = resolveSong(ev.songPath, ev.songKey, byPath, byKey)
                ListeningEventEntity(
                    songId = matched?.id ?: ev.songId,
                    startTimestamp = ev.startTimestamp,
                    endTimestamp = ev.endTimestamp,
                    listenedMs = ev.listenedMs,
                    mediaTimeMs = ev.mediaTimeMs,
                    playCounted = ev.playCounted,
                    titleSnapshot = ev.titleSnapshot,
                    artistSnapshot = ev.artistSnapshot,
                    albumSnapshot = ev.albumSnapshot,
                    genreSnapshot = ev.genreSnapshot,
                    albumIdSnapshot = matched?.albumId ?: ev.albumIdSnapshot,
                    monthKey = ev.monthKey
                )
            }
            if (events.isNotEmpty()) {
                db.listeningEventDao().insertAll(events)
            }
            restoredSections++
        }

        if (BackupSection.SAVED_LYRICS in selectedSections) {
            if (replaceSelected) db.lyricsDao().clearAll()
            val lyricsEntities = payload.savedLyrics.mapNotNull { l ->
                val s = resolveSong(l.songPath, l.songKey, byPath, byKey) ?: return@mapNotNull null
                LyricsCacheEntity(
                    songId = s.id,
                    syncedLrc = l.syncedLrc,
                    plainLyrics = l.plainLyrics,
                    source = l.source,
                    fetchedAt = l.fetchedAt
                )
            }
            if (lyricsEntities.isNotEmpty()) {
                db.lyricsDao().upsertAll(lyricsEntities)
                restoredMatched += lyricsEntities.size
            }
            restoredSections++
        }

        if (BackupSection.SEARCH_HISTORY in selectedSections) {
            if (replaceSelected) db.searchHistoryDao().clearAll()
            if (payload.searchHistory.isNotEmpty()) {
                db.searchHistoryDao().insertAll(payload.searchHistory)
            }
            restoredSections++
        }

        if (BackupSection.ENGAGEMENT_STATS in selectedSections) {
            payload.engagementStats.forEach { stat ->
                resolveSong(stat.songPath, stat.songKey, byPath, byKey)?.let { s ->
                    db.songDao().restoreEngagement(
                        songId = s.id,
                        playCount = stat.playCount,
                        skipCount = stat.skipCount,
                        lastPlayedAt = stat.lastPlayedAt
                    )
                    restoredMatched++
                }
            }
            restoredSections++
        }

        if (BackupSection.ARTIST_IMAGES in selectedSections) {
            if (replaceSelected) db.artistCacheDao().clearAll()
            if (payload.artistCache.isNotEmpty()) {
                db.artistCacheDao().upsertAll(payload.artistCache)
            }
            restoredSections++
        }

        if (BackupSection.PINNED_ITEMS in selectedSections) {
            if (replaceSelected) db.pinnedItemDao().clearAll()
            if (payload.pinnedItems.isNotEmpty()) {
                db.pinnedItemDao().upsertAll(payload.pinnedItems)
            }
            restoredSections++
        }

        if (BackupSection.SETTINGS in selectedSections) {
            payload.settings?.let { s ->
                val defaults = AppSettings()
                @Suppress("USELESS_ELVIS")
                prefs.setThemeMode(s.themeMode ?: defaults.themeMode)
                @Suppress("USELESS_ELVIS")
                prefs.setNowPlayingStyle(s.nowPlayingStyle ?: defaults.nowPlayingStyle)
                @Suppress("USELESS_ELVIS")
                prefs.setAlbumScreenStyle(s.albumScreenStyle ?: defaults.albumScreenStyle)
                @Suppress("USELESS_ELVIS")
                prefs.setLyricsStyle(s.lyricsStyle ?: defaults.lyricsStyle)
                @Suppress("USELESS_ELVIS")
                prefs.setHomeScreenStyle(s.homeScreenStyle ?: defaults.homeScreenStyle)
                prefs.setDynamicColor(s.dynamicColor)
                prefs.setGrayscaleArtwork(s.grayscaleArtwork)
                prefs.setAutoFetchArtistArt(s.autoFetchArtistArt)
                prefs.setArtDrivenBackdrop(s.artDrivenBackdrop)
                prefs.setHapticsEnabled(s.hapticsEnabled)
                prefs.setMusicHapticsEnabled(s.musicHapticsEnabled)
                @Suppress("USELESS_ELVIS")
                prefs.setHapticMode(s.hapticMode ?: defaults.hapticMode)
                @Suppress("USELESS_ELVIS")
                prefs.setHapticIntensity(s.hapticIntensity ?: defaults.hapticIntensity)
                prefs.setClickSoundEnabled(s.clickSoundEnabled)
                @Suppress("USELESS_ELVIS")
                prefs.setTransitionMode(s.transitionMode ?: defaults.transitionMode)
                prefs.setAutoMixEnabled(s.autoMixEnabled)
                @Suppress("USELESS_ELVIS")
                prefs.setAutoMixLength(s.autoMixLength ?: defaults.autoMixLength)
                prefs.setCrossfadeMs(s.crossfadeMs)
                prefs.setAutoMixEffects(s.autoMixEffectsEnabled)
                prefs.setGaplessEnabled(s.gaplessEnabled)
                prefs.setAutoPlayEnabled(s.autoPlayEnabled)
                prefs.setSpatialAudioEnabled(s.spatialAudioEnabled)
                prefs.setPlaybackSpeed(s.defaultPlaybackSpeed)
                prefs.setAutoFetchLyrics(s.autoFetchLyrics)
                prefs.setLyricsFontSizeSp(s.lyricsFontSizeSp)
                prefs.setShowPronunciation(s.showPronunciation)
                prefs.setShowTranslation(s.showTranslation)
                prefs.setShowCanvasVisuals(s.showCanvasVisuals)
                prefs.setCanvasEnabled(s.canvasEnabled)
                prefs.setCanvasFolderUri(s.canvasFolderUri)
                @Suppress("USELESS_ELVIS")
                prefs.setScanFolders(s.scanFolders ?: defaults.scanFolders)
                @Suppress("USELESS_ELVIS")
                prefs.setExcludedFolders(s.excludedFolders ?: defaults.excludedFolders)
                prefs.setMultiArtistParsing(s.multiArtistParsing)
                @Suppress("USELESS_ELVIS")
                prefs.setLibraryTabsOrder(s.libraryTabsOrder?.takeIf { it.isNotEmpty() } ?: defaults.libraryTabsOrder)
                @Suppress("USELESS_ELVIS")
                prefs.setPinDefaultAction(s.pinDefaultAction ?: defaults.pinDefaultAction)
                @Suppress("USELESS_ELVIS")
                prefs.setSort(s.sortField ?: defaults.sortField, s.sortAscending)
                prefs.setShuffleModes(s.normalShuffleEnabled, s.smartShuffleEnabled)
                prefs.setRepeatMode(s.repeatMode)
                @Suppress("USELESS_ELVIS")
                prefs.setGenreCoverAlbumIds(s.genreCoverAlbumIds ?: defaults.genreCoverAlbumIds)
                restoredSections++
            }
        }

        if (BackupSection.EQUALIZER in selectedSections) {
            val eq = payload.eqSettings ?: payload.settings?.let {
                BackupEqSettings(enabled = it.eqEnabled, bands = it.eqBands)
            }
            if (eq != null) {
                prefs.setEq(eq.enabled, eq.bands)
                restoredSections++
            }
        }

        return RestoreSummary(
            restoredSections = restoredSections,
            restoredPlaylists = restoredPlaylists,
            restoredFavorites = restoredFavorites,
            restoredTracksMatched = restoredMatched
        )
    }

    fun suggestedBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "Monotone_Backup_$stamp.mntn"
    }

    suspend fun exportBackup(
        destUri: Uri,
        selectedSections: Set<BackupSection> = BackupSection.entries.toSet()
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildPayload(selectedSections)
            val json = gson.toJson(payload)
            val bytes = json.toByteArray(Charsets.UTF_8)
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                out.write(bytes)
            } ?: error("Cannot write to selected file")

            // Save a local copy so Recent Backups shows it immediately
            runCatching {
                val localName = resolveDisplayName(destUri)
                    ?.takeIf { it.isNotBlank() }
                    ?: suggestedBackupFileName()
                File(backupsDir, localName).writeBytes(bytes)
                // Keep only the 10 most recent local backups
                backupsDir.listFiles()
                    ?.sortedByDescending { it.lastModified() }
                    ?.drop(10)
                    ?.forEach { it.delete() }
            }
            selectedSections.size
        }
    }

    suspend fun inspectBackup(srcUri: Uri): Result<BackupPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val json = context.contentResolver.openInputStream(srcUri)?.use { inp ->
                inp.bufferedReader().readText()
            } ?: error("Cannot read selected backup file")
            val payload = gson.fromJson(json, BackupPayload::class.java)
                ?: error("Invalid or corrupted backup file")
            val name = resolveDisplayName(srcUri) ?: "backup.mntn"
            val size = resolveFileSize(srcUri) ?: json.toByteArray(Charsets.UTF_8).size.toLong()
            BackupPreview(
                displayName = name,
                fileSizeBytes = size,
                exportedAt = payload.exportedAt,
                appVersion = payload.appVersion,
                schemaVersion = payload.version,
                availableSections = extractAvailableSections(payload),
                sourceUri = srcUri,
                localFile = null
            )
        }
    }

    suspend fun inspectLocalBackup(file: File): Result<BackupPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val json = file.readText(Charsets.UTF_8)
            val payload = gson.fromJson(json, BackupPayload::class.java)
                ?: error("Invalid or corrupted backup file")
            BackupPreview(
                displayName = file.name,
                fileSizeBytes = file.length(),
                exportedAt = payload.exportedAt,
                appVersion = payload.appVersion,
                schemaVersion = payload.version,
                availableSections = extractAvailableSections(payload),
                sourceUri = null,
                localFile = file
            )
        }
    }

    suspend fun restoreBackup(
        srcUri: Uri,
        selectedSections: Set<BackupSection>
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val json = context.contentResolver.openInputStream(srcUri)?.use { inp ->
                inp.bufferedReader().readText()
            } ?: error("Cannot read selected file")
            val payload = gson.fromJson(json, BackupPayload::class.java)
                ?: error("Invalid backup file")
            applyPayload(payload, selectedSections = selectedSections, replaceSelected = true)
        }
    }

    suspend fun restoreLocalBackup(
        file: File,
        selectedSections: Set<BackupSection>
    ): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val json = file.readText(Charsets.UTF_8)
            val payload = gson.fromJson(json, BackupPayload::class.java)
                ?: error("Invalid backup file")
            applyPayload(payload, selectedSections = selectedSections, replaceSelected = true)
        }
    }

    suspend fun importBackup(srcUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val json = context.contentResolver.openInputStream(srcUri)?.use { inp ->
                inp.bufferedReader().readText()
            } ?: error("Cannot read selected file")
            val payload = gson.fromJson(json, BackupPayload::class.java)
            applyPayload(payload, replaceSelected = false).restoredPlaylists
        }
    }

    suspend fun listRecentBackups(): List<RecentBackupInfo> = withContext(Dispatchers.IO) {
        val files = backupsDir.listFiles { f ->
            f.isFile && (f.name.endsWith(".mntn") || f.name.endsWith(".json"))
        } ?: return@withContext emptyList()
        files.sortedByDescending { it.lastModified() }.mapNotNull { file ->
            runCatching {
                val json = file.readText(Charsets.UTF_8)
                val payload = gson.fromJson(json, BackupPayload::class.java) ?: return@runCatching null
                val sections = extractAvailableSections(payload)
                RecentBackupInfo(
                    file = file,
                    fileName = file.name,
                    sizeBytes = file.length(),
                    exportedAt = payload.exportedAt,
                    appVersion = payload.appVersion,
                    schemaVersion = payload.version,
                    moduleCount = sections.size
                )
            }.getOrNull()
        }
    }

    suspend fun deleteRecentBackup(file: File): Boolean = withContext(Dispatchers.IO) {
        runCatching { file.delete() }.getOrDefault(false)
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun resolveFileSize(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    }.getOrNull()

    suspend fun autoSaveSnapshotToDocuments() = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildPayload()
            val json = gson.toJson(payload)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val existingUri = findAutoBackupMediaStoreUri()
                val targetUri = existingUri ?: run {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, autoFileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/Monotone")
                    }
                    context.contentResolver.insert(MediaStore.Files.getContentUri("external"), values)
                }
                if (targetUri != null) {
                    context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Monotone")
                dir.mkdirs()
                File(dir, autoFileName).writeText(json, Charsets.UTF_8)
            }
        }
    }

    suspend fun autoRestoreFromDocumentsIfFresh(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val hasEvents = db.listeningEventDao().getAllEventsOnce().isNotEmpty()
            val hasPlaylists = db.playlistDao().getAllPlaylistsOnce().isNotEmpty()
            if (hasEvents || hasPlaylists) return@runCatching false

            val json: String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val uri = findAutoBackupMediaStoreUri() ?: return@runCatching false
                context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
            } else {
                val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Monotone/$autoFileName")
                if (file.exists() && file.canRead()) file.readText(Charsets.UTF_8) else null
            }
            if (json.isNullOrBlank()) return@runCatching false
            val payload = gson.fromJson(json, BackupPayload::class.java)
            applyPayload(payload, replaceSelected = false)
            true
        }.getOrDefault(false)
    }

    private fun findAutoBackupMediaStoreUri(): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val args = arrayOf(autoFileName, "%Monotone%")
        context.contentResolver.query(
            MediaStore.Files.getContentUri("external"),
            projection,
            selection,
            args,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                return ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), id)
            }
        }
        return null
    }
}
