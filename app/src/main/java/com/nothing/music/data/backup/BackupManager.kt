package com.nothing.music.data.backup

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.nothing.music.data.db.AppDatabase
import com.nothing.music.data.db.ListeningEventEntity
import com.nothing.music.data.db.PlayHistoryEntity
import com.nothing.music.data.db.PlaylistEntity
import com.nothing.music.data.db.PlaylistSongCrossRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BackupPayload(
    val version: Int = 2,
    val exportedAt: Long = System.currentTimeMillis(),
    val favoriteSongPaths: List<String> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
    val history: List<BackupHistoryItem> = emptyList(),
    val listeningEvents: List<BackupListeningEvent> = emptyList()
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
    private val db: AppDatabase
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    suspend fun exportBackup(destUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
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
            val payload = BackupPayload(
                favoriteSongPaths = favPaths,
                playlists = playlists,
                history = history,
                listeningEvents = events
            )
            val json = gson.toJson(payload)
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot write to selected file")
            playlists.size
        }
    }

    suspend fun importBackup(srcUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val json = context.contentResolver.openInputStream(srcUri)?.use { inp ->
                inp.bufferedReader().readText()
            } ?: error("Cannot read selected file")
            val payload = gson.fromJson(json, BackupPayload::class.java)
            val allSongs = db.songDao().getAllSongsOnce()
            val byPath = allSongs.associateBy { it.path.ifBlank { it.uriString } }

            payload.favoriteSongPaths.forEach { path ->
                byPath[path]?.let { db.songDao().setFavorite(it.id, true) }
            }

            var restoredPlaylists = 0
            payload.playlists.forEach { bp ->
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
            restoredPlaylists
        }
    }
}
