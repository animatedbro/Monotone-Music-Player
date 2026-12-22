package com.nothing.music.ui.screens

import androidx.activity.compose.BackHandler

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import com.nothing.music.ui.theme.NothingMotion
import com.nothing.music.ui.theme.NothingRed
import com.nothing.music.ui.theme.rememberReducedMotion
import com.nothing.music.ui.theme.tactilePress
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.rememberTapFeedback
import com.nothing.music.ui.theme.LocalNothingColors
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.nothing.music.ui.theme.SpaceMonoFont

private sealed interface MainDestination {
    data object StandBy : MainDestination
    data class Artist(val name: String) : MainDestination
    data object Lyrics : MainDestination
    data object NowPlaying : MainDestination
    data object Stats : MainDestination
    data object Settings : MainDestination
    data object Tabs : MainDestination
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MainScreen(
    vm: MainViewModel,
    openRoute: String? = null,
    onRouteHandled: () -> Unit = {}
) {
    val colors = LocalNothingColors.current
    val currentSong by vm.currentSongFlow.collectAsState()
    val isPlaying by vm.isPlayingFlow.collectAsState()
    val settings by vm.settings.collectAsState()
    val statusMessage by vm.statusMessage.collectAsState()
    val tap = rememberTapFeedback(settings.hapticsEnabled, settings.clickSoundEnabled)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var showStandBy by remember { mutableStateOf(false) }
    var nowPlayingArtist by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openRoute) {
        when (openRoute) {
            "now_playing" -> {
                showStats = false
                showSettings = false
                showNowPlaying = true
                onRouteHandled()
            }
            "wrapped" -> {
                showNowPlaying = false
                showSettings = false
                showStats = true
                onRouteHandled()
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatusMessage()
        }
    }

    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val destination: MainDestination = when {
        showStandBy -> MainDestination.StandBy
        nowPlayingArtist != null -> MainDestination.Artist(nowPlayingArtist!!)
        showLyrics -> MainDestination.Lyrics
        showNowPlaying -> MainDestination.NowPlaying
        showStats -> MainDestination.Stats
        showSettings -> MainDestination.Settings
        else -> MainDestination.Tabs
    }

    BackHandler(enabled = destination !is MainDestination.Tabs || selectedTab != 0) {
        when {
            showStandBy -> showStandBy = false
            nowPlayingArtist != null -> nowPlayingArtist = null
            showLyrics -> showLyrics = false
            showNowPlaying -> showNowPlaying = false
            showStats -> showStats = false
            showSettings -> showSettings = false
            selectedTab != 0 -> selectedTab = 0
        }
    }

    SharedTransitionLayout {
        AnimatedContent(
            targetState = destination,
            contentKey = { dest ->
                when (dest) {
                    is MainDestination.Artist -> "artist:${dest.name}"
                    else -> dest::class.simpleName ?: "tabs"
                }
            },
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    when {
                        targetState is MainDestination.NowPlaying -> {
                            (slideInVertically(NothingMotion.enterTween(NothingMotion.SCREEN_MS)) { it / 3 } +
                                fadeIn(NothingMotion.enterTween(NothingMotion.SCREEN_MS))) togetherWith
                                fadeOut(NothingMotion.exitTween(NothingMotion.SCREEN_EXIT_MS))
                        }
                        initialState is MainDestination.NowPlaying && targetState is MainDestination.Tabs -> {
                            fadeIn(NothingMotion.enterTween(NothingMotion.CONTROL_MS)) togetherWith
                                (slideOutVertically(NothingMotion.exitTween(NothingMotion.SCREEN_EXIT_MS)) { it / 3 } +
                                    fadeOut(NothingMotion.exitTween(NothingMotion.SCREEN_EXIT_MS)))
                        }
                        targetState is MainDestination.Settings || targetState is MainDestination.Stats || targetState is MainDestination.Artist -> {
                            (slideInHorizontally(NothingMotion.enterTween(NothingMotion.SCREEN_MS)) { it / 4 } +
                                fadeIn(NothingMotion.enterTween(NothingMotion.SCREEN_MS))) togetherWith
                                fadeOut(NothingMotion.exitTween(NothingMotion.SCREEN_EXIT_MS))
                        }
                        initialState is MainDestination.Settings || initialState is MainDestination.Stats || initialState is MainDestination.Artist -> {
                            fadeIn(NothingMotion.enterTween(NothingMotion.CONTROL_MS)) togetherWith
                                (slideOutHorizontally(NothingMotion.exitTween(NothingMotion.SCREEN_EXIT_MS)) { it / 4 } +
                                    fadeOut(NothingMotion.exitTween(NothingMotion.SCREEN_EXIT_MS)))
                        }
                        targetState is MainDestination.Lyrics -> {
                            (slideInVertically(NothingMotion.enterTween(NothingMotion.SCREEN_MS)) { it / 4 } +
                                fadeIn(NothingMotion.enterTween(NothingMotion.SCREEN_MS))) togetherWith
                                fadeOut(NothingMotion.exitTween(NothingMotion.SCREEN_EXIT_MS))
                        }
                        initialState is MainDestination.Lyrics -> {
                            fadeIn(NothingMotion.enterTween(NothingMotion.CONTROL_MS)) togetherWith
                                (slideOutVertically(NothingMotion.exitTween(NothingMotion.SCREEN_EXIT_MS)) { it / 4 } +
                                    fadeOut(NothingMotion.exitTween(NothingMotion.SCREEN_EXIT_MS)))
                        }
                        else -> {
                            fadeIn(NothingMotion.enterTween(260)) togetherWith fadeOut(NothingMotion.exitTween(180))
                        }
                    }
                }
            },
            label = "mainOverlay"
        ) { dest ->
            when (dest) {
                is MainDestination.StandBy -> {
                    StandByScreen(vm = vm, onClose = { showStandBy = false })
                }

                is MainDestination.Artist -> {
                    val aName = dest.name
                    val allSongs by vm.allSongs.collectAsState()
                    val artistSongs = remember(aName, allSongs) {
                        allSongs.filter { it.artist.contains(aName, ignoreCase = true) }
                    }
                    var artImg by remember(aName) { mutableStateOf<String?>(null) }
                    var albumArtMap by remember(aName) { mutableStateOf<Map<String, String>>(emptyMap()) }
                    LaunchedEffect(aName) {
                        artImg = vm.loadArtistImage(aName)
                        val resolved = mutableMapOf<String, String>()
                        artistSongs.map { it.album }.distinct().forEach { alb ->
                            vm.loadAlbumImage(aName, alb)?.let { resolved[alb] = it }
                        }
                        albumArtMap = resolved
                    }
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        ArtistPageScreen(
                            artistName = aName,
                            songs = artistSongs,
                            currentSongId = currentSong?.id,
                            isPlaying = isPlaying,
                            grayscale = settings.grayscaleArtwork,
                            isPinned = false,
                            dynamicColor = settings.dynamicColor,
                            artistImagePath = artImg,
                            albumArtOverrides = albumArtMap,
                            onBack = { nowPlayingArtist = null },
                            onTogglePin = { vm.pinItem("ARTIST:$aName", "ARTIST", 0L, aName, "${artistSongs.size} TRACKS", artistSongs.firstOrNull()?.albumId ?: 0L) },
                            onPlayAll = { vm.playSongs(artistSongs, 0) },
                            onShuffle = { vm.playSongs(artistSongs, 0, shuffle = true) },
                            onStartStation = { vm.startStation(it) },
                            onSongClick = { idx -> vm.playSongs(artistSongs, idx) },
                            onPlayNext = { vm.playNext(it) },
                            onAddToQueue = { vm.addToQueue(it) },
                            onToggleFavorite = { vm.toggleFavorite(it) },
                            onAddToPlaylist = {},
                            onEditTags = {},
                            onPlayAlbum = { albumSongs -> vm.playSongs(albumSongs, 0, isAlbumPlayback = true) }
                        )
                    }
                }

                is MainDestination.Lyrics -> {
                    LyricsScreen(vm = vm, onClose = { showLyrics = false })
                }

                is MainDestination.NowPlaying -> {
                    NowPlayingScreen(
                        vm = vm,
                        sharedTransitionScope = this@SharedTransitionLayout,
                        animatedVisibilityScope = this,
                        onMinimize = { showNowPlaying = false },
                        onOpenLyrics = { showLyrics = true },
                        onOpenStandBy = { showStandBy = true },
                        onOpenArtist = { artist -> nowPlayingArtist = artist }
                    )
                }

                is MainDestination.Stats -> {
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        StatsScreen(vm = vm, onBack = { showStats = false })
                    }
                }

                is MainDestination.Settings -> {
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        SettingsScreen(vm = vm, onBack = { showSettings = false })
                    }
                }

                else -> {
                    Scaffold(
                        containerColor = colors.background,
                        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                            SnackbarHost(snackbarHostState) { data ->
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.invertedBg)
                                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = data.visuals.message,
                                        fontFamily = SpaceMonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = colors.invertedText
                                    )
                                }
                            }
                        },
                        bottomBar = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Transparent)
                                    .navigationBarsPadding()
                            ) {
                                // Persistent Mini Player
                                currentSong?.let { song ->
                                    val miniDragX = remember { Animatable(0f) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                            .clip(RoundedCornerShape(36.dp))
                                            .background(Color(0xFF1A1A1F))
                                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(36.dp))
                                            .pointerInput(Unit) {
                                                detectVerticalDragGestures { _, dragAmount ->
                                                    if (dragAmount < -20f) showNowPlaying = true
                                                }
                                            }
                                            .pointerInput(Unit) {
                                                detectHorizontalDragGestures(
                                                    onHorizontalDrag = { change, amount ->
                                                        change.consume()
                                                        scope.launch {
                                                            miniDragX.snapTo((miniDragX.value + amount * 0.55f).coerceIn(-120f, 120f))
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        val dx = miniDragX.value
                                                        if (dx > 48f) {
                                                            tap(); vm.next()
                                                        } else if (dx < -48f) {
                                                            tap(); vm.previous()
                                                        }
                                                        scope.launch {
                                                            miniDragX.animateTo(0f, NothingMotion.SnappyControlSpring)
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        scope.launch {
                                                            miniDragX.animateTo(0f, NothingMotion.SnappyControlSpring)
                                                        }
                                                    }
                                                )
                                            }
                                            .clickable { tap(); showNowPlaying = true }
                                            .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MonochromeArtwork(
                                            albumId = song.albumId,
                                            grayscale = settings.grayscaleArtwork,
                                            cornerRadius = 14.dp,
                                            modifier = Modifier
                                                .sharedElement(
                                                    state = rememberSharedContentState(key = "artwork"),
                                                    animatedVisibilityScope = this@AnimatedContent
                                                )
                                                .size(46.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        AnimatedContent(
                                            targetState = song,
                                            contentKey = { it.id },
                                            transitionSpec = {
                                                if (reducedMotion) {
                                                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                                } else {
                                                    (fadeIn(NothingMotion.enterTween(180)) + slideInHorizontally(NothingMotion.enterTween(180)) { it / 6 }) togetherWith
                                                        fadeOut(NothingMotion.exitTween(120))
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .graphicsLayer { translationX = miniDragX.value },
                                            label = "miniTrackInfo"
                                        ) { targetSong ->
                                            Column {
                                                Text(
                                                    targetSong.title,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    targetSong.artist,
                                                    fontSize = 12.sp,
                                                    color = Color.White.copy(alpha = 0.65f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        MiniPlayerProgressPlayButton(
                                            vm = vm,
                                            isPlaying = isPlaying,
                                            onClick = { tap(); vm.togglePlayPause() }
                                        )
                                    }
                                }

                                // Floating pill Bottom Navigation Bar matching the MiniPlayer
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 8.dp)
                                        .clip(RoundedCornerShape(36.dp))
                                        .background(Color(0xFF1A1A1F))
                                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(36.dp))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val navItems = listOf(
                                        Triple("HOME", Icons.Default.Home, 0),
                                        Triple("LIBRARY", Icons.Default.LibraryMusic, 1),
                                        Triple("SEARCH", Icons.Default.Search, 2),
                                        Triple("PLAYLISTS", Icons.Default.QueueMusic, 3)
                                    )
                                    navItems.forEach { (label, icon, idx) ->
                                        val active = selectedTab == idx
                                        val itemTint by animateColorAsState(
                                            targetValue = if (active) Color.White else Color.White.copy(alpha = 0.58f),
                                            animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(NothingMotion.MICRO_MS),
                                            label = "navTint"
                                        )
                                        val activeBg by animateColorAsState(
                                            targetValue = if (active) Color.White.copy(alpha = 0.12f) else Color.Transparent,
                                            animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(NothingMotion.MICRO_MS),
                                            label = "navPillBg"
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(28.dp))
                                                .background(activeBg)
                                                .tactilePress(pressedScale = 0.90f) { tap(); selectedTab = idx }
                                                .padding(vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = label,
                                                tint = itemTint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = label,
                                                fontFamily = SpaceMonoFont,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 9.sp,
                                                letterSpacing = 0.8.sp,
                                                color = itemTint,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                        ) {
                            val tabStateHolder = rememberSaveableStateHolder()
                            AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = {
                                    if (reducedMotion) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        val dir = if (targetState > initialState) 1 else -1
                                        (slideInHorizontally(NothingMotion.enterTween(180)) { it / 10 * dir } +
                                            fadeIn(NothingMotion.enterTween(160))) togetherWith
                                            (slideOutHorizontally(NothingMotion.exitTween(120)) { -it / 10 * dir } +
                                                fadeOut(NothingMotion.exitTween(120)))
                                    }
                                },
                                label = "mainTabSwitch"
                            ) { tab ->
                                tabStateHolder.SaveableStateProvider(tab) {
                                    when (tab) {
                                        0 -> HomeScreen(
                                            vm = vm,
                                            onOpenSettings = { showSettings = true },
                                            onOpenStats = { showStats = true },
                                            onOpenNowPlaying = { showNowPlaying = true }
                                        )
                                        1 -> LibraryScreen(vm = vm, onOpenStats = { showStats = true })
                                        2 -> SearchScreen(vm = vm)
                                        3 -> PlaylistsScreen(vm = vm)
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
private fun MiniPlayerProgressPlayButton(
    vm: MainViewModel,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val pb by vm.playbackState.collectAsState()
    val progress = if (pb.durationMs > 0L) {
        (pb.positionMs.toFloat() / pb.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Outer subtle track ring
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = size.minDimension * 0.47f,
                style = Stroke(width = 3.5f)
            )
            // Live progress arc
            if (progress > 0f) {
                drawArc(
                    color = Color(0xFFC2D4FF),
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }
            // Scalloped starburst inner fill
            val cx = size.width / 2f
            val cy = size.height / 2f
            val lobes = 10
            val path = Path()
            val samples = 96
            for (i in 0..samples) {
                val a = (i.toDouble() / samples) * 2.0 * PI
                val r = size.minDimension * (0.34f + 0.032f * cos(lobes * a).toFloat())
                val x = cx + r * cos(a).toFloat()
                val y = cy + r * sin(a).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, Color(0xFFC2D4FF))
        }
        Icon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = "Play/Pause",
            tint = Color(0xFF0E1628),
            modifier = Modifier.size(20.dp)
        )
    }
}
