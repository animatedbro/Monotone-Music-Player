package com.nothing.music.data.lyrics

import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.LyricsDao
import com.nothing.music.data.db.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File

class LyricsRepository(
    private val lyricsDao: LyricsDao,
    private val api: LrcLibApi
) {

    fun observeLyrics(songId: Long) = lyricsDao.observeLyrics(songId)

    /**
     * Priority order:
     * 1. Embedded lyrics in the audio file
     * 2. Local .lrc file next to the song
     * 3. Room cache
     * 4. LRCLIB (/api/get then /api/search) if allowNetwork = true
     */
    suspend fun loadLyrics(song: SongEntity, allowNetwork: Boolean): LyricsCacheEntity? =
        withContext(Dispatchers.IO) {
            // 1. Embedded lyrics
            val embedded = readEmbeddedLyrics(song.path)
            if (!embedded.isNullOrBlank()) {
                val isSynced = LrcParser.parse(embedded).isNotEmpty()
                val entity = LyricsCacheEntity(
                    songId = song.id,
                    syncedLrc = if (isSynced) embedded else null,
                    plainLyrics = if (!isSynced) embedded else null,
                    source = "EMBEDDED",
                    fetchedAt = System.currentTimeMillis()
                )
                lyricsDao.upsert(entity)
                return@withContext entity
            }

            // 2. Local .lrc file next to song
            val localLrc = readLocalLrcFile(song.path)
            if (!localLrc.isNullOrBlank()) {
                val isSynced = LrcParser.parse(localLrc).isNotEmpty()
                val entity = LyricsCacheEntity(
                    songId = song.id,
                    syncedLrc = if (isSynced) localLrc else null,
                    plainLyrics = if (!isSynced) localLrc else null,
                    source = "LOCAL_LRC",
                    fetchedAt = System.currentTimeMillis()
                )
                lyricsDao.upsert(entity)
                return@withContext entity
            }

            // 3. Room cache
            val cached = lyricsDao.getLyrics(song.id)
            if (cached != null && (!cached.syncedLrc.isNullOrBlank() || !cached.plainLyrics.isNullOrBlank())) {
                return@withContext cached
            }

            // 4. LRCLIB online fallback
            if (allowNetwork) {
                return@withContext fetchFromLrcLib(song)
            }
            null
        }

    suspend fun fetchFromLrcLib(song: SongEntity): LyricsCacheEntity? = withContext(Dispatchers.IO) {
        try {
            val durationSec = (song.durationMs / 1000L).toInt().coerceAtLeast(1)
            val getResp = api.getLyrics(
                trackName = song.title,
                artistName = song.artist,
                albumName = song.album,
                durationSeconds = durationSec
            )
            val best: LrcLibResponse? = if (getResp.isSuccessful && getResp.body() != null) {
                getResp.body()
            } else {
                val q = "${song.title} ${song.artist}".trim()
                val searchResp = api.searchLyrics(q)
                if (searchResp.isSuccessful) {
                    val list = searchResp.body().orEmpty()
                    list.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
                        ?: list.firstOrNull { !it.plainLyrics.isNullOrBlank() }
                } else null
            }

            if (best != null && (!best.syncedLyrics.isNullOrBlank() || !best.plainLyrics.isNullOrBlank())) {
                val entity = LyricsCacheEntity(
                    songId = song.id,
                    syncedLrc = best.syncedLyrics,
                    plainLyrics = best.plainLyrics,
                    source = "LRCLIB",
                    fetchedAt = System.currentTimeMillis()
                )
                lyricsDao.upsert(entity)
                return@withContext entity
            }
        } catch (_: Exception) {
        }
        null
    }

    suspend fun searchLrcLibMatches(query: String): List<LrcLibResponse> = withContext(Dispatchers.IO) {
        try {
            val resp = api.searchLyrics(query)
            if (resp.isSuccessful) resp.body().orEmpty() else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveManualLyrics(songId: Long, text: String) {
        val isSynced = LrcParser.parse(text).isNotEmpty()
        lyricsDao.upsert(
            LyricsCacheEntity(
                songId = songId,
                syncedLrc = if (isSynced) text else null,
                plainLyrics = if (!isSynced) text else null,
                source = "MANUAL",
                fetchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun applyLrcLibMatch(songId: Long, match: LrcLibResponse) {
        lyricsDao.upsert(
            LyricsCacheEntity(
                songId = songId,
                syncedLrc = match.syncedLyrics,
                plainLyrics = match.plainLyrics,
                source = "LRCLIB",
                fetchedAt = System.currentTimeMillis()
            )
        )
    }

    private fun readEmbeddedLyrics(filePath: String): String? {
        if (filePath.isBlank()) return null
        return runCatching {
            val file = File(filePath)
            if (!file.exists() || !file.canRead()) return@runCatching null
            val audioFile = AudioFileIO.read(file)
            audioFile.tag?.getFirst(FieldKey.LYRICS)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun readLocalLrcFile(filePath: String): String? {
        if (filePath.isBlank()) return null
        return runCatching {
            val audio = File(filePath)
            val lrc = File(audio.parentFile, "${audio.nameWithoutExtension}.lrc")
            if (lrc.exists() && lrc.canRead()) lrc.readText() else null
        }.getOrNull()
    }
}
