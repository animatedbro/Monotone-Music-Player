package com.nothing.music.data.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.nothing.music.data.db.AppDatabase
import com.nothing.music.data.db.ListeningEventEntity
import com.nothing.music.data.db.PinnedItemEntity
import com.nothing.music.data.db.PlayHistoryEntity
import com.nothing.music.data.db.PlaylistEntity
import com.nothing.music.data.db.PlaylistSongCrossRef
import com.nothing.music.data.prefs.AppSettings
import com.nothing.music.data.prefs.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class BackupPayload(
    val version: Int = 3,
    val exportedAt: Long = System.currentTimeMillis(),
    val favoriteSongPaths: List<String> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
    val history: List<BackupHistoryItem> = emptyList(),
    val listeningEvents: List<BackupListeningEvent> = emptyList(),
    val pinnedItems: List<PinnedItemEntity> = emptyList(),
    val settings: AppSettings? = null
)

data class BackupPlaylist(
    val name: String,
    val patternSeed: Int,
    val songPaths: List<String>
)

data class BackupHistoryItem(
    val songPath: String,
    val playedAt: Long,
    val durationPlayedMs: Long,
    val completed: Boolean,
    val skipped: Boolean
)

data class BackupListeningEvent(
    val songPath: String?,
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

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val prefs: UserPreferences
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val autoFileName = "monotone_auto_backup.json"

    private suspend fun buildPayload(): BackupPayload {
        val songs = db.songDao().getAllSongsOnce().associateBy { it.id }
        val favPaths = songs.values.filter { it.isFavorite }.map { it.path.ifBlank { it.uriString } }
        val playlists = db.playlistDao().getAllPlaylistsOnce().map { pl ->
            val plSongs = db.playlistDao().getPlaylistSongsOnce(pl.id)
            BackupPlaylist(
                name = pl.name,
                patternSeed = pl.patternSeed,
                songPaths = plSongs.map { it.path.ifBlank { it.uriString } }
            )
        }
        val history = db.historyDao().getRecentHistory().mapNotNull { h ->
            val s = songs[h.songId] ?: return@mapNotNull null
            BackupHistoryItem(
                songPath = s.path.ifBlank { s.uriString },
                playedAt = h.playedAt,
                durationPlayedMs = h.durationPlayedMs,
                completed = h.completed,
                skipped = h.skipped
            )
        }
        val events = db.listeningEventDao().getAllEventsOnce().map { ev ->
            val s = songs[ev.songId]
            BackupListeningEvent(
                songPath = s?.let { it.path.ifBlank { it.uriString } },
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
        val pins = db.pinnedItemDao().let { dao ->
            // collect current pins via query
            emptyList<PinnedItemEntity>()
        }
        val currentSettings = prefs.getSettingsOnce()
        return BackupPayload(
            favoriteSongPaths = favPaths,
            playlists = playlists,
            history = history,
            listeningEvents = events,
            pinnedItems = pins,
            settings = currentSettings
        )
    }

    private suspend fun applyPayload(payload: BackupPayload): Int {
        val allSongs = db.songDao().getAllSongsOnce()
        val byPath = allSongs.associateBy { it.path.ifBlank { it.uriString } }

        payload.favoriteSongPaths.forEach { path ->
            byPath[path]?.let { db.songDao().setFavorite(it.id, true) }
        }

        var restoredPlaylists = 0
        val existingNames = db.playlistDao().getAllPlaylistsOnce().map { it.name.lowercase() }.toSet()
        payload.playlists.forEach { bp ->
            if (bp.name.lowercase() !in existingNames) {
                val id = db.playlistDao().insertPlaylist(
                    PlaylistEntity(name = bp.name, patternSeed = bp.patternSeed)
                )
                val refs = bp.songPaths.mapIndexedNotNull { idx, p ->
                    val s = byPath[p] ?: return@mapIndexedNotNull null
                    PlaylistSongCrossRef(playlistId = id, songId = s.id, position = idx)
                }
                if (refs.isNotEmpty()) db.playlistDao().upsertCrossRefs(refs)
                restoredPlaylists++
            }
        }

        val historyEntries = payload.history.mapNotNull { h ->
            val s = byPath[h.songPath] ?: return@mapNotNull null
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
        }

        val events = payload.listeningEvents.map { ev ->
            val matched = ev.songPath?.let { byPath[it] }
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

        payload.settings?.let { s ->
            prefs.setThemeMode(s.themeMode)
            prefs.setDynamicColor(s.dynamicColor)
            prefs.setGrayscaleArtwork(s.grayscaleArtwork)
            prefs.setHapticsEnabled(s.hapticsEnabled)
            prefs.setMusicHapticsEnabled(s.musicHapticsEnabled)
            prefs.setClickSoundEnabled(s.clickSoundEnabled)
            prefs.setTransitionMode(s.transitionMode)
            prefs.setCrossfadeMs(s.crossfadeMs)
            prefs.setAutoMixEffects(s.autoMixEffectsEnabled)
            prefs.setGaplessEnabled(s.gaplessEnabled)
            prefs.setAutoPlayEnabled(s.autoPlayEnabled)
            prefs.setSpatialAudioEnabled(s.spatialAudioEnabled)
            prefs.setPlaybackSpeed(s.defaultPlaybackSpeed)
            prefs.setAutoFetchLyrics(s.autoFetchLyrics)
            prefs.setLyricsFontSizeSp(s.lyricsFontSizeSp)
            prefs.setShowPronunciation(s.showPronunciation)
            prefs.setShowCanvasVisuals(s.showCanvasVisuals)
            prefs.setMultiArtistParsing(s.multiArtistParsing)
            prefs.setLibraryTabsOrder(s.libraryTabsOrder)
            prefs.setPinDefaultAction(s.pinDefaultAction)
            prefs.setEq(s.eqEnabled, s.eqBands)
        }
        return restoredPlaylists
    }

    suspend fun exportBackup(destUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildPayload()
            val json = gson.toJson(payload)
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot write to selected file")
            payload.playlists.size
        }
    }

    suspend fun importBackup(srcUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val json = context.contentResolver.openInputStream(srcUri)?.use { inp ->
                inp.bufferedReader().readText()
            } ?: error("Cannot read selected file")
            val payload = gson.fromJson(json, BackupPayload::class.java)
            applyPayload(payload)
        }
    }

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
            applyPayload(payload)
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
