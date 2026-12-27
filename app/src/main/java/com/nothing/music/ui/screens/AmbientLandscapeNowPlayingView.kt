package com.nothing.music.ui.screens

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
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.playback.PlaybackUiState
import com.nothing.music.ui.components.CanvasVideoBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import kotlin.math.PI
import kotlin.math.sin

private data class AmbientLyricLine(
    val timeMs: Long,
    val text: String
)

private val AMBIENT_LRC_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

private fun parseAmbientLyrics(entity: LyricsCacheEntity?): Pair<List<AmbientLyricLine>, Boolean> {
    if (entity == null) return emptyList<AmbientLyricLine>() to false
    val synced = entity.syncedLrc
    if (!synced.isNullOrBlank()) {
        val parsed = synced.lineSequence().mapNotNull { raw ->
            val m = AMBIENT_LRC_REGEX.matchEntire(raw.trim()) ?: return@mapNotNull null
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
            if (line.isEmpty()) null else AmbientLyricLine(min * 60_000L + sec * 1_000L + ms, line)
        }.sortedBy { it.timeMs }.toList()
        if (parsed.isNotEmpty()) return parsed to true
    }
    val plain = entity.plainLyrics
    if (!plain.isNullOrBlank()) {
        val lines = plain.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, line -> AmbientLyricLine(idx.toLong(), line) }
            .toList()
        if (lines.isNotEmpty()) return lines to false
    }
    return emptyList<AmbientLyricLine>() to false
}

/**
 * Landscape 2-column Now Playing view shared by Immersive & Ambient styles.
 * Combines the rich dark blurred ambient backdrop (with optional Canvas video loop)
 * with the clean, unclipped Pixel landscape control layout so nothing overflows.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AmbientLandscapeNowPlayingView(
    song: SongEntity?,
    playback: PlaybackUiState,
    deezerArt: String?,
    topTone: Color,
    bottomTone: Color,
    grayscaleArtwork: Boolean,
    reducedMotion: Boolean,
    canvasVideoUri: String?,
    lyrics: LyricsCacheEntity?,
    qualityBadge: String?,
    onTap: () -> Unit,
    onMinimize: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenMenu: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleNormalShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    menuContent: @Composable () -> Unit
) {
    val bgTop by animateColorAsState(
        targetValue = topTone,
        animationSpec = tween(if (reducedMotion) 0 else 450, easing = FastOutSlowInEasing),
        label = "amb_land_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = bottomTone,
        animationSpec = tween(if (reducedMotion) 0 else 450, easing = FastOutSlowInEasing),
        label = "amb_land_bottom"
    )

    val glassSurface = Color.White.copy(alpha = 0.14f)
    val primaryInk = Color(0xFFF6F6F8)
    val mutedInk = Color(0xFFF6F6F8).copy(alpha = 0.68f)
    val playPillBg = Color(0xFFF4F4F6)
    val playPillInk = Color(0xFF101114)

    val artScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "amb_land_art_scale"
    )

    val durationMs = playback.durationMs.coerceAtLeast(1L)
    val liveProgress = (playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(liveProgress) }
    LaunchedEffect(liveProgress, isScrubbing) {
        if (!isScrubbing) scrubProgress = liveProgress
    }

    var showLyricsPane by remember(song?.id) { mutableStateOf(false) }
    val isFavorite = song?.isFavorite == true
    val shuffleActive = playback.normalShuffle || playback.smartShuffle
    val displayedBadge = qualityBadge?.takeIf { it.isNotBlank() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom, Color(0xFF0A0A0C))))
    ) {
        // Rich dark blurred album art backdrop
        val modelUri = deezerArt ?: song?.albumId?.takeIf { it > 0L }?.let { "content://media/external/audio/albumart/$it" }
        if (modelUri != null) {
            AsyncImage(
                model = modelUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(42.dp)
                    .alpha(0.38f)
            )
        }
        // Optional local Canvas video loop behind the frosted overlay
        if (!canvasVideoUri.isNullOrBlank()) {
            CanvasVideoBackground(
                videoUri = canvasVideoUri,
                isPlaying = playback.isPlaying,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.45f)
            )
        }
        // Readability scrim so white controls pop crisply
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.28f),
                        0.45f to Color.Black.copy(alpha = 0.48f),
                        1f to Color.Black.copy(alpha = 0.62f)
                    )
                )
        )

        // Exact 2-column split layout — fits viewport height with ZERO clipping
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Pane (44%): Back button + Album Art <-> Inline Synced Lyrics
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(glassSurface)
                            .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .clickable { onTap(); onMinimize() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = primaryInk,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = showLyricsPane,
                        transitionSpec = {
                            (fadeIn(tween(240)) + scaleIn(initialScale = 0.96f)) togetherWith
                                (fadeOut(tween(180)) + scaleOut(targetScale = 0.96f))
                        },
                        label = "amb_land_left_pane"
                    ) { showingLyrics ->
                        if (showingLyrics) {
                            AmbientInlineLyricsPane(
                                lyrics = lyrics,
                                positionMs = playback.positionMs,
                                inkColor = primaryInk,
                                onSeekTo = onSeekTo,
                                onOpenFullLyrics = onOpenLyrics
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight(0.95f)
                                    .aspectRatio(1f)
                                    .scale(artScale)
                                    .shadow(
                                        elevation = if (playback.isPlaying) 18.dp else 8.dp,
                                        shape = RoundedCornerShape(26.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.5f),
                                        spotColor = Color.Black.copy(alpha = 0.55f)
                                    )
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { showLyricsPane = true }
                            ) {
                                MonochromeArtwork(
                                    albumId = song?.albumId ?: 0L,
                                    customUri = deezerArt,
                                    grayscale = grayscaleArtwork,
                                    seed = (song?.id ?: 0L).toInt(),
                                    cornerRadius = 26.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            // Right Pane (56%): Pixel-style unclipped controls stack
            Column(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
                    .padding(end = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                // Header: Title + Artist + optional SQ badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song?.title ?: "Nothing playing",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryInk,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = song?.artist ?: "Monotone",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { onTap(); onOpenArtist() }
                        )
                    }
                    if (displayedBadge != null) {
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.4.dp, primaryInk.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = displayedBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryInk,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Hero Play/Pause Stadium Pill + Circular Next
                val playInteraction = remember { MutableInteractionSource() }
                val playPressed by playInteraction.collectIsPressedAsState()
                val playScale by animateFloatAsState(
                    targetValue = if (playPressed) 0.96f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                    label = "amb_play_scale"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .scale(playScale)
                            .clip(CircleShape)
                            .background(playPillBg)
                            .clickable(
                                interactionSource = playInteraction,
                                indication = null,
                                onClick = { onTap(); onTogglePlayPause() }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = playback.isPlaying,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f)) togetherWith
                                    (fadeOut(tween(140)) + scaleOut(targetScale = 0.92f))
                            },
                            label = "amb_play_label"
                        ) { playing ->
                            Text(
                                text = if (playing) "Pause" else "Play",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = playPillInk,
                                letterSpacing = (-0.2).sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(glassSurface)
                            .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable { onTap(); onNext() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = primaryInk,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Circular Previous + Expressive Wavy Seekbar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(glassSurface)
                            .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .clickable { onTap(); onPrevious() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = primaryInk,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        AmbientWavySeekbar(
                            progress = if (isScrubbing) scrubProgress else liveProgress,
                            isPlaying = playback.isPlaying && !reducedMotion,
                            activeColor = primaryInk,
                            inactiveColor = primaryInk.copy(alpha = 0.24f),
                            onScrubStart = { isScrubbing = true },
                            onScrubChange = { scrubProgress = it },
                            onScrubEnd = { finalFrac ->
                                isScrubbing = false
                                onSeekTo((finalFrac * durationMs).toLong())
                            }
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val shownMs = if (isScrubbing) (scrubProgress * durationMs).toLong() else playback.positionMs
                            Text(
                                text = formatDuration(shownMs),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = mutedInk
                            )
                            Text(
                                text = formatDuration(durationMs),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = mutedInk
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Bottom 5-Action Translucent Pill Dock (fits cleanly with zero overflow)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AmbientDockButton(
                        icon = Icons.Rounded.Lyrics,
                        contentDescription = "Lyrics",
                        bg = if (showLyricsPane) playPillBg else glassSurface,
                        tint = if (showLyricsPane) playPillInk else primaryInk,
                        shape = RoundedCornerShape(
                            topStart = 24.dp, bottomStart = 24.dp,
                            topEnd = 10.dp, bottomEnd = 10.dp
                        ),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onTap(); showLyricsPane = !showLyricsPane }
                    )
                    AmbientDockButton(
                        icon = if (isFavorite) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                        contentDescription = "Favorite",
                        bg = if (isFavorite) playPillBg else glassSurface,
                        tint = if (isFavorite) playPillInk else primaryInk,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onTap(); onToggleFavorite() }
                    )
                    AmbientDockButton(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        bg = if (shuffleActive) playPillBg else glassSurface,
                        tint = if (shuffleActive) playPillInk else primaryInk,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onTap(); onToggleNormalShuffle() }
                    )
                    AmbientDockButton(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        bg = glassSurface,
                        tint = primaryInk,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onTap(); onOpenQueue() }
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(
                                RoundedCornerShape(
                                    topStart = 10.dp, bottomStart = 10.dp,
                                    topEnd = 24.dp, bottomEnd = 24.dp
                                )
                            )
                            .background(glassSurface)
                            .border(
                                0.6.dp,
                                Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(
                                    topStart = 10.dp, bottomStart = 10.dp,
                                    topEnd = 24.dp, bottomEnd = 24.dp
                                )
                            )
                            .clickable { onTap(); onOpenMenu() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = primaryInk,
                            modifier = Modifier.size(20.dp)
                        )
                        menuContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun AmbientDockButton(
    icon: ImageVector,
    contentDescription: String,
    bg: Color,
    tint: Color,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val animBg by animateColorAsState(bg, tween(200), label = "amb_dock_bg")
    val animTint by animateColorAsState(tint, tween(200), label = "amb_dock_tint")
    Box(
        modifier = modifier
            .clip(shape)
            .background(animBg)
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = animTint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun AmbientInlineLyricsPane(
    lyrics: LyricsCacheEntity?,
    positionMs: Long,
    inkColor: Color,
    onSeekTo: (Long) -> Unit,
    onOpenFullLyrics: () -> Unit
) {
    val (lines, isSynced) = remember(lyrics) { parseAmbientLyrics(lyrics) }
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
            contentPadding = PaddingValues(vertical = 24.dp, horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(lines, key = { idx, line -> "${idx}_${line.timeMs}" }) { idx, line ->
                val isCurrent = isSynced && idx == activeIdx
                val color by animateColorAsState(
                    targetValue = if (!isSynced || isCurrent) inkColor else inkColor.copy(alpha = 0.42f),
                    animationSpec = tween(220),
                    label = "amb_lyric_color"
                )
                Text(
                    text = line.text,
                    fontSize = if (isCurrent) 20.sp else 16.sp,
                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = color,
                    lineHeight = 25.sp,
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
private fun AmbientWavySeekbar(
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
        label = "amb_wave_amp"
    )
    val phaseTransition = rememberInfiniteTransition(label = "amb_wave_phase")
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
            .height(26.dp)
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
        val thumbRadius = 6.5.dp.toPx()
        val startX = 4.dp.toPx()
        val endX = size.width - 4.dp.toPx()
        val trackW = (endX - startX).coerceAtLeast(1f)
        val thumbX = startX + trackW * progress.coerceIn(0f, 1f)
        val strokeW = 3.2.dp.toPx()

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
            val amplitude = 3.8.dp.toPx() * waveAmp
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
