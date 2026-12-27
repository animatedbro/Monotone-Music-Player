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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.alpha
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
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.widget.WidgetBitmapRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.exp
import kotlin.math.sin

/**
 * Expressive wooden-turntable Vinyl Now Playing screen inspired by tactile analog decks:
 * - Tilted walnut wood-grain plinth with beveled edge, screws, rotary knobs & power LED
 * - Staged open animation: sleeve slides in at top, vinyl emerges & drops onto the spindle
 * - Continuous 33⅓ RPM rotation with smooth inertia coast-down on pause
 * - Articulated brushed-silver tonearm pivoting smoothly onto the outer groove on Play
 * - Reverse close choreography when minimizing
 * - Adaptive per-track accent color driving backdrop tint, wavy seekbar & Play/Pause pill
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
        extractedAccent = if (albumId > 0L) Color(accentInt) else fallbackTone.takeIf { it.luminance() > 0.12f } ?: Color(0xFFD76B59)
    }
    val accent by animateColorAsState(
        targetValue = extractedAccent,
        animationSpec = tween(if (reducedMotion) 0 else 700, easing = FastOutSlowInEasing),
        label = "vinylAccent"
    )
    val accentContent = if (accent.luminance() > 0.55f) Color(0xFF141212) else Color.White

    // Staged open/close choreography
    val deckEntry = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val vinylDrop = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val sleeveAlpha = remember { Animatable(0f) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            launch {
                deckEntry.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
            launch {
                sleeveAlpha.animateTo(1f, animationSpec = tween(260))
                delay(120)
                vinylDrop.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.80f,
                        stiffness = 220f
                    )
                )
                sleeveAlpha.animateTo(0f, animationSpec = tween(280))
            }
        } else {
            deckEntry.snapTo(1f)
            vinylDrop.snapTo(1f)
            sleeveAlpha.snapTo(0f)
        }
    }

    // Re-trigger a crisp vinyl drop when skipping to a different track
    LaunchedEffect(song?.id) {
        if (song != null && !reducedMotion && vinylDrop.value >= 0.99f && !isClosing) {
            vinylDrop.snapTo(0.25f)
            sleeveAlpha.snapTo(0.9f)
            launch {
                vinylDrop.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 240f)
                )
            }
            launch {
                delay(140)
                sleeveAlpha.animateTo(0f, animationSpec = tween(280))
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
            launch { sleeveAlpha.animateTo(0.9f, tween(180)) }
            launch { vinylDrop.animateTo(0.1f, tween(280, easing = FastOutSlowInEasing)) }
            deckEntry.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
            onMinimize()
        }
    }

    // Tonearm pivots onto the vinyl only when seated on platter and playing
    val isArmOnRecord = playback.isPlaying && !isClosing && vinylDrop.value > 0.85f
    val tonearmAngle by animateFloatAsState(
        targetValue = if (isArmOnRecord) 25f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 560, easing = FastOutSlowInEasing),
        label = "tonearmPivot"
    )

    // Real inertia vinyl rotation (33⅓ RPM feel, smoothly coasts down when paused)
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
        val targetVel = if (playback.isPlaying && !isClosing) 54f else 0f // ~9 RPM calm visual read
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val damping = if (targetVel > angularVelocity) 3.2f else 2.2f
                    angularVelocity += (targetVel - angularVelocity) * (1f - exp(-damping * dt))
                    spinDegrees = (spinDegrees + angularVelocity * dt) % 360f
                    if (playback.isPlaying) {
                        wavePhase = (wavePhase + dt * 4.2f) % (2f * Math.PI.toFloat())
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
            .background(Color(0xFF0A0A0D))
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
                .blur(56.dp)
                .graphicsLayer {
                    alpha = 0.52f * deckEntry.value
                    scaleX = 1.18f
                    scaleY = 1.18f
                }
        )
        // Soft atmospheric scrim for crisp contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.52f),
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
            // Top bar: minimize pill (left) + minimal Vinyl indicator (center) + overflow menu (right)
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
                        .background(Color.White.copy(alpha = 0.10f))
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

            // Turntable Stage (Album Sleeve + Wooden Deck + Spinning Vinyl + Tonearm)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.12f),
                contentAlignment = Alignment.Center
            ) {
                // Transient album sleeve peeking above the turntable during open/track-switch
                if (sleeveAlpha.value > 0.01f) {
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .align(Alignment.TopCenter)
                            .graphicsLayer {
                                alpha = sleeveAlpha.value
                                translationY = -120f * (1f - sleeveAlpha.value * 0.6f)
                                rotationZ = -3f
                            }
                            .shadow(16.dp, RoundedCornerShape(10.dp))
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

                // Angled Wooden Turntable Deck
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth(0.96f)
                        .aspectRatio(1.24f)
                        .graphicsLayer {
                            val entry = deckEntry.value
                            translationY = (1f - entry) * 520f
                            rotationZ = -4.5f * entry
                            alpha = entry.coerceIn(0f, 1f)
                        }
                        .shadow(
                            elevation = 28.dp,
                            shape = RoundedCornerShape(14.dp),
                            ambientColor = Color.Black,
                            spotColor = Color.Black
                        )
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    // 1. Walnut Wood Plinth, Corner Screws, Rotary Knobs, LED & Empty Platter
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        // Rich walnut wood gradient
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF5A3B23),
                                    Color(0xFF422916),
                                    Color(0xFF331F11),
                                    Color(0xFF28180D)
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(w, h)
                            ),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                        )

                        // Subtle horizontal wood grain streaks
                        var gy = h * 0.04f
                        var gIdx = 0
                        while (gy < h) {
                            val grainAlpha = if (gIdx % 3 == 0) 0.14f else 0.06f
                            drawLine(
                                color = if (gIdx % 2 == 0) Color(0xFF1A0F07).copy(alpha = grainAlpha) else Color(0xFF7B5334).copy(alpha = grainAlpha),
                                start = Offset(0f, gy),
                                end = Offset(w, gy + (if (gIdx % 4 == 0) 3f else -2f)),
                                strokeWidth = if (gIdx % 5 == 0) 3.5f else 1.8f
                            )
                            gy += h * 0.042f
                            gIdx++
                        }

                        // Outer bevel rim highlight
                        drawRoundRect(
                            color = Color(0xFF8A6140).copy(alpha = 0.45f),
                            cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )

                        // Inner recessed bezel shadow
                        val pad = w * 0.032f
                        drawRoundRect(
                            color = Color(0xFF140D08).copy(alpha = 0.55f),
                            topLeft = Offset(pad, pad),
                            size = Size(w - pad * 2f, h - pad * 2f),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                            style = Stroke(width = 1.5.dp.toPx())
                        )

                        // Corner metallic screws
                        val screwInset = w * 0.055f
                        val screws = listOf(
                            Offset(screwInset, screwInset),
                            Offset(w - screwInset, screwInset),
                            Offset(screwInset, h - screwInset),
                            Offset(w - screwInset, h - screwInset)
                        )
                        screws.forEach { pos ->
                            drawCircle(color = Color(0xFF9C846E), radius = 3.2.dp.toPx(), center = pos)
                            drawCircle(color = Color(0xFF3A2C21), radius = 1.6.dp.toPx(), center = pos)
                        }

                        // Platter center (slightly left of center to leave space for tonearm)
                        val platterCx = w * 0.42f
                        val platterCy = h * 0.50f
                        val platterR = h * 0.415f

                        // Recessed matte platter base
                        drawCircle(color = Color(0xFF141416), radius = platterR + 6.dp.toPx(), center = Offset(platterCx, platterCy))
                        drawCircle(color = Color(0xFF232225), radius = platterR, center = Offset(platterCx, platterCy))

                        // Concentric platter strobe grooves (visible while vinyl is dropping)
                        var sr = platterR * 0.25f
                        while (sr < platterR * 0.96f) {
                            drawCircle(
                                color = Color(0xFF3A393E).copy(alpha = 0.45f),
                                radius = sr,
                                center = Offset(platterCx, platterCy),
                                style = Stroke(width = 0.8.dp.toPx())
                            )
                            sr += platterR * 0.09f
                        }

                        // Spindle pin
                        drawCircle(color = Color(0xFFCFC8BF), radius = 3.5.dp.toPx(), center = Offset(platterCx, platterCy))

                        // Bottom-left brushed metal rotary knobs
                        val knobY = h * 0.885f
                        listOf(w * 0.085f, w * 0.145f).forEach { kx ->
                            drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = 8.dp.toPx(), center = Offset(kx + 1f, knobY + 2f))
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFCFC7BE), Color(0xFF6B6560)),
                                    center = Offset(kx - 2f, knobY - 2f)
                                ),
                                radius = 7.dp.toPx(),
                                center = Offset(kx, knobY)
                            )
                            drawCircle(color = Color(0xFF2B2724), radius = 5.2.dp.toPx(), center = Offset(kx, knobY), style = Stroke(1.dp.toPx()))
                        }

                        // Bottom-right power/pitch pill LED switch
                        val swW = 24.dp.toPx()
                        val swH = 8.dp.toPx()
                        val swX = w * 0.80f
                        val swY = h * 0.885f - swH / 2f
                        drawRoundRect(
                            color = Color(0xFF1A1410),
                            topLeft = Offset(swX - 2f, swY - 2f),
                            size = Size(swW + 4f, swH + 4f),
                            cornerRadius = CornerRadius(swH, swH)
                        )
                        drawRoundRect(
                            color = if (playback.isPlaying) accent else Color(0xFFD9D5CE),
                            topLeft = Offset(swX, swY),
                            size = Size(swW, swH),
                            cornerRadius = CornerRadius(swH, swH)
                        )
                    }

                    // 2. Spinning Vinyl Record aligned mathematically to the platter spindle (0.42w, 0.50h)
                    val dropVal = vinylDrop.value
                    val vinylSize = maxHeight * 0.81f
                    val vinylLeft = (maxWidth * 0.42f) - (vinylSize / 2f)
                    val vinylTop = (maxHeight * 0.50f) - (vinylSize / 2f)
                    Box(
                        modifier = Modifier
                            .size(vinylSize)
                            .offset(x = vinylLeft, y = vinylTop)
                            .graphicsLayer {
                                val dropOffset = (1f - dropVal) * -280f
                                val sc = 0.86f + 0.14f * dropVal
                                translationY = dropOffset
                                scaleX = sc
                                scaleY = sc
                                rotationZ = spinDegrees
                            }
                            .clickable { onTap(); onTogglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        // Microgroove vinyl disc + dynamic specular sheen arcs
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            val c = Offset(size.width / 2f, size.height / 2f)

                            // Shadow under disc
                            drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = r, center = Offset(c.x + 2f, c.y + 4f))

                            // Deep matte black vinyl
                            drawCircle(color = Color(0xFF101012), radius = r, center = c)

                            // Concentric microgrooves
                            var gr = r * 0.42f
                            var gi = 0
                            while (gr < r * 0.96f) {
                                drawCircle(
                                    color = if (gi % 4 == 0) Color(0xFF28282E) else Color(0xFF19191E),
                                    radius = gr,
                                    center = c,
                                    style = Stroke(width = if (gi % 5 == 0) 1.2f else 0.7f)
                                )
                                gr += r * 0.026f
                                gi++
                            }

                            // Dual diagonal specular sheen bands catching overhead light
                            rotate(-38f, pivot = c) {
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        0.0f to Color.Transparent,
                                        0.08f to Color.White.copy(alpha = 0.16f),
                                        0.16f to Color.Transparent,
                                        0.50f to Color.Transparent,
                                        0.58f to Color.White.copy(alpha = 0.14f),
                                        0.66f to Color.Transparent,
                                        1.0f to Color.Transparent
                                    ),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = true,
                                    topLeft = Offset(c.x - r * 0.95f, c.y - r * 0.95f),
                                    size = Size(r * 1.9f, r * 1.9f)
                                )
                            }

                            // Subtle outer bevel edge
                            drawCircle(
                                color = Color.White.copy(alpha = 0.12f),
                                radius = r - 1f,
                                center = c,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                        }

                        // Circular Album-Art Center Label
                        Box(
                            modifier = Modifier
                                .fillMaxSize(0.38f)
                                .clip(CircleShape)
                                .border(1.5.dp, Color(0xFFD6CFC5).copy(alpha = 0.45f), CircleShape),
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
                            // Center spindle hole dot
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF151313))
                                    .border(1.dp, Color(0xFFDCD6CD), CircleShape)
                            )
                        }
                    }

                    // 3. Articulated Brushed-Silver Tonearm on top-right gimbal
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                    ) {
                        val w = size.width
                        val h = size.height
                        val pivot = Offset(w * 0.855f, h * 0.18f)
                        val armLen = h * 0.62f

                        // Gimbal base shadow & housing
                        drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = 19.dp.toPx(), center = Offset(pivot.x + 2f, pivot.y + 3f))
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFF423F3C), Color(0xFF1B1918)),
                                center = pivot
                            ),
                            radius = 18.dp.toPx(),
                            center = pivot
                        )
                        drawCircle(color = Color(0xFF8C857D), radius = 14.dp.toPx(), center = pivot, style = Stroke(1.5.dp.toPx()))

                        rotate(degrees = tonearmAngle, pivot = pivot) {
                            // Subtle shadow beneath arm
                            drawLine(
                                color = Color.Black.copy(alpha = if (isArmOnRecord) 0.42f else 0.28f),
                                start = Offset(pivot.x + 3f, pivot.y - 16.dp.toPx()),
                                end = Offset(pivot.x + 6f, pivot.y + armLen),
                                strokeWidth = 4.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            // Counterweight cylinder behind pivot
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(Color(0xFF6B655F), Color(0xFFE0DAD2), Color(0xFF7B756E)),
                                    startX = pivot.x - 8.dp.toPx(),
                                    endX = pivot.x + 8.dp.toPx()
                                ),
                                topLeft = Offset(pivot.x - 7.dp.toPx(), pivot.y - 26.dp.toPx()),
                                size = Size(14.dp.toPx(), 16.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )

                            // Main brushed-silver tonearm wand
                            val wandEnd = Offset(pivot.x - 2.dp.toPx(), pivot.y + armLen - 18.dp.toPx())
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(Color(0xFF9C9690), Color(0xFFF3EFE9), Color(0xFF8C857D))
                                ),
                                start = Offset(pivot.x, pivot.y - 10.dp.toPx()),
                                end = wandEnd,
                                strokeWidth = 3.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            // Angled gold-accented headshell + cartridge
                            val tipEnd = Offset(wandEnd.x - 10.dp.toPx(), wandEnd.y + 20.dp.toPx())
                            drawLine(
                                color = Color(0xFFD8B77A),
                                start = wandEnd,
                                end = tipEnd,
                                strokeWidth = 6.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = if (isArmOnRecord) accent else Color(0xFF1D1B1A),
                                radius = 3.dp.toPx(),
                                center = tipEnd
                            )

                            // Gimbal top cap screw
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(Color(0xFFEDE8E1), Color(0xFF6C665E)),
                                    center = Offset(pivot.x - 2f, pivot.y - 2f)
                                ),
                                radius = 8.dp.toPx(),
                                center = pivot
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

            Spacer(Modifier.height(18.dp))

            // Expressive Wavy Seekbar + Timestamps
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

            Spacer(Modifier.height(18.dp))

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

                // Rounded-rectangle Prev button
                Box(
                    modifier = Modifier
                        .size(width = 62.dp, height = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.12f))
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

                // Bold Adaptive Rounded-Square Play/Pause button
                Box(
                    modifier = Modifier
                        .size(width = 76.dp, height = 62.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(accent)
                        .clickable { onTap(); onTogglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = accentContent,
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Rounded-rectangle Next button
                Box(
                    modifier = Modifier
                        .size(width = 62.dp, height = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.12f))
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

            Spacer(Modifier.height(18.dp))

            // Bottom Utility Bar (Lyrics · Queue · Smart Shuffle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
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
            Spacer(Modifier.height(6.dp))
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

        // Played wavy animated track (collapses smoothly to flat when paused)
        if (splitX > pad + 1f) {
            val amp = 4.2.dp.toPx() * amplitudeFactor
            val wavelength = 24.dp.toPx()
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

        // Crisp vertical rounded thumb pill matching Material Expressive video
        val thumbW = 4.dp.toPx()
        val thumbH = 14.dp.toPx()
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(splitX - thumbW / 2f, cy - thumbH / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(thumbW, thumbW)
        )
    }
}
