package com.nothing.music.widget

import android.content.Context
import com.nothing.music.NothingMusicApp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.lyrics.LrcParser
import com.nothing.music.domain.StatsAggregator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class MonthlyRowItem(
    val rank: Int,
    val label: String,
    val minutes: Long
)

data class ListeningTimeWidgetData(
    val todayMinutes: Long,
    val last7DaysMinutes: List<Long>
)

data class WrappedCountdownData(
    val isReady: Boolean,
    val daysLeft: Long,
    val targetYear: Int
)

object WidgetDataProvider {

    suspend fun getActiveLyricOrNext(context: Context, snap: WidgetPlaybackSnapshot): String = withContext(Dispatchers.IO) {
        if (snap.songId <= 0L) return@withContext ""
        val app = context.applicationContext as NothingMusicApp
        val lyr = app.container.database.lyricsDao().getLyrics(snap.songId)
        if (lyr != null && !lyr.syncedLrc.isNullOrBlank()) {
            val lines = LrcParser.parse(lyr.syncedLrc)
            val idx = LrcParser.findActiveLineIndex(lines, snap.positionMs)
            val line = lines.getOrNull(idx)?.text?.trim()
            if (!line.isNullOrBlank()) return@withContext line
        }
        if (snap.nextTitle.isNotBlank()) {
            val artistPart = if (snap.nextArtist.isNotBlank()) " · ${snap.nextArtist}" else ""
            return@withContext "UP NEXT: ${snap.nextTitle}$artistPart"
        }
        ""
    }

    suspend fun getRecentSongs(context: Context, limit: Int = 8): List<SongEntity> = withContext(Dispatchers.IO) {
        val app = context.applicationContext as NothingMusicApp
        val db = app.container.database
        val recent = db.songDao().observeRecentlyPlayed().first()
        if (recent.isNotEmpty()) return@withContext recent.take(limit)
        db.songDao().getAllSongsOnce().take(limit)
    }

    suspend fun getDailyFive(context: Context): List<SongEntity> = withContext(Dispatchers.IO) {
        val app = context.applicationContext as NothingMusicApp
        val db = app.container.database
        val all = db.songDao().getAllSongsOnce()
        if (all.isEmpty()) return@withContext emptyList()
        val byId = all.associateBy { it.id }
        val mixes = db.dailyMixDao().getDailyMixesOnce()
        val firstMixIds = mixes.firstOrNull()?.songIdsCsv
            ?.split(",")
            ?.mapNotNull { it.trim().toLongOrNull() }
            ?: emptyList()
        val mixSongs = firstMixIds.mapNotNull { byId[it] }
        if (mixSongs.size >= 5) return@withContext mixSongs.take(5)
        (mixSongs + all.filter { s -> mixSongs.none { it.id == s.id } }).take(5)
    }

    suspend fun getMonthlyTopFive(context: Context, tab: Int): List<MonthlyRowItem> = withContext(Dispatchers.IO) {
        val app = context.applicationContext as NothingMusicApp
        val db = app.container.database
        val monthKey = YearMonth.now().toString()
        val events = db.listeningEventDao().getAllEventsOnce().filter { it.monthKey == monthKey }
        if (events.isEmpty()) return@withContext emptyList()
        val settings = app.container.preferences.getSettingsOnce()
        val summary = StatsAggregator.computeStats(
            periodLabel = monthKey,
            events = events,
            rankByPlays = false,
            multiArtistParsing = settings.multiArtistParsing
        )
        when (tab) {
            1 -> summary.topArtists.take(5).map {
                MonthlyRowItem(it.rank, it.name.uppercase(), (it.totalMs / 60_000L).coerceAtLeast(1L))
            }
            2 -> summary.topGenres.take(5).map {
                MonthlyRowItem(it.rank, it.name.uppercase(), (it.totalMs / 60_000L).coerceAtLeast(1L))
            }
            else -> summary.topSongs.take(5).map {
                MonthlyRowItem(it.rank, it.title.uppercase(), (it.totalMs / 60_000L).coerceAtLeast(1L))
            }
        }
    }

    suspend fun getFavoritesCount(context: Context): Int = withContext(Dispatchers.IO) {
        val app = context.applicationContext as NothingMusicApp
        app.container.database.songDao().observeFavorites().first().size
    }

    suspend fun getListeningTimeStats(context: Context): ListeningTimeWidgetData = withContext(Dispatchers.IO) {
        val app = context.applicationContext as NothingMusicApp
        val events = app.container.database.listeningEventDao().getAllEventsOnce()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val byDate = events.groupBy { ev ->
            Instant.ofEpochMilli(ev.startTimestamp).atZone(zone).toLocalDate()
        }
        val last7 = (6 downTo 0).map { daysAgo ->
            val d = today.minusDays(daysAgo.toLong())
            val ms = byDate[d]?.sumOf { it.listenedMs } ?: 0L
            ms / 60_000L
        }
        ListeningTimeWidgetData(
            todayMinutes = last7.lastOrNull() ?: 0L,
            last7DaysMinutes = last7
        )
    }

    fun getWrappedCountdown(): WrappedCountdownData {
        val today = LocalDate.now()
        if (today.monthValue == 12 && today.dayOfMonth == 2) {
            return WrappedCountdownData(isReady = true, daysLeft = 0L, targetYear = today.year)
        }
        val thisYearDec2 = LocalDate.of(today.year, 12, 2)
        val target = if (today.isAfter(thisYearDec2)) LocalDate.of(today.year + 1, 12, 2) else thisYearDec2
        val days = ChronoUnit.DAYS.between(today, target).coerceAtLeast(0L)
        return WrappedCountdownData(isReady = false, daysLeft = days, targetYear = target.year)
    }
}
