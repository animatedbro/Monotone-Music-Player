package com.nothing.music.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.theme.tactilePress

private val MoodyHomeBg = Color(0xFF000000)
private val MoodyCardDark = Color(0xFF18181B)
private val MoodyChipIdle = Color(0xFF202024)
private val MoodyGreen = Color(0xFF1ED760)
private val MoodyInkDark = Color(0xFF111111)

private val MoodyCuratedPastels = listOf(
    Color(0xFFE7B395), // Warm Peach
    Color(0xFF9AC5DD), // Sky Mist
    Color(0xFFC6B2E3), // Soft Lilac
    Color(0xFFA9D6B6), // Sage Mint
    Color(0xFFE5C98B)  // Honey Sand
)

private enum class MoodyHomeFilter(val label: String) {
    ALL("All"),
    RECENTS("Recents"),
    MIXES("Mixes"),
    ALBUMS("Albums")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MoodyHomeView(
    vm: MainViewModel,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenBeta: () -> Unit
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val currentSong by vm.currentSongFlow.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlayingFlow.collectAsStateWithLifecycle()
    val mixes by vm.dailyMixes.collectAsStateWithLifecycle()
    val recent by vm.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by vm.mostPlayed.collectAsStateWithLifecycle()
    val recentlyAdded by vm.recentlyAdded.collectAsStateWithLifecycle()
    val allSongs by vm.allSongs.collectAsStateWithLifecycle()
    val isScanning by vm.isScanning.collectAsStateWithLifecycle()
    val songsById = remember(allSongs) { allSongs.associateBy { it.id } }

    var selectedFilter by remember { mutableStateOf(MoodyHomeFilter.ALL) }

    val soundtrackSongs = remember(mostPlayed, recent, recentlyAdded) {
        when {
            mostPlayed.isNotEmpty() -> mostPlayed
            recent.isNotEmpty() -> recent
            else -> recentlyAdded
        }
    }
    val heroSong = soundtrackSongs.firstOrNull() ?: currentSong
    val discoverSong = recentlyAdded.firstOrNull() ?: heroSong

    val orbitSongs = remember(recent, mostPlayed, recentlyAdded) {
        (recent + mostPlayed + recentlyAdded).distinctBy { it.id }.take(18)
    }
    val quickPickSongs = remember(mostPlayed, recent, recentlyAdded) {
        (mostPlayed + recentlyAdded + recent).distinctBy { it.id }.take(20)
    }
    val quickPickPages = remember(quickPickSongs) { quickPickSongs.chunked(4) }
    val quickPagerState = rememberPagerState(pageCount = { quickPickPages.size.coerceAtLeast(1) })

    val newAlbums = remember(recentlyAdded) {
        recentlyAdded.groupBy { it.album.ifBlank { "Single" } }
            .values
            .map { it.first() }
            .take(14)
    }

    val showMixesSection = selectedFilter == MoodyHomeFilter.ALL || selectedFilter == MoodyHomeFilter.MIXES
    val showRecentsSection = selectedFilter == MoodyHomeFilter.ALL || selectedFilter == MoodyHomeFilter.RECENTS
    val showAlbumsSection = selectedFilter == MoodyHomeFilter.ALL || selectedFilter == MoodyHomeFilter.ALBUMS

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MoodyHomeBg)
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 148.dp)
        ) {
            // Top horizontal pill bar: Avatar circle + filter chips + utility actions
            item(key = "moody_home_topbar") {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MoodyGreen)
                                .tactilePress { onOpenBeta() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "M",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MoodyInkDark
                            )
                        }
                    }

                    items(MoodyHomeFilter.entries) { filter ->
                        val active = selectedFilter == filter
                        val bg by animateColorAsState(
                            targetValue = if (active) MoodyGreen else MoodyChipIdle,
                            animationSpec = tween(180),
                            label = "moody_chip_bg"
                        )
                        val ink by animateColorAsState(
                            targetValue = if (active) MoodyInkDark else Color.White,
                            animationSpec = tween(180),
                            label = "moody_chip_ink"
                        )
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .clickable { selectedFilter = filter }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter.label,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = ink
                            )
                        }
                    }

                    item {
                        MoodyTopIconChip(
                            icon = Icons.Rounded.BarChart,
                            contentDescription = "Stats",
                            onClick = onOpenStats
                        )
                    }
                    item {
                        MoodyTopIconChip(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = if (isScanning) "Scanning" else "Rescan",
                            onClick = { vm.scanLibrary() }
                        )
                    }
                    item {
                        MoodyTopIconChip(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            onClick = onOpenSettings
                        )
                    }
                }
            }

            // 1. My soundtrack — Signature Crisp Light Hero Card on pure black canvas
            if (showMixesSection && heroSong != null) {
                item(key = "moody_soundtrack") {
                    Column(modifier = Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp)) {
                        Text(
                            text = "My soundtrack",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(12.dp))
                        val isHeroActive = currentSong?.id == heroSong.id && isPlaying
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFF4F4F6))
                                .clickable {
                                    if (currentSong?.id == heroSong.id) vm.togglePlayPause()
                                    else vm.playSongs(soundtrackSongs, 0)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MonochromeArtwork(
                                albumId = heroSong.albumId,
                                grayscale = settings.grayscaleArtwork,
                                seed = heroSong.id.toInt(),
                                cornerRadius = 10.dp,
                                modifier = Modifier.size(106.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = heroSong.artist.ifBlank { heroSong.title },
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MoodyInkDark,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 22.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Starts with ${heroSong.title}",
                                    fontSize = 12.sp,
                                    color = Color(0xFF4A4A52),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Overlapping circular mini-artworks
                                    Box(modifier = Modifier.height(28.dp).width(68.dp)) {
                                        soundtrackSongs.take(3).forEachIndexed { idx, s ->
                                            MonochromeArtwork(
                                                albumId = s.albumId,
                                                grayscale = settings.grayscaleArtwork,
                                                seed = s.id.toInt(),
                                                cornerRadius = 14.dp,
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .offset(x = (idx * 18).dp)
                                                    .clip(CircleShape)
                                                    .border(1.5.dp, Color(0xFFF4F4F6), CircleShape)
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MoodyInkDark)
                                            .tactilePress {
                                                if (currentSong?.id == heroSong.id) vm.togglePlayPause()
                                                else vm.playSongs(soundtrackSongs, 0)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isHeroActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isHeroActive) "Pause" else "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Discover for you — Compact dark card with right arrow
            if (showMixesSection && discoverSong != null) {
                item(key = "moody_discover") {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MoodyCardDark)
                            .clickable {
                                vm.playSongs(recentlyAdded.ifEmpty { listOf(discoverSong) }, 0)
                                onOpenNowPlaying()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonochromeArtwork(
                            albumId = discoverSong.albumId,
                            grayscale = settings.grayscaleArtwork,
                            seed = discoverSong.id.toInt(),
                            cornerRadius = 8.dp,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Discover for you",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "New release · ${discoverSong.title}",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 3. Your orbit — Square artwork carousel with floating green equalizer badge
            if (showRecentsSection && orbitSongs.isNotEmpty()) {
                item(key = "moody_orbit") {
                    Spacer(Modifier.height(24.dp))
                    MoodySectionHeader(
                        title = "Your orbit",
                        actionLabel = "Play all",
                        onAction = { vm.playSongs(orbitSongs, 0) }
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(orbitSongs, key = { _, s -> "orbit_${s.id}" }) { idx, song ->
                            val isCurrent = currentSong?.id == song.id
                            Column(
                                modifier = Modifier
                                    .width(164.dp)
                                    .tactilePress { vm.playSongs(orbitSongs, idx) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                ) {
                                    MonochromeArtwork(
                                        albumId = song.albumId,
                                        grayscale = settings.grayscaleArtwork,
                                        seed = song.id.toInt(),
                                        cornerRadius = 12.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isCurrent) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(8.dp)
                                                .size(32.dp)
                                                .shadow(6.dp, CircleShape)
                                                .clip(CircleShape)
                                                .background(MoodyGreen),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            MoodyMiniEqBars(
                                                color = MoodyInkDark,
                                                isAnimating = isPlaying
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = song.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) MoodyGreen else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.62f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 4. Curated playlists — Pastel square cards with 3 overlapping circular mini-artworks
            if (showMixesSection && mixes.isNotEmpty()) {
                item(key = "moody_curated") {
                    Spacer(Modifier.height(26.dp))
                    Text(
                        text = "Curated playlists",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(mixes, key = { idx, m -> "mix_${idx}_${m.title}" }) { idx, mix ->
                            val mixSongs = remember(mix.songIdsCsv, songsById) {
                                mix.songIdsCsv.split(',').mapNotNull { it.trim().toLongOrNull()?.let(songsById::get) }
                            }
                            val pastel = MoodyCuratedPastels[idx % MoodyCuratedPastels.size]
                            val artistLine = remember(mixSongs) {
                                mixSongs.map { it.artist }.distinct().take(2).joinToString(" · ")
                            }
                            Column(
                                modifier = Modifier
                                    .width(178.dp)
                                    .tactilePress { if (mixSongs.isNotEmpty()) vm.playSongs(mixSongs, 0) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(pastel)
                                        .padding(14.dp)
                                ) {
                                    // 3 overlapping circular artwork bubbles across center
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .offset(y = (-12).dp)
                                            .width(138.dp)
                                            .height(64.dp)
                                    ) {
                                        mixSongs.take(3).forEachIndexed { cIdx, s ->
                                            val circleSize = if (cIdx == 1) 62.dp else 46.dp
                                            val xOff = when (cIdx) {
                                                0 -> 0.dp
                                                1 -> 38.dp
                                                else -> 92.dp
                                            }
                                            MonochromeArtwork(
                                                albumId = s.albumId,
                                                grayscale = settings.grayscaleArtwork,
                                                seed = s.id.toInt(),
                                                cornerRadius = 32.dp,
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .offset(x = xOff)
                                                    .size(circleSize)
                                                    .clip(CircleShape)
                                                    .border(2.dp, pastel, CircleShape)
                                            )
                                        }
                                    }
                                    Text(
                                        text = mix.title,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MoodyInkDark,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 20.sp,
                                        modifier = Modifier.align(Alignment.BottomStart)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = artistLine.ifBlank { "${mixSongs.size} tracks" },
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 5. Quick picks — 4-row HorizontalPager with right-edge peek
            if (showRecentsSection && quickPickSongs.isNotEmpty()) {
                item(key = "moody_quick_picks") {
                    Spacer(Modifier.height(26.dp))
                    MoodySectionHeader(
                        title = "Quick picks",
                        actionLabel = "Play all",
                        onAction = { vm.playSongs(quickPickSongs, 0) }
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalPager(
                        state = quickPagerState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = if (quickPickPages.size > 1) 46.dp else 16.dp
                        ),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { pageIdx ->
                        val pageItems = quickPickPages[pageIdx]
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pageItems.forEachIndexed { localIdx, song ->
                                val isCurrent = currentSong?.id == song.id
                                val playIdx = (pageIdx * 4 + localIdx).coerceIn(0, quickPickSongs.lastIndex)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isCurrent) Color(0xFF1A1F1C) else Color.Transparent)
                                        .clickable { vm.playSongs(quickPickSongs, playIdx) }
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MonochromeArtwork(
                                        albumId = song.albumId,
                                        grayscale = settings.grayscaleArtwork,
                                        seed = song.id.toInt(),
                                        cornerRadius = 8.dp,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCurrent) MoodyGreen else Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = song.artist,
                                            fontSize = 12.sp,
                                            color = Color.White.copy(alpha = 0.60f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isCurrent) {
                                        MoodyMiniEqBars(
                                            color = MoodyGreen,
                                            isAnimating = isPlaying,
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. New albums & singles — Recently added albums carousel
            if (showAlbumsSection && newAlbums.isNotEmpty()) {
                item(key = "moody_new_albums") {
                    Spacer(Modifier.height(26.dp))
                    Text(
                        text = "New albums & singles",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(newAlbums, key = { "new_alb_${it.album}_${it.id}" }) { song ->
                            val albumSongs = remember(song.album, recentlyAdded) {
                                recentlyAdded.filter { it.album == song.album }
                            }
                            Column(
                                modifier = Modifier
                                    .width(164.dp)
                                    .tactilePress { vm.playSongs(albumSongs.ifEmpty { listOf(song) }, 0, isAlbumPlayback = true) }
                            ) {
                                MonochromeArtwork(
                                    albumId = song.albumId,
                                    grayscale = settings.grayscaleArtwork,
                                    seed = song.album.hashCode(),
                                    cornerRadius = 12.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = song.album.ifBlank { song.title },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.62f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodySectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = actionLabel,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.72f),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MoodyTopIconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MoodyChipIdle)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun MoodyMiniEqBars(
    color: Color,
    isAnimating: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "moody_home_eq")
    val h1 by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "meq1"
    )
    val h2 by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "meq2"
    )
    val h3 by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(360, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "meq3"
    )
    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val bars = if (isAnimating) listOf(h1, h2, h3) else listOf(0.42f, 0.72f, 0.35f)
        bars.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(frac.coerceIn(0.2f, 1f))
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}
