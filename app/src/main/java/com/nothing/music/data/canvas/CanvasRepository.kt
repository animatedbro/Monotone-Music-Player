package com.nothing.music.data.canvas

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.nothing.music.data.db.CanvasMappingDao
import com.nothing.music.data.db.CanvasMappingEntity
import com.nothing.music.data.db.SongEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Offline-first repository for local Canvas video loops (.mp4 / .webm).
 * Supports both manual per-song attachments and SAF folder auto-matching.
 */
class CanvasRepository(
    private val context: Context,
    private val dao: CanvasMappingDao
) {
    fun observeVideoUri(songId: Long): Flow<String?> =
        dao.observeBySongId(songId).map { it?.videoUri }

    fun observeMatchedCount(): Flow<Int> =
        dao.observeAll().map { it.size }

    suspend fun attachManualVideo(songId: Long, videoUri: Uri) = withContext(Dispatchers.IO) {
        dao.upsert(
            CanvasMappingEntity(
                songId = songId,
                videoUri = videoUri.toString(),
                source = SOURCE_MANUAL,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeVideo(songId: Long) = withContext(Dispatchers.IO) {
        dao.deleteBySongId(songId)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.clearAll()
    }

    suspend fun rescanFolder(folderUriString: String?, songs: List<SongEntity>): Int =
        withContext(Dispatchers.IO) {
            if (folderUriString.isNullOrBlank()) {
                dao.clearFolderMatches()
                return@withContext 0
            }
            try {
                val treeUri = Uri.parse(folderUriString)
                val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext 0
                val videoIndex = mutableMapOf<String, String>()
                root.listFiles().forEach { doc ->
                    if (!doc.isFile) return@forEach
                    val name = doc.name ?: return@forEach
                    if (!isSupportedVideo(name)) return@forEach
                    val base = stripExtension(name)
                    videoIndex[normalizeKey(base)] = doc.uri.toString()
                }

                val existingManualIds = dao.getAllOnce()
                    .filter { it.source == SOURCE_MANUAL }
                    .map { it.songId }
                    .toSet()

                val now = System.currentTimeMillis()
                val matches = mutableListOf<CanvasMappingEntity>()
                songs.forEach { song ->
                    if (song.id in existingManualIds) return@forEach
                    val uri = matchVideoUri(song.title, song.artist, song.album, videoIndex)
                    if (uri != null) {
                        matches.add(
                            CanvasMappingEntity(
                                songId = song.id,
                                videoUri = uri,
                                source = SOURCE_FOLDER,
                                updatedAt = now
                            )
                        )
                    }
                }
                dao.clearFolderMatches()
                if (matches.isNotEmpty()) {
                    dao.upsertAll(matches)
                }
                matches.size
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                0
            }
        }

    companion object {
        const val SOURCE_MANUAL = "manual"
        const val SOURCE_FOLDER = "folder"

        private val SUPPORTED_EXT = listOf(".mp4", ".webm")
        private val NON_ALNUM = Regex("[^a-z0-9]+")

        fun isSupportedVideo(fileName: String): Boolean {
            val lower = fileName.trim().lowercase()
            return SUPPORTED_EXT.any { lower.endsWith(it) }
        }

        fun stripExtension(fileName: String): String {
            val dot = fileName.lastIndexOf('.')
            return if (dot > 0) fileName.substring(0, dot) else fileName
        }

        fun normalizeKey(raw: String): String =
            raw.trim()
                .lowercase()
                .replace(NON_ALNUM, " ")
                .trim()

        fun matchVideoUri(
            title: String,
            artist: String,
            album: String,
            videoIndex: Map<String, String>
        ): String? {
            val candidates = listOf(
                "$artist - $title",
                "$title - $artist",
                title,
                album
            )
            for (c in candidates) {
                val key = normalizeKey(c)
                if (key.isNotEmpty()) {
                    videoIndex[key]?.let { return it }
                }
            }
            return null
        }
    }
}
