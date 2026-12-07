package com.nothing.music.domain

import com.nothing.music.data.db.SongEntity
import kotlin.math.ln
import kotlin.random.Random

object SmartShuffleEngine {

    const val EXPLANATION_TEXT =
        "SMART SHUFFLE scores every track on-device using five signals:\n\n" +
        "• FAVORITES (+35): Starred tracks receive a strong priority boost.\n" +
        "• PLAY & SKIP RATIO (+20 / -30): Frequently completed songs rise; frequently skipped tracks are suppressed.\n" +
        "• GENRE & ARTIST SIMILARITY (+25 / +12): Tracks matching the current song's genre or artist flow naturally.\n" +
        "• FORGOTTEN GEMS (+18): Loved or older tracks you haven't heard in 14+ days surface again.\n" +
        "• ANTI-REPEAT GUARD: Never schedules the same artist back-to-back when other artists exist."

    fun buildSmartQueue(
        allSongs: List<SongEntity>,
        currentSong: SongEntity?
    ): List<SongEntity> {
        if (allSongs.size <= 1) return allSongs
        val now = System.currentTimeMillis()
        val fourteenDaysMs = 14L * 24L * 3600L * 1000L

        val scored = allSongs.filter { it.id != currentSong?.id }.map { song ->
            var score = 50.0
            if (song.isFavorite) score += 35.0
            val totalInteractions = (song.playCount + song.skipCount).coerceAtLeast(1)
            val skipRatio = song.skipCount.toDouble() / totalInteractions.toDouble()
            score += ln((song.playCount + 1).toDouble()) * 8.0
            score -= skipRatio * 35.0

            if (currentSong != null) {
                if (song.genre.equals(currentSong.genre, ignoreCase = true) && song.genre != "Unknown") {
                    score += 25.0
                }
                if (song.artist.equals(currentSong.artist, ignoreCase = true)) {
                    score += 12.0
                }
            }

            if (song.lastPlayedAt > 0L && (now - song.lastPlayedAt) > fourteenDaysMs && song.skipCount <= 1) {
                score += 18.0
            } else if (song.lastPlayedAt > 0L && (now - song.lastPlayedAt) < 3_600_000L) {
                score -= 22.0
            }

            // Controlled randomness so order stays fresh
            score += Random.nextDouble(0.0, 22.0)
            song to score.coerceAtLeast(1.0)
        }.sortedByDescending { it.second }.map { it.first }.toMutableList()

        // Anti-back-to-back same artist pass
        val result = mutableListOf<SongEntity>()
        if (currentSong != null) result.add(currentSong)

        while (scored.isNotEmpty()) {
            val lastArtist = result.lastOrNull()?.artist
            val nextIdx = scored.indexOfFirst { !it.artist.equals(lastArtist, ignoreCase = true) }
                .takeIf { it >= 0 } ?: 0
            result.add(scored.removeAt(nextIdx))
        }
        return result
    }
}
