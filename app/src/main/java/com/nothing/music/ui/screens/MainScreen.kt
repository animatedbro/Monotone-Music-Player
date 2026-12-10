package com.nothing.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import com.nothing.music.ui.theme.SpaceMonoFont

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MainScreen(
    vm: MainViewModel,
    openRoute: String? = null,
    onRouteHandled: () -> Unit = {}
) {
    val colors = LocalNothingColors.current
    val playback by vm.playbackState.collectAsState()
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

    SharedTransitionLayout {
        AnimatedContent(
            targetState = listOf(showStandBy, showLyrics, showNowPlaying, showSettings, showStats, nowPlayingArtist != null),
            transitionSpec = { (fadeIn(tween(200)) + scaleIn(initialScale = 0.95f, animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))) togetherWith fadeOut(tween(140)) },
            label = "mainOverlay"
        ) { stateList ->
            val standByOpen = stateList[0]
            val lyricsOpen = stateList[1]
            val nowPlayingOpen = stateList[2]
            val settingsOpen = stateList[3]
            val statsOpen = stateList[4]
            val artistOpen = stateList[5]
            when {
                standByOpen -> {
                    StandByScreen(vm = vm, onClose = { showStandBy = false })
                }

                artistOpen && nowPlayingArtist != null -> {
                    val aName = nowPlayingArtist!!
                    val allSongs by vm.allSongs.collectAsState()
                    val artistSongs = remember(aName, allSongs) {
                        allSongs.filter { it.artist.contains(aName, ignoreCase = true) }
                    }
                    var artImg by remember(aName) { mutableStateOf<String?>(null) }
                    LaunchedEffect(aName) { artImg = vm.loadArtistImage(aName) }
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        ArtistPageScreen(
                            artistName = aName,
                            songs = artistSongs,
                            currentSongId = playback.currentSong?.id,
                            isPlaying = playback.isPlaying,
                            grayscale = settings.grayscaleArtwork,
                            isPinned = false,
                            artistImagePath = artImg,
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
                            onEditTags = {}
                        )
                    }
                }

                lyricsOpen -> {
                    LyricsScreen(vm = vm, onClose = { showLyrics = false })
                }

                nowPlayingOpen -> {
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

                statsOpen -> {
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        StatsScreen(vm = vm, onBack = { showStats = false })
                    }
                }

                settingsOpen -> {
                    Box(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        SettingsScreen(vm = vm, onBack = { showSettings = false })
                    }
                }

                else -> {
                    Scaffold(
                        containerColor = colors.background,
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
                                    .background(colors.background)
                                    .navigationBarsPadding()
                            ) {
                                // Persistent Mini Player
                                playback.currentSong?.let { song ->
                                    NothingHairlineDivider()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.surface)
                                            .pointerInput(Unit) {
                                                detectVerticalDragGestures { _, dragAmount ->
                                                    if (dragAmount < -20f) showNowPlaying = true
                                                }
                                            }
                                            .pointerInput(Unit) {
                                                var dragX = 0f
                                                detectHorizontalDragGestures(
                                                    onDragStart = { dragX = 0f },
                                                    onHorizontalDrag = { change, amount ->
                                                        change.consume()
                                                        dragX += amount
                                                    },
                                                    onDragEnd = {
                                                        if (dragX > 65f) {
                                                            tap(); vm.next()
                                                        } else if (dragX < -65f) {
                                                            tap(); vm.previous()
                                                        }
                                                    }
                                                )
                                            }
                                            .clickable { tap(); showNowPlaying = true }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MonochromeArtwork(
                                            albumId = song.albumId,
                                            grayscale = settings.grayscaleArtwork,
                                            cornerRadius = 8.dp,
                                            modifier = Modifier
                                                .sharedElement(
                                                    state = rememberSharedContentState(key = "artwork"),
                                                    animatedVisibilityScope = this@AnimatedContent
                                                )
                                                .size(42.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                song.title,
                                                fontFamily = SpaceMonoFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                song.artist,
                                                fontFamily = SpaceMonoFont,
                                                fontSize = 10.sp,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { tap(); vm.togglePlayPause() }) {
                                            Icon(
                                                imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = "Play/Pause",
                                                tint = colors.textPrimary
                                            )
                                        }
                                        IconButton(onClick = { tap(); vm.next() }) {
                                            Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = colors.textPrimary)
                                        }
                                    }
                                }

                                NothingHairlineDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.background)
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceAround,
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
                                        Column(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { tap(); selectedTab = idx }
                                                .padding(horizontal = 14.dp, vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = label,
                                                tint = if (active) colors.textPrimary else colors.textMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = label,
                                                fontFamily = SpaceMonoFont,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 9.sp,
                                                letterSpacing = 1.sp,
                                                color = if (active) colors.textPrimary else colors.textMuted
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
                                .padding(top = innerPadding.calculateTopPadding())
                        ) {
                            when (selectedTab) {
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
