package com.nothing.music.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.MoreVert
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.theme.tactilePress

private val HorizonBg = Color(0xFF070A0D)
private val HorizonCardSurface = Color(0xFF121820)
private val HorizonAccent = Color(0xFF8ED5F7)
private val HorizonAccentInk = Color(0xFF091218)
private val HorizonEyebrow = Color(0xFF8FA8B8)

private val HorizonGenreGradients = listOf(
    Color(0xFF474952) to Color(0xFF1F2127),
    Color(0xFF2D3C46) to Color(0xFF131B20),
    Color(0xFF5A3742) to Color(0xFF24141A),
    Color(0xFF4F4621) to Color(0xFF211C0D),
    Color(0xFF2E473D) to Color(0xFF121F1A)
)

private enum class HorizonTab(val label: String) {
    ALL("All"),
    MOOD("Mood")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HorizonHomeView(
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
    val songsById = remember(allSongs) { allSongs.associateBy { it.id } }

    var selectedTab by remember { mutableStateOf(HorizonTab.ALL) }

    val soundtrackSongs = remember(mostPlayed, recent, recentlyAdded) {
        when {
            mostPlayed.isNotEmpty() -> mostPlayed
            recent.isNotEmpty() -> recent
            else -> recentlyAdded
        }
    }
    val heroSong = soundtrackSongs.firstOrNull() ?: currentSong
    val heroArtUri = remember(heroSong) {
        heroSong?.albumId?.takeIf { it > 0L }?.let { "content://media/external/audio/albumart/$it" }
    }

    val orbitSongs = remember(recent, mostPlayed, recentlyAdded) {
        (recent + mostPlayed + recentlyAdded).distinctBy { it.id }.take(16)
    }
    val orbitPages = remember(orbitSongs) { orbitSongs.chunked(4) }
    val orbitPagerState = rememberPagerState(pageCount = { orbitPages.size.coerceAtLeast(1) })

    val discoverSongs = remember(recentlyAdded, mostPlayed) {
        (recentlyAdded + mostPlayed).distinctBy { it.id }.take(10)
    }
    val genreHits = remember(allSongs) {
        allSongs.groupBy { it.genre.ifBlank { "Favorites" } }
            .entries
            .sortedByDescending { it.value.size }
            .take(8)
            .map { it.key to it.value }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HorizonBg)
    ) {
        // Full-bleed atmospheric top hero artwork
        if (heroArtUri != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
            ) {
                AsyncImage(
                    model = heroArtUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.45f),
                                0.35f to Color.Black.copy(alpha = 0.12f),
                                0.70f to HorizonBg.copy(alpha = 0.72f),
                                1.0f to HorizonBg
                            )
                        )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 148.dp)
        ) {
            // Top bar + Segmented All | Mood pills
            item(key = "horizon_topbar") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .tactilePress { onOpenBeta() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "M",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizonCircleIconBtn(
                                icon = Icons.Rounded.BarChart,
                                contentDescription = "Stats",
                                onClick = onOpenStats
                            )
                            HorizonCircleIconBtn(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "Rescan",
                                onClick = { vm.scanLibrary() }
                            )
                            HorizonCircleIconBtn(
                                icon = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                onClick = onOpenSettings
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Segmented All | Mood pill matching the video's clean toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.44f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .padding(3.dp)
                        ) {
                            HorizonTab.entries.forEach { tab ->
                                val active = selectedTab == tab
                                val bg by animateColorAsState(
                                    targetValue = if (active) HorizonAccent else Color.Transparent,
                                    animationSpec = tween(180),
                                    label = "horizon_tab_bg"
                                )
                                val ink by animateColorAsState(
                                    targetValue = if (active) HorizonAccentInk else Color.White.copy(alpha = 0.85f),
                                    animationSpec = tween(180),
                                    label = "horizon_tab_ink"
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(bg)
                                        .clickable { selectedTab = tab }
                                        .padding(horizontal = 18.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tab.label,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = ink
                                    )
                                }
                            }
                        }

                        if (mixes.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.44f))
                                    .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                    .clickable { val ms = mixes.first().songIdsCsv.split(',').mapNotNull { it.trim().toLongOrNull()?.let(songsById::get) }; if (ms.isNotEmpty()) vm.playSongs(ms, 0) }
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = "Daily Mix",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.90f)
                                )
                            }
                        }
                    }
                }
            }

            // Hero Overlay Identity: MY SOUNDTRACK + big title + overlapping circles + rounded-square ice-blue Play button
            item(key = "horizon_hero_overlay") {
                Spacer(Modifier.height(110.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MY SOUNDTRACK",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            color = HorizonEyebrow
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = heroSong?.title ?: "Your music",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 34.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                                            .border(1.5.dp, HorizonBg, CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Starts with ${heroSong?.artist ?: "Monotone"}",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(14.dp))
                    val heroActive = heroSong != null && currentSong?.id == heroSong.id && isPlaying
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .shadow(10.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(HorizonAccent)
                            .tactilePress {
                                if (heroSong != null && currentSong?.id == heroSong.id) vm.togglePlayPause()
                                else if (soundtrackSongs.isNotEmpty()) vm.playSongs(soundtrackSongs, 0)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (heroActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (heroActive) "Pause" else "Play",
                            tint = HorizonAccentInk,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // 2. TUNED TO YOU / Your orbit (4-row HorizontalPager with right-edge peek)
            if (orbitSongs.isNotEmpty()) {
                item(key = "horizon_orbit") {
                    Spacer(Modifier.height(28.dp))
                    HorizonSectionHeader(
                        eyebrow = "TUNED TO YOU",
                        title = "Your orbit",
                        actionLabel = "Play all ›",
                        onAction = { vm.playSongs(orbitSongs, 0) }
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalPager(
                        state = orbitPagerState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = if (orbitPages.size > 1) 44.dp else 16.dp
                        ),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { pageIdx ->
                        val pageSongs = orbitPages[pageIdx]
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pageSongs.forEachIndexed { localIdx, song ->
                                val isCurrent = currentSong?.id == song.id
                                val playIdx = (pageIdx * 4 + localIdx).coerceIn(0, orbitSongs.lastIndex)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isCurrent) HorizonCardSurface else Color.Transparent)
                                        .clickable { vm.playSongs(orbitSongs, playIdx) }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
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
                                            color = if (isCurrent) HorizonAccent else Color.White,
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
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. FOR YOU / Discover for you (Rounded card with 3 fanned tilted covers)
            if (discoverSongs.isNotEmpty()) {
                item(key = "horizon_discover") {
                    Spacer(Modifier.height(28.dp))
                    HorizonSectionHeader(
                        eyebrow = "FOR YOU",
                        title = "Discover for you"
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(HorizonCardSurface)
                            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                            .clickable {
                                vm.playSongs(discoverSongs, 0, shuffle = true)
                                onOpenNowPlaying()
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New music picked around your taste",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                lineHeight = 21.sp
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(HorizonAccent)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = HorizonAccentInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Start discovering",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HorizonAccentInk
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))
                        // 3 fanned overlapping rotated album covers
                        Box(modifier = Modifier.width(114.dp).height(94.dp)) {
                            discoverSongs.take(3).forEachIndexed { idx, s ->
                                val rotation = when (idx) {
                                    0 -> -10f
                                    1 -> 0f
                                    else -> 10f
                                }
                                val xOffset = when (idx) {
                                    0 -> 0.dp
                                    1 -> 22.dp
                                    else -> 44.dp
                                }
                                val yOffset = if (idx == 1) 0.dp else 8.dp
                                MonochromeArtwork(
                                    albumId = s.albumId,
                                    grayscale = settings.grayscaleArtwork,
                                    seed = s.id.toInt(),
                                    cornerRadius = 12.dp,
                                    modifier = Modifier
                                        .offset(x = xOffset, y = yOffset)
                                        .size(68.dp)
                                        .rotate(rotation)
                                        .shadow(8.dp, RoundedCornerShape(12.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                )
                            }
                        }
                    }
                }
            }

            // 4. HAND-PICKED / Curated playlists
            if (mixes.isNotEmpty()) {
                item(key = "horizon_curated") {
                    Spacer(Modifier.height(28.dp))
                    HorizonSectionHeader(
                        eyebrow = "HAND-PICKED",
                        title = "Curated playlists",
                        actionLabel = "Show all ›",
                        onAction = { val ms = mixes.first().songIdsCsv.split(',').mapNotNull { it.trim().toLongOrNull()?.let(songsById::get) }; if (ms.isNotEmpty()) vm.playSongs(ms, 0) }
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(mixes, key = { idx, m -> "hmix_${idx}_${m.title}" }) { _, mix ->
                            val mixSongs = remember(mix.songIdsCsv, songsById) {
                                mix.songIdsCsv.split(',').mapNotNull { it.trim().toLongOrNull()?.let(songsById::get) }
                            }
                            val leadSong = mixSongs.firstOrNull()
                            Column(
                                modifier = Modifier
                                    .width(164.dp)
                                    .tactilePress { if (mixSongs.isNotEmpty()) vm.playSongs(mixSongs, 0) }
                            ) {
                                MonochromeArtwork(
                                    albumId = leadSong?.albumId ?: 0L,
                                    grayscale = settings.grayscaleArtwork,
                                    seed = mix.title.hashCode(),
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = mix.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${mixSongs.size} tracks",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.60f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 5. Your daily discover
            if (discoverSongs.isNotEmpty()) {
                item(key = "horizon_daily_discover") {
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = "Your daily discover",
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
                        itemsIndexed(discoverSongs, key = { _, s -> "hdaily_${s.id}" }) { idx, song ->
                            Column(
                                modifier = Modifier
                                    .width(172.dp)
                                    .tactilePress { vm.playSongs(discoverSongs, idx) }
                            ) {
                                MonochromeArtwork(
                                    albumId = song.albumId,
                                    grayscale = settings.grayscaleArtwork,
                                    seed = song.id.toInt(),
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "PICKED FROM ${song.album.ifBlank { "LIBRARY" }.uppercase()}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = HorizonEyebrow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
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
                        }
                    }
                }
            }

            // 6. CHARTS BY GENRE / Genre hits — Numbered gradient cards (01, 02, 03...)
            if (genreHits.isNotEmpty()) {
                item(key = "horizon_genre_hits") {
                    Spacer(Modifier.height(28.dp))
                    HorizonSectionHeader(
                        eyebrow = "CHARTS BY GENRE",
                        title = "Genre hits"
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(genreHits, key = { idx, g -> "hgenre_${idx}_${g.first}" }) { idx, (genreName, gSongs) ->
                            val (topC, botC) = HorizonGenreGradients[idx % HorizonGenreGradients.size]
                            val leadArt = gSongs.firstOrNull { it.albumId > 0L }?.albumId ?: 0L
                            val artistsLine = remember(gSongs) {
                                gSongs.map { it.artist }.distinct().take(3).joinToString(" · ")
                            }
                            Column(
                                modifier = Modifier
                                    .width(164.dp)
                                    .tactilePress { vm.playSongs(gSongs, 0) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Brush.verticalGradient(listOf(topC, botC)))
                                ) {
                                    if (leadArt > 0L) {
                                        MonochromeArtwork(
                                            albumId = leadArt,
                                            grayscale = true,
                                            seed = genreName.hashCode(),
                                            cornerRadius = 16.dp,
                                            modifier = Modifier.fillMaxSize().border(0.dp, Color.Transparent)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        0.0f to topC.copy(alpha = 0.55f),
                                                        0.65f to botC.copy(alpha = 0.72f),
                                                        1.0f to botC.copy(alpha = 0.94f)
                                                    )
                                                )
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "TOP ${gSongs.size}",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.Black.copy(alpha = 0.45f))
                                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                        Text(
                                            text = "%02d".format(idx + 1),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.42f)
                                        )
                                    }
                                    Text(
                                        text = genreName,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(12.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = artistsLine.ifBlank { "${gSongs.size} tracks" },
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.62f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 14.sp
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
private fun HorizonSectionHeader(
    eyebrow: String,
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column {
            Text(
                text = eyebrow,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = HorizonEyebrow
            )
            Text(
                text = title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun HorizonCircleIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.90f),
            modifier = Modifier.size(19.dp)
        )
    }
}
