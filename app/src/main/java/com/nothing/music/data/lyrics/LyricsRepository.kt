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
     * 0. User override in Room cache (MANUAL, LRCLIB_USER, or REMOVED tombstone)
     * 1. Embedded synced lyrics in audio file
     * 2. Local .lrc file next to song
     * 3. Room cache (synced, or plain if offline)
     * 4. LRCLIB (/api/get + /api/search preferring synced) if allowNetwork = true
     * 5. Embedded/local plain lyrics fallback
     */
    suspend fun loadLyrics(song: SongEntity, allowNetwork: Boolean): LyricsCacheEntity? =
        withContext(Dispatchers.IO) {
            // 0. Always honor user overrides (custom LRC, LRCLIB search pick, or explicit removal)
            val existing = lyricsDao.getLyrics(song.id)
            if (existing != null) {
                when (existing.source) {
                    "MANUAL", "LRCLIB_USER" -> return@withContext existing
                    "REMOVED" -> return@withContext null
                }
            }

            var plainFallback: LyricsCacheEntity? = null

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
                if (isSynced) {
                    lyricsDao.upsert(entity)
                    return@withContext entity
                } else {
                    plainFallback = entity
                }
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
                if (isSynced) {
                    lyricsDao.upsert(entity)
                    return@withContext entity
                } else if (plainFallback == null) {
                    plainFallback = entity
                }
            }

            // 3. Room cache
            val cached = existing
            if (cached != null && !cached.syncedLrc.isNullOrBlank()) {
                return@withContext cached
            }
            if (cached != null && !cached.plainLyrics.isNullOrBlank() && plainFallback == null) {
                plainFallback = cached
            }

            // 4. LRCLIB online fallback (also upgrades plain-only to synced when network allowed)
            if (allowNetwork) {
                val remote = fetchFromLrcLib(song)
                if (remote != null && (!remote.syncedLrc.isNullOrBlank() || plainFallback == null)) {
                    return@withContext remote
                }
            }

            if (plainFallback != null) {
                lyricsDao.upsert(plainFallback)
            }
            plainFallback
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
            val direct = if (getResp.isSuccessful) getResp.body() else null
            val best: LrcLibResponse? = if (direct != null && !direct.syncedLyrics.isNullOrBlank()) {
                direct
            } else {
                val q = "${song.title} ${song.artist}".trim()
                val searchResp = api.searchLyrics(q)
                val list = if (searchResp.isSuccessful) searchResp.body().orEmpty() else emptyList()
                list.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
                    ?: direct
                    ?: list.firstOrNull { !it.plainLyrics.isNullOrBlank() }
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
            if (resp.isSuccessful) {
                resp.body().orEmpty().sortedByDescending { !it.syncedLyrics.isNullOrBlank() }
            } else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun deleteLyrics(songId: Long) {
        lyricsDao.upsert(
            LyricsCacheEntity(
                songId = songId,
                syncedLrc = null,
                plainLyrics = null,
                source = "REMOVED",
                fetchedAt = System.currentTimeMillis()
            )
        )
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
                source = "LRCLIB_USER",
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
