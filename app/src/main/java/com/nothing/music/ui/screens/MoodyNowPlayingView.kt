package com.nothing.music.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.lyrics.LyricLine
import com.nothing.music.playback.PlaybackUiState
import com.nothing.music.playback.RepeatState
import com.nothing.music.ui.components.CanvasVideoBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import kotlin.math.roundToInt

private val MoodyEmeraldAccent = Color(0xFF1ED760)

/**
 * Moody Now Playing view:
 * Deep adaptive album-tinted plum/midnight gradient, centered Music | Lyrics pill,
 * crisp square artwork (with optional Canvas video loop), bold marquee metadata,
 * emerald-green active scrubbing & Shuffle/Repeat indicators, large white Play/Pause circle,
 * and a clean 4-icon Monotone utility dock.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MoodyNowPlayingView(
    song: SongEntity?,
    playback: PlaybackUiState,
    deezerArt: String?,
    topTone: Color,
    bottomTone: Color,
    grayscaleArtwork: Boolean,
    reducedMotion: Boolean,
    lyrics: List<LyricLine> = emptyList(),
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
    onToggleSmartShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeekTo: (Long) -> Unit,
    menuContent: @Composable () -> Unit
) {
    // Rich dark moody blend derived from the track's palette
    val moodyTopTarget = remember(topTone) {
        Color(
            red = (topTone.red * 0.62f + 0.14f).coerceIn(0f, 1f),
            green = (topTone.green * 0.50f + 0.08f).coerceIn(0f, 1f),
            blue = (topTone.blue * 0.66f + 0.18f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
    val moodyMidTarget = remember(bottomTone) {
        Color(
            red = (bottomTone.red * 0.34f + 0.07f).coerceIn(0f, 1f),
            green = (bottomTone.green * 0.28f + 0.05f).coerceIn(0f, 1f),
            blue = (bottomTone.blue * 0.38f + 0.10f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
    val bgTop by animateColorAsState(
        targetValue = moodyTopTarget,
        animationSpec = tween(if (reducedMotion) 0 else 550, easing = FastOutSlowInEasing),
        label = "moody_bg_top"
    )
    val bgMid by animateColorAsState(
        targetValue = moodyMidTarget,
        animationSpec = tween(if (reducedMotion) 0 else 550, easing = FastOutSlowInEasing),
        label = "moody_bg_mid"
    )
    val bgBottom = Color(0xFF120D1A)

    var showInlineLyrics by remember(song?.id) { mutableStateOf(false) }

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = if (dragOffsetY == 0f) spring(dampingRatio = 0.85f, stiffness = 360f) else tween(0),
        label = "moody_drag_y"
    )

    val artScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else 0.965f,
        animationSpec = if (reducedMotion) tween(100) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "moody_art_scale"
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
    val whiteInk = Color.White
    val mutedInk = Color.White.copy(alpha = 0.68f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, animatedDragY.roundToInt().coerceAtLeast(0)) }
            .background(
                Brush.verticalGradient(
                    0.0f to bgTop,
                    0.48f to bgMid,
                    1.0f to bgBottom
                )
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        if (!showInlineLyrics) {
                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                        }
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
        // Optional full-bleed Canvas video backdrop behind the moody veil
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
                            0.0f to Color.Black.copy(alpha = 0.36f),
                            0.25f to Color.Black.copy(alpha = 0.14f),
                            0.54f to Color.Black.copy(alpha = 0.34f),
                            0.82f to Color.Black.copy(alpha = 0.68f),
                            1.0f to Color.Black.copy(alpha = 0.84f)
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: minimize chevron, centered Music | Lyrics pill, overflow menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                        tint = whiteInk.copy(alpha = 0.86f),
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Centered 2-segment toggle pill matching the video's top pill layout
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MoodyPillSegment(
                        icon = Icons.Rounded.MusicNote,
                        contentDescription = "Artwork",
                        selected = !showInlineLyrics,
                        onClick = { onTap(); showInlineLyrics = false }
                    )
                    MoodyPillSegment(
                        icon = Icons.Rounded.FormatQuote,
                        contentDescription = "Lyrics",
                        selected = showInlineLyrics,
                        onClick = { onTap(); showInlineLyrics = true }
                    )
                }

                Box {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onTap(); onOpenMenu() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = whiteInk.copy(alpha = 0.86f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    menuContent()
                }
            }

            Spacer(Modifier.weight(0.55f))

            // Center Stage: Crisp Square Artwork or Inline Synced Lyrics
            AnimatedContent(
                targetState = showInlineLyrics,
                transitionSpec = {
                    (fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.96f)) togetherWith
                        (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.96f))
                },
                label = "moody_center_stage"
            ) { showingLyrics ->
                if (showingLyrics) {
                    MoodyInlineLyricsCard(
                        lyrics = lyrics,
                        positionMs = playback.positionMs,
                        onSeekTo = onSeekTo,
                        onOpenFullLyrics = onOpenLyrics,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                    )
                } else if (hasCanvasVideo) {
                    // Let full-bleed Canvas video shine cleanly without blocking it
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
                                elevation = 24.dp,
                                shape = RoundedCornerShape(14.dp),
                                ambientColor = Color.Black.copy(alpha = 0.6f),
                                spotColor = Color.Black.copy(alpha = 0.65f)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                    ) {
                        MonochromeArtwork(
                            albumId = song?.albumId ?: 0L,
                            customUri = deezerArt,
                            grayscale = grayscaleArtwork,
                            seed = (song?.id ?: 0L).toInt(),
                            cornerRadius = 14.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            Spacer(Modifier.weight(0.60f))

            // Metadata Row: Marquee Title & Artist + Right Favorite Toggle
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
                        fontSize = 15.sp,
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
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { onTap(); onToggleFavorite() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFav) "Remove favorite" else "Favorite",
                        tint = if (isFav) MoodyEmeraldAccent else whiteInk.copy(alpha = 0.88f),
                        modifier = Modifier.size(25.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Interactive Seekbar (smoothly turns emerald green & thickens when scrubbing!)
            val barColor by animateColorAsState(
                targetValue = if (isScrubbing) MoodyEmeraldAccent else Color.White,
                animationSpec = tween(160),
                label = "moody_seek_color"
            )
            val barHeight by animateDpAsState(
                targetValue = if (isScrubbing) 5.5.dp else 3.5.dp,
                animationSpec = tween(160),
                label = "moody_seek_height"
            )
            val thumbSize by animateDpAsState(
                targetValue = if (isScrubbing) 15.dp else 12.dp,
                animationSpec = tween(160),
                label = "moody_thumb_size"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(durationMs) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            scrubProgress = frac
                            onSeekTo((frac * durationMs).toLong())
                        }
                    }
                    .pointerInput(durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isScrubbing = true
                                scrubProgress = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                scrubProgress = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                onSeekTo((scrubProgress * durationMs).toLong())
                                isScrubbing = false
                            },
                            onDragCancel = { isScrubbing = false }
                        )
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                // Track rail
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(displayedProgress)
                            .height(barHeight)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
                // Crisp thumb
                Box(
                    modifier = Modifier
                        .fillMaxWidth(displayedProgress)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(thumbSize)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(shownPosMs),
                    fontSize = 11.sp,
                    color = if (isScrubbing) MoodyEmeraldAccent else mutedInk,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = formatDuration(durationMs),
                    fontSize = 11.sp,
                    color = mutedInk,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(14.dp))

            // Main 5-Control Transport Row
            val playInteraction = remember { MutableInteractionSource() }
            val isPlayPressed by playInteraction.collectIsPressedAsState()
            val playScale by animateFloatAsState(
                targetValue = if (isPlayPressed) 0.90f else 1f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
                label = "moody_play_scale"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Shuffle with emerald active dot
                MoodyTransportToggleIcon(
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    active = playback.normalShuffleEnabled,
                    onClick = { onTap(); onToggleNormalShuffle() }
                )

                // Previous
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onTap(); onPrevious() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = whiteInk,
                        modifier = Modifier.size(36.dp)
                    )
                }

                // Large White Circular Play / Pause
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .scale(playScale)
                        .clip(CircleShape)
                        .background(Color.White)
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
                        label = "moody_play_icon"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "Pause" else "Play",
                            tint = Color(0xFF14101B),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                // Next
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onTap(); onNext() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = whiteInk,
                        modifier = Modifier.size(36.dp)
                    )
                }

                // Repeat / Loop with emerald active dot
                MoodyTransportToggleIcon(
                    icon = if (playback.repeatState == RepeatState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    active = playback.repeatState != RepeatState.OFF,
                    onClick = { onTap(); onCycleRepeat() }
                )
            }

            Spacer(Modifier.height(22.dp))

            // Minimal 4-Icon Bottom Utility Row (Monotone Immersive/Pixel controls only)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MoodyUtilityIcon(
                    icon = Icons.Rounded.FormatQuote,
                    contentDescription = "Lyrics",
                    active = showInlineLyrics,
                    onClick = { onTap(); onOpenLyrics() }
                )
                MoodyUtilityIcon(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Queue",
                    active = false,
                    onClick = { onTap(); onOpenQueue() }
                )
                MoodyUtilityIcon(
                    icon = Icons.Rounded.AutoAwesome,
                    contentDescription = "Smart Shuffle",
                    active = playback.smartShuffleEnabled,
                    onClick = { onTap(); onToggleSmartShuffle() }
                )
                MoodyUtilityIcon(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = "Add to playlist",
                    active = false,
                    onClick = { onTap(); onOpenAddToPlaylist() }
                )
            }
        }
    }
}

@Composable
private fun MoodyPillSegment(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(180),
        label = "moody_pill_seg"
    )
    Box(
        modifier = Modifier
            .width(48.dp)
            .height(30.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun MoodyTransportToggleIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val tint by animateColorAsState(
        targetValue = if (active) MoodyEmeraldAccent else Color.White.copy(alpha = 0.86f),
        animationSpec = tween(180),
        label = "moody_toggle_tint"
    )
    Column(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (active) MoodyEmeraldAccent else Color.Transparent)
        )
    }
}

@Composable
private fun MoodyUtilityIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) MoodyEmeraldAccent else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun MoodyInlineLyricsCard(
    lyrics: List<LyricLine>,
    positionMs: Long,
    onSeekTo: (Long) -> Unit,
    onOpenFullLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeIdx = remember(lyrics, positionMs) {
        val idx = lyrics.indexOfLast { it.timestampMs <= positionMs }
        idx.coerceAtLeast(0)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIdx) {
        if (lyrics.isNotEmpty()) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .border(0.6.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
            .clickable { if (lyrics.isEmpty()) onOpenFullLyrics() }
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        if (lyrics.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No synced lyrics yet",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tap to open Lyrics editor",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.56f)
                )
            }
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(lyrics) { idx, line ->
                    val isCurrent = idx == activeIdx
                    Text(
                        text = line.text.ifBlank { "♪" },
                        fontSize = if (isCurrent) 20.sp else 16.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.42f),
                        lineHeight = if (isCurrent) 26.sp else 22.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSeekTo(line.timestampMs) }
                    )
                }
            }
        }
    }
}
