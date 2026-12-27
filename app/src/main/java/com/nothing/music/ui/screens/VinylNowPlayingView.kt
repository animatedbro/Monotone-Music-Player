package com.nothing.music.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.playback.PlaybackUiState
import com.nothing.music.playback.RepeatState
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.MonotonePredictiveBackHandler
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.widget.WidgetBitmapRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.exp
import kotlin.math.sin

/**
 * Refined walnut-turntable Vinyl Now Playing screen:
 * - Unclipped sleeve → vinyl drop choreography: sleeve sits IN FRONT of the emerging vinyl
 *   above the bare strobe platter; vinyl lands cleanly onto the exact spindle center
 * - Reverse close choreography wired to Minimize arrow, swipe-down gesture & predictive back
 * - Dark espresso-walnut plinth angled -5.2° with warm top-left lighting, corner vignette,
 *   metallic screws, dual rotary knobs & warm-ivory pill power switch
 * - High-contrast dual specular sheen wedges on spinning microgrooves with real inertia coast-down
 * - Slim articulated brushed-silver tonearm with angled gold headshell & dark metallic cartridge
 */
@Composable
fun VinylNowPlayingView(
    song: SongEntity?,
    playback: PlaybackUiState,
    deezerArt: String?,
    fallbackTone: Color,
    grayscaleArtwork: Boolean,
    reducedMotion: Boolean,
    onTap: () -> Unit,
    onMinimize: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenArtist: (String) -> Unit,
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
    menuContent: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Extract vibrant per-track adaptive accent color from album artwork
    var extractedAccent by remember { mutableStateOf(Color(0xFFD76B59)) }
    val albumId = song?.albumId ?: 0L
    LaunchedEffect(albumId, fallbackTone) {
        val accentInt = withContext(Dispatchers.IO) {
            WidgetBitmapRenderer.extractAdaptiveAccent(
                context = context,
                albumId = albumId,
                fallback = AndroidColor.parseColor("#D76B59")
            )
        }
        extractedAccent = if (albumId > 0L) {
            Color(accentInt)
        } else {
            fallbackTone.takeIf { it.luminance() > 0.12f } ?: Color(0xFFD76B59)
        }
    }
    val accent by animateColorAsState(
        targetValue = extractedAccent,
        animationSpec = tween(if (reducedMotion) 0 else 700, easing = FastOutSlowInEasing),
        label = "vinylAccent"
    )
    val accentContent = if (accent.luminance() > 0.55f) Color(0xFF141212) else Color.White

    // Staged open/close choreography matching physical vinyl sleeve slip-off & tuck-back:
    // sleeveSlide: 0f = centered above deck holding vinyl, 1f = slipped completely off to the side
    val deckEntry = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val vinylDrop = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val sleeveAlpha = remember { Animatable(if (reducedMotion) 0f else 1f) }
    val sleeveSlide = remember { Animatable(if (reducedMotion) 1f else 0f) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            sleeveAlpha.snapTo(1f)
            sleeveSlide.snapTo(0f)
            vinylDrop.snapTo(0f)
            // Phase 1: deck glides up with bare strobe platter visible underneath
            launch {
                deckEntry.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
            // Phase 2: vinyl visibly slides DOWN out from underneath the sleeve onto the spindle
            delay(210)
            launch {
                vinylDrop.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.84f,
                        stiffness = 190f
                    )
                )
            }
            // Phase 3: sleeve slips cleanly OFF to the left side revealing the full turntable & vinyl
            delay(330)
            launch {
                sleeveSlide.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
                )
            }
            delay(240)
            sleeveAlpha.animateTo(0f, animationSpec = tween(220))
        } else {
            deckEntry.snapTo(1f)
            vinylDrop.snapTo(1f)
            sleeveSlide.snapTo(1f)
            sleeveAlpha.snapTo(0f)
        }
    }

    // Re-trigger sleeve slide-in + vinyl drop when skipping to another track
    LaunchedEffect(song?.id) {
        if (song != null && !reducedMotion && vinylDrop.value >= 0.99f && !isClosing) {
            sleeveSlide.snapTo(0.85f)
            sleeveAlpha.snapTo(0.95f)
            vinylDrop.snapTo(0.14f)
            launch {
                sleeveSlide.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                delay(120)
                sleeveSlide.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            }
            launch {
                delay(100)
                vinylDrop.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 215f)
                )
            }
            launch {
                delay(420)
                sleeveAlpha.animateTo(0f, tween(220))
            }
        }
    }

    fun triggerClose() {
        if (isClosing) return
        isClosing = true
        onTap()
        if (reducedMotion) {
            onMinimize()
            return
        }
        scope.launch {
            // Phase 1: sleeve glides back IN from the side while vinyl lifts UP off the platter
            sleeveSlide.snapTo(1f)
            launch { sleeveAlpha.animateTo(1f, tween(160)) }
            launch { sleeveSlide.animateTo(0f, tween(260, easing = FastOutSlowInEasing)) }
            launch {
                delay(60)
                vinylDrop.animateTo(0.0f, tween(320, easing = FastOutSlowInEasing))
            }
            // Phase 2: once vinyl tucks back inside the sleeve, slide deck & sleeve smoothly away
            delay(280)
            launch { sleeveAlpha.animateTo(0f, tween(200)) }
            deckEntry.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
            onMinimize()
        }
    }

    // Intercept system predictive back so Vinyl always runs its reverse close animation
    MonotonePredictiveBackHandler(enabled = !isClosing) {
        triggerClose()
    }

    // Tonearm pivots cleanly onto the outer groove only once seated and playing
    val isArmOnRecord = playback.isPlaying && !isClosing && vinylDrop.value > 0.90f
    val tonearmAngle by animateFloatAsState(
        targetValue = if (isArmOnRecord) 24.5f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 560, easing = FastOutSlowInEasing),
        label = "tonearmPivot"
    )

    // Real inertia vinyl rotation (smooth spin up & natural coast-down on pause)
    var spinDegrees by remember { mutableFloatStateOf(0f) }
    var angularVelocity by remember { mutableFloatStateOf(0f) }
    var wavePhase by remember { mutableFloatStateOf(0f) }
    val waveAmp by animateFloatAsState(
        targetValue = if (playback.isPlaying && !reducedMotion) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 360),
        label = "waveAmp"
    )

    LaunchedEffect(playback.isPlaying, isClosing, reducedMotion) {
        if (reducedMotion) {
            angularVelocity = 0f
            return@LaunchedEffect
        }
        val targetVel = if (playback.isPlaying && !isClosing) 52f else 0f
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val damping = if (targetVel > angularVelocity) 3.0f else 2.1f
                    angularVelocity += (targetVel - angularVelocity) * (1f - exp(-damping * dt))
                    spinDegrees = (spinDegrees + angularVelocity * dt) % 360f
                    if (playback.isPlaying) {
                        wavePhase = (wavePhase + dt * 3.8f) % (2f * Math.PI.toFloat())
                    }
                }
                lastNs = ns
            }
            if (targetVel == 0f && angularVelocity < 0.08f) {
                angularVelocity = 0f
                break
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D).copy(alpha = 0.72f * deckEntry.value))
            .pointerInput(Unit) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) totalDrag += dragAmount
                        if (totalDrag > 96f) triggerClose()
                    }
                )
            }
    ) {
        // Blurred ambient album-art backdrop tinted with track accent
        MonochromeArtwork(
            albumId = albumId,
            customUri = deezerArt,
            grayscale = grayscaleArtwork,
            seed = (song?.id ?: 0L).toInt(),
            cornerRadius = 0.dp,
            modifier = Modifier
                .fillMaxSize()
                .blur(58.dp)
                .graphicsLayer {
                    alpha = 0.56f * deckEntry.value
                    scaleX = 1.2f
                    scaleY = 1.2f
                }
        )
        // Soft atmospheric scrim (fades cleanly over Home on open/close)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = deckEntry.value }
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.48f),
                        0.32f to accent.copy(alpha = 0.14f),
                        0.68f to Color.Black.copy(alpha = 0.72f),
                        1.0f to Color.Black.copy(alpha = 0.94f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: minimize pill + subtle status pill + overflow menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = deckEntry.value },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable { triggerClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Minimize",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (playback.isPlaying) accent else Color.White.copy(alpha = 0.45f))
                    )
                    Text(
                        text = if (playback.isPlaying) "33⅓ RPM" else "STANDBY",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable { onTap(); onOpenMenu() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    menuContent()
                }
            }

            Spacer(Modifier.weight(1f))

            // Turntable Stage (UNCLIPPED so vinyl visibly drops from sleeve above onto the bare strobe platter)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.06f)
                    .graphicsLayer { clip = false },
                contentAlignment = Alignment.Center
            ) {
                // Tilted deck frame (unclipped outer container; wood plinth itself is clipped cleanly to 14.dp)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth(0.97f)
                        .aspectRatio(1.26f)
                        .graphicsLayer {
                            clip = false
                            val entry = deckEntry.value
                            translationY = (1f - entry) * 560f
                            rotationZ = -5.2f * entry
                            alpha = entry.coerceIn(0f, 1f)
                        }
                ) {
                    // Layer 1: Espresso-Walnut Plinth, Corner Screws, Rotary Knobs, Warm-Ivory Switch & Bare Strobe Platter
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .shadow(
                                elevation = 30.dp,
                                shape = RoundedCornerShape(14.dp),
                                ambientColor = Color.Black,
                                spotColor = Color.Black
                            )
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        val w = size.width
                        val h = size.height

                        // Deep espresso-walnut base gradient with warm top-left falloff
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF472C1A),
                                    Color(0xFF321E11),
                                    Color(0xFF23150C),
                                    Color(0xFF190F09)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(w, h)
                            ),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                        )

                        // Organic varied-width wood grain streaks
                        var gy = h * 0.025f
                        var gIdx = 0
                        while (gy < h) {
                            val grainAlpha = when (gIdx % 5) {
                                0 -> 0.16f
                                2 -> 0.09f
                                else -> 0.05f
                            }
                            val tiltDrift = when (gIdx % 4) {
                                0 -> 4f
                                1 -> -3f
                                2 -> 2f
                                else -> -1.5f
                            }
                            drawLine(
                                color = if (gIdx % 2 == 0) Color(0xFF120A05).copy(alpha = grainAlpha) else Color(0xFF6B4429).copy(alpha = grainAlpha),
                                start = Offset(0f, gy),
                                end = Offset(w, gy + tiltDrift),
                                strokeWidth = when (gIdx % 6) {
                                    0 -> 4.2f
                                    3 -> 2.8f
                                    else -> 1.3f
                                }
                            )
                            gy += h * (if (gIdx % 3 == 0) 0.036f else 0.026f)
                            gIdx++
                        }

                        // Soft top-left lighting wash & corner vignette
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF8C5D39).copy(alpha = 0.18f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.36f)
                                ),
                                center = Offset(w * 0.18f, h * 0.12f),
                                radius = w * 1.1f
                            ),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                        )

                        // Outer bevel rim highlight
                        drawRoundRect(
                            color = Color(0xFF7B5436).copy(alpha = 0.42f),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                            style = Stroke(width = 1.6.dp.toPx())
                        )

                        // Inner recessed bezel frame
                        val pad = w * 0.03f
                        drawRoundRect(
                            color = Color(0xFF0E0905).copy(alpha = 0.6f),
                            topLeft = Offset(pad, pad),
                            size = Size(w - pad * 2f, h - pad * 2f),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                            style = Stroke(width = 1.2.dp.toPx())
                        )

                        // Brushed-metal corner screws
                        val screwInset = w * 0.052f
                        listOf(
                            Offset(screwInset, screwInset),
                            Offset(w - screwInset, screwInset),
                            Offset(screwInset, h - screwInset),
                            Offset(w - screwInset, h - screwInset)
                        ).forEach { pos ->
                            drawCircle(color = Color(0xFF8E7B68), radius = 2.6.dp.toPx(), center = pos)
                            drawCircle(color = Color(0xFF2B2118), radius = 1.3.dp.toPx(), center = pos)
                        }

                        // Platter center & strobe groove markings (visible when vinyl lifts/drops)
                        val platterCx = w * 0.42f
                        val platterCy = h * 0.50f
                        val platterR = h * 0.415f

                        drawCircle(color = Color(0xFF0E0E10), radius = platterR + 5.dp.toPx(), center = Offset(platterCx, platterCy))
                        drawCircle(color = Color(0xFF1D1C1F), radius = platterR, center = Offset(platterCx, platterCy))

                        var sr = platterR * 0.22f
                        while (sr < platterR * 0.96f) {
                            drawCircle(
                                color = Color(0xFF3E3C42).copy(alpha = 0.52f),
                                radius = sr,
                                center = Offset(platterCx, platterCy),
                                style = Stroke(width = 0.8.dp.toPx())
                            )
                            sr += platterR * 0.085f
                        }

                        // Metallic spindle pin
                        drawCircle(color = Color(0xFFD6CEC4), radius = 3.2.dp.toPx(), center = Offset(platterCx, platterCy))

                        // Bottom-left brushed-metal rotary knobs
                        val knobY = h * 0.89f
                        listOf(w * 0.082f, w * 0.142f).forEach { kx ->
                            drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = 7.5.dp.toPx(), center = Offset(kx + 1f, knobY + 2f))
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFCFC7BE), Color(0xFF5D5752)),
                                    center = Offset(kx - 2f, knobY - 2f)
                                ),
                                radius = 6.5.dp.toPx(),
                                center = Offset(kx, knobY)
                            )
                            drawCircle(color = Color(0xFF231F1D), radius = 4.6.dp.toPx(), center = Offset(kx, knobY), style = Stroke(0.9.dp.toPx()))
                        }

                        // Bottom-right subtle warm-ivory pill power switch (soft glow only when playing)
                        val swW = 22.dp.toPx()
                        val swH = 7.5.dp.toPx()
                        val swX = w * 0.81f
                        val swY = h * 0.89f - swH / 2f
                        if (playback.isPlaying) {
                            drawRoundRect(
                                color = Color(0xFFF3E9DC).copy(alpha = 0.28f),
                                topLeft = Offset(swX - 4f, swY - 3f),
                                size = Size(swW + 8f, swH + 6f),
                                cornerRadius = CornerRadius(swH, swH)
                            )
                        }
                        drawRoundRect(
                            color = Color(0xFF120E0B),
                            topLeft = Offset(swX - 1.5f, swY - 1.5f),
                            size = Size(swW + 3f, swH + 3f),
                            cornerRadius = CornerRadius(swH, swH)
                        )
                        drawRoundRect(
                            color = if (playback.isPlaying) Color(0xFFF5EDE2) else Color(0xFF9F968C),
                            topLeft = Offset(swX, swY),
                            size = Size(swW, swH),
                            cornerRadius = CornerRadius(swH, swH)
                        )
                    }

                    // Layer 2: Unclipped Vinyl Record aligned dead-center to spindle (0.42w, 0.50h)
                    val dropVal = vinylDrop.value
                    val vinylSize = maxHeight * 0.81f
                    val vinylLeft = (maxWidth * 0.42f) - (vinylSize / 2f)
                    val vinylTop = (maxHeight * 0.50f) - (vinylSize / 2f)
                    Box(
                        modifier = Modifier
                            .size(vinylSize)
                            .offset(x = vinylLeft, y = vinylTop)
                            .graphicsLayer {
                                val dropOffset = (1f - dropVal) * -420f
                                val sc = 0.82f + 0.18f * dropVal
                                translationY = dropOffset
                                scaleX = sc
                                scaleY = sc
                                rotationZ = spinDegrees
                            }
                            .clickable { onTap(); onTogglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        // Matte black microgroove disc + crisp opposite-quadrant specular light wedges
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            val c = Offset(size.width / 2f, size.height / 2f)

                            // Soft contact shadow under disc
                            drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = r, center = Offset(c.x + 2f, c.y + 4f))

                            // Deep vinyl body
                            drawCircle(color = Color(0xFF0E0E10), radius = r, center = c)

                            // Dense microgrooves
                            var gr = r * 0.41f
                            var gi = 0
                            while (gr < r * 0.965f) {
                                drawCircle(
                                    color = if (gi % 4 == 0) Color(0xFF2B2B32) else Color(0xFF18181D),
                                    radius = gr,
                                    center = c,
                                    style = Stroke(width = if (gi % 5 == 0) 1.25f else 0.7f)
                                )
                                gr += r * 0.025f
                                gi++
                            }

                            // Crisp dual diagonal specular sheen wedges catching overhead light
                            rotate(-36f, pivot = c) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        0.0f to Color.Transparent,
                                        0.06f to Color.White.copy(alpha = 0.24f),
                                        0.13f to Color.Transparent,
                                        0.48f to Color.Transparent,
                                        0.56f to Color.White.copy(alpha = 0.22f),
                                        0.63f to Color.Transparent,
                                        1.0f to Color.Transparent
                                    ),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = true,
                                    topLeft = Offset(c.x - r * 0.96f, c.y - r * 0.96f),
                                    size = Size(r * 1.92f, r * 1.92f)
                                )
                            }

                            // Subtle outer rim light
                            drawCircle(
                                color = Color.White.copy(alpha = 0.14f),
                                radius = r - 1f,
                                center = c,
                                style = Stroke(width = 1.1.dp.toPx())
                            )
                        }

                        // Circular Album-Art Center Label with crisp subtle rim
                        Box(
                            modifier = Modifier
                                .fillMaxSize(0.38f)
                                .shadow(4.dp, CircleShape)
                                .clip(CircleShape)
                                .border(1.2.dp, Color(0xFFDDD5CA).copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            MonochromeArtwork(
                                albumId = albumId,
                                customUri = deezerArt,
                                grayscale = grayscaleArtwork,
                                seed = (song?.id ?: 0L).toInt(),
                                cornerRadius = 0.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                            // Tiny metallic center spindle dot
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF141212))
                                    .border(1.dp, Color(0xFFE0D9D0), CircleShape)
                            )
                        }
                    }

                    // Layer 3: Slim Articulated Brushed-Silver Tonearm on top-right gimbal (always above vinyl)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val pivot = Offset(w * 0.858f, h * 0.175f)
                        val armLen = h * 0.65f

                        // Compact circular gimbal housing
                        drawCircle(color = Color.Black.copy(alpha = 0.52f), radius = 14.dp.toPx(), center = Offset(pivot.x + 1.5f, pivot.y + 2.5f))
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFF3E3A37), Color(0xFF191716)),
                                center = pivot
                            ),
                            radius = 13.5.dp.toPx(),
                            center = pivot
                        )
                        drawCircle(color = Color(0xFF8C847B), radius = 10.5.dp.toPx(), center = pivot, style = Stroke(1.dp.toPx()))

                        rotate(degrees = tonearmAngle, pivot = pivot) {
                            // Soft cast shadow beneath wand
                            drawLine(
                                color = Color.Black.copy(alpha = if (isArmOnRecord) 0.42f else 0.25f),
                                start = Offset(pivot.x + 2.5f, pivot.y - 14.dp.toPx()),
                                end = Offset(pivot.x + 4.5f, pivot.y + armLen),
                                strokeWidth = 3.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            // Balanced metallic counterweight
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(Color(0xFF635D57), Color(0xFFE4DDD4), Color(0xFF6D6760)),
                                    startX = pivot.x - 5.5.dp.toPx(),
                                    endX = pivot.x + 5.5.dp.toPx()
                                ),
                                topLeft = Offset(pivot.x - 5.5.dp.toPx(), pivot.y - 22.dp.toPx()),
                                size = Size(11.dp.toPx(), 13.dp.toPx()),
                                cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                            )

                            // Slim brushed-silver tonearm wand
                            val wandEnd = Offset(pivot.x - 1.dp.toPx(), pivot.y + armLen - 18.dp.toPx())
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(Color(0xFF96908A), Color(0xFFF5F1EB), Color(0xFF857F77))
                                ),
                                start = Offset(pivot.x, pivot.y - 9.dp.toPx()),
                                end = wandEnd,
                                strokeWidth = 2.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            // Sleek angled gold headshell + dark metallic cartridge/stylus
                            val headEnd = Offset(wandEnd.x - 11.dp.toPx(), wandEnd.y + 18.dp.toPx())
                            drawLine(
                                color = Color(0xFFD5B170),
                                start = wandEnd,
                                end = headEnd,
                                strokeWidth = 4.6.dp.toPx(),
                                cap = StrokeCap.Butt
                            )
                            drawLine(
                                color = Color(0xFF201E1D),
                                start = Offset(headEnd.x + 3.dp.toPx(), headEnd.y - 5.dp.toPx()),
                                end = Offset(headEnd.x - 1.5.dp.toPx(), headEnd.y + 2.5.dp.toPx()),
                                strokeWidth = 3.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            // Minimal gimbal cap screw
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(Color(0xFFEEE9E2), Color(0xFF666058)),
                                    center = Offset(pivot.x - 1.5f, pivot.y - 1.5f)
                                ),
                                radius = 5.5.dp.toPx(),
                                center = pivot
                            )
                        }
                    }

                    // Layer 4: Album Sleeve slips off to the side on open & slides back in to catch vinyl on close
                    if (sleeveAlpha.value > 0.01f) {
                        val sleeveSize = maxHeight * 0.60f
                        val sleeveLeft = (maxWidth * 0.42f) - (sleeveSize / 2f)
                        Box(
                            modifier = Modifier
                                .size(sleeveSize)
                                .offset(x = sleeveLeft, y = -sleeveSize * 0.58f)
                                .graphicsLayer {
                                    val slide = sleeveSlide.value
                                    alpha = sleeveAlpha.value
                                    translationX = -slide * (size.width * 2.1f)
                                    translationY = -slide * 48f
                                    rotationZ = 2.5f - (slide * 18f)
                                    scaleX = 1f - (slide * 0.12f)
                                    scaleY = 1f - (slide * 0.12f)
                                }
                                .shadow(22.dp, RoundedCornerShape(10.dp))
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            MonochromeArtwork(
                                albumId = albumId,
                                customUri = deezerArt,
                                grayscale = grayscaleArtwork,
                                seed = (song?.id ?: 0L).toInt(),
                                cornerRadius = 10.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Track Info + Favorite button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = deckEntry.value },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = song?.title ?: "Nothing Playing",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = song?.artist ?: "Tap a song to spin",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = song != null) {
                            song?.artist?.let(onOpenArtist)
                        }
                    )
                }
                IconButton(
                    onClick = { onTap(); onToggleFavorite() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(
                        imageVector = if (song?.isFavorite == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (song?.isFavorite == true) accent else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Smoother, Wider-Period Wavy Seekbar + Timestamps
            val progress = if (playback.durationMs > 0L) {
                (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            var dragFraction by remember { mutableStateOf<Float?>(null) }
            val displayedProgress = dragFraction ?: progress

            WavyExpressiveSeekbar(
                progress = displayedProgress,
                activeColor = accent,
                amplitudeFactor = waveAmp,
                phase = wavePhase,
                onSeekChange = { frac -> dragFraction = frac },
                onSeekCommit = { frac ->
                    dragFraction = null
                    onSeekTo((frac * playback.durationMs).toLong())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .graphicsLayer { alpha = deckEntry.value }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = deckEntry.value },
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration((displayedProgress * playback.durationMs).toLong()),
                    fontFamily = SpaceMonoFont,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.65f)
                )
                val remMs = (playback.durationMs - (displayedProgress * playback.durationMs).toLong()).coerceAtLeast(0L)
                Text(
                    text = "-${formatDuration(remMs)}",
                    fontFamily = SpaceMonoFont,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.65f)
                )
            }

            Spacer(Modifier.height(16.dp))

            // Expressive Transport Controls (Shuffle | [Prev] [Play/Pause Accent] [Next] | Repeat)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = deckEntry.value },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onTap(); onToggleNormalShuffle() }) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playback.normalShuffle) accent else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 60.dp, height = 54.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.11f))
                        .clickable { onTap(); onPrevious() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 72.dp, height = 58.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent)
                        .clickable { onTap(); onTogglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = accentContent,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 60.dp, height = 54.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White.copy(alpha = 0.11f))
                        .clickable { onTap(); onNext() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(onClick = { onTap(); onCycleRepeat() }) {
                    Icon(
                        imageVector = if (playback.repeatState == RepeatState.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (playback.repeatState == RepeatState.OFF) Color.White.copy(alpha = 0.55f) else accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Bottom Utility Bar (Lyrics · Queue · Smart Shuffle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer { alpha = deckEntry.value },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onTap(); onOpenLyrics() }) {
                    Icon(
                        imageVector = Icons.Default.FormatQuote,
                        contentDescription = "Lyrics",
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = { onTap(); onOpenQueue() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = "Queue",
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = { onTap(); onToggleSmartShuffle() }) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Smart Shuffle",
                        tint = if (playback.smartShuffle) accent else Color.White.copy(alpha = 0.60f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun WavyExpressiveSeekbar(
    progress: Float,
    activeColor: Color,
    amplitudeFactor: Float,
    phase: Float,
    onSeekChange: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekCommit(frac)
                }
            }
            .pointerInput(Unit) {
                var lastFrac = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        lastFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekChange(lastFrac)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        lastFrac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekChange(lastFrac)
                    },
                    onDragEnd = { onSeekCommit(lastFrac) },
                    onDragCancel = { onSeekCommit(lastFrac) }
                )
            }
    ) {
        val w = size.width
        val cy = size.height / 2f
        val strokePx = 3.2.dp.toPx()
        val pad = strokePx
        val usableW = (w - pad * 2f).coerceAtLeast(1f)
        val splitX = pad + usableW * progress.coerceIn(0f, 1f)

        // Unplayed straight muted track
        if (splitX < w - pad) {
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(splitX, cy),
                end = Offset(w - pad, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Smooth wider-wavelength sinusoidal played track
        if (splitX > pad + 1f) {
            val amp = 3.6.dp.toPx() * amplitudeFactor
            val wavelength = 30.dp.toPx()
            val path = Path()
            var x = pad
            var first = true
            while (x <= splitX) {
                val y = cy + (sin(((x - pad) / wavelength * 2f * Math.PI) - phase) * amp).toFloat()
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += 3f
            }
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Compact vertical rounded thumb pill
        val thumbW = 4.dp.toPx()
        val thumbH = 13.dp.toPx()
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(splitX - thumbW / 2f, cy - thumbH / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW, thumbW)
        )
    }
}
