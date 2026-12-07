package com.nothing.music.domain

import com.nothing.music.data.db.DailyMixDao
import com.nothing.music.data.db.DailyMixEntity
import com.nothing.music.data.db.SongDao
import com.nothing.music.data.db.SongEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class DailyMixGenerator(
    private val songDao: SongDao,
    private val dailyMixDao: DailyMixDao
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

        val mixes = mutableListOf<DailyMixEntity>()

        // Cluster by genre (excluding Unknown unless it's the only one)
        val genreGroups = allSongs
            .groupBy { it.genre.ifBlank { "Unknown" } }
            .entries
            .sortedByDescending { (_, list) ->
                list.sumOf { (it.playCount * 3) + (if (it.isFavorite) 10 else 1) - (it.skipCount * 2) }
            }

        var mixNumber = 1
        for ((genre, groupSongs) in genreGroups) {
            if (mixNumber > 3) break
            if (groupSongs.size < 3 && genreGroups.size > 3) continue
            val picked = pickMixSongs(groupSongs, allSongs, targetSize = 18, seedOffset = mixNumber)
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

        // Add Favorites / High-Affinity Mix if room
        if (mixNumber <= 4) {
            val topPlayed = allSongs
                .sortedByDescending { (it.playCount * 4) + (if (it.isFavorite) 20 else 0) - (it.skipCount * 3) }
                .take(20)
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

        // Add Rediscovery Mix (rarely played / forgotten tracks)
        if (mixNumber <= 5 && allSongs.size >= 5) {
            val rediscovery = allSongs
                .sortedBy { it.playCount * 10L + it.lastPlayedAt / 1_000_000L }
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
        seedOffset: Int
    ): List<SongEntity> {
        val ranked = cluster.sortedByDescending {
            (it.playCount * 3) + (if (it.isFavorite) 15 else 0) - (it.skipCount * 2)
        }.take((targetSize * 0.75).toInt().coerceAtLeast(1))

        val usedIds = ranked.map { it.id }.toMutableSet()
        val rediscover = allSongs
            .filter { it.id !in usedIds && it.skipCount <= 1 }
            .sortedBy { it.playCount + (it.id.toInt() + seedOffset) % 5 }
            .take((targetSize - ranked.size).coerceAtLeast(2))

        return (ranked + rediscover).distinctBy { it.id }.take(targetSize)
    }
}
