package com.nothing.music.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nothing.music.data.db.LyricsCacheEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.playback.PlaybackUiState
import com.nothing.music.playback.RepeatState
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val AtlusEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

private data class AtlusPaletteTokens(
    val primaryBase: Color,
    val accentSlash: Color,
    val secondaryHighlight: Color,
    val contrastInk: Color
)

private val DefaultAtlusPalette = AtlusPaletteTokens(
    primaryBase = Color(0xFF060E1F),
    accentSlash = Color(0xFF00D4FF),
    secondaryHighlight = Color(0xFF8EF0FF),
    contrastInk = Color(0xFF05080F)
)

private object AtlusPaletteCache {
    val lru = LruCache<Long, AtlusPaletteTokens>(64)
}

private fun wcagContrast(a: Color, b: Color): Float {
    val l1 = maxOf(a.luminance(), b.luminance())
    val l2 = minOf(a.luminance(), b.luminance())
    return (l1 + 0.05f) / (l2 + 0.05f)
}

private fun computeContrastInk(accent: Color): Color {
    val dark = Color(0xFF05080F)
    val light = Color(0xFFFFFFFF)
    return if (wcagContrast(accent, dark) >= wcagContrast(accent, light)) dark else light
}

private suspend fun extractAtlusPalette(
    context: Context,
    albumId: Long,
    fallback: Color
): AtlusPaletteTokens = withContext(Dispatchers.IO) {
    if (albumId > 0L) {
        AtlusPaletteCache.lru.get(albumId)?.let { return@withContext it }
    }
    val computed = runCatching {
        if (albumId <= 0L) return@runCatching null
        val uri = Uri.parse("content://media/external/audio/albumart/$albumId")
        val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return@runCatching null

        var bestSatScore = -1f
        val bestHsv = FloatArray(3)
        var rSum = 0L; var gSum = 0L; var bSum = 0L; var darkCount = 0L
        val hsv = FloatArray(3)

        val stepX = (bmp.width / 24).coerceAtLeast(1)
        val stepY = (bmp.height / 24).coerceAtLeast(1)
        var x = 0
        while (x < bmp.width) {
            var y = 0
            while (y < bmp.height) {
                val px = bmp.getPixel(x, y)
                val r = android.graphics.Color.red(px)
                val g = android.graphics.Color.green(px)
                val b = android.graphics.Color.blue(px)
                android.graphics.Color.RGBToHSV(r, g, b, hsv)
                val score = hsv[1] * hsv[2]
                if (score > bestSatScore && hsv[2] > 0.25f) {
                    bestSatScore = score
                    hsv.copyInto(bestHsv)
                }
                if (hsv[2] < 0.45f) {
                    rSum += r; gSum += g; bSum += b; darkCount++
                }
                y += stepY
            }
            x += stepX
        }
        bmp.recycle()

        val accent = if (bestSatScore < 0.14f) {
            DefaultAtlusPalette.accentSlash
        } else {
            val boosted = floatArrayOf(
                bestHsv[0],
                bestHsv[1].coerceIn(0.68f, 0.96f),
                bestHsv[2].coerceIn(0.76f, 0.98f)
            )
            Color(android.graphics.Color.HSVToColor(boosted))
        }

        val baseHue = if (darkCount > 0) {
            val bHsv = FloatArray(3)
            android.graphics.Color.RGBToHSV(
                (rSum / darkCount).toInt(),
                (gSum / darkCount).toInt(),
                (bSum / darkCount).toInt(),
                bHsv
            )
            bHsv[0]
        } else {
            bestHsv[0]
        }
        // Strictly clamp Primary Base < 12% luminance so white text always pops
        val primary = Color(android.graphics.Color.HSVToColor(floatArrayOf(baseHue, 0.65f, 0.11f)))
        val secondary = Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf((bestHsv[0] + 18f) % 360f, 0.42f, 0.96f)
            )
        )
        AtlusPaletteTokens(
            primaryBase = primary,
            accentSlash = accent,
            secondaryHighlight = secondary,
            contrastInk = computeContrastInk(accent)
        )
    }.getOrNull() ?: run {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(
            (fallback.red * 255).toInt().coerceIn(0, 255),
            (fallback.green * 255).toInt().coerceIn(0, 255),
            (fallback.blue * 255).toInt().coerceIn(0, 255),
            hsv
        )
        if (hsv[1] < 0.10f) DefaultAtlusPalette
        else {
            val acc = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.85f, 0.92f)))
            AtlusPaletteTokens(
                primaryBase = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], 0.65f, 0.11f))),
                accentSlash = acc,
                secondaryHighlight = Color(android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + 20f) % 360f, 0.40f, 0.96f))),
                contrastInk = computeContrastInk(acc)
            )
        }
    }

    if (albumId > 0L) AtlusPaletteCache.lru.put(albumId, computed)
    computed
}

private enum class AtlusOverlay { NONE, LYRICS, QUEUE, QUALITY }

private data class AtlusLyricLine(val timeMs: Long, val text: String)

private val ATLUS_LRC_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

private fun parseAtlusLyrics(entity: LyricsCacheEntity?): Pair<List<AtlusLyricLine>, Boolean> {
    if (entity == null) return emptyList<AtlusLyricLine>() to false
    val synced = entity.syncedLrc
    if (!synced.isNullOrBlank()) {
        val parsed = synced.lineSequence().mapNotNull { raw ->
            val m = ATLUS_LRC_REGEX.matchEntire(raw.trim()) ?: return@mapNotNull null
            val min = m.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val sec = m.groupValues[2].toLongOrNull() ?: return@mapNotNull null
            val fRaw = m.groupValues[3]
            val ms = when (fRaw.length) {
                0 -> 0L
                1 -> (fRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fRaw.toLongOrNull() ?: 0L) * 10L
                else -> fRaw.take(3).toLongOrNull() ?: 0L
            }
            val text = m.groupValues[4].trim()
            if (text.isEmpty()) null else AtlusLyricLine(min * 60_000L + sec * 1_000L + ms, text)
        }.sortedBy { it.timeMs }.toList()
        if (parsed.isNotEmpty()) return parsed to true
    }
    val plain = entity.plainLyrics
    if (!plain.isNullOrBlank()) {
        val lines = plain.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, s -> AtlusLyricLine(idx.toLong(), s) }
            .toList()
        if (lines.isNotEmpty()) return lines to false
    }
    return emptyList<AtlusLyricLine>() to false
}

private fun SlantedShape(slantPx: Float = 26f) = GenericShape { size, _ ->
    val s = slantPx.coerceAtMost(size.width * 0.25f)
    moveTo(s, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - s, size.height)
    lineTo(0f, size.height)
    close()
}

private fun computeMoonPhaseFraction(): Float {
    // Reference new moon: Jan 6, 2000 18:14 UTC
    val knownNewMoonMs = 947182440000L
    val synodicMs = 29.53058867 * 86_400_000.0
    val elapsed = ((System.currentTimeMillis() - knownNewMoonMs) % synodicMs + synodicMs) % synodicMs
    return (elapsed / synodicMs).toFloat()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AtlusNowPlayingView(
    song: SongEntity?,
    playback: PlaybackUiState,
    deezerArt: String?,
    fallbackTone: Color,
    grayscaleArtwork: Boolean,
    reducedMotion: Boolean,
    lyrics: LyricsCacheEntity? = null,
    bpm: Float = 112f,
    isLossless: Boolean = false,
    spatialAudioEnabled: Boolean = false,
    onTap: () -> Unit,
    onMinimize: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenMenu: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    menuContent: @Composable () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var palette by remember { mutableStateOf(DefaultAtlusPalette) }
    LaunchedEffect(song?.albumId, fallbackTone) {
        palette = extractAtlusPalette(context, song?.albumId ?: 0L, fallbackTone)
    }

    val primaryBase by animateColorAsState(palette.primaryBase, tween(if (reducedMotion) 120 else 280, easing = AtlusEase), label = "atlus_base")
    val accentSlash by animateColorAsState(palette.accentSlash, tween(if (reducedMotion) 120 else 280, easing = AtlusEase), label = "atlus_accent")
    val secondaryHighlight by animateColorAsState(palette.secondaryHighlight, tween(if (reducedMotion) 120 else 280, easing = AtlusEase), label = "atlus_sec")
    val contrastInk by animateColorAsState(palette.contrastInk, tween(if (reducedMotion) 120 else 280, easing = AtlusEase), label = "atlus_ink")

    // Entry choreography animatables (320 ms total)
    val entryArtScale = remember { Animatable(if (reducedMotion) 1f else 1.08f) }
    val entryMenuProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val entryHudAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val entryFlashAlpha = remember { Animatable(0f) }
    val slashProgress = remember { Animatable(0f) }
    var slashDirection by remember { mutableIntStateOf(1) } // 1 = Next, -1 = Previous
    val pauseWipeProgress = remember { Animatable(0f) }
    val playRippleProgress = remember { Animatable(0f) }
    val seekFlashProgress = remember { Animatable(0f) }
    var lastSongId by remember { mutableLongStateOf(song?.id ?: -1L) }

    var activeOverlay by remember { mutableStateOf(AtlusOverlay.NONE) }
    var flashRow by remember { mutableStateOf<String?>(null) }
    var dateFlipped by remember { mutableStateOf(false) }

    // Gyroscope parallax tilt (safely disabled in reduced motion)
    var gyroX by remember { mutableFloatStateOf(0f) }
    var gyroY by remember { mutableFloatStateOf(0f) }
    DisposableEffect(reducedMotion) {
        if (reducedMotion) {
            gyroX = 0f; gyroY = 0f
            return@DisposableEffect onDispose {}
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val tx = (event.values[0] / 9.8f).coerceIn(-1f, 1f) * 14f
                val ty = ((event.values[1] - 5f) / 9.8f).coerceIn(-1f, 1f) * 10f
                gyroX = gyroX * 0.85f + tx * 0.15f
                gyroY = gyroY * 0.85f + ty * 0.15f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(listener) }
    }

    // Screen entry choreography
    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            launch { entryArtScale.animateTo(1f, tween(320, easing = AtlusEase)) }
            launch { entryMenuProgress.animateTo(1f, tween(320, easing = AtlusEase)) }
            launch {
                entryHudAlpha.animateTo(1f, tween(180, easing = AtlusEase))
                entryFlashAlpha.snapTo(0.85f)
                entryFlashAlpha.animateTo(0f, tween(60))
            }
        }
    }

    // Cut-in slash on track change
    LaunchedEffect(song?.id) {
        val id = song?.id ?: -1L
        if (lastSongId != -1L && id != lastSongId && !reducedMotion) {
            slashProgress.snapTo(0f)
            slashProgress.animateTo(1f, tween(380, easing = AtlusEase))
            slashProgress.snapTo(0f)
        }
        lastSongId = id
    }

    // Ambient idle animations
    val safeBpm = bpm.coerceIn(60f, 200f)
    val beatMs = (60_000f / safeBpm).toInt()
    val infinite = rememberInfiniteTransition(label = "atlus_idle")
    val causticPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing)),
        label = "caustic"
    )
    val floatDrift by infinite.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(3000, easing = AtlusEase), RepeatMode.Reverse),
        label = "shard_drift"
    )
    val chevronNudge by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(beatMs, easing = AtlusEase), RepeatMode.Reverse),
        label = "chev_nudge"
    )
    val loopDotPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(beatMs, easing = LinearEasing)),
        label = "loop_dot"
    )

    val artDesat by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1f else 0.58f,
        animationSpec = tween(220, easing = AtlusEase),
        label = "art_desat"
    )
    val artZoom by animateFloatAsState(
        targetValue = when (activeOverlay) {
            AtlusOverlay.LYRICS -> 1.12f
            else -> entryArtScale.value
        },
        animationSpec = tween(260, easing = AtlusEase),
        label = "art_zoom"
    )
    val shardDrop by animateFloatAsState(
        targetValue = if (playback.isPlaying) 0f else 10f,
        animationSpec = tween(240, easing = AtlusEase),
        label = "shard_drop"
    )
    val dateFlipRot by animateFloatAsState(
        targetValue = if (dateFlipped) 180f else 0f,
        animationSpec = tween(240, easing = AtlusEase),
        label = "date_flip"
    )
    val loopSpin by animateFloatAsState(
        targetValue = playback.repeatState.ordinal * 180f,
        animationSpec = tween(220, easing = AtlusEase),
        label = "loop_spin"
    )

    val durationMs = playback.durationMs.coerceAtLeast(1L)
    val liveProgress = (playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(liveProgress) }
    LaunchedEffect(liveProgress, isScrubbing) {
        if (!isScrubbing) scrubProgress = liveProgress
    }
    val displayedProgress = if (isScrubbing) scrubProgress else liveProgress
    val shownTimeMs = (displayedProgress * durationMs).toLong()

    val dateInfo = remember {
        val cal = Calendar.getInstance()
        val mm = cal.get(Calendar.MONTH) + 1
        val dd = cal.get(Calendar.DAY_OF_MONTH)
        val dow = cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.US)?.uppercase() ?: "DAY"
        val isDarkHour = cal.get(Calendar.HOUR_OF_DAY) in 0..4 || cal.get(Calendar.HOUR_OF_DAY) >= 22
        Triple("$mm/$dd", dow, if (isDarkHour) "DARK HOUR" else "NOW PLAYING")
    }
    val moonPhase = remember { computeMoonPhaseFraction() }

    val qualityText = remember(song?.path, song?.mimeType, isLossless) {
        val ext = song?.path?.substringAfterLast('.', "")?.uppercase()?.ifBlank { "AUDIO" } ?: "AUDIO"
        if (isLossless) "$ext 24-BIT / LOSSLESS" else "$ext STEREO"
    }

    val colorMatrix = remember(artDesat) {
        ColorMatrix().apply { setToSaturation(if (grayscaleArtwork) 0f else artDesat) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(primaryBase)
            .pointerInput(activeOverlay) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (activeOverlay == AtlusOverlay.NONE && dragAmount > 28f) {
                        onMinimize()
                    }
                }
            }
    ) {
        // 1. Asymmetric Full-Bleed Album Artwork (Upper 2/3 anchored top-right + diagonal mask)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    scaleX = artZoom
                    scaleY = artZoom
                    translationX = (if (reducedMotion) 0f else gyroX) + (displayedProgress - 0.5f) * -28f
                    translationY = if (reducedMotion) 0f else gyroY
                }
        ) {
            val artModel = deezerArt ?: song?.albumId?.takeIf { it > 0L }?.let { "content://media/external/audio/albumart/$it" }
            if (artModel != null) {
                AsyncImage(
                    model = artModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(accentSlash.copy(alpha = 0.35f), primaryBase)))
                )
            }

            // Animated caustic rays + diagonal halftone texture + rising ambient specks
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val rayShift = if (playback.isPlaying && !reducedMotion) causticPhase * w * 0.4f else 0f
                val rayAlpha = if (playback.isPlaying) 0.14f else 0.05f
                for (i in 0..3) {
                    val x = ((i * w * 0.32f + rayShift) % (w * 1.4f)) - w * 0.2f
                    val p = Path().apply {
                        moveTo(x, 0f)
                        lineTo(x + 70f, 0f)
                        lineTo(x - 130f, h)
                        lineTo(x - 200f, h)
                        close()
                    }
                    drawPath(p, color = secondaryHighlight.copy(alpha = rayAlpha))
                }

                // 16% opacity diagonal halftone dots
                val step = 22f
                val dotColor = Color.Black.copy(alpha = if (activeOverlay == AtlusOverlay.LYRICS) 0.34f else 0.16f)
                var yy = 0f
                var rowIdx = 0
                while (yy < h) {
                    val offset = if (rowIdx % 2 == 0) 0f else step / 2f
                    var xx = offset
                    while (xx < w) {
                        val sizeFactor = (yy / h).coerceIn(0.1f, 1f)
                        drawCircle(dotColor, radius = 2.6f * sizeFactor, center = Offset(xx, yy))
                        xx += step
                    }
                    yy += step
                    rowIdx++
                }

                // Sparse rising particles
                if (!reducedMotion && playback.isPlaying) {
                    for (i in 0..7) {
                        val px = ((i * 97 + 41) % 100) / 100f * w
                        val py = ((1f - ((causticPhase + i * 0.17f) % 1f)) * h)
                        drawCircle(
                            color = secondaryHighlight.copy(alpha = 0.28f),
                            radius = (2f + (i % 3) * 1.2f),
                            center = Offset(px, py)
                        )
                    }
                }

                // Fast outward ripple on resume
                if (playRippleProgress.value > 0f && playRippleProgress.value < 1f) {
                    val r = playRippleProgress.value * w * 0.9f
                    drawCircle(
                        color = accentSlash.copy(alpha = (1f - playRippleProgress.value) * 0.55f),
                        radius = r,
                        center = Offset(w * 0.5f, h * 0.55f),
                        style = Stroke(width = 8f * (1f - playRippleProgress.value) + 2f)
                    )
                }
            }

            // Diagonal ink gradient mask blending artwork into dark command deck below
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.36f to primaryBase.copy(alpha = 0.24f),
                            0.74f to primaryBase.copy(alpha = 0.88f),
                            1f to primaryBase
                        )
                    )
            )
            if (activeOverlay == AtlusOverlay.LYRICS) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
            }
        }

        // Bold diagonal decorative shards framing right & bottom edge
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val shard = Path().apply {
                moveTo(w * 0.82f, 0f)
                lineTo(w * 0.90f, 0f)
                lineTo(w, h * 0.34f)
                lineTo(w, h * 0.20f)
                close()
            }
            drawPath(shard, accentSlash.copy(alpha = 0.72f))
        }

        // 2. Main Interactive Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Row: Date / Moon HUD (Left) + Close/More pill (Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Clickable Date / Moon HUD with coin-flip skew
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = entryHudAlpha.value
                            rotationZ = if (reducedMotion) 0f else -6f
                            rotationY = dateFlipRot
                            cameraDistance = 12 * density
                        }
                        .clip(SlantedShape(18f))
                        .background(Color(0xFF070A10))
                        .border(2.dp, accentSlash, SlantedShape(18f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dateFlipped = !dateFlipped
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    if (dateFlipRot <= 90f) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = dateInfo.first,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    fontStyle = FontStyle.Italic,
                                    color = Color.White,
                                    letterSpacing = (-1).sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color.White)
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = dateInfo.second,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.Black
                                    )
                                }
                                // Moon phase icon
                                Canvas(modifier = Modifier.size(18.dp)) {
                                    drawCircle(Color.White.copy(alpha = 0.25f), style = Stroke(2f))
                                    val sweep = if (moonPhase < 0.5f) 180f else -180f
                                    drawArc(
                                        color = accentSlash,
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = true
                                    )
                                }
                            }
                            Text(
                                text = dateInfo.third,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontStyle = FontStyle.Italic,
                                color = accentSlash,
                                letterSpacing = 1.2.sp
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.graphicsLayer { rotationY = 180f },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${song?.playCount ?: 0} PLAYS",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                fontStyle = FontStyle.Italic,
                                color = accentSlash
                            )
                            Text(
                                text = "LOCAL TRACK STATS",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                // Minimal angled BACK & MORE badges
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer { rotationZ = if (reducedMotion) 0f else -6f }
                            .clip(SlantedShape(12f))
                            .background(Color(0xFF070A10).copy(alpha = 0.88f))
                            .border(1.5.dp, Color.White.copy(alpha = 0.45f), SlantedShape(12f))
                            .clickable {
                                onTap()
                                if (activeOverlay != AtlusOverlay.NONE) activeOverlay = AtlusOverlay.NONE
                                else onMinimize()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (activeOverlay != AtlusOverlay.NONE) "BACK" else "EXIT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .graphicsLayer { rotationZ = if (reducedMotion) 0f else -6f }
                            .clip(SlantedShape(10f))
                            .background(Color(0xFF070A10).copy(alpha = 0.88f))
                            .border(1.5.dp, accentSlash, SlantedShape(10f))
                            .clickable { onTap(); onOpenMenu() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "•••",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = accentSlash
                        )
                        menuContent()
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // 3. Lower Deck: Either Main Atlus Command View, Inline Lyrics Overlay, or Queue Page
            AnimatedContent(
                targetState = activeOverlay,
                transitionSpec = {
                    val dur = if (reducedMotion) 120 else 280
                    (slideInHorizontally(tween(dur, easing = AtlusEase)) { if (targetState == AtlusOverlay.NONE) -it / 4 else it / 3 } + fadeIn(tween(dur))) togetherWith
                        (slideOutHorizontally(tween(dur, easing = AtlusEase)) { if (targetState == AtlusOverlay.NONE) it / 3 else -it / 4 } + fadeOut(tween(dur / 2)))
                },
                label = "atlus_overlay"
            ) { overlay ->
                when (overlay) {
                    AtlusOverlay.LYRICS -> {
                        AtlusLyricsPanel(
                            lyrics = lyrics,
                            positionMs = playback.positionMs,
                            accentSlash = accentSlash,
                            contrastInk = contrastInk,
                            reducedMotion = reducedMotion,
                            onSeekTo = onSeekTo,
                            onBack = { activeOverlay = AtlusOverlay.NONE },
                            onOpenFullLyrics = onOpenLyrics
                        )
                    }
                    AtlusOverlay.QUEUE -> {
                        AtlusQueuePanel(
                            queue = playback.queue,
                            currentIndex = playback.currentIndex,
                            accentSlash = accentSlash,
                            contrastInk = contrastInk,
                            grayscale = grayscaleArtwork,
                            onSelect = { idx ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayQueueIndex(idx)
                            },
                            onBack = { activeOverlay = AtlusOverlay.NONE }
                        )
                    }
                    else -> {
                        // Main Persona Command Deck
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            // Floating mini angled album cover shard
                            Box(
                                modifier = Modifier
                                    .padding(start = 22.dp, bottom = 4.dp)
                                    .offset {
                                        val dy = if (reducedMotion) 0f else (if (playback.isPlaying) floatDrift else shardDrop)
                                        IntOffset(0, dy.dp.roundToPx())
                                    }
                                    .graphicsLayer { rotationZ = if (reducedMotion) 0f else -5.5f }
                                    .size(96.dp)
                                    .shadow(16.dp, RoundedCornerShape(4.dp))
                                    .border(2.5.dp, Color.White, RoundedCornerShape(4.dp))
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black)
                            ) {
                                MonochromeArtwork(
                                    albumId = song?.albumId ?: 0L,
                                    customUri = deezerArt,
                                    grayscale = grayscaleArtwork,
                                    seed = (song?.id ?: 0L).toInt(),
                                    cornerRadius = 4.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Track Title Banner (black slanted bar slamming from right)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.92f)
                                    .graphicsLayer { rotationZ = if (reducedMotion) 0f else -6.5f }
                                    .offset(x = (-8).dp)
                                    .background(Color(0xFF05070C))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.22f))
                                    .padding(start = 24.dp, end = 22.dp, top = 8.dp, bottom = 8.dp)
                            ) {
                                Column {
                                    Text(
                                        text = (song?.title ?: "NO TRACK").uppercase(),
                                        fontSize = 23.sp,
                                        fontWeight = FontWeight.Black,
                                        fontStyle = FontStyle.Italic,
                                        color = Color.White,
                                        maxLines = 1,
                                        modifier = Modifier.basicMarquee()
                                    )
                                    Text(
                                        text = song?.artist ?: "MONOTONE",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontStyle = FontStyle.Italic,
                                        color = secondaryHighlight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable { onTap(); onOpenArtist() }
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            // Staggered Skewed Command Menu Rows
                            val commands = listOf(
                                if (playback.isPlaying) "PAUSE" else "PLAY",
                                "NEXT TRACK",
                                "PREVIOUS",
                                "LYRICS",
                                "LOOP",
                                "QUEUE"
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                commands.forEachIndexed { idx, label ->
                                    val isPlayRow = idx == 0
                                    val isFlashing = flashRow == label
                                    val staggerOffset = if (reducedMotion) 0f else {
                                        val rowP = ((entryMenuProgress.value - idx * 0.06f) / 0.65f).coerceIn(0f, 1f)
                                        (1f - rowP) * -220f
                                    }
                                    val rowInteraction = remember { MutableInteractionSource() }
                                    val pressed by rowInteraction.collectIsPressedAsState()
                                    val pressScaleY by animateFloatAsState(if (pressed) 0.92f else 1f, tween(80), label = "row_sy_$idx")
                                    val pressTx by animateFloatAsState(if (pressed) 6f else 0f, tween(80), label = "row_tx_$idx")

                                    val rowBg = when {
                                        isPlayRow -> accentSlash
                                        isFlashing -> Color.White
                                        else -> Color(0xFF04060B).copy(alpha = 0.88f)
                                    }
                                    val rowInk = when {
                                        isPlayRow -> contrastInk
                                        isFlashing -> Color.Black
                                        else -> Color.White
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth(if (isPlayRow) 1.0f else 0.78f - idx * 0.02f)
                                            .graphicsLayer {
                                                rotationZ = if (reducedMotion) 0f else -6.5f
                                                translationX = staggerOffset + pressTx
                                                scaleY = pressScaleY
                                            }
                                            .background(rowBg)
                                            .clickable(
                                                interactionSource = rowInteraction,
                                                indication = null,
                                                onClick = {
                                                    onTap()
                                                    when (idx) {
                                                        0 -> {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            scope.launch {
                                                                pauseWipeProgress.snapTo(0f)
                                                                pauseWipeProgress.animateTo(1f, tween(180, easing = AtlusEase))
                                                            }
                                                            if (!playback.isPlaying && !reducedMotion) {
                                                                scope.launch {
                                                                    playRippleProgress.snapTo(0f)
                                                                    playRippleProgress.animateTo(1f, tween(420, easing = AtlusEase))
                                                                }
                                                            }
                                                            onTogglePlayPause()
                                                        }
                                                        1 -> {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            slashDirection = 1
                                                            scope.launch {
                                                                flashRow = "NEXT TRACK"
                                                                delay(90)
                                                                flashRow = null
                                                            }
                                                            onNext()
                                                        }
                                                        2 -> {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            slashDirection = -1
                                                            scope.launch {
                                                                flashRow = "PREVIOUS"
                                                                delay(90)
                                                                flashRow = null
                                                            }
                                                            onPrevious()
                                                        }
                                                        3 -> {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            activeOverlay = AtlusOverlay.LYRICS
                                                        }
                                                        4 -> {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onCycleRepeat()
                                                        }
                                                        5 -> {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            activeOverlay = AtlusOverlay.QUEUE
                                                        }
                                                    }
                                                }
                                            )
                                            .padding(start = 18.dp, end = 18.dp, top = if (isPlayRow) 7.dp else 4.dp, bottom = if (isPlayRow) 7.dp else 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isPlayRow) {
                                            Text(
                                                text = ">",
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Black,
                                                fontStyle = FontStyle.Italic,
                                                color = Color.White,
                                                modifier = Modifier
                                                    .offset(x = (if (playback.isPlaying && !reducedMotion) chevronNudge else 0f).dp)
                                                    .padding(end = 10.dp)
                                            )
                                        }
                                        Text(
                                            text = label,
                                            fontSize = if (isPlayRow) 27.sp else 21.sp,
                                            fontWeight = FontWeight.Black,
                                            fontStyle = FontStyle.Italic,
                                            color = rowInk,
                                            letterSpacing = (-0.5).sp
                                        )
                                        if (idx == 4) {
                                            Spacer(Modifier.width(12.dp))
                                            // Spinning sharp geometric ring + badge (ALL / 1)
                                            Canvas(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .rotate(loopSpin)
                                            ) {
                                                drawArc(
                                                    color = if (playback.repeatState == RepeatState.OFF) Color.White.copy(alpha = 0.45f) else accentSlash,
                                                    startAngle = 0f,
                                                    sweepAngle = 140f,
                                                    useCenter = false,
                                                    style = Stroke(3f, cap = StrokeCap.Butt)
                                                )
                                                drawArc(
                                                    color = if (playback.repeatState == RepeatState.OFF) Color.White.copy(alpha = 0.45f) else accentSlash,
                                                    startAngle = 180f,
                                                    sweepAngle = 140f,
                                                    useCenter = false,
                                                    style = Stroke(3f, cap = StrokeCap.Butt)
                                                )
                                            }
                                            if (playback.repeatState != RepeatState.OFF) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = if (playback.repeatState == RepeatState.ONE) "1" else "ALL",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Black,
                                                    fontStyle = FontStyle.Italic,
                                                    color = contrastInk,
                                                    modifier = Modifier
                                                        .clip(SlantedShape(8f))
                                                        .background(accentSlash)
                                                        .padding(horizontal = 8.dp, vertical = 1.dp)
                                                )
                                                if (playback.repeatState == RepeatState.ONE && !reducedMotion) {
                                                    Spacer(Modifier.width(6.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .alpha(0.4f + 0.6f * sin(loopDotPhase * 2 * PI).toFloat().coerceAtLeast(0f))
                                                            .clip(CircleShape)
                                                            .background(accentSlash)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            // 4. Skewed Interactive TIME & QUALITY Gauges (Bottom-Right)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 16.dp),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Interactive TIME Gauge
                                val barScaleY by animateFloatAsState(if (isScrubbing) 1.45f else 1f, tween(120, easing = AtlusEase), label = "time_sy")
                                Box(contentAlignment = Alignment.TopCenter) {
                                    if (isScrubbing) {
                                        Text(
                                            text = formatDuration(shownTimeMs),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            fontStyle = FontStyle.Italic,
                                            color = contrastInk,
                                            modifier = Modifier
                                                .offset(y = (-24).dp)
                                                .graphicsLayer { rotationZ = if (reducedMotion) 0f else -6.5f }
                                                .clip(SlantedShape(8f))
                                                .background(accentSlash)
                                                .padding(horizontal = 10.dp, vertical = 2.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth(0.76f)
                                            .graphicsLayer { rotationZ = if (reducedMotion) 0f else -6.5f },
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "TIME",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                fontStyle = FontStyle.Italic,
                                                color = accentSlash
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "${formatDuration(shownTimeMs)} / ${formatDuration(durationMs)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontStyle = FontStyle.Italic,
                                                color = Color.White
                                            )
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .graphicsLayer { scaleY = barScaleY }
                                                .clip(SlantedShape(8f))
                                                .background(Color(0xFF04060B))
                                                .border(1.5.dp, accentSlash, SlantedShape(8f))
                                                .pointerInput(durationMs) {
                                                    detectTapGestures { offset ->
                                                        val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                                        onSeekTo((f * durationMs).toLong())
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
                                                            val targetMs = (scrubProgress * durationMs).toLong()
                                                            isScrubbing = false
                                                            onSeekTo(targetMs)
                                                            scope.launch {
                                                                seekFlashProgress.snapTo(1f)
                                                                seekFlashProgress.animateTo(0f, tween(220))
                                                            }
                                                        },
                                                        onDragCancel = { isScrubbing = false }
                                                    )
                                                }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(displayedProgress)
                                                    .background(
                                                        if (seekFlashProgress.value > 0.1f) Color.White
                                                        else accentSlash
                                                    )
                                            )
                                        }
                                    }
                                }

                                // QUALITY Gauge (tappable -> Persona weapon-stats popup)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth(0.72f)
                                        .graphicsLayer { rotationZ = if (reducedMotion) 0f else -6.5f }
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            activeOverlay = AtlusOverlay.QUALITY
                                        }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "QUALITY",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            fontStyle = FontStyle.Italic,
                                            color = Color.White.copy(alpha = 0.72f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = qualityText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontStyle = FontStyle.Italic,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(9.dp)
                                            .clip(SlantedShape(8f))
                                            .background(Color(0xFF04060B))
                                            .border(1.5.dp, Color.White, SlantedShape(8f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(if (isLossless) 0.92f else 0.64f)
                                                .background(Color.White)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Angled Persona Signal-Path / Quality Popup Card
        if (activeOverlay == AtlusOverlay.QUALITY) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable { activeOverlay = AtlusOverlay.NONE },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .graphicsLayer { rotationZ = if (reducedMotion) 0f else -4f }
                        .clip(SlantedShape(20f))
                        .background(Color(0xFF070B14))
                        .border(2.5.dp, accentSlash, SlantedShape(20f))
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SIGNAL PATH // STATS",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = accentSlash
                    )
                    QualityStatRow("CODEC", song?.mimeType?.ifBlank { "UNKNOWN" }?.uppercase() ?: "UNKNOWN")
                    QualityStatRow("PROFILE", if (isLossless) "LOSSLESS" else "STANDARD")
                    QualityStatRow("FILE SIZE", "${((song?.sizeBytes ?: 0L) / 1048576.0).let { "%.1f MB".format(it) }}")
                    QualityStatRow("SPATIAL", if (spatialAudioEnabled) "ENABLED" else "OFF")
                    QualityStatRow("BPM EST.", "${bpm.roundToInt()} BPM")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "TAP ANYWHERE TO CLOSE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                }
            }
        }

        // 2-frame crisp white entry flash
        if (entryFlashAlpha.value > 0f) {
            Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = entryFlashAlpha.value * 0.25f)))
        }

        // 380 ms Diagonal Cut-In Slash Wipe on Track Change
        if (slashProgress.value > 0f && slashProgress.value < 1f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = slashProgress.value
                val w = size.width
                val h = size.height
                val offset = (if (slashDirection > 0) p else (1f - p)) * (w + h) - h * 0.5f
                val band = Path().apply {
                    moveTo(offset - 160f, 0f)
                    lineTo(offset + 180f, 0f)
                    lineTo(offset - 220f, h)
                    lineTo(offset - 560f, h)
                    close()
                }
                drawPath(band, accentSlash)
                val edge = Path().apply {
                    moveTo(offset + 180f, 0f)
                    lineTo(offset + 210f, 0f)
                    lineTo(offset - 190f, h)
                    lineTo(offset - 220f, h)
                    close()
                }
                drawPath(edge, Color.White)
            }
        }
    }
}

@Composable
private fun QualityStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.65f)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            color = Color.White
        )
    }
}

@Composable
private fun AtlusLyricsPanel(
    lyrics: LyricsCacheEntity?,
    positionMs: Long,
    accentSlash: Color,
    contrastInk: Color,
    reducedMotion: Boolean,
    onSeekTo: (Long) -> Unit,
    onBack: () -> Unit,
    onOpenFullLyrics: () -> Unit
) {
    val (lines, isSynced) = remember(lyrics) { parseAtlusLyrics(lyrics) }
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.76f)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount ->
                    if (dragAmount > 28f) onBack()
                }
            }
    ) {
        if (lines.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().clickable { onOpenFullLyrics() }.padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "NO LYRICS FOUND",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    color = accentSlash
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "TAP TO FETCH ONLINE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 28.dp, horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(lines, key = { i, l -> "${i}_${l.timeMs}" }) { idx, line ->
                    val current = isSynced && idx == activeIdx
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (current) 0.96f else 0.86f)
                            .graphicsLayer { rotationZ = if (reducedMotion) 0f else -4f }
                            .clip(SlantedShape(12f))
                            .background(if (current) accentSlash else Color(0xFF04060B).copy(alpha = 0.82f))
                            .clickable {
                                if (isSynced) onSeekTo(line.timeMs) else onOpenFullLyrics()
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = line.text,
                            fontSize = if (current) 18.sp else 14.sp,
                            fontWeight = if (current) FontWeight.Black else FontWeight.SemiBold,
                            fontStyle = FontStyle.Italic,
                            color = if (current) contrastInk else Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AtlusQueuePanel(
    queue: List<SongEntity>,
    currentIndex: Int,
    accentSlash: Color,
    contrastInk: Color,
    grayscale: Boolean,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.76f)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount ->
                    if (dragAmount > 28f) onBack()
                }
            }
            .padding(horizontal = 14.dp)
    ) {
        Text(
            text = "UP NEXT // ${queue.size} TRACKS",
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            color = accentSlash,
            modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            itemsIndexed(queue, key = { i, s -> "${i}_${s.id}" }) { idx, track ->
                val isCurrent = idx == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { rotationZ = -3f }
                        .clip(SlantedShape(12f))
                        .background(if (isCurrent) accentSlash else Color(0xFF04060B).copy(alpha = 0.90f))
                        .border(1.5.dp, if (isCurrent) Color.White else accentSlash.copy(alpha = 0.45f), SlantedShape(12f))
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonochromeArtwork(
                        albumId = track.albumId,
                        grayscale = grayscale,
                        modifier = Modifier.size(38.dp),
                        cornerRadius = 4.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title.uppercase(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            color = if (isCurrent) contrastInk else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) contrastInk.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (isCurrent) "NOW" else "${idx + 1}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = if (isCurrent) contrastInk else accentSlash
                    )
                }
            }
        }
    }
}
