package com.nothing.music.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.prefs.HomeScreenStyle
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.DotMatrixPatternCover
import com.nothing.music.ui.components.DottedLoadingIndicator
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.NothingOutlinedCard
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenArtist: (String) -> Unit = {}
) {
    val colors = LocalNothingColors.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val currentSong by vm.currentSongFlow.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlayingFlow.collectAsStateWithLifecycle()
    val mixes by vm.dailyMixes.collectAsStateWithLifecycle()
    val recent by vm.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by vm.mostPlayed.collectAsStateWithLifecycle()
    val recentlyAdded by vm.recentlyAdded.collectAsStateWithLifecycle()
    val isScanning by vm.isScanning.collectAsStateWithLifecycle()
    var showBeta by remember { mutableStateOf(false) }

    if (settings.homeScreenStyle == HomeScreenStyle.IMMERSIVE) {
        ImmersiveHomeView(
            vm = vm,
            onOpenSettings = onOpenSettings,
            onOpenStats = onOpenStats,
            onOpenNowPlaying = onOpenNowPlaying,
            onOpenBeta = { showBeta = true }
        )
        if (showBeta) {
            BetaChangelogSheet(onDismiss = { showBeta = false })
        }
        return
    }

    if (settings.homeScreenStyle == HomeScreenStyle.MOODY) {
        MoodyHomeView(
            vm = vm,
            onOpenSettings = onOpenSettings,
            onOpenStats = onOpenStats,
            onOpenNowPlaying = onOpenNowPlaying,
            onOpenBeta = { showBeta = true }
        )
        if (showBeta) {
            BetaChangelogSheet(onDismiss = { showBeta = false })
        }
        return
    }

    if (settings.homeScreenStyle == HomeScreenStyle.PLAYFUL) {
        PlayfulHomeView(
            vm = vm,
            onOpenSettings = onOpenSettings,
            onOpenStats = onOpenStats,
            onOpenNowPlaying = onOpenNowPlaying,
            onOpenArtist = onOpenArtist,
            onOpenBeta = { showBeta = true }
        )
        if (showBeta) {
            BetaChangelogSheet(onDismiss = { showBeta = false })
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        DotGridBackground()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MONOTONE",
                            fontFamily = DotMatrixFont,
                            fontSize = 24.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "OFFLINE LIBRARY",
                            fontFamily = SpaceMonoFont,
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp,
                            color = colors.textSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "BETA",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = colors.textPrimary,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                .clickable { showBeta = true }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                        if (isScanning) {
                            DottedLoadingIndicator(modifier = Modifier.padding(end = 8.dp))
                        } else {
                            IconButton(onClick = { vm.scanLibrary() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Rescan", tint = colors.textPrimary)
                            }
                        }
                        IconButton(onClick = onOpenStats) {
                            Icon(Icons.Default.BarChart, contentDescription = "Stats", tint = colors.textPrimary)
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = colors.textPrimary)
                        }
                    }
                }
                NothingHairlineDivider()
            }

            // Continue Listening Card
            currentSong?.let { current ->
                item {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "CONTINUE LISTENING",
                        fontFamily = SpaceMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    NothingOutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        onClick = onOpenNowPlaying
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MonochromeArtwork(
                                albumId = current.albumId,
                                grayscale = settings.grayscaleArtwork,
                                modifier = Modifier.size(62.dp),
                                cornerRadius = 12.dp
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = current.title,
                                    fontFamily = DotMatrixFont,
                                    fontSize = 17.sp,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                HomeContinueSubtitle(vm = vm, artist = current.artist)
                            }
                            IconButton(
                                onClick = { vm.togglePlayPause() },
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(21.dp))
                                    .background(colors.invertedBg)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = colors.invertedText
                                )
                            }
                        }
                    }
                }
            }

            // MONOTONE // ECHO Recap Card on Home
            item {
                Spacer(Modifier.height(16.dp))
                NothingOutlinedCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    onClick = onOpenStats
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("MONOTONE // ECHO", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary)
                            Text("MONTHLY BREAKDOWNS · 2026 RECAP · WEEKLY TOP-100 · ALL TIME", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = colors.textSecondary)
                        }
                        Text("OPEN →", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = colors.textPrimary)
                    }
                }
            }

            // Daily Mix Row
            if (mixes.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(22.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DAILY MIXES",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp,
                            color = colors.textSecondary
                        )
                        Text(
                            text = mixes.first().dateKey,
                            fontFamily = SpaceMonoFont,
                            fontSize = 10.sp,
                            color = colors.textMuted
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(mixes, key = { it.mixIndex }) { mix ->
                            NothingOutlinedCard(
                                modifier = Modifier.width(154.dp),
                                onClick = { vm.playDailyMix(mix) }
                            ) {
                                Column {
                                    DotMatrixPatternCover(
                                        seed = mix.patternSeed,
                                        label = mix.title,
                                        subLabel = mix.dateKey,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(132.dp)
                                    )
                                    Text(
                                        text = mix.subtitle,
                                        fontFamily = SpaceMonoFont,
                                        fontSize = 10.sp,
                                        color = colors.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (recent.isNotEmpty()) {
                item {
                    HorizontalSongSection(
                        title = "RECENTLY PLAYED",
                        songs = recent.take(15),
                        grayscale = settings.grayscaleArtwork,
                        onPlay = { idx -> vm.playSongs(recent.take(15), idx) }
                    )
                }
            }

            if (mostPlayed.isNotEmpty()) {
                item {
                    HorizontalSongSection(
                        title = "MOST PLAYED",
                        songs = mostPlayed.take(15),
                        grayscale = settings.grayscaleArtwork,
                        onPlay = { idx -> vm.playSongs(mostPlayed.take(15), idx) }
                    )
                }
            }

            if (recentlyAdded.isNotEmpty()) {
                item {
                    HorizontalSongSection(
                        title = "RECENTLY ADDED",
                        songs = recentlyAdded.take(15),
                        grayscale = settings.grayscaleArtwork,
                        onPlay = { idx -> vm.playSongs(recentlyAdded.take(15), idx) }
                    )
                }
            }
        }
    }
    if (showBeta) {
        BetaChangelogSheet(onDismiss = { showBeta = false })
    }
}

@Composable
private fun HorizontalSongSection(
    title: String,
    songs: List<SongEntity>,
    grayscale: Boolean,
    onPlay: (Int) -> Unit
) {
    val colors = LocalNothingColors.current
    Column(modifier = Modifier.padding(top = 22.dp)) {
        Text(
            text = title,
            fontFamily = SpaceMonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.4.sp,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(songs.size, key = { idx -> "${title}_${songs[idx].id}_$idx" }) { idx ->
                val song = songs[idx]
                Column(
                    modifier = Modifier
                        .width(126.dp)
                        .clickable { onPlay(idx) }
                ) {
                    MonochromeArtwork(
                        albumId = song.albumId,
                        grayscale = grayscale,
                        modifier = Modifier.size(126.dp),
                        cornerRadius = 14.dp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = song.title,
                        fontFamily = SpaceMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeContinueSubtitle(vm: MainViewModel, artist: String) {
    val colors = LocalNothingColors.current
    val playback by vm.playbackState.collectAsStateWithLifecycle()
    Text(
        text = "$artist · ${formatDuration(playback.positionMs)} / ${formatDuration(playback.durationMs)}",
        fontFamily = SpaceMonoFont,
        fontSize = 11.sp,
        color = colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
