package com.nothing.music.domain

import com.nothing.music.data.db.ListeningEventEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class TopSongStat(
    val rank: Int,
    val songId: Long,
    val title: String,
    val artist: String,
    val albumId: Long,
    val totalMs: Long,
    val playCount: Int,
    val barFraction: Float
)

data class TopArtistStat(
    val rank: Int,
    val name: String,
    val albumId: Long,
    val totalMs: Long,
    val playCount: Int,
    val barFraction: Float
)

data class TopGenreStat(
    val rank: Int,
    val name: String,
    val totalMs: Long,
    val playCount: Int,
    val percentage: Int,
    val barFraction: Float
)

data class MonthlyStatsSummary(
    val monthKey: String,
    val totalListenedMs: Long,
    val uniqueSongsCount: Int,
    val mostListenedDayLabel: String,
    val mostListenedDayMs: Long,
    val topSongs: List<TopSongStat>,
    val topArtists: List<TopArtistStat>,
    val topGenres: List<TopGenreStat>
)

object StatsAggregator {
    private val SPLIT_REGEX = Regex("\\s*(?:;|/|\\bfeat\\.?\\b|\\bft\\.?\\b|,|&)\\s*", RegexOption.IGNORE_CASE)
    private val DAY_FORMAT = DateTimeFormatter.ofPattern("dd MMM")

    fun splitTags(raw: String): List<String> {
        val parts = raw.split(SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        return if (parts.isEmpty()) listOf(raw.ifBlank { "Unknown" }) else parts
    }

    fun computeMonthlyStats(
        monthKey: String,
        events: List<ListeningEventEntity>,
        rankByPlays: Boolean
    ): MonthlyStatsSummary {
        if (events.isEmpty()) {
            return MonthlyStatsSummary(
                monthKey = monthKey,
                totalListenedMs = 0L,
                uniqueSongsCount = 0,
                mostListenedDayLabel = "—",
                mostListenedDayMs = 0L,
                topSongs = emptyList(),
                topArtists = emptyList(),
                topGenres = emptyList()
            )
        }

        val totalMs = events.sumOf { it.listenedMs }
        val uniqueSongs = events.map { it.songId }.distinct().size

        // Most listened day
        val byDay = events.groupBy { ev ->
            Instant.ofEpochMilli(ev.startTimestamp)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
        }
        val bestDay = byDay.maxByOrNull { (_, list) -> list.sumOf { it.listenedMs } }
        val bestDayLabel = bestDay?.key?.format(DAY_FORMAT)?.uppercase() ?: "—"
        val bestDayMs = bestDay?.value?.sumOf { it.listenedMs } ?: 0L

        // Top 5 Songs
        val songGroups = events.groupBy { it.songId }.map { (sid, list) ->
            val latest = list.maxByOrNull { it.endTimestamp }!!
            Triple(latest, list.sumOf { it.listenedMs }, list.sumOf { it.playCounted })
        }.sortedByDescending { (_, ms, plays) ->
            if (rankByPlays) plays.toLong() * 1_000_000_000L + ms else ms
        }.take(5)

        val maxSongMetric = songGroups.firstOrNull()?.let {
            if (rankByPlays) it.third.toFloat().coerceAtLeast(1f) else it.second.toFloat().coerceAtLeast(1f)
        } ?: 1f

        val topSongs = songGroups.mapIndexed { idx, (ev, ms, plays) ->
            val metric = if (rankByPlays) plays.toFloat() else ms.toFloat()
            TopSongStat(
                rank = idx + 1,
                songId = ev.songId,
                title = ev.titleSnapshot,
                artist = ev.artistSnapshot,
                albumId = ev.albumIdSnapshot,
                totalMs = ms,
                playCount = plays,
                barFraction = (metric / maxSongMetric).coerceIn(0.05f, 1f)
            )
        }

        // Top 5 Artists (split multi-artists, credit full time to each)
        data class Acc(var name: String, var albumId: Long, var ms: Long, var plays: Int)
        val artistMap = linkedMapOf<String, Acc>()
        events.forEach { ev ->
            splitTags(ev.artistSnapshot).forEach { artistName ->
                val key = artistName.lowercase()
                val acc = artistMap.getOrPut(key) { Acc(artistName, ev.albumIdSnapshot, 0L, 0) }
                acc.ms += ev.listenedMs
                acc.plays += ev.playCounted
                if (acc.albumId == 0L && ev.albumIdSnapshot != 0L) acc.albumId = ev.albumIdSnapshot
            }
        }
        val artistSorted = artistMap.values.sortedByDescending {
            if (rankByPlays) it.plays.toLong() * 1_000_000_000L + it.ms else it.ms
        }.take(5)
        val maxArtistMetric = artistSorted.firstOrNull()?.let {
            if (rankByPlays) it.plays.toFloat().coerceAtLeast(1f) else it.ms.toFloat().coerceAtLeast(1f)
        } ?: 1f
        val topArtists = artistSorted.mapIndexed { idx, acc ->
            val metric = if (rankByPlays) acc.plays.toFloat() else acc.ms.toFloat()
            TopArtistStat(
                rank = idx + 1,
                name = acc.name,
                albumId = acc.albumId,
                totalMs = acc.ms,
                playCount = acc.plays,
                barFraction = (metric / maxArtistMetric).coerceIn(0.05f, 1f)
            )
        }

        // Top 5 Genres (split multi-genres, credit full time to each)
        val genreMap = linkedMapOf<String, Acc>()
        events.forEach { ev ->
            splitTags(ev.genreSnapshot).forEach { genreName ->
                val key = genreName.lowercase()
                val acc = genreMap.getOrPut(key) { Acc(genreName, 0L, 0L, 0) }
                acc.ms += ev.listenedMs
                acc.plays += ev.playCounted
            }
        }
        val genreSorted = genreMap.values.sortedByDescending {
            if (rankByPlays) it.plays.toLong() * 1_000_000_000L + it.ms else it.ms
        }.take(5)
        val maxGenreMetric = genreSorted.firstOrNull()?.let {
            if (rankByPlays) it.plays.toFloat().coerceAtLeast(1f) else it.ms.toFloat().coerceAtLeast(1f)
        } ?: 1f
        val topGenres = genreSorted.mapIndexed { idx, acc ->
            val metric = if (rankByPlays) acc.plays.toFloat() else acc.ms.toFloat()
            val pct = if (totalMs > 0L) ((acc.ms * 100.0) / totalMs).toInt().coerceIn(0, 100) else 0
            TopGenreStat(
                rank = idx + 1,
                name = acc.name,
                totalMs = acc.ms,
                playCount = acc.plays,
                percentage = pct,
                barFraction = (metric / maxGenreMetric).coerceIn(0.05f, 1f)
            )
        }

        return MonthlyStatsSummary(
            monthKey = monthKey,
            totalListenedMs = totalMs,
            uniqueSongsCount = uniqueSongs,
            mostListenedDayLabel = bestDayLabel,
            mostListenedDayMs = bestDayMs,
            topSongs = topSongs,
            topArtists = topArtists,
            topGenres = topGenres
        )
    }
}
