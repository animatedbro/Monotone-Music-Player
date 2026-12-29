package com.nothing.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.playback.PlaybackUiState
import com.nothing.music.playback.RepeatState
import com.nothing.music.ui.components.CanvasVideoBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Material 3 Expressive Now Playing view:
 * Dynamic warm tonal surface, crisp rounded artwork, expressive wavy seekbar with
 * centered audio spec pill, shape-morphing 3-button transport cluster, and
 * 6-button rounded-square Monotone dock.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MaterialNowPlayingView(
    song: SongEntity?,
    playback: PlaybackUiState,
    deezerArt: String?,
    topTone: Color,
    bottomTone: Color,
    grayscaleArtwork: Boolean,
    reducedMotion: Boolean,
    isLossless: Boolean,
    canvasVideoUri: String? = null,
    onTap: () -> Unit,
    onMinimize: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
    onOpenMenu: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleNormalShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeekTo: (Long) -> Unit,
    menuContent: @Composable () -> Unit
) {
    // Rich warm Material tonal palette derived from the song's cover colors
    val bgTarget = remember(topTone, bottomTone) {
        Color(
            red = (topTone.red * 0.56f + bottomTone.red * 0.20f + 0.08f).coerceIn(0.10f, 0.44f),
            green = (topTone.green * 0.56f + bottomTone.green * 0.20f + 0.07f).coerceIn(0.08f, 0.40f),
            blue = (topTone.blue * 0.56f + bottomTone.blue * 0.20f + 0.09f).coerceIn(0.10f, 0.44f),
            alpha = 1f
        )
    }
    val tonalBtnTarget = remember(bgTarget) {
        Color(
            red = (bgTarget.red * 0.45f + 0.55f).coerceIn(0.72f, 0.96f),
            green = (bgTarget.green * 0.45f + 0.50f).coerceIn(0.68f, 0.93f),
            blue = (bgTarget.blue * 0.45f + 0.48f).coerceIn(0.66f, 0.94f),
            alpha = 1f
        )
    }
    val primaryPlayTarget = remember(bgTarget) {
        Color(
            red = (bgTarget.red * 0.25f + 0.68f).coerceIn(0.78f, 0.95f),
            green = (bgTarget.green * 0.25f + 0.72f).coerceIn(0.80f, 0.96f),
            blue = (bgTarget.blue * 0.25f + 0.62f).coerceIn(0.74f, 0.92f),
            alpha = 1f
        )
    }
    val darkInk = remember(bgTarget) {
        Color(
            red = (bgTarget.red * 0.45f).coerceIn(0.06f, 0.20f),
            green = (bgTarget.green * 0.45f).coerceIn(0.05f, 0.18f),
            blue = (bgTarget.blue * 0.45f).coerceIn(0.06f, 0.20f),
            alpha = 1f
        )
    }
    val dockIdleTarget = Color.Black.copy(alpha = 0.28f)
    val softCreamInk = Color(0xFFFFF8F2)
    val mutedCreamInk = softCreamInk.copy(alpha = 0.74f)

    val bgColor by animateColorAsState(
        targetValue = bgTarget,
        animationSpec = tween(if (reducedMotion) 0 else 500, easing = FastOutSlowInEasing),
        label = "mat_bg"
    )
    val tonalBtn by animateColorAsState(
        targetValue = tonalBtnTarget,
        animationSpec = tween(if (reducedMotion) 0 else 500, easing = FastOutSlowInEasing),
        label = "mat_tonal_btn"
    )
    val primaryPlayBg by animateColorAsState(
        targetValue = primaryPlayTarget,
        animationSpec = tween(if (reducedMotion) 0 else 500, easing = FastOutSlowInEasing),
        label = "mat_play_btn"
    )

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = if (dragOffsetY == 0f) spring(dampingRatio = 0.84f, stiffness = 360f) else tween(0),
        label = "mat_drag_y"
    )

    val artScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else 0.95f,
        animationSpec = if (reducedMotion) tween(100) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "mat_art_scale"
    )

    val durationMs = playback.durationMs.coerceAtLeast(1L)
    val liveProgress = (playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(liveProgress) }
    LaunchedEffect(liveProgress, isScrubbing) {
        if (!isScrubbing) scrubProgress = liveProgress
    }
    val displayedProgress = if (isScrubbing) scrubProgress else liveProgress
    val shownPosMs = (displayedProgress * durationMs).toLong()

    val hasCanvasVideo = !canvasVideoUri.isNullOrBlank()
    val specBadgeText = remember(song?.path, isLossless) {
        val ext = song?.path?.substringAfterLast('.', "")?.uppercase()?.ifBlank { "AUDIO" } ?: "AUDIO"
        if (isLossless) "$ext · LOSSLESS" else ext
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, animatedDragY.roundToInt().coerceAtLeast(0)) }
            .background(bgColor)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                    },
                    onDragEnd = {
                        if (dragOffsetY > 180f) {
                            onTap(); onMinimize()
                        }
                        dragOffsetY = 0f
                    },
                    onDragCancel = { dragOffsetY = 0f }
                )
            }
    ) {
        if (hasCanvasVideo) {
            CanvasVideoBackground(
                videoUri = canvasVideoUri!!,
                isPlaying = playback.isPlaying,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to bgColor.copy(alpha = 0.55f),
                            0.35f to Color.Transparent,
                            0.62f to bgColor.copy(alpha = 0.72f),
                            1.0f to bgColor.copy(alpha = 0.94f)
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: minimize pill, Now Playing + spec pill, bookmark/playlist button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(dockIdleTarget)
                        .clickable { onTap(); onMinimize() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize",
                        tint = softCreamInk,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Text(
                    text = "Now Playing",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = softCreamInk
                )

                val isFav = song?.isFavorite == true
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isFav) tonalBtn else dockIdleTarget)
                        .clickable { onTap(); onOpenAddToPlaylist() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Save to playlist",
                        tint = if (isFav) darkInk else softCreamInk,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.weight(0.55f))

            // Rounded Expressive Square Artwork
            if (hasCanvasVideo) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .scale(artScale)
                        .shadow(
                            elevation = if (playback.isPlaying) 22.dp else 8.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.50f)
                        )
                        .clip(RoundedCornerShape(28.dp))
                        .background(dockIdleTarget)
                ) {
                    MonochromeArtwork(
                        albumId = song?.albumId ?: 0L,
                        customUri = deezerArt,
                        grayscale = grayscaleArtwork,
                        seed = (song?.id ?: 0L).toInt(),
                        cornerRadius = 28.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.weight(0.60f))

            // Left-aligned Bold Metadata
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = song?.title ?: "Nothing playing",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = softCreamInk,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = song?.artist ?: "Monotone",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = mutedCreamInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { onTap(); onOpenArtist() }
                )
            }

            Spacer(Modifier.height(14.dp))

            // Expressive Wavy Seekbar (waves while playing, flattens when paused)
            MaterialWavySeekbar(
                progress = displayedProgress,
                isPlaying = playback.isPlaying && !reducedMotion,
                activeColor = tonalBtn,
                trackColor = softCreamInk.copy(alpha = 0.28f),
                onScrubChange = { frac ->
                    isScrubbing = true
                    scrubProgress = frac
                },
                onScrubEnd = { frac ->
                    onSeekTo((frac * durationMs).toLong())
                    isScrubbing = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )

            // Left timestamp · Centered Quality Spec Pill · Right timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(shownPosMs),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = mutedCreamInk
                )
                Text(
                    text = specBadgeText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = softCreamInk.copy(alpha = 0.88f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(dockIdleTarget)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
                Text(
                    text = formatDuration(durationMs),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = mutedCreamInk
                )
            }

            Spacer(Modifier.height(18.dp))

            // Signature 3-Shape Morphing Transport Row: Circle Prev · Morphing Play/Pause · Circle Next
            val playInteraction = remember { MutableInteractionSource() }
            val isPlayPressed by playInteraction.collectIsPressedAsState()
            val playCorner by animateDpAsState(
                targetValue = if (playback.isPlaying) 22.dp else 40.dp,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
                label = "mat_play_corner"
            )
            val playScale by animateFloatAsState(
                targetValue = if (isPlayPressed) 0.92f else 1f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
                label = "mat_play_scale"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Previous circle
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(tonalBtn)
                        .clickable { onTap(); onPrevious() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = darkInk,
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Shape-morphing Center Play / Pause
                Box(
                    modifier = Modifier
                        .width(108.dp)
                        .height(76.dp)
                        .scale(playScale)
                        .clip(RoundedCornerShape(playCorner))
                        .background(primaryPlayBg)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = null
                        ) { onTap(); onTogglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = playback.isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(140)) + scaleIn(tween(140), initialScale = 0.72f)) togetherWith
                                (fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.72f))
                        },
                        label = "mat_play_icon"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "Pause" else "Play",
                            tint = darkInk,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                // Next circle
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(tonalBtn)
                        .clickable { onTap(); onNext() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = darkInk,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // 6-Button Rounded-Square Bottom Dock (Monotone controls only)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MaterialDockButton(
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    active = playback.normalShuffleEnabled,
                    activeBg = softCreamInk,
                    activeInk = darkInk,
                    idleBg = dockIdleTarget,
                    idleInk = softCreamInk,
                    onClick = { onTap(); onToggleNormalShuffle() },
                    modifier = Modifier.weight(1f)
                )
                MaterialDockButton(
                    icon = if (playback.repeatState == RepeatState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    active = playback.repeatState != RepeatState.OFF,
                    activeBg = softCreamInk,
                    activeInk = darkInk,
                    idleBg = dockIdleTarget,
                    idleInk = softCreamInk,
                    onClick = { onTap(); onCycleRepeat() },
                    modifier = Modifier.weight(1f)
                )
                val isFav = song?.isFavorite == true
                MaterialDockButton(
                    icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    active = isFav,
                    activeBg = softCreamInk,
                    activeInk = darkInk,
                    idleBg = dockIdleTarget,
                    idleInk = softCreamInk,
                    onClick = { onTap(); onToggleFavorite() },
                    modifier = Modifier.weight(1f)
                )
                MaterialDockButton(
                    icon = Icons.Rounded.FormatQuote,
                    contentDescription = "Lyrics",
                    active = false,
                    activeBg = softCreamInk,
                    activeInk = darkInk,
                    idleBg = dockIdleTarget,
                    idleInk = softCreamInk,
                    onClick = { onTap(); onOpenLyrics() },
                    modifier = Modifier.weight(1f)
                )
                MaterialDockButton(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Queue",
                    active = false,
                    activeBg = softCreamInk,
                    activeInk = darkInk,
                    idleBg = dockIdleTarget,
                    idleInk = softCreamInk,
                    onClick = { onTap(); onOpenQueue() },
                    modifier = Modifier.weight(1f)
                )
                Box(modifier = Modifier.weight(1f)) {
                    MaterialDockButton(
                        icon = Icons.Rounded.MoreHoriz,
                        contentDescription = "More",
                        active = false,
                        activeBg = softCreamInk,
                        activeInk = darkInk,
                        idleBg = dockIdleTarget,
                        idleInk = softCreamInk,
                        onClick = { onTap(); onOpenMenu() },
                        modifier = Modifier.fillMaxWidth()
                    )
                    menuContent()
                }
            }
        }
    }
}

@Composable
private fun MaterialDockButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    activeBg: Color,
    activeInk: Color,
    idleBg: Color,
    idleInk: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (active) activeBg else idleBg,
        animationSpec = tween(180),
        label = "mat_dock_bg"
    )
    val ink by animateColorAsState(
        targetValue = if (active) activeInk else idleInk,
        animationSpec = tween(180),
        label = "mat_dock_ink"
    )
    val corner by animateDpAsState(
        targetValue = if (active) 24.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 400f),
        label = "mat_dock_corner"
    )
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = ink,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun MaterialWavySeekbar(
    progress: Float,
    isPlaying: Boolean,
    activeColor: Color,
    trackColor: Color,
    onScrubChange: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val amp by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(260),
        label = "mat_wave_amp"
    )
    val transition = rememberInfiniteTransition(label = "mat_wave_phase")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "mat_phase"
    )
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onScrubEnd(frac)
                }
            }
            .pointerInput(Unit) {
                var latestFrac = progress
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        latestFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrubChange(latestFrac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        latestFrac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrubChange(latestFrac)
                    },
                    onDragEnd = { onScrubEnd(latestFrac) },
                    onDragCancel = { onScrubEnd(latestFrac) }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val cy = size.height / 2f
            val clamped = progress.coerceIn(0f, 1f)
            val thumbX = w * clamped
            val wavePx = 3.2.dp.toPx() * amp
            val wavelength = 36.dp.toPx()

            // Inactive flat track
            drawLine(
                color = trackColor,
                start = Offset(thumbX, cy),
                end = Offset(w, cy),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Active wavy track
            if (thumbX > 1f) {
                val path = Path()
                val step = 3f
                var x = 0f
                var first = true
                while (x <= thumbX) {
                    val y = cy + sin((x / wavelength) * 2f * PI.toFloat() - phase) * wavePx
                    if (first) {
                        path.moveTo(x, y)
                        first = false
                    } else {
                        path.lineTo(x, y)
                    }
                    x += step
                }
                val endY = cy + sin((thumbX / wavelength) * 2f * PI.toFloat() - phase) * wavePx
                path.lineTo(thumbX, endY)
                drawPath(
                    path = path,
                    color = activeColor,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Crisp thumb dot
            drawCircle(
                color = activeColor,
                radius = 6.dp.toPx(),
                center = Offset(thumbX, cy)
            )
        }
    }
}
