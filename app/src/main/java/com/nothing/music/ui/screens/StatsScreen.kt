package com.nothing.music.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.domain.StatsAggregator
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.NothingOutlinedCard
import com.nothing.music.ui.components.NothingSegmentedControl
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun StatsScreen(
    vm: MainViewModel,
    onBack: () -> Unit
) {
    val colors = LocalNothingColors.current
    val settings by vm.settings.collectAsState()
    val allSongs by vm.allSongs.collectAsState()
    val availableMonths by vm.availableStatsMonths.collectAsState()
    val currentMonthKey = remember { YearMonth.now().toString() }
    val selectedMonth by vm.selectedStatsMonth.collectAsState()
    val events by vm.selectedMonthEvents.collectAsState()
    val playback by vm.playbackState.collectAsState()

    var rankByPlays by remember { mutableStateOf(false) }
    var drillDown by remember { mutableStateOf<GroupDetail?>(null) }

    val summary = remember(selectedMonth, events, rankByPlays) {
        StatsAggregator.computeMonthlyStats(selectedMonth, events, rankByPlays)
    }

    val monthsList = remember(availableMonths, currentMonthKey) {
        (availableMonths + currentMonthKey).distinct().sortedDescending()
    }
    val currentMonthIdx = monthsList.indexOf(selectedMonth).coerceAtLeast(0)

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()

        if (drillDown != null) {
            val d = drillDown!!
            GroupSongsDetailView(
                title = d.title,
                subtitle = d.subtitle,
                songs = d.songs,
                currentSongId = playback.currentSong?.id,
                isPlaying = playback.isPlaying,
                grayscale = settings.grayscaleArtwork,
                onBack = { drillDown = null },
                onPlayAll = { vm.playSongs(d.songs, 0) },
                onShuffle = { vm.playSongs(d.songs, 0, shuffle = true) },
                onSongClick = { idx -> vm.playSongs(d.songs, idx) },
                onPlayNext = { vm.playNext(it) },
                onAddToQueue = { vm.addToQueue(it) },
                onToggleFavorite = { vm.toggleFavorite(it) },
                onAddToPlaylist = {},
                onEditTags = {}
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                    }
                    Text("STATS // MONTHLY", fontFamily = DotMatrixFont, fontSize = 20.sp, color = colors.textPrimary)
                }

                // Month Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = currentMonthIdx < monthsList.lastIndex,
                        onClick = {
                            if (currentMonthIdx < monthsList.lastIndex) {
                                vm.selectStatsMonth(monthsList[currentMonthIdx + 1])
                            }
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            tint = if (currentMonthIdx < monthsList.lastIndex) colors.textPrimary else colors.textMuted
                        )
                    }
                    val displayMonth = runCatching {
                        YearMonth.parse(selectedMonth).format(DateTimeFormatter.ofPattern("MMMM yyyy")).uppercase()
                    }.getOrDefault(selectedMonth)
                    Text(displayMonth, fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary)
                    IconButton(
                        enabled = currentMonthIdx > 0,
                        onClick = {
                            if (currentMonthIdx > 0) {
                                vm.selectStatsMonth(monthsList[currentMonthIdx - 1])
                            }
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = if (currentMonthIdx > 0) colors.textPrimary else colors.textMuted
                        )
                    }
                }

                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    NothingSegmentedControl(
                        items = listOf("BY TIME", "BY PLAYS"),
                        selectedIndex = if (rankByPlays) 1 else 0,
                        onSelect = { rankByPlays = it == 1 }
                    )
                }
                NothingHairlineDivider()

                if (events.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("NO DATA FOR THIS MONTH", fontFamily = DotMatrixFont, fontSize = 22.sp, color = colors.textPrimary)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "LISTEN TO TRACKS OFFLINE TO POPULATE MONTHLY STATS.",
                            fontFamily = SpaceMonoFont,
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 140.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Summary Hero Numbers
                        item {
                            val totalHours = summary.totalListenedMs / 3_600_000L
                            val totalMins = (summary.totalListenedMs % 3_600_000L) / 60_000L
                            NothingOutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("TOTAL LISTENING TIME", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "${totalHours}H ${"%02d".format(totalMins)}M",
                                        fontFamily = DotMatrixFont,
                                        fontSize = 34.sp,
                                        color = colors.textPrimary
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    NothingHairlineDivider(dotted = true)
                                    Spacer(Modifier.height(12.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("UNIQUE SONGS", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = colors.textSecondary)
                                            Text("${summary.uniqueSongsCount}", fontFamily = DotMatrixFont, fontSize = 22.sp, color = colors.textPrimary)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("PEAK DAY", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = colors.textSecondary)
                                            Text(
                                                "${summary.mostListenedDayLabel} · ${formatHoursMins(summary.mostListenedDayMs)}",
                                                fontFamily = DotMatrixFont,
                                                fontSize = 16.sp,
                                                color = colors.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // TOP 5 SONGS
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TOP 5 SONGS", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.invertedBg)
                                        .clickable {
                                            val byId = allSongs.associateBy { it.id }
                                            val topList = summary.topSongs.mapNotNull { byId[it.songId] }
                                            if (topList.isNotEmpty()) vm.playSongs(topList, 0)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = colors.invertedText, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PLAY TOP 5", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = colors.invertedText)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            NothingOutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    summary.topSongs.forEach { item ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    val s = allSongs.firstOrNull { it.id == item.songId }
                                                    if (s != null) vm.playSongs(listOf(s), 0)
                                                }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("0${item.rank}", fontFamily = DotMatrixFont, fontSize = 16.sp, color = colors.textSecondary, modifier = Modifier.width(28.dp))
                                                MonochromeArtwork(albumId = item.albumId, grayscale = settings.grayscaleArtwork, modifier = Modifier.size(40.dp), cornerRadius = 8.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(item.title, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(item.artist, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(formatHoursMins(item.totalMs), fontFamily = DotMatrixFont, fontSize = 13.sp, color = colors.textPrimary)
                                                    Text("${item.playCount} PLAYS", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = colors.textMuted)
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            DottedStatBar(fraction = item.barFraction)
                                        }
                                    }
                                }
                            }
                        }

                        // TOP 5 ARTISTS
                        item {
                            Text("TOP 5 ARTISTS", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary)
                            Spacer(Modifier.height(8.dp))
                            NothingOutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    summary.topArtists.forEach { item ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    val matched = allSongs.filter {
                                                        StatsAggregator.splitTags(it.artist).any { a -> a.equals(item.name, ignoreCase = true) }
                                                    }
                                                    if (matched.isNotEmpty()) {
                                                        drillDown = GroupDetail(item.name, "${matched.size} TRACKS", matched)
                                                    }
                                                }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("0${item.rank}", fontFamily = DotMatrixFont, fontSize = 16.sp, color = colors.textSecondary, modifier = Modifier.width(28.dp))
                                                MonochromeArtwork(albumId = item.albumId, grayscale = settings.grayscaleArtwork, seed = item.name.hashCode(), modifier = Modifier.size(36.dp), cornerRadius = 18.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Text(item.name, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(formatHoursMins(item.totalMs), fontFamily = DotMatrixFont, fontSize = 13.sp, color = colors.textPrimary)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            DottedStatBar(fraction = item.barFraction)
                                        }
                                    }
                                }
                            }
                        }

                        // TOP 5 GENRES
                        item {
                            Text("TOP 5 GENRES", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary)
                            Spacer(Modifier.height(8.dp))
                            NothingOutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    summary.topGenres.forEach { item ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    val matched = allSongs.filter {
                                                        StatsAggregator.splitTags(it.genre).any { g -> g.equals(item.name, ignoreCase = true) }
                                                    }
                                                    if (matched.isNotEmpty()) {
                                                        drillDown = GroupDetail(item.name, "${matched.size} TRACKS", matched)
                                                    }
                                                }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text("0${item.rank}", fontFamily = DotMatrixFont, fontSize = 16.sp, color = colors.textSecondary, modifier = Modifier.width(28.dp))
                                                Text(item.name, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${formatHoursMins(item.totalMs)} · ${item.percentage}%", fontFamily = DotMatrixFont, fontSize = 13.sp, color = colors.textPrimary)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            DottedStatBar(fraction = item.barFraction)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DottedStatBar(fraction: Float, modifier: Modifier = Modifier) {
    val colors = LocalNothingColors.current
    Canvas(modifier = modifier.fillMaxWidth().height(8.dp)) {
        val totalDots = 34
        val step = size.width / (totalDots - 1).coerceAtLeast(1)
        val litCount = (fraction * totalDots).toInt().coerceIn(1, totalDots)
        val y = size.height / 2f
        for (i in 0 until totalDots) {
            val lit = i < litCount
            drawCircle(
                color = if (lit) colors.textPrimary else colors.divider,
                radius = if (lit) 2.2.dp.toPx() else 1.2.dp.toPx(),
                center = Offset(i * step, y)
            )
        }
    }
}

private fun formatHoursMins(ms: Long): String {
    val totalMins = (ms / 60_000L)
    val h = totalMins / 60L
    val m = totalMins % 60L
    return if (h > 0L) "${h}H ${m}M" else "${m}M"
}
