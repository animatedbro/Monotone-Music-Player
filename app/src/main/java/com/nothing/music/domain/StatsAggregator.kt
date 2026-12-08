package com.nothing.music.domain

import com.nothing.music.data.db.ListeningEventEntity
import com.nothing.music.data.db.PlaylistWithCount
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

data class TopAlbumStat(
    val rank: Int,
    val name: String,
    val artist: String,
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
    val periodLabel: String,
    val totalListenedMs: Long,
    val totalPlays: Int,
    val uniqueSongsCount: Int,
    val mostListenedDayLabel: String,
    val mostListenedDayMs: Long,
    val topSongs: List<TopSongStat>,
    val topArtists: List<TopArtistStat>,
    val topAlbums: List<TopAlbumStat>,
    val topGenres: List<TopGenreStat>,
    val topPlaylists: List<PlaylistWithCount>,
    val milestones: List<String>,
    val discoveryCount: Int = 0,
    val loyaltyArtist: String = "—",
    val comebackSong: String = "—",
    val weeklyTop100Ids: List<Long> = emptyList()
)

object StatsAggregator {
    private val SPLIT_REGEX = Regex("\\s*(?:;|/|\\bfeat\\.?\\b|\\bft\\.?\\b|,|&)\\s*", RegexOption.IGNORE_CASE)
    private val DAY_FORMAT = DateTimeFormatter.ofPattern("dd MMM")

    fun splitTags(raw: String, enableSplitting: Boolean = true): List<String> {
        if (!enableSplitting) return listOf(raw.ifBlank { "Unknown" })
        val parts = raw.split(SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        return if (parts.isEmpty()) listOf(raw.ifBlank { "Unknown" }) else parts
    }

    fun computeStats(
        periodLabel: String,
        events: List<ListeningEventEntity>,
        rankByPlays: Boolean,
        playlists: List<PlaylistWithCount> = emptyList(),
        multiArtistParsing: Boolean = true
    ): MonthlyStatsSummary {
        if (events.isEmpty()) {
            return MonthlyStatsSummary(
                periodLabel = periodLabel,
                totalListenedMs = 0L,
                totalPlays = 0,
                uniqueSongsCount = 0,
                mostListenedDayLabel = "—",
                mostListenedDayMs = 0L,
                topSongs = emptyList(),
                topArtists = emptyList(),
                topAlbums = emptyList(),
                topGenres = emptyList(),
                topPlaylists = emptyList(),
                milestones = emptyList(),
                discoveryCount = 0,
                loyaltyArtist = "—",
                comebackSong = "—",
                weeklyTop100Ids = emptyList()
            )
        }

        val totalMs = events.sumOf { it.listenedMs }
        val totalPlays = events.sumOf { it.playCounted }
        val uniqueSongs = events.map { it.songId }.distinct().size

        val byDay = events.groupBy { ev ->
            Instant.ofEpochMilli(ev.startTimestamp)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
        }
        val bestDay = byDay.maxByOrNull { (_, list) -> list.sumOf { it.listenedMs } }
        val bestDayLabel = bestDay?.key?.format(DAY_FORMAT)?.uppercase() ?: "—"
        val bestDayMs = bestDay?.value?.sumOf { it.listenedMs } ?: 0L

        // Top 5 Songs
        val songGroups = events.groupBy { it.songId }.map { (_, list) ->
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

        // Top 5 Artists
        data class Acc(var name: String, var extra: String, var albumId: Long, var ms: Long, var plays: Int)
        val artistMap = linkedMapOf<String, Acc>()
        events.forEach { ev ->
            splitTags(ev.artistSnapshot, multiArtistParsing).forEach { artistName ->
                val key = artistName.lowercase()
                val acc = artistMap.getOrPut(key) { Acc(artistName, "", ev.albumIdSnapshot, 0L, 0) }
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

        // Top 5 Albums
        val albumMap = linkedMapOf<String, Acc>()
        events.forEach { ev ->
            val alName = ev.albumSnapshot.ifBlank { "Unknown Album" }
            val key = alName.lowercase()
            val acc = albumMap.getOrPut(key) { Acc(alName, ev.artistSnapshot, ev.albumIdSnapshot, 0L, 0) }
            acc.ms += ev.listenedMs
            acc.plays += ev.playCounted
            if (acc.albumId == 0L && ev.albumIdSnapshot != 0L) acc.albumId = ev.albumIdSnapshot
        }
        val albumSorted = albumMap.values.sortedByDescending {
            if (rankByPlays) it.plays.toLong() * 1_000_000_000L + it.ms else it.ms
        }.take(5)
        val maxAlbumMetric = albumSorted.firstOrNull()?.let {
            if (rankByPlays) it.plays.toFloat().coerceAtLeast(1f) else it.ms.toFloat().coerceAtLeast(1f)
        } ?: 1f
        val topAlbums = albumSorted.mapIndexed { idx, acc ->
            val metric = if (rankByPlays) acc.plays.toFloat() else acc.ms.toFloat()
            TopAlbumStat(
                rank = idx + 1,
                name = acc.name,
                artist = acc.extra,
                albumId = acc.albumId,
                totalMs = acc.ms,
                playCount = acc.plays,
                barFraction = (metric / maxAlbumMetric).coerceIn(0.05f, 1f)
            )
        }

        // Top 5 Genres
        val genreMap = linkedMapOf<String, Acc>()
        events.forEach { ev ->
            splitTags(ev.genreSnapshot, multiArtistParsing).forEach { genreName ->
                val key = genreName.lowercase()
                val acc = genreMap.getOrPut(key) { Acc(genreName, "", 0L, 0L, 0) }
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

        val hours = totalMs / 3_600_000L
        val milestones = buildList {
            if (hours >= 100) add("100+ HOURS CLUB")
            else if (hours >= 25) add("25+ HOURS LISTENED")
            else if (hours >= 5) add("5+ HOURS LISTENED")
            if (uniqueSongs >= 100) add("100+ UNIQUE TRACKS")
            else if (uniqueSongs >= 25) add("25+ UNIQUE TRACKS")
            if (byDay.size >= 14) add("${byDay.size} ACTIVE DAYS")
            if (totalPlays >= 50) add("$totalPlays TRACK PLAYS")
        }

        val topPlaylists = playlists.sortedByDescending { it.songCount }.take(3)

        // Discovery, Loyalty, Comebacks & Weekly Top 100
        val discoveryCount = events.groupBy { it.songId }.count { (_, l) -> l.sumOf { it.playCounted } <= 2 }
        val loyaltyArtist = topArtists.firstOrNull()?.name ?: "—"
        val comebackSong = events.groupBy { it.songId }
            .filter { (_, l) -> l.size >= 2 && (l.maxOf { it.startTimestamp } - l.minOf { it.startTimestamp }) > 7L * 24L * 3600L * 1000L }
            .maxByOrNull { (_, l) -> l.sumOf { it.listenedMs } }
            ?.value?.firstOrNull()?.titleSnapshot ?: "—"
        val sevenDaysAgo = System.currentTimeMillis() - 7L * 24L * 3600L * 1000L
        val weeklyTop100Ids = events.filter { it.startTimestamp >= sevenDaysAgo }
            .ifEmpty { events }
            .groupBy { it.songId }
            .entries
            .sortedByDescending { (_, l) -> l.sumOf { it.listenedMs } }
            .take(100)
            .map { it.key }

        return MonthlyStatsSummary(
            periodLabel = periodLabel,
            totalListenedMs = totalMs,
            totalPlays = totalPlays,
            uniqueSongsCount = uniqueSongs,
            mostListenedDayLabel = bestDayLabel,
            mostListenedDayMs = bestDayMs,
            topSongs = topSongs,
            topArtists = topArtists,
            topAlbums = topAlbums,
            topGenres = topGenres,
            topPlaylists = topPlaylists,
            milestones = milestones,
            discoveryCount = discoveryCount,
            loyaltyArtist = loyaltyArtist,
            comebackSong = comebackSong,
            weeklyTop100Ids = weeklyTop100Ids
        )
    }
}
