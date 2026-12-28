package com.nothing.music.ui.screens

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nothing.music.data.db.SongEntity
import com.nothing.music.playback.PlaybackUiState
import com.nothing.music.playback.RepeatState
import com.nothing.music.ui.components.CanvasVideoBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import kotlin.math.roundToInt

/**
 * Apple Music Liquid Glass-inspired Now Playing view.
 * Full-bleed blurred album backdrop, spring-breathing floating artwork,
 * frosted glass pills, expanding glass seek & live AudioManager volume sliders,
 * and clean Monotone controls (Immersive / Pixel parity).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassNowPlayingView(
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
    onOpenMenu: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleNormalShuffle: () -> Unit,
    onToggleSmartShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeekTo: (Long) -> Unit,
    menuContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volumeFrac by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat())
    }
    var isAdjustingVolume by remember { mutableStateOf(false) }

    // Keep volume bar synced with hardware volume keys
    DisposableEffect(Unit) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                if (!isAdjustingVolume) {
                    volumeFrac = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                }
            }
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    val bgTop by animateColorAsState(
        targetValue = topTone,
        animationSpec = tween(if (reducedMotion) 0 else 500, easing = FastOutSlowInEasing),
        label = "glass_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = bottomTone,
        animationSpec = tween(if (reducedMotion) 0 else 500, easing = FastOutSlowInEasing),
        label = "glass_bottom"
    )

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = if (dragOffsetY == 0f) spring(dampingRatio = 0.84f, stiffness = 360f) else tween(0),
        label = "glass_drag_y"
    )

    // Signature Liquid Glass breathing artwork scale: shrinks smoothly when paused, springs outward when playing
    val artScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else 0.86f,
        animationSpec = if (reducedMotion) tween(100) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "glass_art_scale"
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
    val remainingMs = (durationMs - shownPosMs).coerceAtLeast(0L)

    val glassPillFill = Color.White.copy(alpha = 0.14f)
    val glassPillBorder = Color.White.copy(alpha = 0.22f)
    val whiteInk = Color.White
    val mutedInk = Color.White.copy(alpha = 0.62f)
    val formatLabel = remember(song?.path, song?.mimeType, isLossless) {
        val ext = song?.path?.substringAfterLast('.', "")?.uppercase()?.ifBlank { "" } ?: ""
        when {
            isLossless -> "$ext · LOSSLESS"
            ext.isNotEmpty() -> ext
            else -> ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, animatedDragY.roundToInt().coerceAtLeast(0)) }
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom, Color(0xFF101012))))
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
        val hasCanvasVideo = !canvasVideoUri.isNullOrBlank()
        // Full-bleed blurred album artwork backdrop (fallback behind Canvas video too)
        val modelUri = deezerArt ?: song?.albumId?.takeIf { it > 0L }?.let { "content://media/external/audio/albumart/$it" }
        if (modelUri != null) {
            AsyncImage(
                model = modelUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(64.dp)
                    .alpha(0.58f)
            )
        }
        if (hasCanvasVideo) {
            CanvasVideoBackground(
                videoUri = canvasVideoUri!!,
                isPlaying = playback.isPlaying,
                modifier = Modifier.fillMaxSize()
            )
        }
        // Soft vertical tonal readability veil
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (hasCanvasVideo) {
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.30f),
                            0.20f to Color.Transparent,
                            0.50f to Color.Transparent,
                            0.78f to Color.Black.copy(alpha = 0.48f),
                            1f to Color.Black.copy(alpha = 0.72f)
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.18f),
                            0.45f to Color.Black.copy(alpha = 0.28f),
                            0.82f to Color.Black.copy(alpha = 0.52f),
                            1f to Color.Black.copy(alpha = 0.66f)
                        )
                    }
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: minimal chevron down
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { onTap(); onMinimize() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize",
                        tint = whiteInk.copy(alpha = 0.88f),
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            if (hasCanvasVideo) {
                Spacer(Modifier.weight(1.85f))
            } else {
                Spacer(Modifier.weight(0.55f))

                // Centered Floating Rounded Artwork (Apple Music breathing scale)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .aspectRatio(1f)
                        .scale(artScale)
                        .shadow(
                            elevation = if (playback.isPlaying) 28.dp else 10.dp,
                            shape = RoundedCornerShape(20.dp),
                            ambientColor = Color.Black.copy(alpha = 0.55f),
                            spotColor = Color.Black.copy(alpha = 0.6f)
                        )
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    MonochromeArtwork(
                        albumId = song?.albumId ?: 0L,
                        customUri = deezerArt,
                        grayscale = grayscaleArtwork,
                        seed = (song?.id ?: 0L).toInt(),
                        cornerRadius = 20.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.weight(0.65f))
            }

            // Metadata Row (Left) + Frosted Glass Star & More Pills (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song?.title ?: "Nothing playing",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = whiteInk,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = song?.artist ?: "Monotone",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onTap(); onOpenArtist() }
                    )
                }
                Spacer(Modifier.width(12.dp))
                val isFav = song?.isFavorite == true
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isFav) Color.White.copy(alpha = 0.28f) else glassPillFill)
                        .border(0.6.dp, glassPillBorder, CircleShape)
                        .clickable { onTap(); onToggleFavorite() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Favorite",
                        tint = whiteInk,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(glassPillFill)
                        .border(0.6.dp, glassPillBorder, CircleShape)
                        .clickable { onTap(); onOpenMenu() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "More options",
                        tint = whiteInk,
                        modifier = Modifier.size(19.dp)
                    )
                    menuContent()
                }
            }

            Spacer(Modifier.height(22.dp))

            // Sleek Expanding Glass Progress Bar + Timestamps
            GlassSliderBar(
                value = displayedProgress,
                isInteracting = isScrubbing,
                onStart = { isScrubbing = true },
                onChange = { scrubProgress = it },
                onEnd = { finalFrac ->
                    isScrubbing = false
                    onSeekTo((finalFrac * durationMs).toLong())
                }
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDuration(shownPosMs),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = mutedInk
                )
                if (formatLabel.isNotEmpty()) {
                    Text(
                        text = formatLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = mutedInk.copy(alpha = 0.72f),
                        letterSpacing = 0.6.sp
                    )
                }
                Text(
                    text = "-${formatDuration(remainingMs)}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = mutedInk
                )
            }

            Spacer(Modifier.height(22.dp))

            // Primary Floating Transport Row (Shuffle, Previous, Play/Pause, Next, Loop)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val shuffleOn = playback.normalShuffle
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (shuffleOn) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                        .clickable { onTap(); onToggleNormalShuffle() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleOn) whiteInk else mutedInk,
                        modifier = Modifier.size(21.dp)
                    )
                }

                GlassPressIconButton(onClick = { onTap(); onPrevious() }) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = "Previous",
                        tint = whiteInk,
                        modifier = Modifier.size(40.dp)
                    )
                }

                GlassPressIconButton(onClick = { onTap(); onTogglePlayPause() }) {
                    AnimatedContent(
                        targetState = playback.isPlaying,
                        transitionSpec = {
                            (fadeIn(tween(160)) + scaleIn(initialScale = 0.85f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.85f))
                        },
                        label = "glass_play_icon"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "Pause" else "Play",
                            tint = whiteInk,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }

                GlassPressIconButton(onClick = { onTap(); onNext() }) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "Next",
                        tint = whiteInk,
                        modifier = Modifier.size(40.dp)
                    )
                }

                val repeatOn = playback.repeatState != RepeatState.OFF
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (repeatOn) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                        .clickable { onTap(); onCycleRepeat() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.repeatState == RepeatState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Loop",
                        tint = if (repeatOn) whiteInk else mutedInk,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Real Android Media Volume Glass Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (volumeFrac <= 0.01f) Icons.AutoMirrored.Rounded.VolumeMute else Icons.AutoMirrored.Rounded.VolumeDown,
                    contentDescription = "Volume down",
                    tint = mutedInk,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    GlassSliderBar(
                        value = volumeFrac,
                        isInteracting = isAdjustingVolume,
                        onStart = { isAdjustingVolume = true },
                        onChange = { frac ->
                            volumeFrac = frac
                            val target = (frac * maxVolume).roundToInt().coerceIn(0, maxVolume)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                        },
                        onEnd = { isAdjustingVolume = false }
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Volume up",
                    tint = mutedInk,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(Modifier.height(22.dp))

            // Minimal Bottom 3-Icon Dock (Lyrics, Queue, Smart Shuffle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onTap(); onOpenLyrics() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatQuote,
                        contentDescription = "Lyrics",
                        tint = whiteInk.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onTap(); onOpenQueue() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        tint = whiteInk.copy(alpha = 0.85f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                val smartOn = playback.smartShuffle
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (smartOn) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { onTap(); onToggleSmartShuffle() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Smart Shuffle",
                        tint = if (smartOn) whiteInk else whiteInk.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun GlassSliderBar(
    value: Float,
    isInteracting: Boolean,
    onStart: () -> Unit,
    onChange: (Float) -> Unit,
    onEnd: (Float) -> Unit
) {
    val barHeight by animateDpAsState(
        targetValue = if (isInteracting) 10.dp else 5.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "glass_bar_h"
    )
    var latest by remember { mutableFloatStateOf(value) }
    latest = value

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onStart()
                    onChange(f)
                    onEnd(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        onStart()
                        val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latest = f
                        onChange(f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latest = f
                        onChange(f)
                    },
                    onDragEnd = { onEnd(latest) },
                    onDragCancel = { onEnd(latest) }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(value.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isInteracting) 0.96f else 0.78f))
            )
        }
    }
}

@Composable
private fun GlassPressIconButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "glass_btn_scale"
    )
    Box(
        modifier = Modifier
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
