package com.nothing.music.domain

import com.nothing.music.data.db.DailyMixDao
import com.nothing.music.data.db.DailyMixEntity
import com.nothing.music.data.db.ListeningEventDao
import com.nothing.music.data.db.SongDao
import com.nothing.music.data.db.SongEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class DailyMixGenerator(
    private val songDao: SongDao,
    private val dailyMixDao: DailyMixDao,
    private val listeningEventDao: ListeningEventDao
) {
    private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")

    suspend fun generateIfNeeded(force: Boolean = false): List<DailyMixEntity> {
        val todayKey = LocalDate.now().format(dateFormatter).uppercase()
        val existing = dailyMixDao.getDailyMixesOnce()
        if (!force && existing.isNotEmpty() && existing.first().dateKey == todayKey) {
            return existing
        }

        val allSongs = songDao.getAllSongsOnce()
        if (allSongs.isEmpty()) return emptyList()

        val listenedMap = listeningEventDao.getSongListeningSummaries()
            .associate { it.songId to (it.totalListenedMs / 60_000L).toInt() }

        fun affinity(s: SongEntity): Int {
            val mins = listenedMap[s.id] ?: 0
            return (mins * 2) + (s.playCount * 3) + (if (s.isFavorite) 15 else 1) - (s.skipCount * 4)
        }

        val mixes = mutableListOf<DailyMixEntity>()
        val genreGroups = allSongs
            .groupBy { it.genre.ifBlank { "Unknown" } }
            .entries
            .sortedByDescending { (_, list) -> list.sumOf { affinity(it) } }

        var mixNumber = 1
        for ((genre, groupSongs) in genreGroups) {
            if (mixNumber > 3) break
            if (groupSongs.size < 3 && genreGroups.size > 3) continue
            val picked = pickMixSongs(groupSongs, allSongs, targetSize = 18, seedOffset = mixNumber, affinity = ::affinity)
            if (picked.isNotEmpty()) {
                val topArtists = picked.map { it.artist }.distinct().take(2).joinToString(" · ")
                mixes.add(
                    DailyMixEntity(
                        mixIndex = mixNumber,
                        title = "DAILY MIX 0$mixNumber",
                        subtitle = "${genre.uppercase()} // $topArtists",
                        dateKey = todayKey,
                        songIdsCsv = picked.joinToString(",") { it.id.toString() },
                        patternSeed = todayKey.hashCode() + mixNumber * 31,
                        generatedAt = System.currentTimeMillis()
                    )
                )
                mixNumber++
            }
        }

        if (mixNumber <= 4) {
            val topPlayed = allSongs.sortedByDescending { affinity(it) }.take(20)
            if (topPlayed.isNotEmpty()) {
                mixes.add(
                    DailyMixEntity(
                        mixIndex = mixNumber,
                        title = "DAILY MIX 0$mixNumber",
                        subtitle = "HEAVY ROTATION // FAVORITES",
                        dateKey = todayKey,
                        songIdsCsv = topPlayed.joinToString(",") { it.id.toString() },
                        patternSeed = todayKey.hashCode() + mixNumber * 73,
                        generatedAt = System.currentTimeMillis()
                    )
                )
                mixNumber++
            }
        }

        if (mixNumber <= 5 && allSongs.size >= 5) {
            val rediscovery = allSongs
                .sortedBy { (listenedMap[it.id] ?: 0) * 10L + it.playCount * 5L + it.lastPlayedAt / 1_000_000L }
                .take(18)
            mixes.add(
                DailyMixEntity(
                    mixIndex = mixNumber,
                    title = "DAILY MIX 0$mixNumber",
                    subtitle = "REDISCOVERY // DEEP CUTS",
                    dateKey = todayKey,
                    songIdsCsv = rediscovery.joinToString(",") { it.id.toString() },
                    patternSeed = todayKey.hashCode() + mixNumber * 97,
                    generatedAt = System.currentTimeMillis()
                )
            )
        }

        if (mixes.isNotEmpty()) {
            dailyMixDao.replaceAll(mixes)
        }
        return mixes
    }

    private fun pickMixSongs(
        cluster: List<SongEntity>,
        allSongs: List<SongEntity>,
        targetSize: Int,
        seedOffset: Int,
        affinity: (SongEntity) -> Int
    ): List<SongEntity> {
        val ranked = cluster.sortedByDescending { affinity(it) }
            .take((targetSize * 0.75).toInt().coerceAtLeast(1))
        val usedIds = ranked.map { it.id }.toMutableSet()
        val rediscover = allSongs
            .filter { it.id !in usedIds && it.skipCount <= 1 }
            .sortedBy { it.playCount + (it.id.toInt() + seedOffset) % 5 }
            .take((targetSize - ranked.size).coerceAtLeast(2))
        return (ranked + rediscover).distinctBy { it.id }.take(targetSize)
    }
}
