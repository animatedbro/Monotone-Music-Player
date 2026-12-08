package com.nothing.music.domain

import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.PlaylistWithCount
import com.nothing.music.data.db.SongEntity
import java.text.Normalizer
import kotlin.math.min

data class LyricSearchMatch(
    val song: SongEntity,
    val snippet: String
)

data class SearchResults(
    val songs: List<SongEntity> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val genres: List<GenreGroup> = emptyList(),
    val playlists: List<PlaylistWithCount> = emptyList(),
    val lyricMatches: List<LyricSearchMatch> = emptyList()
)

data class AlbumGroup(val name: String, val artist: String, val albumId: Long, val songs: List<SongEntity>)
data class ArtistGroup(val name: String, val songs: List<SongEntity>)
data class GenreGroup(val name: String, val songs: List<SongEntity>)

object SearchEngine {
    private val DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val TIME_TAG = Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?\\]")

    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return DIACRITICS.replace(decomposed, "").lowercase().trim()
    }

    fun search(
        query: String,
        songs: List<SongEntity>,
        playlists: List<PlaylistWithCount> = emptyList(),
        lyrics: List<LyricsCacheEntity> = emptyList(),
        multiArtistParsing: Boolean = true
    ): SearchResults {
        val q = normalize(query)
        if (q.isBlank()) return SearchResults()

        val scoredSongs = songs.mapNotNull { song ->
            val t = normalize(song.title)
            val a = normalize(song.artist)
            val al = normalize(song.album)
            val score = maxOf(
                scoreField(q, t) * 1.4,
                scoreField(q, a) * 1.1,
                scoreField(q, al) * 0.9
            )
            if (score > 0.0) song to score else null
        }.sortedByDescending { it.second }.map { it.first }

        val albums = songs.groupBy { it.album }.mapNotNull { (albumName, list) ->
            val score = scoreField(q, normalize(albumName))
            if (score > 0.0) {
                AlbumGroup(albumName, list.first().artist, list.first().albumId, list) to score
            } else null
        }.sortedByDescending { it.second }.map { it.first }

        val artistMap = linkedMapOf<String, MutableList<SongEntity>>()
        songs.forEach { s ->
            StatsAggregator.splitTags(s.artist, multiArtistParsing).forEach { a ->
                artistMap.getOrPut(a) { mutableListOf() }.add(s)
            }
        }
        val artists = artistMap.mapNotNull { (artistName, list) ->
            val score = scoreField(q, normalize(artistName))
            if (score > 0.0) ArtistGroup(artistName, list) to score else null
        }.sortedByDescending { it.second }.map { it.first }

        val genres = songs.groupBy { it.genre }.mapNotNull { (genreName, list) ->
            val score = scoreField(q, normalize(genreName))
            if (score > 0.0) GenreGroup(genreName, list) to score else null
        }.sortedByDescending { it.second }.map { it.first }

        val matchedPlaylists = playlists.mapNotNull { pl ->
            val score = scoreField(q, normalize(pl.playlist.name))
            if (score > 0.0) pl to score else null
        }.sortedByDescending { it.second }.map { it.first }

        val songById = songs.associateBy { it.id }
        val lyricMatches = if (q.length >= 3) {
            lyrics.mapNotNull { l ->
                val song = songById[l.songId] ?: return@mapNotNull null
                val raw = l.syncedLrc ?: l.plainLyrics ?: return@mapNotNull null
                val matchingLine = raw.lineSequence()
                    .map { TIME_TAG.replace(it, "").trim() }
                    .firstOrNull { it.isNotBlank() && normalize(it).contains(q) }
                if (matchingLine != null) LyricSearchMatch(song, matchingLine) else null
            }.take(20)
        } else emptyList()

        return SearchResults(
            songs = scoredSongs.take(60),
            albums = albums.take(25),
            artists = artists.take(25),
            genres = genres.take(20),
            playlists = matchedPlaylists.take(15),
            lyricMatches = lyricMatches
        )
    }

    private fun scoreField(query: String, target: String): Double {
        if (target.isEmpty()) return 0.0
        if (target == query) return 100.0
        if (target.startsWith(query)) return 85.0
        if (target.contains(query)) return 65.0

        val words = target.split(" ", "-", "_", "/")
        var best = 0.0
        for (w in words) {
            if (w.startsWith(query)) best = maxOf(best, 75.0)
            if (query.length >= 3 && w.length >= 3) {
                val maxDist = if (query.length <= 4) 1 else 2
                val dist = levenshtein(query, w.take(query.length + 1))
                if (dist <= maxDist) {
                    best = maxOf(best, 50.0 - dist * 12.0)
                }
            }
        }
        return best
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        val dp = IntArray(n + 1) { it }
        for (i in 1..m) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..n) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[n]
    }
}
