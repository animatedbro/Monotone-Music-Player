package com.nothing.music.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.playback.PlaybackUiState
import com.nothing.music.playback.RepeatState
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private data class PixelPalette(
    val bg: Color,
    val chip: Color,
    val ink: Color
)

private data class PixelLyricLine(
    val timeMs: Long,
    val text: String
)

private val LRC_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

private fun parsePixelLyrics(entity: LyricsCacheEntity?): Pair<List<PixelLyricLine>, Boolean> {
    if (entity == null) return emptyList<PixelLyricLine>() to false
    val synced = entity.syncedLrc
    if (!synced.isNullOrBlank()) {
        val parsed = synced.lineSequence().mapNotNull { raw ->
            val m = LRC_REGEX.matchEntire(raw.trim()) ?: return@mapNotNull null
            val min = m.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val sec = m.groupValues[2].toLongOrNull() ?: return@mapNotNull null
            val fracRaw = m.groupValues[3]
            val ms = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val line = m.groupValues[4].trim()
            if (line.isEmpty()) null else PixelLyricLine(min * 60_000L + sec * 1_000L + ms, line)
        }.sortedBy { it.timeMs }.toList()
        if (parsed.isNotEmpty()) return parsed to true
    }
    val plain = entity.plainLyrics
    if (!plain.isNullOrBlank()) {
        val lines = plain.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, line -> PixelLyricLine(idx.toLong(), line) }
            .toList()
        if (lines.isNotEmpty()) return lines to false
    }
    return emptyList<PixelLyricLine>() to false
}

private fun derivePixelPalette(source: Color): PixelPalette {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV(
        (source.red * 255).toInt().coerceIn(0, 255),
        (source.green * 255).toInt().coerceIn(0, 255),
        (source.blue * 255).toInt().coerceIn(0, 255),
        hsv
    )
    val hue = if (hsv[1] < 0.08f) 20f else hsv[0] // Warm peach default for monochrome covers
    val bgSat = if (hsv[1] < 0.08f) 0.28f else hsv[1].coerceIn(0.24f, 0.36f)
    val bg = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, bgSat, 0.96f)))
    val chip = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, (bgSat + 0.08f).coerceAtMost(0.46f), 0.87f)))
    val ink = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, (bgSat + 0.36f).coerceIn(0.58f, 0.82f), 0.27f)))
    return PixelPalette(bg = bg, chip = chip, ink = ink)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PixelNowPlayingView(
    song: SongEntity?,
    playback: PlaybackUiState,
    deezerArt: String?,
    fallbackTone: Color,
    grayscaleArtwork: Boolean,
    reducedMotion: Boolean,
    lyrics: LyricsCacheEntity? = null,
    qualityBadge: String? = null,
    onTap: () -> Unit,
    onMinimize: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMenu: () -> Unit,
    onCycleRepeat: () -> Unit = {},
    onToggleNormalShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    menuContent: @Composable () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val targetPalette = remember(fallbackTone) { derivePixelPalette(fallbackTone) }
    val bgColor by animateColorAsState(
        targetValue = targetPalette.bg,
        animationSpec = tween(if (reducedMotion) 0 else 420, easing = FastOutSlowInEasing),
        label = "pixel_bg"
    )
    val chipColor by animateColorAsState(
        targetValue = targetPalette.chip,
        animationSpec = tween(if (reducedMotion) 0 else 420, easing = FastOutSlowInEasing),
        label = "pixel_chip"
    )
    val inkColor by animateColorAsState(
        targetValue = targetPalette.ink,
        animationSpec = tween(if (reducedMotion) 0 else 420, easing = FastOutSlowInEasing),
        label = "pixel_ink"
    )

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = if (dragOffsetY == 0f) spring(dampingRatio = 0.82f, stiffness = 360f) else tween(0),
        label = "pixel_drag_y"
    )

    val artScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "pixel_art_scale"
    )

    val durationMs = playback.durationMs.coerceAtLeast(1L)
    val liveProgress = (playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(liveProgress) }
    LaunchedEffect(liveProgress, isScrubbing) {
        if (!isScrubbing) scrubProgress = liveProgress
    }

    var showLandscapeLyrics by remember(song?.id) { mutableStateOf(false) }
    val shuffleActive = playback.normalShuffle || playback.smartShuffle
    val displayedBadge = qualityBadge?.takeIf { it.isNotBlank() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, animatedDragY.roundToInt().coerceAtLeast(0)) }
            .background(bgColor)
            .pointerInput(isLandscape) {
                if (!isLandscape) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, dragAmount ->
                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                        },
                        onDragEnd = {
                            if (dragOffsetY > 180f) {
                                onTap()
                                onMinimize()
                            }
                            dragOffsetY = 0f
                        },
                        onDragCancel = { dragOffsetY = 0f }
                    )
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AnimatedContent(
            targetState = isLandscape,
            transitionSpec = {
                fadeIn(tween(if (reducedMotion) 0 else 260)) togetherWith
                    fadeOut(tween(if (reducedMotion) 0 else 180))
            },
            label = "pixel_orientation_switch"
        ) { landscape ->
            if (landscape) {
                // ===== LANDSCAPE 2-COLUMN SPLIT LAYOUT (matches reference video 0:06-0:30) =====
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left pane: circular back button + Album Art OR inline synced Lyrics
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            PixelBackButton(chipColor = chipColor, inkColor = inkColor) {
                                onTap(); onMinimize()
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = showLandscapeLyrics,
                                transitionSpec = {
                                    (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f)) togetherWith
                                        (fadeOut(tween(180)) + scaleOut(targetScale = 0.96f))
                                },
                                label = "pixel_landscape_left_pane"
                            ) { showingLyrics ->
                                if (showingLyrics) {
                                    PixelInlineLyricsPane(
                                        lyrics = lyrics,
                                        positionMs = playback.positionMs,
                                        inkColor = inkColor,
                                        onSeekTo = onSeekTo,
                                        onOpenFullLyrics = onOpenLyrics
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight(0.94f)
                                            .aspectRatio(1f)
                                            .scale(artScale)
                                            .shadow(
                                                elevation = if (playback.isPlaying) 14.dp else 6.dp,
                                                shape = RoundedCornerShape(28.dp),
                                                ambientColor = inkColor.copy(alpha = 0.25f),
                                                spotColor = inkColor.copy(alpha = 0.28f)
                                            )
                                            .clip(RoundedCornerShape(28.dp))
                                            .background(chipColor)
                                            .clickable { showLandscapeLyrics = true }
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
                            }
                        }
                    }

                    // Right pane: Title + Badge, Hero Controls, Wavy Seekbar, 5-button Pill Dock
                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                            .padding(end = 6.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song?.title ?: "Nothing playing",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = inkColor,
                                    maxLines = 1,
                                    modifier = Modifier.basicMarquee()
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = song?.artist ?: "Monotone",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = inkColor.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { onTap(); onOpenArtist() }
                                )
                            }
                            if (displayedBadge != null) {
                                Spacer(Modifier.width(12.dp))
                                PixelQualityBadge(label = displayedBadge, inkColor = inkColor)
                            }
                        }

                        Spacer(Modifier.height(22.dp))

                        PixelPlayAndNextRow(
                            isPlaying = playback.isPlaying,
                            bgColor = bgColor,
                            chipColor = chipColor,
                            inkColor = inkColor,
                            height = 60.dp,
                            onTogglePlayPause = { onTap(); onTogglePlayPause() },
                            onNext = { onTap(); onNext() }
                        )

                        Spacer(Modifier.height(14.dp))

                        PixelPrevAndSeekRow(
                            positionMs = if (isScrubbing) (scrubProgress * durationMs).toLong() else playback.positionMs,
                            durationMs = durationMs,
                            progress = if (isScrubbing) scrubProgress else liveProgress,
                            isPlaying = playback.isPlaying && !reducedMotion,
                            chipColor = chipColor,
                            inkColor = inkColor,
                            prevSize = 54.dp,
                            onPrevious = { onTap(); onPrevious() },
                            onScrubStart = { isScrubbing = true },
                            onScrubChange = { scrubProgress = it },
                            onScrubEnd = { finalFrac ->
                                isScrubbing = false
                                onSeekTo((finalFrac * durationMs).toLong())
                            }
                        )

                        Spacer(Modifier.height(20.dp))

                        PixelBottomActionDock(
                            repeatState = playback.repeatState,
                            shuffleActive = shuffleActive,
                            lyricsActive = showLandscapeLyrics,
                            bgColor = bgColor,
                            chipColor = chipColor,
                            inkColor = inkColor,
                            height = 50.dp,
                            onLyrics = {
                                onTap()
                                showLandscapeLyrics = !showLandscapeLyrics
                            },
                            onCycleRepeat = { onTap(); onCycleRepeat() },
                            onShuffle = { onTap(); onToggleNormalShuffle() },
                            onQueue = { onTap(); onOpenQueue() },
                            onMore = { onTap(); onOpenMenu() },
                            menuContent = menuContent
                        )
                    }
                }
            } else {
                // ===== PORTRAIT LAYOUT (matches reference video 0:02-0:04, 0:11-0:14, 0:32) =====
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelBackButton(chipColor = chipColor, inkColor = inkColor) {
                            onTap(); onMinimize()
                        }
                        if (displayedBadge != null) {
                            PixelQualityBadge(label = displayedBadge, inkColor = inkColor)
                        }
                    }

                    Spacer(Modifier.weight(0.55f))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.79f)
                            .aspectRatio(1f)
                            .scale(artScale)
                            .shadow(
                                elevation = if (playback.isPlaying) 14.dp else 6.dp,
                                shape = RoundedCornerShape(30.dp),
                                ambientColor = inkColor.copy(alpha = 0.25f),
                                spotColor = inkColor.copy(alpha = 0.28f)
                            )
                            .clip(RoundedCornerShape(30.dp))
                            .background(chipColor)
                    ) {
                        MonochromeArtwork(
                            albumId = song?.albumId ?: 0L,
                            customUri = deezerArt,
                            grayscale = grayscaleArtwork,
                            seed = (song?.id ?: 0L).toInt(),
                            cornerRadius = 30.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(Modifier.weight(0.65f))

                    Text(
                        text = song?.title ?: "Nothing playing",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = inkColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .basicMarquee()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = song?.artist ?: "Monotone",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = inkColor.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clickable { onTap(); onOpenArtist() }
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                    )

                    Spacer(Modifier.height(26.dp))

                    PixelPlayAndNextRow(
                        isPlaying = playback.isPlaying,
                        bgColor = bgColor,
                        chipColor = chipColor,
                        inkColor = inkColor,
                        height = 66.dp,
                        onTogglePlayPause = { onTap(); onTogglePlayPause() },
                        onNext = { onTap(); onNext() }
                    )

                    Spacer(Modifier.height(16.dp))

                    PixelPrevAndSeekRow(
                        positionMs = if (isScrubbing) (scrubProgress * durationMs).toLong() else playback.positionMs,
                        durationMs = durationMs,
                        progress = if (isScrubbing) scrubProgress else liveProgress,
                        isPlaying = playback.isPlaying && !reducedMotion,
                        chipColor = chipColor,
                        inkColor = inkColor,
                        prevSize = 58.dp,
                        onPrevious = { onTap(); onPrevious() },
                        onScrubStart = { isScrubbing = true },
                        onScrubChange = { scrubProgress = it },
                        onScrubEnd = { finalFrac ->
                            isScrubbing = false
                            onSeekTo((finalFrac * durationMs).toLong())
                        }
                    )

                    Spacer(Modifier.height(24.dp))

                    PixelBottomActionDock(
                        repeatState = playback.repeatState,
                        shuffleActive = shuffleActive,
                        lyricsActive = false,
                        bgColor = bgColor,
                        chipColor = chipColor,
                        inkColor = inkColor,
                        height = 52.dp,
                        onLyrics = { onTap(); onOpenLyrics() },
                        onCycleRepeat = { onTap(); onCycleRepeat() },
                        onShuffle = { onTap(); onToggleNormalShuffle() },
                        onQueue = { onTap(); onOpenQueue() },
                        onMore = { onTap(); onOpenMenu() },
                        menuContent = menuContent
                    )

                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun PixelBackButton(
    chipColor: Color,
    inkColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(chipColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = inkColor,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun PixelQualityBadge(
    label: String,
    inkColor: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .border(1.5.dp, inkColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = inkColor,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun PixelPlayAndNextRow(
    isPlaying: Boolean,
    bgColor: Color,
    chipColor: Color,
    inkColor: Color,
    height: Dp,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pixel_play_scale"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(height)
                .scale(playScale)
                .clip(CircleShape)
                .background(inkColor)
                .clickable(
                    interactionSource = playInteraction,
                    indication = null,
                    onClick = onTogglePlayPause
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f)) togetherWith
                        (fadeOut(tween(140)) + scaleOut(targetScale = 0.92f))
                },
                label = "pixel_play_label"
            ) { playing ->
                Text(
                    text = if (playing) "Pause" else "Play",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = bgColor,
                    letterSpacing = (-0.2).sp
                )
            }
        }

        Box(
            modifier = Modifier
                .size(height)
                .clip(CircleShape)
                .background(chipColor)
                .clickable(onClick = onNext),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = inkColor,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun PixelPrevAndSeekRow(
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    isPlaying: Boolean,
    chipColor: Color,
    inkColor: Color,
    prevSize: Dp,
    onPrevious: () -> Unit,
    onScrubStart: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(prevSize)
                .clip(CircleShape)
                .background(chipColor)
                .clickable(onClick = onPrevious),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = inkColor,
                modifier = Modifier.size(26.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            PixelWavySeekbar(
                progress = progress,
                isPlaying = isPlaying,
                activeColor = inkColor,
                inactiveColor = inkColor.copy(alpha = 0.24f),
                onScrubStart = onScrubStart,
                onScrubChange = onScrubChange,
                onScrubEnd = onScrubEnd
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(positionMs),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = inkColor.copy(alpha = 0.72f)
                )
                Text(
                    text = formatDuration(durationMs),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = inkColor.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@Composable
private fun PixelBottomActionDock(
    repeatState: RepeatState,
    shuffleActive: Boolean,
    lyricsActive: Boolean,
    bgColor: Color,
    chipColor: Color,
    inkColor: Color,
    height: Dp,
    onLyrics: () -> Unit,
    onCycleRepeat: () -> Unit,
    onShuffle: () -> Unit,
    onQueue: () -> Unit,
    onMore: () -> Unit,
    menuContent: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DockActionButton(
            icon = Icons.Rounded.Lyrics,
            contentDescription = "Lyrics",
            bg = if (lyricsActive) inkColor else chipColor,
            tint = if (lyricsActive) bgColor else inkColor,
            shape = RoundedCornerShape(
                topStart = 26.dp, bottomStart = 26.dp,
                topEnd = 10.dp, bottomEnd = 10.dp
            ),
            modifier = Modifier.weight(1f).fillMaxHeight(),
            onClick = onLyrics
        )
        val repeatActive = repeatState != RepeatState.OFF
        DockActionButton(
            icon = if (repeatState == RepeatState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = "Loop",
            bg = if (repeatActive) inkColor else chipColor,
            tint = if (repeatActive) bgColor else inkColor,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).fillMaxHeight(),
            onClick = onCycleRepeat
        )
        DockActionButton(
            icon = Icons.Rounded.Shuffle,
            contentDescription = "Shuffle",
            bg = if (shuffleActive) inkColor else chipColor,
            tint = if (shuffleActive) bgColor else inkColor,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).fillMaxHeight(),
            onClick = onShuffle
        )
        DockActionButton(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = "Queue",
            bg = chipColor,
            tint = inkColor,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).fillMaxHeight(),
            onClick = onQueue
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(
                    RoundedCornerShape(
                        topStart = 10.dp, bottomStart = 10.dp,
                        topEnd = 26.dp, bottomEnd = 26.dp
                    )
                )
                .background(chipColor)
                .clickable(onClick = onMore),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More options",
                tint = inkColor,
                modifier = Modifier.size(21.dp)
            )
            menuContent()
        }
    }
}

@Composable
private fun PixelInlineLyricsPane(
    lyrics: LyricsCacheEntity?,
    positionMs: Long,
    inkColor: Color,
    onSeekTo: (Long) -> Unit,
    onOpenFullLyrics: () -> Unit
) {
    val (lines, isSynced) = remember(lyrics) { parsePixelLyrics(lyrics) }
    val activeIdx = remember(lines, isSynced, positionMs) {
        if (!isSynced || lines.isEmpty()) -1
        else lines.indexOfLast { it.timeMs <= positionMs + 150L }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx) {
        if (isSynced && activeIdx >= 0) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    if (lines.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable { onOpenFullLyrics() }
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "No lyrics yet",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = inkColor
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tap to fetch or open lyrics",
                fontSize = 13.sp,
                color = inkColor.copy(alpha = 0.65f)
            )
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 28.dp, horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(lines, key = { idx, line -> "${idx}_${line.timeMs}" }) { idx, line ->
                val isCurrent = isSynced && idx == activeIdx
                val color by animateColorAsState(
                    targetValue = if (!isSynced || isCurrent) inkColor else inkColor.copy(alpha = 0.42f),
                    animationSpec = tween(220),
                    label = "pixel_lyric_color"
                )
                Text(
                    text = line.text,
                    fontSize = if (isCurrent) 20.sp else 17.sp,
                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = color,
                    lineHeight = 26.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (isSynced) onSeekTo(line.timeMs) else onOpenFullLyrics()
                        }
                )
            }
        }
    }
}

@Composable
private fun DockActionButton(
    icon: ImageVector,
    contentDescription: String,
    bg: Color,
    tint: Color,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val animBg by animateColorAsState(bg, tween(200), label = "dock_bg")
    val animTint by animateColorAsState(tint, tween(200), label = "dock_tint")
    Box(
        modifier = modifier
            .clip(shape)
            .background(animBg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = animTint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun PixelWavySeekbar(
    progress: Float,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onScrubStart: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit
) {
    val waveAmp by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "pixel_wave_amp"
    )
    val phaseTransition = rememberInfiniteTransition(label = "pixel_wave_phase")
    val phase by phaseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing)
        ),
        label = "phase"
    )

    var latestProgress by remember { mutableFloatStateOf(progress) }
    latestProgress = progress

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onScrubStart()
                    onScrubChange(frac)
                    onScrubEnd(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        onScrubStart()
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestProgress = frac
                        onScrubChange(frac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestProgress = frac
                        onScrubChange(frac)
                    },
                    onDragEnd = { onScrubEnd(latestProgress) },
                    onDragCancel = { onScrubEnd(latestProgress) }
                )
            }
    ) {
        val midY = size.height / 2f
        val thumbRadius = 7.dp.toPx()
        val startX = 4.dp.toPx()
        val endX = size.width - 4.dp.toPx()
        val trackW = (endX - startX).coerceAtLeast(1f)
        val thumbX = startX + trackW * progress.coerceIn(0f, 1f)
        val strokeW = 3.5.dp.toPx()

        if (thumbX < endX) {
            drawLine(
                color = inactiveColor,
                start = Offset(thumbX, midY),
                end = Offset(endX, midY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        if (thumbX > startX) {
            val amplitude = 4.dp.toPx() * waveAmp
            val wavelength = 30.dp.toPx()
            val path = Path()
            val step = 3.dp.toPx()
            var x = startX
            val firstY = midY + amplitude * sin((x / wavelength) * 2.0 * PI - phase).toFloat()
            path.moveTo(x, firstY)
            while (x < thumbX) {
                x = (x + step).coerceAtMost(thumbX)
                val distToThumb = (thumbX - x).coerceAtLeast(0f)
                val taper = (distToThumb / 14.dp.toPx()).coerceIn(0f, 1f)
                val y = midY + amplitude * taper * sin((x / wavelength) * 2.0 * PI - phase).toFloat()
                path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        drawCircle(
            color = activeColor,
            radius = thumbRadius,
            center = Offset(thumbX, midY)
        )
    }
}
