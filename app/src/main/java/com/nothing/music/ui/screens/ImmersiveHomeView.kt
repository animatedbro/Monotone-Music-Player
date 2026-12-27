package com.nothing.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nothing.music.data.db.DailyMixEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotMatrixPatternCover
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.theme.rememberAmbientAlbumColor
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ImmersiveBaseBg = Color(0xFF0A0B0E)
private val ImmersiveCardBg = Color(0xFF16181D)
private val ImmersiveTextPrimary = Color(0xFFF6F7F9)
private val ImmersiveTextMuted = Color(0xFF9EA4B0)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImmersiveHomeView(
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

    val grayscale = settings.grayscaleArtwork

    // Build real offline pools with zero hardcoded tracks
    val orbitPool = remember(recent, mostPlayed, allSongs) {
        (recent + mostPlayed + allSongs).distinctBy { it.id }.take(27)
    }
    val heroSong = remember(currentSong, orbitPool) {
        currentSong ?: orbitPool.firstOrNull()
    }
    val heroCluster = remember(heroSong, orbitPool) {
        val list = mutableListOf<SongEntity>()
        heroSong?.let { list.add(it) }
        orbitPool.filter { it.id != heroSong?.id }.take(3 - list.size).forEach { list.add(it) }
        list
    }
    val discoverPick = remember(recentlyAdded, mostPlayed, heroSong) {
        (recentlyAdded + mostPlayed).firstOrNull { it.id != heroSong?.id } ?: heroSong
    }
    val dailyDiscoverList = remember(mostPlayed, recentlyAdded, allSongs) {
        val daySeed = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val source = (mostPlayed + recentlyAdded + allSongs).distinctBy { it.id }
        if (source.isEmpty()) emptyList()
        else source.sortedBy { ((it.id * 31L) xor daySeed.toLong()) and 0x7FFF }.take(12)
    }
    val quickPickPages = remember(recent, allSongs) {
        val source = (recent.drop(1) + allSongs).distinctBy { it.id }.take(20)
        source.chunked(4)
    }

    // Adaptive pastel accent derived from active/featured album art
    val rawHeroColor = rememberAmbientAlbumColor(
        albumId = heroSong?.albumId ?: 0L,
        seedText = heroSong?.artist ?: "monotone"
    )
    val targetAccent = remember(rawHeroColor) { toPastelAccent(rawHeroColor) }
    val heroAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "immersive_hero_accent"
    )

    val listState = rememberLazyListState()
    val headerCollapse by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
        }
    }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late night"
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ImmersiveBaseBg)) {
        // Full-bleed ambient blurred hero backdrop that smoothly dissolves as user scrolls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(470.dp)
                .alpha((1f - headerCollapse * 0.72f).coerceIn(0.18f, 1f))
        ) {
            Crossfade(
                targetState = heroSong?.albumId ?: 0L,
                animationSpec = tween(550),
                label = "hero_art_crossfade"
            ) { artAlbumId ->
                if (artAlbumId > 0L) {
                    AsyncImage(
                        model = "content://media/external/audio/albumart/$artAlbumId",
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(radius = (headerCollapse * 18f).dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(heroAccent.copy(alpha = 0.4f), ImmersiveBaseBg)
                                )
                            )
                    )
                }
            }
            // Subtle color wash + vertical fade into obsidian
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to ImmersiveBaseBg.copy(alpha = 0.30f),
                            0.42f to ImmersiveBaseBg.copy(alpha = 0.56f),
                            0.78f to ImmersiveBaseBg.copy(alpha = 0.90f),
                            1f to ImmersiveBaseBg
                        )
                    )
            )
        }

        // Scrollable Feed
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 170.dp)
        ) {
            // Hero Section ("Your sound today")
            item(key = "hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 86.dp, start = 20.dp, end = 20.dp, bottom = 24.dp)
                ) {
                    Spacer(Modifier.height(66.dp))
                    AnimatedContent(
                        targetState = if (isPlaying && currentSong != null) "NOW PLAYING" else greeting.uppercase(),
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                        label = "hero_eyebrow"
                    ) { label ->
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp,
                            color = ImmersiveTextPrimary.copy(alpha = 0.72f)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Your sound today",
                        fontSize = 31.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                        color = ImmersiveTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 3 overlapping circular mini-artworks
                        if (heroCluster.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .width((30 + (heroCluster.size - 1) * 19).dp)
                                    .height(32.dp)
                            ) {
                                heroCluster.forEachIndexed { idx, s ->
                                    MonochromeArtwork(
                                        albumId = s.albumId,
                                        grayscale = grayscale,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .offset(x = (idx * 19).dp)
                                            .border(1.5.dp, ImmersiveBaseBg.copy(alpha = 0.85f), CircleShape),
                                        cornerRadius = 15.dp
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f).clickable {
                            if (currentSong != null) onOpenNowPlaying()
                            else if (heroSong != null) vm.playSongs(orbitPool, 0)
                        }) {
                            Text(
                                text = if (isPlaying && currentSong != null) currentSong!!.title else "Starts with",
                                fontSize = 12.sp,
                                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                                color = if (isPlaying) ImmersiveTextPrimary else ImmersiveTextPrimary.copy(alpha = 0.74f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = heroSong?.artist ?: "Your local library",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ImmersiveTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        // Scalloped starburst Play/Pause button
                        StarburstPlayButton(
                            isPlaying = isPlaying,
                            fillColor = heroAccent,
                            onClick = {
                                if (currentSong != null) vm.togglePlayPause()
                                else if (orbitPool.isNotEmpty()) vm.playSongs(orbitPool, 0)
                            }
                        )
                    }
                }
            }

            // Section 1: FROM YOUR LISTENING / Your orbit (3x3 HorizontalPager)
            if (orbitPool.isNotEmpty()) {
                item(key = "orbit") {
                    val pages = remember(orbitPool) { orbitPool.chunked(9).take(3) }
                    val pagerState = rememberPagerState(pageCount = { pages.size })
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SectionEyebrowHeader(
                            eyebrow = "FROM YOUR LISTENING",
                            title = "Your orbit"
                        )
                        Spacer(Modifier.height(12.dp))
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            pageSpacing = 14.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) { pageIdx ->
                            val pageSongs = pages[pageIdx]
                            val rows = pageSongs.chunked(3)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                rows.forEach { rowSongs ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowSongs.forEach { song ->
                                            val isActive = currentSong?.id == song.id
                                            OrbitGridTile(
                                                song = song,
                                                grayscale = grayscale,
                                                isActive = isActive,
                                                isPlaying = isActive && isPlaying,
                                                accent = heroAccent,
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    val idx = orbitPool.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                                    vm.playSongs(orbitPool, idx)
                                                }
                                            )
                                        }
                                        repeat(3 - rowSongs.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                        if (pages.size > 1) {
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(pages.size) { i ->
                                    val selected = pagerState.currentPage == i
                                    val dotWidth by animateDpAsState(
                                        targetValue = if (selected) 18.dp else 6.dp,
                                        animationSpec = tween(220),
                                        label = "orbit_dot_w"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .height(6.dp)
                                            .width(dotWidth)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) ImmersiveTextPrimary
                                                else ImmersiveTextPrimary.copy(alpha = 0.28f)
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: NEW PICKS / Discover for you
            discoverPick?.let { pick ->
                item(key = "discover_card") {
                    val pickRawColor = rememberAmbientAlbumColor(pick.albumId, pick.artist)
                    val pickPastel = remember(pickRawColor) { toPastelAccent(pickRawColor) }
                    Spacer(Modifier.height(28.dp))
                    SectionEyebrowHeader(
                        eyebrow = "NEW PICKS",
                        title = "Discover for you"
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        pickRawColor.copy(alpha = 0.36f),
                                        ImmersiveCardBg
                                    )
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp))
                            .clickable {
                                val pool = (recentlyAdded + mostPlayed).distinctBy { it.id }
                                val idx = pool.indexOfFirst { it.id == pick.id }.coerceAtLeast(0)
                                vm.playSongs(pool, idx)
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonochromeArtwork(
                            albumId = pick.albumId,
                            grayscale = grayscale,
                            modifier = Modifier.size(104.dp),
                            cornerRadius = 18.dp
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Recently added",
                                fontSize = 11.sp,
                                color = ImmersiveTextMuted
                            )
                            Text(
                                text = pick.title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = ImmersiveTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pick.artist,
                                fontSize = 12.sp,
                                color = ImmersiveTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(pickPastel)
                                    .clickable {
                                        val pool = (recentlyAdded + mostPlayed).distinctBy { it.id }
                                        val idx = pool.indexOfFirst { it.id == pick.id }.coerceAtLeast(0)
                                        vm.playSongs(pool, idx)
                                        onOpenNowPlaying()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Start listening",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF101216)
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = Color(0xFF101216),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Section 3: HAND-PICKED / Daily mixes
            if (mixes.isNotEmpty()) {
                item(key = "curated_mixes") {
                    Spacer(Modifier.height(28.dp))
                    SectionEyebrowHeader(
                        eyebrow = "HAND-PICKED",
                        title = "Curated mixes",
                        trailingText = mixes.first().dateKey
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(mixes, key = { "imm_mix_${it.mixIndex}" }) { mix: DailyMixEntity ->
                            Column(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clickable { vm.playDailyMix(mix) }
                            ) {
                                DotMatrixPatternCover(
                                    seed = mix.patternSeed,
                                    label = mix.title,
                                    subLabel = "DAILY MIX",
                                    modifier = Modifier
                                        .size(156.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = mix.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ImmersiveTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = mix.subtitle,
                                    fontSize = 11.sp,
                                    color = ImmersiveTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Section 4: FRESH PICKS EVERY DAY / Your daily discover (snapping wide cards)
            if (dailyDiscoverList.isNotEmpty()) {
                item(key = "daily_discover") {
                    val discoverListState = rememberLazyListState()
                    val discoverSnap = rememberSnapFlingBehavior(discoverListState)
                    Spacer(Modifier.height(28.dp))
                    SectionEyebrowHeader(
                        eyebrow = "FRESH PICKS EVERY DAY",
                        title = "Your daily discover",
                        playAccent = heroAccent,
                        onPlayAll = { vm.playSongs(dailyDiscoverList, 0) }
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        state = discoverListState,
                        flingBehavior = discoverSnap,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(dailyDiscoverList.size, key = { "dd_${dailyDiscoverList[it].id}" }) { idx ->
                            val song = dailyDiscoverList[idx]
                            DailyDiscoverCard(
                                song = song,
                                grayscale = grayscale,
                                onClick = { vm.playSongs(dailyDiscoverList, idx) }
                            )
                        }
                    }
                }
            }

            // Section 5: READY TO PLAY / Quick picks (horizontal snapping 4-row track lists)
            if (quickPickPages.isNotEmpty()) {
                item(key = "quick_picks") {
                    val qpState = rememberLazyListState()
                    val qpSnap = rememberSnapFlingBehavior(qpState)
                    val colWidth = (LocalConfiguration.current.screenWidthDp * 0.85f).dp
                    val flatQuick = remember(quickPickPages) { quickPickPages.flatten() }
                    Spacer(Modifier.height(28.dp))
                    SectionEyebrowHeader(
                        eyebrow = "READY TO PLAY",
                        title = "Quick picks",
                        playAccent = heroAccent,
                        onPlayAll = { if (flatQuick.isNotEmpty()) vm.playSongs(flatQuick, 0) }
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        state = qpState,
                        flingBehavior = qpSnap,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(quickPickPages.size, key = { "qp_col_$it" }) { pageIdx ->
                            Column(
                                modifier = Modifier.width(colWidth),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                quickPickPages[pageIdx].forEach { song ->
                                    val active = currentSong?.id == song.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) Color.White.copy(alpha = 0.06f) else Color.Transparent)
                                            .clickable {
                                                val idx = flatQuick.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                                vm.playSongs(flatQuick, idx)
                                            }
                                            .padding(vertical = 4.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MonochromeArtwork(
                                            albumId = song.albumId,
                                            grayscale = grayscale,
                                            modifier = Modifier.size(48.dp),
                                            cornerRadius = 10.dp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (active) heroAccent else ImmersiveTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = song.artist,
                                                fontSize = 12.sp,
                                                color = ImmersiveTextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (active) {
                                            Icon(
                                                Icons.Rounded.GraphicEq,
                                                contentDescription = null,
                                                tint = heroAccent,
                                                modifier = Modifier.size(18.dp).padding(end = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 6: FRESH ADDITIONS / Recently added
            if (recentlyAdded.isNotEmpty()) {
                item(key = "recently_added") {
                    val fresh = remember(recentlyAdded) { recentlyAdded.take(15) }
                    Spacer(Modifier.height(28.dp))
                    SectionEyebrowHeader(
                        eyebrow = "NEW IN LIBRARY",
                        title = "Recently added"
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(fresh.size, key = { "fresh_${fresh[it].id}" }) { idx ->
                            val song = fresh[idx]
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { vm.playSongs(fresh, idx) }
                            ) {
                                MonochromeArtwork(
                                    albumId = song.albumId,
                                    grayscale = grayscale,
                                    modifier = Modifier.size(136.dp),
                                    cornerRadius = 18.dp
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = song.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ImmersiveTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    fontSize = 11.sp,
                                    color = ImmersiveTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sticky Top Header (transparent chips at top -> dark frosted greeting bar on scroll)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ImmersiveBaseBg.copy(alpha = headerCollapse * 0.90f))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular Monotone brand emblem
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(heroAccent, Color(0xFF8C72F5))
                        )
                    )
                    .clickable { onOpenBeta() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "M",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0A0B0E)
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (headerCollapse < 0.55f) {
                    LazyRow(
                        modifier = Modifier.alpha((1f - headerCollapse * 1.8f).coerceIn(0f, 1f)),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            HeaderPillChip("Mixes") {
                                mixes.firstOrNull()?.let { vm.playDailyMix(it) }
                            }
                        }
                        item {
                            HeaderPillChip("Echo Recap", onClick = onOpenStats)
                        }
                        item {
                            HeaderPillChip(if (isScanning) "Scanning..." else "Rescan") {
                                vm.scanLibrary()
                            }
                        }
                        item {
                            HeaderPillChip("Settings", onClick = onOpenSettings)
                        }
                    }
                } else {
                    Text(
                        text = greeting,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = ImmersiveTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alpha(((headerCollapse - 0.45f) * 2f).coerceIn(0f, 1f))
                    )
                }
            }
            if (headerCollapse >= 0.55f) {
                IconButton(
                    onClick = { vm.scanLibrary() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Rescan",
                        tint = ImmersiveTextPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = ImmersiveTextPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderPillChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = ImmersiveTextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun SectionEyebrowHeader(
    eyebrow: String,
    title: String,
    trailingText: String? = null,
    playAccent: Color? = null,
    onPlayAll: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
                color = ImmersiveTextMuted
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
                color = ImmersiveTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingText != null) {
            Text(
                text = trailingText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = ImmersiveTextMuted
            )
        } else if (playAccent != null && onPlayAll != null) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(playAccent.copy(alpha = 0.22f))
                    .clickable(onClick = onPlayAll),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Play all",
                    tint = playAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun OrbitGridTile(
    song: SongEntity,
    grayscale: Boolean,
    isActive: Boolean,
    isPlaying: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(13.dp))
            .background(ImmersiveCardBg)
            .clickable(onClick = onClick)
    ) {
        MonochromeArtwork(
            albumId = song.albumId,
            grayscale = grayscale,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 13.dp
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.52f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.78f)
                    )
                )
        )
        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                MiniEqualizerBars(isPlaying = isPlaying, color = Color(0xFF0A0B0E))
            }
        }
        Text(
            text = song.title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 8.dp, vertical = 7.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DailyDiscoverCard(
    song: SongEntity,
    grayscale: Boolean,
    onClick: () -> Unit
) {
    val rawColor = rememberAmbientAlbumColor(song.albumId, song.artist)
    val pastel = remember(rawColor) { toPastelAccent(rawColor) }
    Box(
        modifier = Modifier
            .width(292.dp)
            .height(188.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(rawColor.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
    ) {
        MonochromeArtwork(
            albumId = song.albumId,
            grayscale = grayscale,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 24.dp
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.14f),
                        0.45f to Color.Black.copy(alpha = 0.42f),
                        1f to Color.Black.copy(alpha = 0.88f)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = pastel,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = song.album.ifBlank { "From your library" },
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = song.artist,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(pastel),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = Color(0xFF0E1014),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StarburstPlayButton(
    isPlaying: Boolean,
    fillColor: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "starburst_scale"
    )
    Box(
        modifier = Modifier
            .size(58.dp)
            .scale(scale)
            .clip(StarburstShape(lobes = 10, depth = 0.085f))
            .background(fillColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isPlaying,
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
            label = "starburst_icon"
        ) { playing ->
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                tint = Color(0xFF0E1014),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun MiniEqualizerBars(isPlaying: Boolean, color: Color) {
    val infinite = rememberInfiniteTransition(label = "orbit_eq")
    val b1 by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val b2 by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val b3 by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3"
    )
    Row(
        modifier = Modifier.size(12.dp),
        horizontalArrangement = Arrangement.spacedBy(1.8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(
            if (isPlaying) b1 else 0.45f,
            if (isPlaying) b2 else 0.8f,
            if (isPlaying) b3 else 0.5f
        ).forEach { frac ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(1.dp))
                    .background(color)
            )
        }
    }
}

private class StarburstShape(
    private val lobes: Int = 10,
    private val depth: Float = 0.085f
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(cx, cy)
        val steps = 120
        for (i in 0..steps) {
            val theta = (i.toDouble() / steps.toDouble()) * 2.0 * PI
            val r = maxR * (1f - depth + depth * cos(lobes * theta).toFloat())
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

private fun toPastelAccent(base: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV(
        (base.red * 255).toInt().coerceIn(0, 255),
        (base.green * 255).toInt().coerceIn(0, 255),
        (base.blue * 255).toInt().coerceIn(0, 255),
        hsv
    )
    hsv[1] = hsv[1].coerceIn(0.28f, 0.44f)
    hsv[2] = 0.96f
    return Color(android.graphics.Color.HSVToColor(hsv))
}
