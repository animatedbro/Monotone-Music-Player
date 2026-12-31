package com.nothing.music.data.tags

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import coil.Coil
import com.kyant.taglib.Picture
import com.kyant.taglib.TagLib
import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.LyricsDao
import com.nothing.music.data.db.SongDao
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.lyrics.LrcParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class CustomTagField(
    val key: String,
    val value: String
)

data class TagMetadataSnapshot(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val genre: String = "",
    val composer: String = "",
    val trackNumber: String = "",
    val discNumber: String = "",
    val replayGainTrack: String = "",
    val replayGainAlbum: String = "",
    val lyrics: String = "",
    val rating: Int? = null,
    val customFields: List<CustomTagField> = emptyList(),
    val coverArtBytes: ByteArray? = null,
    val coverArtMime: String? = null
)

data class TagEditRequest(
    val title: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val year: String? = null,
    val composer: String? = null,
    val trackNumber: String? = null,
    val discNumber: String? = null,
    val replayGainTrack: String? = null,
    val replayGainAlbum: String? = null,
    val rating: Int? = null,
    val ratingChanged: Boolean = false,
    val customFields: List<CustomTagField>? = null,
    val removedCustomKeys: Set<String> = emptySet(),
    val lyrics: String? = null,
    val artworkUri: Uri? = null,
    val artworkBytes: ByteArray? = null,
    val deleteArtwork: Boolean = false
)

sealed class TagEditResult {
    data class Success(val updatedCount: Int) : TagEditResult()
    data class NeedsPermission(val intentSender: IntentSender) : TagEditResult()
    data class Error(val message: String) : TagEditResult()
}

class TagEditor(
    private val context: Context,
    private val songDao: SongDao,
    private val lyricsDao: LyricsDao
) {
    private val writableExtensions = setOf(
        "mp3", "flac", "ogg", "opus", "m4a", "m4b", "mp4", "wav", "wma", "aiff", "aif", "ape", "wv"
    )

    private val standardKeys = setOf(
        "TITLE", "ARTIST", "ALBUM", "ALBUMARTIST", "ALBUM ARTIST",
        "GENRE", "COMPOSER", "TRACKNUMBER", "TRACK", "DISCNUMBER", "DISC",
        "REPLAYGAIN_TRACK_GAIN", "REPLAYGAIN_ALBUM_GAIN",
        "LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS", "RATING", "POPM"
    )

    suspend fun readEmbeddedLyrics(song: SongEntity): String = withContext(Dispatchers.IO) {
        readMetadata(song).lyrics
    }

    suspend fun readMetadata(song: SongEntity): TagMetadataSnapshot = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(song.uriString) }.getOrNull()
        var map: Map<String, Array<String>> = emptyMap()
        var coverBytes: ByteArray? = null
        var coverMime: String? = null

        if (uri != null) {
            runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    val meta = TagLib.getMetadata(pfd.dup().detachFd())
                    if (meta != null) {
                        map = meta.propertyMap
                    }
                    val pics = TagLib.getPictures(pfd.dup().detachFd())
                    val front = pics.firstOrNull { it.pictureType.equals("Front Cover", ignoreCase = true) }
                        ?: pics.firstOrNull()
                    if (front != null && front.data.isNotEmpty()) {
                        coverBytes = front.data
                        coverMime = front.mimeType
                    }
                }
            }
        }

        fun firstOf(vararg keys: String): String {
            for (k in keys) {
                val v = map.entries.firstOrNull { it.key.equals(k, ignoreCase = true) }
                    ?.value?.firstOrNull()?.trim()
                if (!v.isNullOrEmpty()) return v
            }
            return ""
        }

        val rawRating = firstOf("RATING", "POPM").toFloatOrNull()
        val parsedRating = when {
            rawRating == null -> null
            rawRating > 5f -> ((rawRating / 255f) * 5f).toInt().coerceIn(0, 5)
            else -> rawRating.toInt().coerceIn(0, 5)
        }

        val customList = map.entries
            .filter { entry ->
                val upper = entry.key.uppercase()
                upper !in standardKeys && entry.value.any { it.isNotBlank() }
            }
            .map { CustomTagField(it.key.uppercase(), it.value.joinToString(", ").trim()) }
            .sortedBy { it.key }

        TagMetadataSnapshot(
            title = firstOf("TITLE").ifBlank { song.title },
            artist = firstOf("ARTIST").ifBlank { song.artist },
            album = firstOf("ALBUM").ifBlank { song.album },
            albumArtist = firstOf("ALBUMARTIST", "ALBUM ARTIST").ifBlank { song.albumArtist },
            genre = firstOf("GENRE").ifBlank { song.genre },
            composer = firstOf("COMPOSER"),
            trackNumber = firstOf("TRACKNUMBER", "TRACK").ifBlank {
                if (song.trackNumber > 0) song.trackNumber.toString() else ""
            },
            discNumber = firstOf("DISCNUMBER", "DISC"),
            replayGainTrack = firstOf("REPLAYGAIN_TRACK_GAIN"),
            replayGainAlbum = firstOf("REPLAYGAIN_ALBUM_GAIN"),
            lyrics = firstOf("LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS"),
            rating = parsedRating,
            customFields = customList,
            coverArtBytes = coverBytes,
            coverArtMime = coverMime
        )
    }

    suspend fun exportCoverArt(song: SongEntity): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val snap = readMetadata(song)
            val bytes = snap.coverArtBytes ?: throw IllegalStateException("No embedded cover art found.")
            val mime = snap.coverArtMime?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
            val ext = if (mime.contains("png", ignoreCase = true)) "png" else "jpg"
            val safeName = "${song.title}_${song.artist}".replace(Regex("[^a-zA-Z0-9._-]+"), "_").take(64)
            val fileName = "Monotone_${safeName}_${System.currentTimeMillis()}.$ext"

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Monotone")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val outUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Failed to create image file.")
            resolver.openOutputStream(outUri)?.use { it.write(bytes) }
                ?: throw IllegalStateException("Failed to write cover art.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(outUri, values, null, null)
            }
            "Pictures/Monotone/$fileName"
        }
    }

    suspend fun applyEdits(songs: List<SongEntity>, request: TagEditRequest): TagEditResult =
        withContext(Dispatchers.IO) {
            if (songs.isEmpty()) return@withContext TagEditResult.Error("No songs selected.")

            songs.forEach { song ->
                val ext = song.path.substringAfterLast(".", "").lowercase()
                if (ext.isNotEmpty() && ext !in writableExtensions) {
                    return@withContext TagEditResult.Error(
                        "Tag writing is not supported for .$ext files (${song.title})."
                    )
                }
            }

            // Resolve artwork bytes once (either cropped JPEG bytes from adjust dialog or raw URI)
            val newArtBytes: ByteArray? = when {
                request.deleteArtwork -> null
                request.artworkBytes != null && request.artworkBytes.isNotEmpty() -> request.artworkBytes
                request.artworkUri != null -> runCatching {
                    context.contentResolver.openInputStream(request.artworkUri)?.use { it.readBytes() }
                }.getOrNull()
                else -> null
            }

            val mediaStoreUris = songs
                .mapNotNull { runCatching { Uri.parse(it.uriString) }.getOrNull() }
                .filter { it.scheme == "content" && it.authority == MediaStore.AUTHORITY }

            var updated = 0
            val pathsToScan = mutableListOf<String>()

            try {
                for (song in songs) {
                    val uri = Uri.parse(song.uriString)

                    // Open directly with read/write mode so TagLib permanently edits the file on disk
                    val pfd = try {
                        context.contentResolver.openFileDescriptor(uri, "rw")
                    } catch (sec: SecurityException) {
                        return@withContext buildPermissionOrError(sec, mediaStoreUris, song.title)
                    } ?: run {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mediaStoreUris.isNotEmpty()) {
                            val pi = MediaStore.createWriteRequest(context.contentResolver, mediaStoreUris)
                            return@withContext TagEditResult.NeedsPermission(pi.intentSender)
                        }
                        return@withContext TagEditResult.Error("Cannot open file for writing: ${song.title}")
                    }

                    pfd.use { fd ->
                        // 1. Read existing propertyMap so untouched tags are preserved 100%
                        val existingMeta = TagLib.getMetadata(fd.dup().detachFd())
                        val propMap = HashMap<String, Array<String>>()
                        existingMeta?.propertyMap?.forEach { (k, v) -> propMap[k] = v }

                        fun setOrRemove(key: String, value: String?, allowClear: Boolean = false) {
                            if (value == null) return
                            val trimmed = value.trim()
                            if (trimmed.isNotEmpty()) {
                                propMap[key] = arrayOf(trimmed)
                            } else if (allowClear) {
                                propMap.remove(key)
                            }
                        }

                        setOrRemove("TITLE", request.title)
                        setOrRemove("ARTIST", request.artist)
                        setOrRemove("ALBUM", request.album, allowClear = songs.size == 1)
                        setOrRemove("ALBUMARTIST", request.albumArtist, allowClear = songs.size == 1)
                        setOrRemove("GENRE", request.genre, allowClear = songs.size == 1)
                        setOrRemove("COMPOSER", request.composer, allowClear = songs.size == 1)
                        setOrRemove("TRACKNUMBER", request.trackNumber, allowClear = songs.size == 1)
                        setOrRemove("DISCNUMBER", request.discNumber, allowClear = songs.size == 1)
                        setOrRemove("REPLAYGAIN_TRACK_GAIN", request.replayGainTrack, allowClear = songs.size == 1)
                        setOrRemove("REPLAYGAIN_ALBUM_GAIN", request.replayGainAlbum, allowClear = songs.size == 1)
                        setOrRemove("DATE", request.year)
                        setOrRemove("LYRICS", request.lyrics, allowClear = songs.size == 1)

                        if (request.ratingChanged) {
                            if (request.rating == null) {
                                propMap.remove("RATING")
                            } else {
                                propMap["RATING"] = arrayOf(request.rating.coerceIn(0, 5).toString())
                            }
                        }

                        request.removedCustomKeys.forEach { key ->
                            propMap.remove(key)
                            propMap.remove(key.uppercase())
                        }
                        request.customFields?.forEach { field ->
                            val cleanKey = field.key.trim().uppercase()
                            val cleanVal = field.value.trim()
                            if (cleanKey.isNotEmpty()) {
                                if (cleanVal.isNotEmpty()) {
                                    propMap[cleanKey] = arrayOf(cleanVal)
                                } else {
                                    propMap.remove(cleanKey)
                                }
                            }
                        }

                        val metaSaved = TagLib.savePropertyMap(fd.dup().detachFd(), propMap)
                        if (!metaSaved) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mediaStoreUris.isNotEmpty()) {
                                val pi = MediaStore.createWriteRequest(context.contentResolver, mediaStoreUris)
                                return@withContext TagEditResult.NeedsPermission(pi.intentSender)
                            }
                            return@withContext TagEditResult.Error("TagLib failed to write metadata to ${song.title}.")
                        }

                        // 2. Write or delete embedded cover art permanently via TagLib
                        if (request.deleteArtwork) {
                            TagLib.savePictures(fd.dup().detachFd(), emptyArray())
                        } else if (newArtBytes != null && newArtBytes.isNotEmpty()) {
                            val picture = Picture(
                                data = newArtBytes,
                                description = "Front Cover",
                                pictureType = "Front Cover",
                                mimeType = "image/jpeg"
                            )
                            TagLib.savePictures(fd.dup().detachFd(), arrayOf(picture))
                        }
                    }

                    if (song.path.isNotBlank()) pathsToScan.add(song.path)

                    // 3. Update Monotone's Room database immediately to match the permanently saved file
                    val updatedSong = song.copy(
                        title = request.title?.takeIf { it.isNotBlank() } ?: song.title,
                        artist = request.artist?.takeIf { it.isNotBlank() } ?: song.artist,
                        albumArtist = if (songs.size == 1 && request.albumArtist != null) request.albumArtist.trim() else request.albumArtist?.takeIf { it.isNotBlank() } ?: song.albumArtist,
                        album = if (songs.size == 1 && request.album != null) request.album.trim() else request.album?.takeIf { it.isNotBlank() } ?: song.album,
                        genre = if (songs.size == 1 && request.genre != null) request.genre.trim() else request.genre?.takeIf { it.isNotBlank() } ?: song.genre,
                        year = request.year?.toIntOrNull()
                            ?: request.customFields?.firstOrNull { it.key.equals("YEAR", true) || it.key.equals("DATE", true) }?.value?.take(4)?.toIntOrNull()
                            ?: song.year,
                        trackNumber = request.trackNumber?.toIntOrNull() ?: song.trackNumber
                    )
                    songDao.upsert(updatedSong)

                    if (request.lyrics != null && request.lyrics.isNotBlank()) {
                        val isSynced = LrcParser.parse(request.lyrics).isNotEmpty()
                        lyricsDao.upsert(
                            LyricsCacheEntity(
                                songId = song.id,
                                syncedLrc = if (isSynced) request.lyrics else null,
                                plainLyrics = if (!isSynced) request.lyrics else null,
                                source = "EMBEDDED",
                                fetchedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    updated++
                }

                // 4. Refresh Android MediaStore so all other music apps see the updated tags & cover art immediately
                if (pathsToScan.isNotEmpty()) {
                    MediaScannerConnection.scanFile(context, pathsToScan.toTypedArray(), null, null)
                }

                // 5. Clear Coil image cache so the new/deleted cover art renders immediately across Monotone
                if (request.deleteArtwork || (newArtBytes != null && newArtBytes.isNotEmpty())) {
                    runCatching {
                        val imageLoader = Coil.imageLoader(context)
                        imageLoader.memoryCache?.clear()
                    }
                }

                TagEditResult.Success(updated)
            } catch (sec: SecurityException) {
                buildPermissionOrError(sec, mediaStoreUris, songs.first().title)
            } catch (e: Exception) {
                TagEditResult.Error(e.message ?: "Failed to write audio tags via TagLib.")
            }
        }

    private fun buildPermissionOrError(
        sec: SecurityException,
        mediaStoreUris: List<Uri>,
        title: String
    ): TagEditResult {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mediaStoreUris.isNotEmpty()) {
            val pi = MediaStore.createWriteRequest(context.contentResolver, mediaStoreUris)
            TagEditResult.NeedsPermission(pi.intentSender)
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
            TagEditResult.NeedsPermission(sec.userAction.actionIntent.intentSender)
        } else {
            TagEditResult.Error("Permission denied writing to $title: ${sec.message}")
        }
    }
}
