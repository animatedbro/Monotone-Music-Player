package com.nothing.music.data.tags

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.LyricsDao
import com.nothing.music.data.db.SongDao
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.lyrics.LrcParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.images.ArtworkFactory
import java.io.File

data class TagEditRequest(
    val title: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val year: String? = null,
    val trackNumber: String? = null,
    val lyrics: String? = null,
    val artworkUri: Uri? = null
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
    private val writableExtensions = setOf("mp3", "flac", "ogg", "m4a", "mp4", "wav", "wma", "aiff", "opus")

    suspend fun readEmbeddedLyrics(song: SongEntity): String = withContext(Dispatchers.IO) {
        if (song.path.isBlank()) return@withContext ""
        runCatching {
            val af = AudioFileIO.read(File(song.path))
            af.tag?.getFirst(FieldKey.LYRICS) ?: ""
        }.getOrDefault("")
    }

    suspend fun applyEdits(songs: List<SongEntity>, request: TagEditRequest): TagEditResult =
        withContext(Dispatchers.IO) {
            if (songs.isEmpty()) return@withContext TagEditResult.Error("No songs selected.")

            // Check format support first
            songs.forEach { song ->
                val ext = song.path.substringAfterLast(".", "").lowercase()
                if (ext.isNotEmpty() && ext !in writableExtensions) {
                    return@withContext TagEditResult.Error(
                        "Tag writing is not supported for .$ext files (${song.title})."
                    )
                }
            }

            // Prepare temp artwork file if requested
            val tempArtFile: File? = request.artworkUri?.let { artUri ->
                runCatching {
                    val tmp = File(context.cacheDir, "tag_art_${System.currentTimeMillis()}.jpg")
                    context.contentResolver.openInputStream(artUri)?.use { input ->
                        tmp.outputStream().use { output -> input.copyTo(output) }
                    }
                    tmp
                }.getOrNull()
            }

            // On Android 11+ (API 30+), check write permission via MediaStore.createWriteRequest
            // if direct write fails or preemptively for MediaStore URIs
            val uris = songs.mapNotNull { runCatching { Uri.parse(it.uriString) }.getOrNull() }
                .filter { it.scheme == "content" && it.authority == MediaStore.AUTHORITY }

            var updated = 0
            val pathsToScan = mutableListOf<String>()

            try {
                for (song in songs) {
                    val uri = Uri.parse(song.uriString)
                    val ext = song.path.substringAfterLast(".", "mp3").ifBlank { "mp3" }
                    val tempAudio = File(context.cacheDir, "edit_${song.id}.$ext")

                    context.contentResolver.openInputStream(uri)?.use { input ->
                        tempAudio.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@withContext TagEditResult.Error("Cannot read audio file: ${song.title}")

                    val audioFile = AudioFileIO.read(tempAudio)
                    val tag = audioFile.tagOrCreateAndSetDefault

                    request.title?.takeIf { it.isNotBlank() }?.let { tag.setField(FieldKey.TITLE, it) }
                    request.artist?.takeIf { it.isNotBlank() }?.let { tag.setField(FieldKey.ARTIST, it) }
                    request.albumArtist?.takeIf { it.isNotBlank() }?.let { tag.setField(FieldKey.ALBUM_ARTIST, it) }
                    request.album?.takeIf { it.isNotBlank() }?.let { tag.setField(FieldKey.ALBUM, it) }
                    request.genre?.takeIf { it.isNotBlank() }?.let { tag.setField(FieldKey.GENRE, it) }
                    request.year?.takeIf { it.isNotBlank() }?.let { tag.setField(FieldKey.YEAR, it) }
                    request.trackNumber?.takeIf { it.isNotBlank() }?.let { tag.setField(FieldKey.TRACK, it) }
                    request.lyrics?.let {
                        if (it.isNotBlank()) tag.setField(FieldKey.LYRICS, it)
                    }
                    if (tempArtFile != null && tempArtFile.exists()) {
                        val artwork = ArtworkFactory.createArtworkFromFile(tempArtFile)
                        tag.deleteArtworkField()
                        tag.setField(artwork)
                    }

                    audioFile.commit()

                    // Write modified temp file back to MediaStore / SAF Uri
                    try {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            tempAudio.inputStream().use { inp -> inp.copyTo(out) }
                        } ?: throw SecurityException("OutputStream null")
                    } catch (sec: SecurityException) {
                        tempAudio.delete()
                        tempArtFile?.delete()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uris.isNotEmpty()) {
                            val pi = MediaStore.createWriteRequest(context.contentResolver, uris)
                            return@withContext TagEditResult.NeedsPermission(pi.intentSender)
                        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                            return@withContext TagEditResult.NeedsPermission(sec.userAction.actionIntent.intentSender)
                        } else {
                            return@withContext TagEditResult.Error("Permission denied writing to ${song.title}: ${sec.message}")
                        }
                    }

                    tempAudio.delete()
                    if (song.path.isNotBlank()) pathsToScan.add(song.path)

                    // Update Room immediately
                    val updatedSong = song.copy(
                        title = request.title?.takeIf { it.isNotBlank() } ?: song.title,
                        artist = request.artist?.takeIf { it.isNotBlank() } ?: song.artist,
                        albumArtist = request.albumArtist?.takeIf { it.isNotBlank() } ?: song.albumArtist,
                        album = request.album?.takeIf { it.isNotBlank() } ?: song.album,
                        genre = request.genre?.takeIf { it.isNotBlank() } ?: song.genre,
                        year = request.year?.toIntOrNull() ?: song.year,
                        trackNumber = request.trackNumber?.toIntOrNull() ?: song.trackNumber
                    )
                    songDao.upsert(updatedSong)

                    if (!request.lyrics.isNullOrBlank()) {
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
                tempArtFile?.delete()
                if (pathsToScan.isNotEmpty()) {
                    MediaScannerConnection.scanFile(context, pathsToScan.toTypedArray(), null, null)
                }
                TagEditResult.Success(updated)
            } catch (e: Exception) {
                tempArtFile?.delete()
                TagEditResult.Error(e.message ?: "Failed to write audio tags.")
            }
        }
}
