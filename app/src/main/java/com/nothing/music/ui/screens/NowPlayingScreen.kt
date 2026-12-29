package com.nothing.music.ui.screens

import android.content.Intent
import android.content.res.Configuration
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.prefs.NowPlayingStyle
import com.nothing.music.domain.SmartShuffleEngine
import com.nothing.music.playback.RepeatState
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.CanvasLoopVisual
import com.nothing.music.ui.components.DotMatrixPlayButton
import com.nothing.music.ui.components.DottedSeekBar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.nothing.music.ui.components.CanvasVideoBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.components.rememberTapFeedback
import com.nothing.music.ui.components.springBounceClickable
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.ui.theme.rememberNowPlayingTones
import com.nothing.music.data.lyrics.LrcParser

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingScreen(
    vm: MainViewModel,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onMinimize: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenStandBy: () -> Unit,
    onOpenArtist: (String) -> Unit
) {
    val colors = LocalNothingColors.current
    val context = LocalContext.current
    val playback by vm.playbackState.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val allSongs by vm.allSongs.collectAsStateWithLifecycle()
    val tap = rememberTapFeedback(settings.hapticsEnabled, settings.clickSoundEnabled)

    val currentBpm by vm.currentSongBpm.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()

    val song = playback.currentSong
    var deezerArt by remember(song?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(song?.id, song?.artist, song?.album, song?.title, settings.autoFetchArtistArt) {
        val s = song ?: return@LaunchedEffect
        deezerArt = vm.loadAlbumImage(s.artist, s.album) ?: vm.loadSongImage(s.artist, s.title)
    }
    val (rawPrimary, rawSecondary) = rememberNowPlayingTones(song?.albumId ?: 0L)
    val topTone by animateColorAsState(
        targetValue = if (settings.artDrivenBackdrop) rawPrimary else Color(0xFF141414),
        animationSpec = tween(if (reducedMotion) 0 else 700, easing = NothingMotion.EaseOutExpo),
        label = "topTone"
    )
    val bottomTone by animateColorAsState(
        targetValue = if (settings.artDrivenBackdrop) rawSecondary else Color.Black,
        animationSpec = tween(if (reducedMotion) 0 else 700, easing = NothingMotion.EaseOutExpo),
        label = "bottomTone"
    )

    // Subtle animated cover breathing motion while playing (paused when idle or reduced motion)
    val coverScale = if (playback.isPlaying && !reducedMotion) {
        val breathTransition = rememberInfiniteTransition(label = "coverBreath")
        val s by breathTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.026f,
            animationSpec = infiniteRepeatable(
                animation = tween(NothingMotion.beatCycleMs(currentBpm, 6f), easing = NothingMotion.EaseInOutSmooth),
                repeatMode = RepeatMode.Reverse
            ),
            label = "coverScale"
        )
        s
    } else 1.0f

    var showQueue by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSmartInfo by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showAddPlaylist by remember { mutableStateOf(false) }
    var showTagEditor by remember { mutableStateOf(false) }

    val isLossless = remember(song?.path, song?.mimeType) {
        val ext = song?.path?.substringAfterLast(".", "")?.lowercase() ?: ""
        ext in setOf("flac", "wav", "alac", "ape", "aiff", "wv") ||
            (song?.mimeType?.contains("flac", true) == true)
    }

    val isLandscapeNowPlaying = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if ((settings.nowPlayingStyle == NowPlayingStyle.VINYL && !isLandscapeNowPlaying) || settings.nowPlayingStyle == NowPlayingStyle.PIXEL || ((settings.nowPlayingStyle == NowPlayingStyle.GLASS || settings.nowPlayingStyle == NowPlayingStyle.MOODY || settings.nowPlayingStyle == NowPlayingStyle.MATERIAL) && !isLandscapeNowPlaying)) Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)) else Brush.verticalGradient(listOf(topTone, bottomTone, Color.Black)))
            .pointerInput(settings.nowPlayingStyle) {
                if (settings.nowPlayingStyle != NowPlayingStyle.VINYL && settings.nowPlayingStyle != NowPlayingStyle.PIXEL && settings.nowPlayingStyle != NowPlayingStyle.GLASS && settings.nowPlayingStyle != NowPlayingStyle.MOODY && settings.nowPlayingStyle != NowPlayingStyle.MATERIAL) {
                    detectVerticalDragGestures { _, dragAmount ->
                        if (dragAmount > 28f) onMinimize()
                    }
                }
            }
    ) {
        val isImmersive = settings.nowPlayingStyle == NowPlayingStyle.IMMERSIVE
        val isAmbient = settings.nowPlayingStyle == NowPlayingStyle.AMBIENT
        val isVinyl = settings.nowPlayingStyle == NowPlayingStyle.VINYL
        val isPixel = settings.nowPlayingStyle == NowPlayingStyle.PIXEL
        val isGlass = settings.nowPlayingStyle == NowPlayingStyle.GLASS
        val isMoody = settings.nowPlayingStyle == NowPlayingStyle.MOODY
        val isMaterial = settings.nowPlayingStyle == NowPlayingStyle.MATERIAL
        val currentSongId = song?.id ?: -1L
        val canvasVideoUri by remember(currentSongId) {
            vm.observeCanvasVideoUri(currentSongId)
        }.collectAsStateWithLifecycle(initialValue = null)
        val npContext = androidx.compose.ui.platform.LocalContext.current
        val canvasPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            val targetSong = song
            if (uri != null && targetSong != null) {
                runCatching {
                    npContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                vm.attachCanvasVideo(targetSong.id, uri)
            }
        }
        val activeCanvasUri = if (settings.canvasEnabled) canvasVideoUri else null
        if (isVinyl && !isLandscapeNowPlaying) {
            VinylNowPlayingView(
                song = song,
                playback = playback,
                deezerArt = deezerArt,
                fallbackTone = rawPrimary,
                grayscaleArtwork = settings.grayscaleArtwork,
                reducedMotion = reducedMotion,
                onTap = tap,
                onMinimize = onMinimize,
                onOpenLyrics = onOpenLyrics,
                onOpenArtist = onOpenArtist,
                onOpenQueue = { showQueue = true },
                onOpenMenu = { showMenu = true },
                onToggleFavorite = { song?.let { vm.toggleFavorite(it) } },
                onToggleNormalShuffle = { vm.toggleNormalShuffle() },
                onToggleSmartShuffle = { vm.toggleSmartShuffle() },
                onPrevious = { vm.previous() },
                onTogglePlayPause = { vm.togglePlayPause() },
                onNext = { vm.next() },
                onCycleRepeat = { vm.cycleRepeatMode() },
                onSeekTo = { vm.seekTo(it) },
                menuContent = {
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (song != null) {
                            DropdownMenuItem(
                                text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showAddPlaylist = true }
                            )
                            DropdownMenuItem(
                                text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showTagEditor = true }
                            )
                            DropdownMenuItem(
                                text = { Text("SMART INFO", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showSmartInfo = true }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("SLEEP TIMER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSleepDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("PLAYBACK SPEED", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSpeedDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showEq = true }
                        )
                        DropdownMenuItem(
                            text = { Text("STANDBY MODE", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; onOpenStandBy() }
                        )
                    }
                }
            )
        } else if (isMaterial && !isLandscapeNowPlaying) {
            MaterialNowPlayingView(
                song = song,
                playback = playback,
                deezerArt = deezerArt,
                topTone = topTone,
                bottomTone = bottomTone,
                grayscaleArtwork = settings.grayscaleArtwork,
                reducedMotion = reducedMotion,
                isLossless = isLossless,
                canvasVideoUri = activeCanvasUri,
                onTap = tap,
                onMinimize = onMinimize,
                onOpenLyrics = onOpenLyrics,
                onOpenArtist = { song?.artist?.let(onOpenArtist) },
                onOpenQueue = { showQueue = true },
                onOpenAddToPlaylist = { showAddPlaylist = true },
                onOpenMenu = { showMenu = true },
                onToggleFavorite = { song?.let { vm.toggleFavorite(it) } },
                onToggleNormalShuffle = { vm.toggleNormalShuffle() },
                onPrevious = { vm.previous() },
                onTogglePlayPause = { vm.togglePlayPause() },
                onNext = { vm.next() },
                onCycleRepeat = { vm.cycleRepeatMode() },
                onSeekTo = { vm.seekTo(it) },
                menuContent = {
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (song != null) {
                            DropdownMenuItem(
                                text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showAddPlaylist = true }
                            )
                            DropdownMenuItem(
                                text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showTagEditor = true }
                            )
                            DropdownMenuItem(
                                text = { Text("SMART INFO", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showSmartInfo = true }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (canvasVideoUri.isNullOrBlank()) "ATTACH CANVAS VIDEO" else "REPLACE CANVAS VIDEO",
                                        fontFamily = SpaceMonoFont,
                                        fontSize = 11.sp
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    canvasPickerLauncher.launch(arrayOf("video/mp4", "video/webm"))
                                }
                            )
                            if (!canvasVideoUri.isNullOrBlank()) {
                                DropdownMenuItem(
                                    text = { Text("REMOVE CANVAS VIDEO", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = NothingRed) },
                                    onClick = { showMenu = false; vm.removeCanvasVideo(song.id) }
                                )
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("SLEEP TIMER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSleepDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("PLAYBACK SPEED", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSpeedDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showEq = true }
                        )
                        DropdownMenuItem(
                            text = { Text("STANDBY MODE", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; onOpenStandBy() }
                        )
                    }
                }
            )
        } else if (isMoody && !isLandscapeNowPlaying) {
            val moodyLyricsEntity by vm.currentLyrics.collectAsStateWithLifecycle()
            val moodyLyrics = remember(moodyLyricsEntity?.syncedLrc) {
                moodyLyricsEntity?.syncedLrc?.takeIf { it.isNotBlank() }?.let { LrcParser.parse(it) } ?: emptyList()
            }
            MoodyNowPlayingView(
                song = song,
                playback = playback,
                deezerArt = deezerArt,
                topTone = topTone,
                bottomTone = bottomTone,
                grayscaleArtwork = settings.grayscaleArtwork,
                reducedMotion = reducedMotion,
                lyrics = moodyLyrics,
                canvasVideoUri = activeCanvasUri,
                onTap = tap,
                onMinimize = onMinimize,
                onOpenLyrics = onOpenLyrics,
                onOpenArtist = { song?.artist?.let(onOpenArtist) },
                onOpenQueue = { showQueue = true },
                onOpenAddToPlaylist = { showAddPlaylist = true },
                onOpenMenu = { showMenu = true },
                onToggleFavorite = { song?.let { vm.toggleFavorite(it) } },
                onToggleNormalShuffle = { vm.toggleNormalShuffle() },
                onToggleSmartShuffle = { vm.toggleSmartShuffle() },
                onPrevious = { vm.previous() },
                onTogglePlayPause = { vm.togglePlayPause() },
                onNext = { vm.next() },
                onCycleRepeat = { vm.cycleRepeatMode() },
                onSeekTo = { vm.seekTo(it) },
                menuContent = {
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (song != null) {
                            DropdownMenuItem(
                                text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showAddPlaylist = true }
                            )
                            DropdownMenuItem(
                                text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showTagEditor = true }
                            )
                            DropdownMenuItem(
                                text = { Text("SMART INFO", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showSmartInfo = true }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (canvasVideoUri.isNullOrBlank()) "ATTACH CANVAS VIDEO" else "REPLACE CANVAS VIDEO",
                                        fontFamily = SpaceMonoFont,
                                        fontSize = 11.sp
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    canvasPickerLauncher.launch(arrayOf("video/mp4", "video/webm"))
                                }
                            )
                            if (!canvasVideoUri.isNullOrBlank()) {
                                DropdownMenuItem(
                                    text = { Text("REMOVE CANVAS VIDEO", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = NothingRed) },
                                    onClick = { showMenu = false; vm.removeCanvasVideo(song.id) }
                                )
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("SLEEP TIMER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSleepDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("PLAYBACK SPEED", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSpeedDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showEq = true }
                        )
                        DropdownMenuItem(
                            text = { Text("STANDBY MODE", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; onOpenStandBy() }
                        )
                    }
                }
            )
        } else if (isGlass && !isLandscapeNowPlaying) {
            GlassNowPlayingView(
                song = song,
                playback = playback,
                deezerArt = deezerArt,
                topTone = topTone,
                bottomTone = bottomTone,
                grayscaleArtwork = settings.grayscaleArtwork,
                reducedMotion = reducedMotion,
                isLossless = isLossless,
                canvasVideoUri = activeCanvasUri,
                onTap = tap,
                onMinimize = onMinimize,
                onOpenLyrics = onOpenLyrics,
                onOpenArtist = { song?.artist?.let(onOpenArtist) },
                onOpenQueue = { showQueue = true },
                onOpenMenu = { showMenu = true },
                onToggleFavorite = { song?.let { vm.toggleFavorite(it) } },
                onToggleNormalShuffle = { vm.toggleNormalShuffle() },
                onToggleSmartShuffle = { vm.toggleSmartShuffle() },
                onPrevious = { vm.previous() },
                onTogglePlayPause = { vm.togglePlayPause() },
                onNext = { vm.next() },
                onCycleRepeat = { vm.cycleRepeatMode() },
                onSeekTo = { vm.seekTo(it) },
                menuContent = {
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (song != null) {
                            DropdownMenuItem(
                                text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showAddPlaylist = true }
                            )
                            DropdownMenuItem(
                                text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showTagEditor = true }
                            )
                            DropdownMenuItem(
                                text = { Text("SMART INFO", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showSmartInfo = true }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (canvasVideoUri.isNullOrBlank()) "ATTACH CANVAS VIDEO" else "REPLACE CANVAS VIDEO",
                                        fontFamily = SpaceMonoFont,
                                        fontSize = 11.sp
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    canvasPickerLauncher.launch(arrayOf("video/mp4", "video/webm"))
                                }
                            )
                            if (!canvasVideoUri.isNullOrBlank()) {
                                DropdownMenuItem(
                                    text = { Text("REMOVE CANVAS VIDEO", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = NothingRed) },
                                    onClick = { showMenu = false; vm.removeCanvasVideo(song.id) }
                                )
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("SLEEP TIMER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSleepDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("PLAYBACK SPEED", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSpeedDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showEq = true }
                        )
                        DropdownMenuItem(
                            text = { Text("STANDBY MODE", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; onOpenStandBy() }
                        )
                    }
                }
            )
        } else if (isPixel) {
            val pixelLyrics by vm.currentLyrics.collectAsStateWithLifecycle()
            val pixelQualityBadge = remember(isLossless, song?.mimeType, song?.path) {
                if (isLossless) "SQ"
                else null
            }
            PixelNowPlayingView(
                song = song,
                playback = playback,
                deezerArt = deezerArt,
                fallbackTone = rawPrimary,
                grayscaleArtwork = settings.grayscaleArtwork,
                reducedMotion = reducedMotion,
                lyrics = pixelLyrics,
                qualityBadge = pixelQualityBadge,
                onTap = tap,
                onMinimize = onMinimize,
                onOpenLyrics = onOpenLyrics,
                onOpenArtist = { song?.artist?.let(onOpenArtist) },
                onOpenQueue = { showQueue = true },
                onOpenMenu = { showMenu = true },
                onCycleRepeat = { vm.cycleRepeatMode() },
                onToggleNormalShuffle = { vm.toggleNormalShuffle() },
                onPrevious = { vm.previous() },
                onTogglePlayPause = { vm.togglePlayPause() },
                onNext = { vm.next() },
                onSeekTo = { vm.seekTo(it) },
                menuContent = {
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (song != null) {
                            DropdownMenuItem(
                                text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showAddPlaylist = true }
                            )
                            DropdownMenuItem(
                                text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showTagEditor = true }
                            )
                            DropdownMenuItem(
                                text = { Text("SMART INFO", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showSmartInfo = true }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("SLEEP TIMER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSleepDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("PLAYBACK SPEED", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSpeedDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showEq = true }
                        )
                        DropdownMenuItem(
                            text = { Text("STANDBY MODE", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; onOpenStandBy() }
                        )
                    }
                }
            )
        } else if ((isVinyl || isImmersive || isAmbient || isGlass || isMoody || isMaterial) && isLandscapeNowPlaying) {
            val ambLyrics by vm.currentLyrics.collectAsStateWithLifecycle()
            val ambQualityBadge = remember(isLossless) { if (isLossless) "SQ" else null }
            AmbientLandscapeNowPlayingView(
                song = song,
                playback = playback,
                deezerArt = deezerArt,
                topTone = topTone,
                bottomTone = bottomTone,
                grayscaleArtwork = settings.grayscaleArtwork,
                reducedMotion = reducedMotion,
                canvasVideoUri = if (isVinyl) null else activeCanvasUri,
                lyrics = ambLyrics,
                qualityBadge = ambQualityBadge,
                onTap = tap,
                onMinimize = onMinimize,
                onOpenLyrics = onOpenLyrics,
                onOpenArtist = { song?.artist?.let(onOpenArtist) },
                onOpenQueue = { showQueue = true },
                onOpenMenu = { showMenu = true },
                onToggleFavorite = { song?.let { vm.toggleFavorite(it) } },
                onToggleNormalShuffle = { vm.toggleNormalShuffle() },
                onPrevious = { vm.previous() },
                onTogglePlayPause = { vm.togglePlayPause() },
                onNext = { vm.next() },
                onSeekTo = { vm.seekTo(it) },
                menuContent = {
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (song != null) {
                            DropdownMenuItem(
                                text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showAddPlaylist = true }
                            )
                            DropdownMenuItem(
                                text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showTagEditor = true }
                            )
                            DropdownMenuItem(
                                text = { Text("SMART INFO", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showMenu = false; showSmartInfo = true }
                            )
                            if (!isVinyl) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (canvasVideoUri.isNullOrBlank()) "ATTACH CANVAS VIDEO" else "REPLACE CANVAS VIDEO",
                                            fontFamily = SpaceMonoFont,
                                            fontSize = 11.sp
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        canvasPickerLauncher.launch(arrayOf("video/mp4", "video/webm"))
                                    }
                                )
                                if (!canvasVideoUri.isNullOrBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("REMOVE CANVAS VIDEO", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = NothingRed) },
                                        onClick = { showMenu = false; vm.removeCanvasVideo(song.id) }
                                    )
                                }
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("SLEEP TIMER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSleepDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("PLAYBACK SPEED", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showSpeedDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; showEq = true }
                        )
                        DropdownMenuItem(
                            text = { Text("STANDBY MODE", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showMenu = false; onOpenStandBy() }
                        )
                    }
                }
            )
        } else if (isAmbient) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(if (!activeCanvasUri.isNullOrBlank()) 1f else 0.68f)
                    .align(Alignment.TopCenter)
                    .clipToBounds()
            ) {
                with(sharedTransitionScope) {
                    MonochromeArtwork(
                        albumId = song?.albumId ?: 0L,
                        customUri = deezerArt,
                        grayscale = settings.grayscaleArtwork,
                        seed = (song?.id ?: 0L).toInt(),
                        cornerRadius = 0.dp,
                        modifier = Modifier
                            .sharedElement(
                                sharedContentState = rememberSharedContentState(key = "artwork"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = coverScale
                                scaleY = coverScale
                            }
                    )
                }
                if (!activeCanvasUri.isNullOrBlank()) {
                    CanvasVideoBackground(
                        videoUri = activeCanvasUri,
                        isPlaying = playback.isPlaying,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = coverScale
                                scaleY = coverScale
                            }
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (!activeCanvasUri.isNullOrBlank()) {
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.35f),
                                    0.15f to Color.Transparent,
                                    0.52f to Color.Transparent,
                                    0.78f to Color.Black.copy(alpha = 0.42f),
                                    1.0f to Color.Black.copy(alpha = 0.70f)
                                )
                            } else {
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.35f),
                                    0.16f to Color.Transparent,
                                    0.48f to Color.Transparent,
                                    0.78f to topTone.copy(alpha = 0.85f),
                                    1.0f to bottomTone
                                )
                            }
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Bar: circular frosted Minimize (left) + StandBy & Cast (right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.32f))
                            .tactilePress(pressedScale = 0.9f) { tap(); onMinimize() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.32f))
                                .tactilePress(pressedScale = 0.9f) { tap(); onOpenStandBy() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Bedtime, contentDescription = "StandBy Mode", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.32f))
                                .tactilePress(pressedScale = 0.9f) {
                                    tap()
                                    runCatching { context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS)) }
                                        .onFailure { vm.showMessage("CAST UNAVAILABLE") }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Cast, contentDescription = "Audio Output / Cast", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                // Title / Artist + Circular Frosted Favorite & Menu buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song?.title ?: "NO TRACK SELECTED",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = song?.artist ?: "—",
                            fontFamily = SpaceMonoFont,
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                if (song != null && song.artist.isNotBlank()) {
                                    tap()
                                    onOpenArtist(song.artist)
                                }
                            }
                        )
                    }
                    if (song != null) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .tactilePress(pressedScale = 0.88f) { tap(); vm.toggleFavorite(song) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (song.isFavorite) NothingRed else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Box {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .tactilePress(pressedScale = 0.88f) { tap(); showMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(Color(0xFF141414)).border(1.dp, Color(0xFF333333))
                        ) {
                            if (song != null) {
                                DropdownMenuItem(
                                    text = { Text("START STATION", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { showMenu = false; vm.startStation(song) }
                                )
                                DropdownMenuItem(
                                    text = { Text("PIN SONG", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { showMenu = false; vm.pinItem("SONG:${song.id}", "SONG", song.id, song.title, song.artist, song.albumId) }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (canvasVideoUri.isNullOrBlank()) "ATTACH CANVAS VIDEO" else "REPLACE CANVAS VIDEO",
                                            fontFamily = SpaceMonoFont,
                                            fontSize = 11.sp,
                                            color = Color.White
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        canvasPickerLauncher.launch(arrayOf("video/mp4", "video/webm"))
                                    }
                                )
                                if (!canvasVideoUri.isNullOrBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("REMOVE CANVAS VIDEO", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = NothingRed) },
                                        onClick = { showMenu = false; vm.removeCanvasVideo(song.id) }
                                    )
                                }
                            }
                            DropdownMenuItem(
                                text = { Text("A-B LOOP (${if (playback.abLoopEndMs != null) "ACTIVE" else if (playback.abLoopStartMs != null) "SET B" else "OFF"})", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { showMenu = false; vm.toggleAbLoop() }
                            )
                            DropdownMenuItem(
                                text = { Text("SPEED (${playback.playbackSpeed}x)", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { showMenu = false; showSpeedDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("SLEEP TIMER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { showMenu = false; showSleepDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { showMenu = false; showEq = true }
                            )
                            if (song != null) {
                                DropdownMenuItem(
                                    text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { showMenu = false; showAddPlaylist = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { showMenu = false; showTagEditor = true }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Sleek Progress Slider
                Slider(
                    value = if (playback.durationMs > 0L) (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                    onValueChange = { frac -> vm.seekTo((frac * playback.durationMs).toLong()) },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.Transparent,
                        activeTrackColor = Color.White.copy(alpha = 0.90f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                    ),
                    modifier = Modifier.fillMaxWidth().height(18.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(formatDuration(playback.positionMs), fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                    val badgeText = when {
                        playback.isAutoMixing -> "AUTOMIX"
                        isLossless -> "LOSSLESS"
                        settings.spatialAudioEnabled -> if (playback.isSpatialAudioHardwareSupported) "SPATIAL // ATMOS" else "SPATIAL"
                        else -> ""
                    }
                    if (badgeText.isNotEmpty()) {
                        Text(badgeText, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f))
                    }
                    val rem = (playback.durationMs - playback.positionMs).coerceAtLeast(0L)
                    Text("-${formatDuration(rem)}", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                }

                Spacer(Modifier.height(22.dp))

                // Floating Transport Controls (NO circular fill behind Play/Pause)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { tap(); vm.toggleNormalShuffle() }) {
                        Icon(
                            Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playback.normalShuffle) Color.White else Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = { tap(); vm.previous() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                    IconButton(onClick = { tap(); vm.togglePlayPause() }, modifier = Modifier.size(64.dp)) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(50.dp)
                        )
                    }
                    IconButton(onClick = { tap(); vm.next() }, modifier = Modifier.size(52.dp)) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                    IconButton(onClick = { tap(); vm.cycleRepeatMode() }) {
                        Icon(
                            imageVector = if (playback.repeatState == RepeatState.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            contentDescription = "Repeat",
                            tint = if (playback.repeatState == RepeatState.OFF) Color.White.copy(alpha = 0.5f) else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Clean Bottom Icon Bar (ONLY existing Monotone actions: Lyrics, Queue, Smart Shuffle)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { tap(); onOpenLyrics() }) {
                        Icon(Icons.Default.FormatQuote, contentDescription = "Lyrics", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(24.dp))
                    }
                    IconButton(onClick = { tap(); showQueue = true }) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Queue", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(24.dp))
                    }
                    IconButton(onClick = { tap(); vm.toggleSmartShuffle() }) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Smart Shuffle",
                            tint = if (playback.smartShuffle) Color.White else Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        } else {
        if (isImmersive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(if (!activeCanvasUri.isNullOrBlank()) 1f else 0.66f)
                    .align(Alignment.TopCenter)
                    .clipToBounds()
            ) {
                with(sharedTransitionScope) {
                    MonochromeArtwork(
                        albumId = song?.albumId ?: 0L,
                        customUri = deezerArt,
                        grayscale = settings.grayscaleArtwork,
                        seed = (song?.id ?: 0L).toInt(),
                        cornerRadius = 0.dp,
                        modifier = Modifier
                            .sharedElement(
                                sharedContentState = rememberSharedContentState(key = "artwork"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = coverScale
                                scaleY = coverScale
                            }
                    )
                }
                if (!activeCanvasUri.isNullOrBlank()) {
                    CanvasVideoBackground(
                        videoUri = activeCanvasUri,
                        isPlaying = playback.isPlaying,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = coverScale
                                scaleY = coverScale
                            }
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (!activeCanvasUri.isNullOrBlank()) {
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.38f),
                                    0.15f to Color.Transparent,
                                    0.52f to Color.Transparent,
                                    0.78f to Color.Black.copy(alpha = 0.45f),
                                    1.0f to Color.Black.copy(alpha = 0.72f)
                                )
                            } else {
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.42f),
                                    0.16f to Color.Transparent,
                                    0.50f to Color.Transparent,
                                    0.74f to bottomTone.copy(alpha = 0.85f),
                                    0.94f to Color.Black,
                                    1.0f to Color.Black
                                )
                            }
                        )
                )
            }
        } else if (settings.showCanvasVisuals) {
            CanvasLoopVisual(isPlaying = playback.isPlaying, bpm = currentBpm, modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal Floating Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { tap(); onMinimize() }) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.White)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (playback.smartShuffle) "NOW PLAYING // SMART" else "NOW PLAYING",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        color = Color(0xFFBDBDBD)
                    )
                    if (isLossless || settings.spatialAudioEnabled || playback.isAutoMixing) {
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            AnimatedVisibility(
                                visible = playback.isAutoMixing,
                                enter = if (reducedMotion) fadeIn(tween(0)) else (fadeIn(NothingMotion.enterTween(180)) + scaleIn(initialScale = 0.85f, animationSpec = NothingMotion.enterTween(180))),
                                exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(NothingMotion.exitTween(120))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(NothingRed)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "AUTOMIX // BLEND",
                                        fontFamily = DotMatrixFont,
                                        fontSize = 9.sp,
                                        color = Color.Black
                                    )
                                }
                            }
                            if (isLossless) {
                                Text("LOSSLESS", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 8.sp, color = Color.White)
                            }
                            if (settings.spatialAudioEnabled) {
                                Text(
                                    if (playback.isSpatialAudioHardwareSupported) "SPATIAL // ATMOS" else "SPATIAL",
                                    fontFamily = SpaceMonoFont,
                                    fontSize = 8.sp,
                                    color = Color(0xFFBDBDBD)
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { tap(); onOpenStandBy() }) {
                        Icon(Icons.Default.Bedtime, contentDescription = "StandBy Mode", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Box {
                        IconButton(onClick = { tap(); showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(Color(0xFF141414)).border(1.dp, Color(0xFF333333))
                        ) {
                            if (song != null) {
                                DropdownMenuItem(
                                    text = { Text("START STATION", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { showMenu = false; vm.startStation(song) }
                                )
                                DropdownMenuItem(
                                    text = { Text("PIN SONG", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { showMenu = false; vm.pinItem("SONG:${song.id}", "SONG", song.id, song.title, song.artist, song.albumId) }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (canvasVideoUri.isNullOrBlank()) "ATTACH CANVAS VIDEO" else "REPLACE CANVAS VIDEO",
                                            fontFamily = SpaceMonoFont,
                                            fontSize = 11.sp,
                                            color = Color.White
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        canvasPickerLauncher.launch(arrayOf("video/mp4", "video/webm"))
                                    }
                                )
                                if (!canvasVideoUri.isNullOrBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("REMOVE CANVAS VIDEO", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = NothingRed) },
                                        onClick = { showMenu = false; vm.removeCanvasVideo(song.id) }
                                    )
                                }
                            }
                            DropdownMenuItem(
                                text = { Text("A-B LOOP (${if (playback.abLoopEndMs != null) "ACTIVE" else if (playback.abLoopStartMs != null) "SET B" else "OFF"})", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { showMenu = false; vm.toggleAbLoop() }
                            )
                            DropdownMenuItem(
                                text = { Text("SPEED (${playback.playbackSpeed}x)", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { showMenu = false; showSpeedDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("SLEEP TIMER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { showMenu = false; showSleepDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { showMenu = false; showEq = true }
                            )
                            if (song != null) {
                                DropdownMenuItem(
                                    text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { showMenu = false; showAddPlaylist = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { showMenu = false; showTagEditor = true }
                                )
                            }
                        }
                    }
                }
            }

            if (isImmersive) {
                Spacer(Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(0.55f))

                // Hero Expressive Animated Artwork
                with(sharedTransitionScope) {
                    MonochromeArtwork(
                        albumId = song?.albumId ?: 0L,
                        customUri = deezerArt,
                        grayscale = settings.grayscaleArtwork,
                        seed = (song?.id ?: 0L).toInt(),
                        cornerRadius = 24.dp,
                        modifier = Modifier
                            .sharedElement(
                                sharedContentState = rememberSharedContentState(key = "artwork"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                            .fillMaxWidth(0.90f)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                scaleX = coverScale
                                scaleY = coverScale
                            }
                    )
                }

                Spacer(Modifier.weight(0.65f))
            }

            // Clean Hierarchy: Swipeable Title (with live drag feedback) + Tappable Artist + Pop Favorite
            val titleDragX = remember { Animatable(0f) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    titleDragX.snapTo((titleDragX.value + dragAmount * 0.6f).coerceIn(-140f, 140f))
                                }
                            },
                            onDragEnd = {
                                val dx = titleDragX.value
                                if (dx > 52f) {
                                    tap(); vm.next()
                                } else if (dx < -52f) {
                                    tap(); vm.previous()
                                }
                                scope.launch {
                                    titleDragX.animateTo(0f, NothingMotion.SnappyControlSpring)
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    titleDragX.animateTo(0f, NothingMotion.SnappyControlSpring)
                                }
                            }
                        )
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = song,
                    contentKey = { it?.id ?: -1L },
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (fadeIn(NothingMotion.enterTween(220)) + slideInHorizontally(NothingMotion.enterTween(220)) { it / 6 }) togetherWith
                                fadeOut(NothingMotion.exitTween(140))
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { translationX = titleDragX.value },
                    label = "nowPlayingTrackInfo"
                ) { targetSong ->
                    Column {
                        Text(
                            text = targetSong?.title ?: "NO TRACK SELECTED",
                            fontFamily = DotMatrixFont,
                            fontSize = 24.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = targetSong?.artist ?: "—",
                            fontFamily = SpaceMonoFont,
                            fontSize = 13.sp,
                            color = Color(0xFFBDBDBD),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                if (targetSong != null && targetSong.artist.isNotBlank()) {
                                    tap()
                                    onOpenArtist(targetSong.artist)
                                }
                            }
                        )
                    }
                }
                if (song != null) {
                    val favScale = remember { Animatable(1f) }
                    LaunchedEffect(song.isFavorite) {
                        if (song.isFavorite && !reducedMotion) {
                            favScale.snapTo(1.26f)
                            favScale.animateTo(1f, NothingMotion.PopHeartSpring)
                        }
                    }
                    val favTint by animateColorAsState(
                        targetValue = if (song.isFavorite) NothingRed else Color.White,
                        animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(NothingMotion.MICRO_MS),
                        label = "favTint"
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .tactilePress(pressedScale = 0.88f) { tap(); vm.toggleFavorite(song) }
                            .graphicsLayer {
                                scaleX = favScale.value
                                scaleY = favScale.value
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = favTint
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            DottedSeekBar(
                durationMs = playback.durationMs,
                isPlaying = playback.isPlaying,
                hapticsEnabled = settings.hapticsEnabled,
                bpm = currentBpm,
                positionProvider = { playback.positionMs },
                onSeek = { vm.seekTo(it) }
            )
            PlaybackTimeRow(
                positionProvider = { playback.positionMs },
                durationMs = playback.durationMs,
                sleepTimerRemainingSec = playback.sleepTimerRemainingSec
            )

            Spacer(Modifier.height(20.dp))

            // Main Floating Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val shuffleTint by animateColorAsState(
                    targetValue = if (playback.normalShuffle) Color.White else Color(0xFF666666),
                    animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(NothingMotion.MICRO_MS),
                    label = "shuffleTint"
                )
                val repeatTint by animateColorAsState(
                    targetValue = if (playback.repeatState == RepeatState.OFF) Color(0xFF666666) else Color.White,
                    animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(NothingMotion.MICRO_MS),
                    label = "repeatTint"
                )
                Box(modifier = Modifier.size(44.dp).tactilePress(pressedScale = 0.88f) { tap(); vm.toggleNormalShuffle() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Shuffle, contentDescription = "Shuffle", tint = shuffleTint)
                }
                Box(modifier = Modifier.size(50.dp).springBounceClickable { tap(); vm.previous() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                DotMatrixPlayButton(isPlaying = playback.isPlaying, onClick = { tap(); vm.togglePlayPause() }, size = 74.dp)
                Box(modifier = Modifier.size(50.dp).springBounceClickable { tap(); vm.next() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Box(modifier = Modifier.size(44.dp).tactilePress(pressedScale = 0.88f) { tap(); vm.cycleRepeatMode() }, contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (playback.repeatState == RepeatState.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = repeatTint
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Clean Bottom Utility Pills: Smart Shuffle, Lyrics, Output/Cast, Queue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (playback.smartShuffle) Color.White else Color(0xFF141414))
                        .border(1.dp, Color(0xFF333333), RoundedCornerShape(12.dp))
                        .springBounceClickable { tap(); vm.toggleSmartShuffle() }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = if (playback.smartShuffle) Color.Black else Color(0xFFBDBDBD), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("SMART", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = if (playback.smartShuffle) Color.Black else Color(0xFFBDBDBD))
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.Info, contentDescription = "Info", tint = if (playback.smartShuffle) Color.Black else Color(0xFF777777), modifier = Modifier.size(13.dp).clickable { showSmartInfo = true })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        tap()
                        runCatching { context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS)) }
                            .onFailure { vm.showMessage("CAST UNAVAILABLE") }
                    }) {
                        Icon(Icons.Default.Cast, contentDescription = "Audio Output / Cast", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF333333), RoundedCornerShape(12.dp))
                            .springBounceClickable { tap(); onOpenLyrics() }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lyrics, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("LYRICS", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF333333), RoundedCornerShape(12.dp))
                            .springBounceClickable { tap(); showQueue = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("QUEUE", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        }
    }

    if (showQueue) {
        QueueSheet(
            queue = playback.queue,
            currentIndex = playback.currentIndex,
            allSongs = allSongs,
            grayscale = settings.grayscaleArtwork,
            normalShuffle = playback.normalShuffle,
            smartShuffle = playback.smartShuffle,
            repeatState = playback.repeatState,
            autoPlayEnabled = settings.autoPlayEnabled,
            onToggleShuffle = { vm.toggleNormalShuffle() },
            onToggleSmartShuffle = { vm.toggleSmartShuffle() },
            onCycleRepeat = { vm.cycleRepeatMode() },
            onToggleAutoPlay = { vm.setAutoPlay(!settings.autoPlayEnabled) },
            onAddToQueue = { vm.addToQueue(it) },
            onJumpTo = { vm.jumpToQueueIndex(it) },
            onRemove = { vm.removeFromQueue(it) },
            onMove = { f, t -> vm.moveQueueItem(f, t) },
            onClearRest = { vm.clearQueueExceptCurrent() },
            onDismiss = { showQueue = false }
        )
    }

    if (showSmartInfo) {
        AlertDialog(
            onDismissRequest = { showSmartInfo = false },
            containerColor = colors.surface,
            title = { Text("SMART SHUFFLE LOGIC", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = { Text(SmartShuffleEngine.EXPLANATION_TEXT, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textSecondary, lineHeight = 17.sp) },
            confirmButton = { TextButton(onClick = { showSmartInfo = false }) { Text("GOT IT", fontFamily = SpaceMonoFont, color = colors.textPrimary) } }
        )
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            containerColor = colors.surface,
            title = { Text("SLEEP TIMER", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "OFF", 15 to "15 MINUTES", 30 to "30 MINUTES", 45 to "45 MINUTES", 60 to "60 MINUTES").forEach { (mins, label) ->
                        Text(
                            text = label,
                            fontFamily = SpaceMonoFont,
                            fontSize = 12.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.fillMaxWidth().border(1.dp, colors.border, RoundedCornerShape(8.dp)).clickable { vm.setSleepTimer(mins); showSleepDialog = false }.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showSpeedDialog) {
        var speed by remember { mutableStateOf(playback.playbackSpeed) }
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = colors.surface,
            title = { Text("PLAYBACK SPEED // ${"%.2f".format(speed)}x", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = {
                Slider(
                    value = speed,
                    onValueChange = { speed = (it * 20).toInt() / 20f; vm.setPlaybackSpeed(speed) },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = colors.textPrimary, activeTrackColor = colors.textPrimary)
                )
            },
            confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("DONE", fontFamily = SpaceMonoFont, color = colors.textPrimary) } }
        )
    }

    if (showEq) {
        EqualizerSheet(vm = vm, initialEnabled = settings.eqEnabled, initialBands = settings.eqBands, audioSessionId = playback.audioSessionId, onDismiss = { showEq = false })
    }

    if (showAddPlaylist && song != null) {
        AddToPlaylistDialog(
            playlists = playlists,
            onSelectPlaylist = { vm.addSongsToPlaylist(it, listOf(song)) },
            onCreateNew = { vm.createPlaylist(it, initialSongs = listOf(song)) },
            onDismiss = { showAddPlaylist = false }
        )
    }

    if (showTagEditor && song != null) {
        TagEditorDialog(songs = listOf(song), vm = vm, onDismiss = { showTagEditor = false })
    }
}

@Composable
private fun PlaybackTimeRow(
    positionProvider: () -> Long,
    durationMs: Long,
    sleepTimerRemainingSec: Int?
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatDuration(positionProvider()), fontFamily = DotMatrixFont, fontSize = 12.sp, color = Color(0xFF9E9E9E))
        if (sleepTimerRemainingSec != null) {
            Text(
                text = "SLEEP ${sleepTimerRemainingSec / 60}:${"%02d".format(sleepTimerRemainingSec % 60)}",
                fontFamily = SpaceMonoFont,
                fontSize = 10.sp,
                color = Color.White
            )
        }
        Text(formatDuration(durationMs), fontFamily = DotMatrixFont, fontSize = 12.sp, color = Color(0xFF9E9E9E))
    }
}
