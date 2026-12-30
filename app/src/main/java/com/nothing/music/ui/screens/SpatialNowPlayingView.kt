package com.nothing.music.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.lyrics.LrcParser
import com.nothing.music.playback.RepeatState
import com.nothing.music.playback.PlaybackUiState
import com.nothing.music.ui.components.CanvasVideoBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.theme.tactilePress
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.NothingRed
import com.nothing.music.ui.theme.SpaceMonoFont
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

private data class SpatialPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val pastelAccent: Color,
    val pillFill: Color
)

private fun deriveSpatialPalette(topTone: Color, bottomTone: Color): SpatialPalette {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(topTone.toArgb(), hsv)
    val hue = hsv[0]
    val sat = hsv[1].coerceIn(0.08f, 0.55f)

    val bgTop = Color(AndroidColor.HSVToColor(floatArrayOf(hue, (sat * 0.72f).coerceIn(0.08f, 0.42f), 0.22f)))
    val bgBottom = Color(AndroidColor.HSVToColor(floatArrayOf(hue, (sat * 0.65f).coerceIn(0.06f, 0.36f), 0.10f)))
    val pastel = Color(AndroidColor.HSVToColor(floatArrayOf(hue, (sat * 0.52f).coerceIn(0.12f, 0.34f), 0.94f)))
    val pillFill = Color.White.copy(alpha = 0.14f)

    return SpatialPalette(
        bgTop = bgTop,
        bgBottom = bgBottom,
        pastelAccent = pastel,
        pillFill = pillFill
    )
}

@Composable
fun SpatialNowPlayingView(
    song: SongEntity?,
    playback: PlaybackUiState,
    deezerArt: String?,
    topTone: Color,
    bottomTone: Color,
    grayscaleArtwork: Boolean,
    reducedMotion: Boolean,
    canvasVideoUri: String?,
    hasRawCanvasVideo: Boolean,
    lyrics: LyricsCacheEntity?,
    onTap: () -> Unit,
    onMinimize: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onAttachCanvasVideo: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleNormalShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onOpenMenu: () -> Unit,
    menuContent: @Composable () -> Unit
) {
    val rawPalette = remember(topTone, bottomTone) {
        deriveSpatialPalette(topTone, bottomTone)
    }
    val bgTop by animateColorAsState(
        targetValue = rawPalette.bgTop,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "spatialBgTop"
    )
    val bgBottom by animateColorAsState(
        targetValue = rawPalette.bgBottom,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "spatialBgBottom"
    )
    val pastelAccent by animateColorAsState(
        targetValue = rawPalette.pastelAccent,
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "spatialPastelAccent"
    )

    var showInlineQueue by remember { mutableStateOf(false) }
    var useVideoMode by remember(song?.id, hasRawCanvasVideo) { mutableStateOf(hasRawCanvasVideo && !canvasVideoUri.isNullOrBlank()) }
    var showTrackLoadRing by remember { mutableStateOf(false) }

    LaunchedEffect(song?.id) {
        if (song != null && !reducedMotion) {
            showTrackLoadRing = true
            delay(480L)
            showTrackLoadRing = false
        }
    }

    val artworkHeightFraction by animateFloatAsState(
        targetValue = if (showInlineQueue) 0.44f else 0.62f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "spatialArtworkHeight"
    )

    // Parse synced lyrics for the single-line inline preview above the title
    val parsedLines = remember(lyrics?.syncedLrc) {
        LrcParser.parse(lyrics?.syncedLrc)
    }
    val currentLyricText = remember(parsedLines, playback.positionMs) {
        if (parsedLines.isEmpty()) null
        else {
            val pos = playback.positionMs + 180L
            parsedLines.lastOrNull { it.timeMs <= pos }?.text?.trim()?.takeIf { it.isNotEmpty() }
        }
    }

    val queueListState = rememberLazyListState()
    LaunchedEffect(showInlineQueue, playback.currentIndex) {
        if (showInlineQueue && playback.currentIndex in playback.queue.indices) {
            queueListState.animateScrollToItem((playback.currentIndex - 1).coerceAtLeast(0))
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "spatialShimmer")
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerPhase"
    )
    val loadArcAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loadArcAngle"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to bgTop,
                    0.55f to bgTop,
                    1.0f to bgBottom
                )
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 32f) {
                        if (showInlineQueue) showInlineQueue = false
                        else onMinimize()
                    }
                }
            }
    ) {
        // Full-bleed edge-to-edge artwork or Canvas video loop with horizontal slide crossfade
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(artworkHeightFraction)
                .align(Alignment.TopCenter)
                .clipToBounds()
        ) {
            AnimatedContent(
                targetState = Triple(song?.id ?: -1L, song?.albumId ?: 0L, deezerArt),
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                    } else {
                        (slideInHorizontally(tween(380, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(340))) togetherWith
                            (slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 4 } + fadeOut(tween(260)))
                    }
                },
                label = "spatialArtworkTransition"
            ) { (targetSongId, targetAlbumId, targetArt) ->
                Box(modifier = Modifier.fillMaxSize()) {
                    MonochromeArtwork(
                        albumId = targetAlbumId,
                        customUri = targetArt,
                        grayscale = grayscaleArtwork,
                        seed = targetSongId.toInt(),
                        cornerRadius = 0.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (useVideoMode && !canvasVideoUri.isNullOrBlank() && targetSongId == (song?.id ?: -1L)) {
                        CanvasVideoBackground(
                            videoUri = canvasVideoUri,
                            isPlaying = playback.isPlaying,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Smooth feathered gradient scrim dissolving artwork seamlessly into tonal background
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.24f),
                            0.18f to Color.Transparent,
                            0.50f to Color.Transparent,
                            0.78f to bgTop.copy(alpha = 0.65f),
                            0.94f to bgTop.copy(alpha = 0.94f),
                            1.0f to bgTop
                        )
                    )
            )
        }

        // Foreground layout anchored cleanly below the artwork scrim
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp)
        ) {
            // Subtle floating minimize chevron on top-left
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.18f))
                        .tactilePress(pressedScale = 0.9f) { onTap(); onMinimize() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Minimize",
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Push controls beneath the hero artwork zone
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (showInlineQueue) 0.56f else 1f)
            )

            // Inline single-line synced lyric preview above title (hidden when inline queue is expanded)
            AnimatedVisibility(
                visible = !showInlineQueue,
                enter = fadeIn(tween(220)) + expandVertically(),
                exit = fadeOut(tween(150)) + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTap(); onOpenLyrics() }
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = currentLyricText,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                            } else {
                                (fadeIn(tween(280)) + slideInVertically { it / 3 }) togetherWith
                                    (fadeOut(tween(200)) + slideOutVertically { -it / 3 })
                            }
                        },
                        label = "spatialLyricPreview"
                    ) { line ->
                        if (line.isNullOrBlank()) {
                            SpatialPulsingDots(
                                color = Color.White.copy(alpha = 0.85f),
                                animate = !reducedMotion
                            )
                        } else {
                            Text(
                                text = line,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open Lyrics",
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Title, Artist + Favorite / More actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song?.title ?: "NO TRACK SELECTED",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            repeatDelayMillis = 2200,
                            velocity = 28.dp
                        )
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = song?.artist ?: "—",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            if (song != null && song.artist.isNotBlank()) {
                                onTap()
                                onOpenArtist(song.artist)
                            }
                        }
                    )
                }
                if (song != null) {
                    IconButton(
                        onClick = { onTap(); onToggleFavorite() },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (song.isFavorite) NothingRed else Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Box {
                    IconButton(
                        onClick = { onTap(); onOpenMenu() },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    menuContent()
                }
            }

            Spacer(Modifier.height(14.dp))

            // Shimmering Sparkle Seekbar + Timestamps
            val progress = if (playback.durationMs > 0L) {
                (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f

            SpatialSparkleSeekbar(
                progress = progress,
                accentColor = pastelAccent,
                shimmerPhase = if (reducedMotion || !playback.isPlaying) 0.5f else shimmerPhase,
                onSeekFraction = { frac ->
                    if (playback.durationMs > 0L) {
                        onSeekTo((frac * playback.durationMs).toLong())
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDuration(playback.positionMs),
                    fontFamily = SpaceMonoFont,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.65f)
                )
                Text(
                    text = formatDuration(playback.durationMs),
                    fontFamily = SpaceMonoFont,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.65f)
                )
            }

            Spacer(Modifier.height(16.dp))

            // Centered Spatial Transport Row: Shuffle | [ Prev  (Play/Pause)  Next ] | Repeat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onTap(); onToggleNormalShuffle() },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playback.normalShuffle) pastelAccent else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Translucent Pill Container housing Prev / Play-Pause / Next
                Row(
                    modifier = Modifier
                        .height(72.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(rawPalette.pillFill)
                        .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(36.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = { onTap(); onPrevious() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    // Pastel circular Play/Pause button with track-switch loading ring
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(pastelAccent)
                            .tactilePress(pressedScale = 0.92f) { onTap(); onTogglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (showTrackLoadRing) {
                            Canvas(modifier = Modifier.size(46.dp)) {
                                drawArc(
                                    color = Color(0xFF141418).copy(alpha = 0.8f),
                                    startAngle = loadArcAngle,
                                    sweepAngle = 250f,
                                    useCenter = false,
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                tint = Color(0xFF141418),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { onTap(); onNext() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { onTap(); onCycleRepeat() },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (playback.repeatState == RepeatState.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (playback.repeatState == RepeatState.OFF) Color.White.copy(alpha = 0.72f) else pastelAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Inline Queue Drawer when toggled open
            AnimatedVisibility(
                visible = showInlineQueue,
                enter = expandVertically(tween(280, easing = FastOutSlowInEasing)) + fadeIn(tween(240)),
                exit = shrinkVertically(tween(240, easing = FastOutSlowInEasing)) + fadeOut(tween(180)),
                modifier = if (showInlineQueue) Modifier.weight(1f) else Modifier
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = queueListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(
                            items = playback.queue,
                            key = { idx, item -> "sq_${idx}_${item.id}" }
                        ) { idx, item ->
                            val isCurrent = idx == playback.currentIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isCurrent) Color.White.copy(alpha = 0.12f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        onTap()
                                        onJumpToQueueIndex(idx)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MonochromeArtwork(
                                        albumId = item.albumId,
                                        customUri = null,
                                        grayscale = grayscaleArtwork,
                                        seed = item.id.toInt(),
                                        cornerRadius = 8.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isCurrent) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.48f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SpatialMiniEqualizer(
                                                color = Color.White,
                                                isPlaying = playback.isPlaying && !reducedMotion
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        fontSize = 14.sp,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isCurrent) pastelAccent else Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(1.dp))
                                    Text(
                                        text = "${item.artist}  •  ${formatDuration(item.durationMs)}",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.6f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Utility Row: Lyrics | Cover/Video Pill | Queue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onTap(); onOpenLyrics() },
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatQuote,
                        contentDescription = "Lyrics",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(23.dp)
                    )
                }

                // Cover / Video outlined pill toggle
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            if (useVideoMode && !canvasVideoUri.isNullOrBlank()) Color.White.copy(alpha = 0.16f)
                            else Color.Transparent
                        )
                        .border(
                            1.dp,
                            Color.White.copy(alpha = if (useVideoMode && !canvasVideoUri.isNullOrBlank()) 0.55f else 0.32f),
                            RoundedCornerShape(15.dp)
                        )
                        .tactilePress(pressedScale = 0.92f) {
                            onTap()
                            if (hasRawCanvasVideo && !canvasVideoUri.isNullOrBlank()) {
                                useVideoMode = !useVideoMode
                            } else {
                                onAttachCanvasVideo()
                            }
                        }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (useVideoMode && !canvasVideoUri.isNullOrBlank()) "Video" else "Cover",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }

                IconButton(
                    onClick = { onTap(); showInlineQueue = !showInlineQueue },
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = "Queue",
                        tint = if (showInlineQueue) pastelAccent else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpatialPulsingDots(color: Color, animate: Boolean) {
    val phase = if (animate) {
        val t = rememberInfiniteTransition(label = "spatialDots")
        val p by t.animateFloat(
            initialValue = 0f,
            targetValue = 6.28318f,
            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
            label = "dotPhase"
        )
        p
    } else 0f

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until 3) {
            val a = if (animate) (0.35f + 0.65f * ((sin(phase - i * 0.9f) + 1f) * 0.5f)) else 0.7f
            Box(
                modifier = Modifier
                    .size(4.5.dp)
                    .alpha(a)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun SpatialSparkleSeekbar(
    progress: Float,
    accentColor: Color,
    shimmerPhase: Float,
    onSeekFraction: (Float) -> Unit
) {
    var dragFraction by remember { mutableFloatStateOf(-1f) }
    val displayFrac = if (dragFraction >= 0f) dragFraction else progress

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekFraction(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        if (dragFraction >= 0f) onSeekFraction(dragFraction)
                        dragFraction = -1f
                    },
                    onDragCancel = { dragFraction = -1f }
                )
            }
    ) {
        val trackHeight = 4.dp.toPx()
        val cy = size.height / 2f
        val topY = cy - trackHeight / 2f
        val activeW = (size.width * displayFrac).coerceIn(0f, size.width)
        val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)

        // Inactive track
        drawRoundRect(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(0f, topY),
            size = Size(size.width, trackHeight),
            cornerRadius = radius
        )

        if (activeW > 0f) {
            // Soft outer glow under active progress
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.16f), accentColor.copy(alpha = 0.42f)),
                    startX = 0f,
                    endX = activeW
                ),
                topLeft = Offset(0f, cy - 5.dp.toPx()),
                size = Size(activeW, 10.dp.toPx()),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )

            // Active progress bar with gentle moving luminous highlight
            val shimmerX = activeW * shimmerPhase
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    0.0f to accentColor.copy(alpha = 0.65f),
                    0.6f to Color.White.copy(alpha = 0.92f),
                    1.0f to Color.White,
                    startX = (shimmerX - 80.dp.toPx()).coerceAtLeast(0f),
                    endX = (shimmerX + 60.dp.toPx()).coerceAtLeast(10f)
                ),
                topLeft = Offset(0f, topY),
                size = Size(activeW, trackHeight),
                cornerRadius = radius
            )

            // Subtle twinkling sparkle dots along the filled bar
            val dotCount = ((activeW / 18.dp.toPx()).toInt()).coerceIn(0, 14)
            for (i in 0 until dotCount) {
                val seed = (i * 37) % 100
                val x = ((i + 0.5f) / dotCount.coerceAtLeast(1)) * activeW
                val yOff = ((seed % 7) - 3) * 1.1.dp.toPx()
                val twinkle = 0.35f + 0.65f * abs(sin(shimmerPhase * 6.28318f + i * 1.3f))
                drawCircle(
                    color = if (i % 3 == 0) accentColor.copy(alpha = twinkle * 0.9f) else Color.White.copy(alpha = twinkle * 0.85f),
                    radius = (1.1f + (seed % 2) * 0.5f).dp.toPx(),
                    center = Offset(x, cy + yOff)
                )
            }

            // Crisp luminous thumb dot
            drawCircle(
                color = Color.White,
                radius = 4.5.dp.toPx(),
                center = Offset(activeW, cy)
            )
        }
    }
}

@Composable
private fun SpatialMiniEqualizer(color: Color, isPlaying: Boolean) {
    val t = rememberInfiniteTransition(label = "spatialEq")
    val b1 by t.animateFloat(0.25f, 1.0f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val b2 by t.animateFloat(0.85f, 0.30f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "b2")
    val b3 by t.animateFloat(0.35f, 0.90f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "b3")

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(14.dp)
    ) {
        listOf(if (isPlaying) b1 else 0.4f, if (isPlaying) b2 else 0.75f, if (isPlaying) b3 else 0.5f).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((14f * frac).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(color)
            )
        }
    }
}
