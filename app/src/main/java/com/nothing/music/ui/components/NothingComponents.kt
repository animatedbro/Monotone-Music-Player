package com.nothing.music.ui.components

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import coil.size.Precision
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.NothingMotion
import com.nothing.music.ui.theme.NothingRed
import com.nothing.music.ui.theme.rememberReducedMotion
import com.nothing.music.ui.theme.tactilePress
import com.nothing.music.ui.theme.SpaceMonoFont
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

object FeedbackHelper {
    fun tap(view: View, context: Context, haptics: Boolean, clickSound: Boolean) {
        if (haptics) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (clickSound) {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.35f)
        }
    }
}

@Composable
fun rememberTapFeedback(haptics: Boolean, clickSound: Boolean): () -> Unit {
    val view = LocalView.current
    val context = LocalContext.current
    return remember(view, context, haptics, clickSound) {
        { FeedbackHelper.tap(view, context, haptics, clickSound) }
    }
}

@Composable
fun DotGridBackground(
    modifier: Modifier = Modifier,
    spacingDp: Dp = 18.dp,
    dotRadiusDp: Dp = 0.85.dp
) {
    val colors = LocalNothingColors.current
    val dotColor = colors.dotGrid
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer()
            .drawWithCache {
                val spacing = spacingDp.toPx()
                val stroke = dotRadiusDp.toPx() * 2f
                val points = ArrayList<Offset>()
                var x = spacing / 2f
                while (x < size.width) {
                    var y = spacing / 2f
                    while (y < size.height) {
                        points.add(Offset(x, y))
                        y += spacing
                    }
                    x += spacing
                }
                onDrawBehind {
                    drawPoints(
                        points = points,
                        pointMode = PointMode.Points,
                        color = dotColor,
                        strokeWidth = stroke,
                        cap = StrokeCap.Round
                    )
                }
            }
    )
}

@Composable
fun NothingHairlineDivider(
    modifier: Modifier = Modifier,
    dotted: Boolean = false
) {
    val colors = LocalNothingColors.current
    if (!dotted) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.divider)
        )
    } else {
        Canvas(
            modifier = modifier
                .fillMaxWidth()
                .height(2.dp)
        ) {
            val step = 6.dp.toPx()
            val r = 0.9.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawCircle(colors.border, r, Offset(x, size.height / 2f))
                x += step
            }
        }
    }
}

@Composable
fun NothingOutlinedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = LocalNothingColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .then(if (onClick != null) Modifier.springBounceClickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(cornerRadius),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        content()
    }
}

@Composable
fun NothingSegmentedControl(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNothingColors.current
    val reducedMotion = rememberReducedMotion()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .padding(3.dp)
    ) {
        val count = items.size.coerceAtLeast(1)
        val slotWidth = maxWidth / count
        val clampedIndex = selectedIndex.coerceIn(0, count - 1)
        val indicatorOffset by animateDpAsState(
            targetValue = slotWidth * clampedIndex,
            animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(NothingMotion.CONTROL_MS),
            label = "segIndicator"
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(slotWidth)
                .height(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.invertedBg)
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (selected) colors.invertedText else colors.textSecondary,
                    animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(NothingMotion.CONTROL_MS),
                    label = "segText"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label.uppercase(),
                        fontFamily = SpaceMonoFont,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun DotMatrixPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp
) {
    val colors = LocalNothingColors.current
    val reducedMotion = rememberReducedMotion()
    val morph by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(180),
        label = "playPauseMorph"
    )
    Box(
        modifier = modifier
            .size(size)
            .tactilePress(pressedScale = 0.91f, onClick = onClick)
            .clip(CircleShape)
            .background(colors.invertedBg)
            .border(1.dp, colors.border, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.44f)) {
            val dotR = this.size.minDimension * 0.085f
            val c = colors.invertedText
            // Pause dots fade/slide in as morph -> 1f
            if (morph > 0.01f) {
                val leftX = this.size.width * (0.26f + 0.04f * morph)
                val rightX = this.size.width * (0.74f - 0.04f * morph)
                for (row in 0..3) {
                    val y = this.size.height * (0.16f + row * 0.22f)
                    drawCircle(c.copy(alpha = morph), dotR * (0.7f + 0.3f * morph), Offset(leftX, y))
                    drawCircle(c.copy(alpha = morph), dotR * (0.7f + 0.3f * morph), Offset(rightX, y))
                }
            }
            // Play triangle dots fade/scale out as morph -> 1f
            val playAlpha = 1f - morph
            if (playAlpha > 0.01f) {
                val cols = listOf(
                    0.22f to listOf(0.15f, 0.38f, 0.62f, 0.85f),
                    0.46f to listOf(0.27f, 0.50f, 0.73f),
                    0.70f to listOf(0.39f, 0.61f),
                    0.90f to listOf(0.50f)
                )
                cols.forEach { (xf, yList) ->
                    yList.forEach { yf ->
                        drawCircle(
                            c.copy(alpha = playAlpha),
                            dotR * (0.7f + 0.3f * playAlpha),
                            Offset(this.size.width * xf, this.size.height * yf)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DottedSeekBar(
    positionMs: Long = 0L,
    durationMs: Long,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    hapticsEnabled: Boolean = true,
    bpm: Float = 110f,
    positionProvider: (() -> Long)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalNothingColors.current
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val isDragging = dragFraction != null

    val headScale by animateFloatAsState(
        targetValue = if (isDragging && !reducedMotion) 1.38f else 1f,
        animationSpec = NothingMotion.TactilePressSpring,
        label = "seekHeadScale"
    )

    val wavePhase = if (isPlaying && !reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "dotWave")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(NothingMotion.beatCycleMs(bpm, 2f), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )
        phase
    } else 0f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    if (durationMs > 0L) {
                        val f = (offset.x / size.width).coerceIn(0f, 1f)
                        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onSeek((f * durationMs).toLong())
                    }
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        val f = dragFraction
                        dragFraction = null
                        if (f != null && durationMs > 0L) {
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onSeek((f * durationMs).toLong())
                        }
                    },
                    onDragCancel = { dragFraction = null }
                )
            }
    ) {
        val pos = positionProvider?.invoke() ?: positionMs
        val fraction = dragFraction ?: if (durationMs > 0L) {
            (pos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        val totalDots = 46
        val step = size.width / (totalDots - 1).coerceAtLeast(1)
        val centerY = size.height / 2f
        val activeIdx = (fraction * (totalDots - 1)).toInt()

        for (i in 0 until totalDots) {
            val x = i * step
            val isPlayed = i <= activeIdx
            val waveY = if (isPlaying && !reducedMotion && isPlayed) {
                sin(wavePhase - i * 0.45f) * 3.2.dp.toPx()
            } else 0f
            val radius = when {
                i == activeIdx -> 4.2.dp.toPx() * headScale
                isPlayed -> 2.1.dp.toPx()
                else -> 1.3.dp.toPx()
            }
            val dotColor = when {
                i == activeIdx -> NothingRed
                isPlayed -> colors.textPrimary
                else -> colors.textMuted
            }
            drawCircle(
                color = dotColor,
                radius = radius,
                center = Offset(x, centerY + waveY)
            )
        }
    }
}

@Composable
fun DotMatrixVisualizer(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    columns: Int = 8,
    rows: Int = 5,
    bpm: Float = 110f
) {
    val colors = LocalNothingColors.current
    val reducedMotion = rememberReducedMotion()
    val phase = if (isPlaying && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "viz")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(NothingMotion.beatCycleMs(bpm, 2f), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vizPhase"
        )
        p
    } else 0f

    Canvas(modifier = modifier) {
        val colStep = size.width / columns
        val rowStep = size.height / rows
        val dotR = minOf(colStep, rowStep) * 0.26f

        for (c in 0 until columns) {
            val activeRows = if (isPlaying) {
                val amp = (sin(phase + c * 0.85f) + 1f) / 2f
                (1 + (amp * (rows - 1)).toInt()).coerceIn(1, rows)
            } else 1

            for (r in 0 until rows) {
                val fromBottom = rows - 1 - r
                val lit = fromBottom < activeRows
                drawCircle(
                    color = if (lit) colors.textPrimary else colors.divider,
                    radius = dotR,
                    center = Offset(colStep * (c + 0.5f), rowStep * (r + 0.5f))
                )
            }
        }
    }
}

@Composable
fun DottedLoadingIndicator(modifier: Modifier = Modifier) {
    val colors = LocalNothingColors.current
    val transition = rememberInfiniteTransition(label = "loader")
    val step by transition.animateFloat(
        initialValue = 0f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loaderStep"
    )
    Canvas(modifier = modifier.size(36.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val orbit = size.minDimension * 0.35f
        val active = step.toInt() % 8
        for (i in 0 until 8) {
            val angle = (i * 45.0) * PI / 180.0
            val x = cx + (orbit * kotlin.math.cos(angle)).toFloat()
            val y = cy + (orbit * sin(angle)).toFloat()
            val isLit = i == active || i == (active + 7) % 8
            drawCircle(
                color = if (isLit) colors.textPrimary else colors.textMuted,
                radius = if (isLit) 2.8.dp.toPx() else 1.5.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

private val SharedGrayscaleColorFilter: ColorFilter =
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun MonochromeArtwork(
    albumId: Long,
    customUri: String? = null,
    fallbackUri: String? = null,
    grayscale: Boolean = true,
    seed: Int = albumId.toInt(),
    thumbnailSizePx: Int = 0,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp
) {
    val colors = LocalNothingColors.current
    val context = LocalContext.current
    val isThumb = thumbnailSizePx > 0
    val artUri = remember(customUri, fallbackUri, albumId) {
        when {
            !customUri.isNullOrBlank() -> customUri
            albumId > 0L -> "content://media/external/audio/albumart/$albumId"
            !fallbackUri.isNullOrBlank() -> fallbackUri
            else -> null
        }
    }
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val colorFilter = if (grayscale) SharedGrayscaleColorFilter else null

    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceElevated)
            .then(
                if (cornerRadius > 0.dp && !isThumb) Modifier.border(0.75.dp, colors.border, shape)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (artUri == null) {
            if (!isThumb) {
                DotMatrixPatternCover(seed = seed, modifier = Modifier.fillMaxSize())
            }
        } else {
            val req = remember(artUri, thumbnailSizePx) {
                ImageRequest.Builder(context)
                    .data(artUri)
                    .apply {
                        if (thumbnailSizePx > 0) {
                            size(thumbnailSizePx)
                            precision(Precision.INEXACT)
                            scale(Scale.FILL)
                            memoryCacheKey("thumb_${artUri}_$thumbnailSizePx")
                            diskCacheKey("thumb_${artUri}_$thumbnailSizePx")
                            crossfade(false)
                        } else {
                            crossfade(true)
                        }
                    }
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun DotMatrixPatternCover(
    seed: Int,
    label: String? = null,
    subLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalNothingColors.current
    Box(
        modifier = modifier.background(colors.surfaceElevated)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grid = 9
            val stepX = size.width / (grid + 1)
            val stepY = size.height / (grid + 1)
            val rng = Random(seed)
            for (gx in 1..grid) {
                for (gy in 1..grid) {
                    val symX = if (gx <= (grid + 1) / 2) gx else (grid + 1 - gx)
                    val active = ((symX * 31 + gy * 17 + seed) and 3) == 0 || rng.nextFloat() < 0.25f
                    if (active) {
                        val r = minOf(stepX, stepY) * 0.25f
                        drawCircle(
                            color = colors.textPrimary.copy(alpha = 0.72f),
                            radius = r,
                            center = Offset(gx * stepX, gy * stepY)
                        )
                    }
                }
            }
        }
        if (label != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(colors.background.copy(alpha = 0.82f))
                    .padding(8.dp)
            ) {
                Text(
                    text = label,
                    fontFamily = DotMatrixFont,
                    fontSize = 13.sp,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subLabel != null) {
                    Text(
                        text = subLabel,
                        fontFamily = SpaceMonoFont,
                        fontSize = 9.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}

fun Modifier.springBounceClickable(onClick: () -> Unit): Modifier =
    tactilePress(pressedScale = 0.92f, onClick = onClick)

@Composable
fun CanvasLoopVisual(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    bpm: Float = 110f
) {
    val colors = LocalNothingColors.current
    val reducedMotion = rememberReducedMotion()
    val phase = if (isPlaying && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "canvasLoop")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(NothingMotion.beatCycleMs(bpm, 8f), easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "canvasPhase"
        )
        p
    } else 0f
    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rings = 4
        for (r in 1..rings) {
            val baseRadius = size.minDimension * (0.14f * r)
            val dots = 12 * r
            for (d in 0 until dots) {
                val angle = (d.toFloat() / dots) * 2f * PI.toFloat() + (if (isPlaying) phase * (if (r % 2 == 0) 1f else -1f) * 0.4f else 0f)
                val pulse = if (isPlaying) sin(phase * 2f + d * 0.5f) * 4.dp.toPx() else 0f
                val px = cx + kotlin.math.cos(angle) * (baseRadius + pulse)
                val py = cy + sin(angle) * (baseRadius + pulse)
                drawCircle(
                    color = colors.textPrimary.copy(alpha = 0.08f + (if (isPlaying) 0.06f else 0f)),
                    radius = 1.6.dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }
    }
}
