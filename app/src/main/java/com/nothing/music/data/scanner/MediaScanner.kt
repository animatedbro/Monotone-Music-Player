package com.nothing.music.data.scanner

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.nothing.music.data.db.SongDao
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.prefs.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MediaScanner(
    private val context: Context,
    private val songDao: SongDao,
    private val prefs: UserPreferences
) {
    private var observer: ContentObserver? = null
    private var rescanJob: Job? = null

    fun registerContentObserver(scope: CoroutineScope, onRescanComplete: () -> Unit = {}) {
        if (observer != null) return
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                rescanJob?.cancel()
                rescanJob = scope.launch {
                    delay(1500L)
                    scanLibrary()
                    onRescanComplete()
                }
            }
        }
        context.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            obs
        )
        observer = obs
    }

    fun unregisterContentObserver() {
        observer?.let { context.contentResolver.unregisterContentObserver(it) }
        observer = null
    }

    suspend fun scanLibrary(): Int = withContext(Dispatchers.IO) {
        val settings = prefs.getSettingsOnce()
        val existingMap = songDao.getAllSongsOnce().associateBy { it.id }
        val scanned = mutableListOf<SongEntity>()
        val excluded = settings.excludedFolders

        // 1. Scan MediaStore
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%'"
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.TITLE} ASC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                cursor.getColumnIndex(MediaStore.Audio.Media.GENRE) else -1
            val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST) else -1

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val path = cursor.getString(dataCol) ?: ""
                val duration = cursor.getLong(durationCol)
                if (duration < 1000L) continue
                val folder = File(path).parent ?: ""
                if (excluded.any { folder.startsWith(it, ignoreCase = true) }) continue

                val uri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
                ).toString()
                val existing = existingMap[id]
                val artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                val album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Album"
                val genre = if (genreCol >= 0) cursor.getString(genreCol)?.takeIf { it.isNotBlank() } ?: "Unknown" else "Unknown"
                val albumArtist = if (albumArtistCol >= 0) cursor.getString(albumArtistCol)?.takeIf { it.isNotBlank() } ?: artist else artist

                scanned.add(
                    SongEntity(
                        id = id,
                        title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: File(path).nameWithoutExtension,
                        artist = artist,
                        albumArtist = albumArtist,
                        album = album,
                        albumId = cursor.getLong(albumIdCol),
                        genre = genre,
                        year = cursor.getInt(yearCol),
                        trackNumber = cursor.getInt(trackCol) % 1000,
                        durationMs = duration,
                        path = path,
                        uriString = uri,
                        dateAddedSec = cursor.getLong(dateCol),
                        sizeBytes = cursor.getLong(sizeCol),
                        mimeType = cursor.getString(mimeCol) ?: "audio/*",
                        folderPath = folder,
                        playCount = existing?.playCount ?: 0,
                        skipCount = existing?.skipCount ?: 0,
                        lastPlayedAt = existing?.lastPlayedAt ?: 0L,
                        isFavorite = existing?.isFavorite ?: false
                    )
                )
            }
        }

        // 2. Scan custom SAF folders if any
        val existingPaths = scanned.map { it.path }.toMutableSet()
        settings.scanFolders.forEach { treeUriStr ->
            runCatching {
                val treeUri = Uri.parse(treeUriStr)
                val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@runCatching
                scanDocumentTree(rootDoc, treeUriStr, excluded, existingMap, existingPaths, scanned)
            }
        }

        if (scanned.isNotEmpty()) {
            songDao.upsertAll(scanned)
            songDao.deleteMissing(scanned.map { it.id })
        }
        scanned.size
    }

    private fun scanDocumentTree(
        dir: DocumentFile,
        rootLabel: String,
        excluded: Set<String>,
        existingMap: Map<Long, SongEntity>,
        existingPaths: MutableSet<String>,
        out: MutableList<SongEntity>
    ) {
        if (excluded.any { dir.uri.toString().startsWith(it) }) return
        dir.listFiles().forEach { doc ->
            if (doc.isDirectory) {
                scanDocumentTree(doc, rootLabel, excluded, existingMap, existingPaths, out)
            } else if (doc.isFile && isAudioFile(doc.name ?: "", doc.type)) {
                val uriStr = doc.uri.toString()
                if (existingPaths.contains(uriStr)) return@forEach
                existingPaths.add(uriStr)
                val syntheticId = -(uriStr.hashCode().toLong() and 0x7FFFFFFFL) - 1000L
                val existing = existingMap[syntheticId]
                val meta = extractMeta(doc.uri, doc.name ?: "Unknown")
                if (meta.durationMs >= 1000L) {
                    out.add(
                        SongEntity(
                            id = syntheticId,
                            title = meta.title,
                            artist = meta.artist,
                            albumArtist = meta.artist,
                            album = meta.album,
                            albumId = 0L,
                            genre = meta.genre,
                            year = meta.year,
                            trackNumber = 0,
                            durationMs = meta.durationMs,
                            path = "",
                            uriString = uriStr,
                            dateAddedSec = (doc.lastModified() / 1000L),
                            sizeBytes = doc.length(),
                            mimeType = doc.type ?: "audio/*",
                            folderPath = dir.name ?: "SAF Folder",
                            playCount = existing?.playCount ?: 0,
                            skipCount = existing?.skipCount ?: 0,
                            lastPlayedAt = existing?.lastPlayedAt ?: 0L,
                            isFavorite = existing?.isFavorite ?: false
                        )
                    )
                }
            }
        }
    }

    private data class QuickMeta(
        val title: String,
        val artist: String,
        val album: String,
        val genre: String,
        val year: Int,
        val durationMs: Long
    )

    private fun extractMeta(uri: Uri, fallbackName: String): QuickMeta {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            val title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: fallbackName.substringBeforeLast(".")
            val artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
            val album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: "Unknown Album"
            val genre = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.takeIf { it.isNotBlank() } ?: "Unknown"
            val year = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.toIntOrNull() ?: 0
            val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            QuickMeta(title, artist, album, genre, year, dur)
        } catch (_: Exception) {
            QuickMeta(fallbackName.substringBeforeLast("."), "Unknown Artist", "Unknown Album", "Unknown", 0, 0L)
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun isAudioFile(name: String, mime: String?): Boolean {
        if (mime != null && mime.startsWith("audio/")) return true
        val ext = name.substringAfterLast(".", "").lowercase()
        return ext in setOf("mp3", "flac", "wav", "aac", "m4a", "ogg", "opus", "mka", "amr", "mid", "midi", "wma", "ape", "alac", "wv", "aiff")
    }
}
