package com.nothing.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.ListeningEventEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.domain.MonthlyStatsSummary
import com.nothing.music.domain.ShareCardRenderer
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.SpaceMonoFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class RecapRankItem(
    val title: String,
    val subtitle: String,
    val metric: String,
    val albumId: Long = 0L,
    val songId: Long = 0L,
    val totalMs: Long = 0L,
    val plays: Int = 0
)

private data class MonotoneRecapData(
    val year: Int,
    val totalMinutes: Int,
    val nonstopDays: Int,
    val dailyAvgMinutes: Int,
    val activeDays: Int,
    val biggestMonthName: String,
    val biggestMonthMs: Long,
    val monthlyMs: List<Long>,
    val biggestMonthIdx: Int,
    val hourlyMs: List<Long>,
    val peakHour: Int,
    val listenerType: String,
    val favoriteDay: String,
    val longestStreakDays: Int,
    val longestSessionMs: Long,
    val biggestDayLabel: String,
    val biggestDayMs: Long,
    val firstSongTitle: String,
    val firstSongArtist: String,
    val firstSongAlbumId: Long,
    val topGenres: List<RecapRankItem>,
    val totalGenresCount: Int,
    val topAlbums: List<RecapRankItem>,
    val totalAlbumsCount: Int,
    val topArtists: List<RecapRankItem>,
    val totalArtistsCount: Int,
    val topSongs: List<RecapRankItem>,
    val totalSongsCount: Int
)

private fun computeRecap(year: Int, events: List<ListeningEventEntity>): MonotoneRecapData {
    val zone = ZoneId.systemDefault()
    val totalMs = events.sumOf { it.listenedMs }
    val totalMinutes = (totalMs / 60_000L).toInt()
    val nonstopDays = (totalMinutes / 1440).coerceAtLeast(if (totalMinutes > 0) 1 else 0)

    val byDate = mutableMapOf<LocalDate, Long>()
    val monthly = LongArray(12)
    val hourly = LongArray(24)
    val byDayOfWeek = LongArray(7)

    events.forEach { ev ->
        val dt = Instant.ofEpochMilli(ev.startTimestamp).atZone(zone)
        byDate[dt.toLocalDate()] = (byDate[dt.toLocalDate()] ?: 0L) + ev.listenedMs
        monthly[dt.monthValue - 1] += ev.listenedMs
        hourly[dt.hour] += ev.listenedMs
        byDayOfWeek[dt.dayOfWeek.value - 1] += ev.listenedMs
    }

    val activeDays = byDate.size
    val dailyAvg = if (activeDays > 0) (totalMinutes / activeDays) else 0
    val bigMonthIdx = monthly.indices.maxByOrNull { monthly[it] } ?: 0
    val bigMonthName = Month.of(bigMonthIdx + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())
    val peakHour = hourly.indices.maxByOrNull { hourly[it] } ?: 12
    val listenerType = when (peakHour) {
        in 5..10 -> "Morning listener"
        in 11..16 -> "Daytime listener"
        in 17..21 -> "Evening listener"
        else -> "Night owl"
    }
    val favDowIdx = byDayOfWeek.indices.maxByOrNull { byDayOfWeek[it] } ?: 0
    val favDay = java.time.DayOfWeek.of(favDowIdx + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())

    // Longest streak
    val sortedDates = byDate.keys.sorted()
    var maxStreak = 0
    var curStreak = 0
    var prev: LocalDate? = null
    sortedDates.forEach { d ->
        curStreak = if (prev != null && d == prev!!.plusDays(1)) curStreak + 1 else 1
        if (curStreak > maxStreak) maxStreak = curStreak
        prev = d
    }

    val longestSession = events.maxOfOrNull { it.listenedMs } ?: 0L
    val biggestDayEntry = byDate.maxByOrNull { it.value }
    val biggestDayLabel = biggestDayEntry?.key?.let {
        "${it.dayOfMonth} ${it.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${it.year}"
    } ?: "—"

    val firstEv = events.minByOrNull { it.startTimestamp }

    // Genres
    val genreMap = mutableMapOf<String, Long>()
    events.forEach { ev ->
        val g = ev.genreSnapshot.ifBlank { "Unknown" }
        genreMap[g] = (genreMap[g] ?: 0L) + ev.listenedMs
    }
    val safeTotal = totalMs.coerceAtLeast(1L)
    val topGenres = genreMap.entries
        .sortedByDescending { it.value }
        .take(5)
        .map { (g, ms) ->
            val pct = ((ms * 100L) / safeTotal).toInt().coerceAtLeast(1)
            RecapRankItem(title = g, subtitle = "$pct% of your listening", metric = "$pct%", totalMs = ms)
        }

    // Albums
    val albumMap = mutableMapOf<String, MutableList<ListeningEventEntity>>()
    events.forEach { ev ->
        val alb = ev.albumSnapshot.ifBlank { "Unknown Album" }
        albumMap.getOrPut(alb) { mutableListOf() }.add(ev)
    }
    val topAlbums = albumMap.entries
        .map { (alb, list) ->
            val ms = list.sumOf { it.listenedMs }
            val plays = list.sumOf { it.playCounted }.coerceAtLeast(list.size)
            RecapRankItem(alb, list.first().artistSnapshot, formatHm(ms), list.first().albumIdSnapshot, 0L, ms, plays)
        }
        .sortedByDescending { it.totalMs }
        .take(5)

    // Artists
    val artistMap = mutableMapOf<String, MutableList<ListeningEventEntity>>()
    events.forEach { ev ->
        val art = ev.artistSnapshot.ifBlank { "Unknown Artist" }
        artistMap.getOrPut(art) { mutableListOf() }.add(ev)
    }
    val topArtists = artistMap.entries
        .map { (art, list) ->
            val ms = list.sumOf { it.listenedMs }
            val uniq = list.map { it.songId }.distinct().size
            RecapRankItem(art, "$uniq track${if (uniq == 1) "" else "s"}", formatHm(ms), list.first().albumIdSnapshot, 0L, ms, uniq)
        }
        .sortedByDescending { it.totalMs }
        .take(5)

    // Songs
    val songMap = mutableMapOf<Long, MutableList<ListeningEventEntity>>()
    events.forEach { ev ->
        songMap.getOrPut(ev.songId) { mutableListOf() }.add(ev)
    }
    val topSongs = songMap.entries
        .map { (sid, list) ->
            val ms = list.sumOf { it.listenedMs }
            val plays = list.sumOf { it.playCounted }.coerceAtLeast(list.size)
            RecapRankItem(list.first().titleSnapshot, list.first().artistSnapshot, formatHm(ms), list.first().albumIdSnapshot, sid, ms, plays)
        }
        .sortedByDescending { it.totalMs }
        .take(5)

    return MonotoneRecapData(
        year = year,
        totalMinutes = totalMinutes,
        nonstopDays = nonstopDays,
        dailyAvgMinutes = dailyAvg,
        activeDays = activeDays,
        biggestMonthName = bigMonthName,
        biggestMonthMs = monthly[bigMonthIdx],
        monthlyMs = monthly.toList(),
        biggestMonthIdx = bigMonthIdx,
        hourlyMs = hourly.toList(),
        peakHour = peakHour,
        listenerType = listenerType,
        favoriteDay = favDay,
        longestStreakDays = maxStreak,
        longestSessionMs = longestSession,
        biggestDayLabel = biggestDayLabel,
        biggestDayMs = biggestDayEntry?.value ?: 0L,
        firstSongTitle = firstEv?.titleSnapshot ?: "No tracks yet",
        firstSongArtist = firstEv?.artistSnapshot ?: "",
        firstSongAlbumId = firstEv?.albumIdSnapshot ?: 0L,
        topGenres = topGenres,
        totalGenresCount = genreMap.size,
        topAlbums = topAlbums,
        totalAlbumsCount = albumMap.size,
        topArtists = topArtists,
        totalArtistsCount = artistMap.size,
        topSongs = topSongs,
        totalSongsCount = songMap.size
    )
}

private fun formatHm(ms: Long): String {
    val totalMin = (ms / 60_000L).toInt()
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

@Composable
fun MonotoneRecapScreen(
    year: Int,
    events: List<ListeningEventEntity>,
    allSongs: List<SongEntity>,
    summary: MonthlyStatsSummary,
    grayscale: Boolean,
    onPlayTopSongs: (List<SongEntity>) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val recap = remember(year, events) { computeRecap(year, events) }
    val slideCount = 10
    var currentSlide by remember { mutableIntStateOf(0) }
    var isPaused by remember { mutableStateOf(false) }
    var isHolding by remember { mutableStateOf(false) }
    var slideProgress by remember { mutableFloatStateOf(0f) }

    val bgPalette = remember {
        listOf(
            Color(0xFFAEC6FF),
            Color(0xFF0A43B6),
            Color(0xFF47376E),
            Color(0xFF534873),
            Color(0xFFD7DCF5),
            Color(0xFFC5B3F0),
            Color(0xFFB5CDFF),
            Color(0xFF0842B4),
            Color(0xFF443669),
            Color(0xFFA6C0FF)
        )
    }
    val isDarkSlide = currentSlide in setOf(1, 2, 3, 7, 8)
    val animatedBg by animateColorAsState(
        targetValue = bgPalette[currentSlide],
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "recapBg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (isDarkSlide) Color.White else Color(0xFF0E1628),
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "recapFg"
    )
    val subColor = fgColor.copy(alpha = 0.72f)
    val cardBg = if (isDarkSlide) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.48f)
    val effectivelyPaused = isPaused || isHolding

    // Smooth frame-synced auto-advance timer (6 seconds per slide)
    LaunchedEffect(currentSlide, effectivelyPaused) {
        if (currentSlide == slideCount - 1) {
            slideProgress = 1f
            return@LaunchedEffect
        }
        if (effectivelyPaused) return@LaunchedEffect
        val durationMs = 6000L
        var lastNanos = withFrameNanos { it }
        while (slideProgress < 1f) {
            val now = withFrameNanos { it }
            val deltaMs = (now - lastNanos) / 1_000_000f
            lastNanos = now
            slideProgress = (slideProgress + deltaMs / durationMs).coerceIn(0f, 1f)
        }
        slideProgress = 0f
        currentSlide = (currentSlide + 1).coerceAtMost(slideCount - 1)
    }

    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(animatedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(currentSlide) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragEnd = {
                        if (dragAccum < -90f && currentSlide < slideCount - 1) {
                            currentSlide += 1
                            slideProgress = 0f
                        } else if (dragAccum > 90f && currentSlide > 0) {
                            currentSlide -= 1
                            slideProgress = 0f
                        }
                        dragAccum = 0f
                    },
                    onDragCancel = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                    }
                )
            }
            .pointerInput(currentSlide) {
                detectTapGestures(
                    onPress = {
                        isHolding = true
                        tryAwaitRelease()
                        isHolding = false
                    },
                    onTap = { offset ->
                        if (offset.x < size.width * 0.32f) {
                            if (currentSlide > 0) {
                                currentSlide -= 1
                                slideProgress = 0f
                            } else {
                                slideProgress = 0f
                            }
                        } else {
                            if (currentSlide < slideCount - 1) {
                                currentSlide += 1
                                slideProgress = 0f
                            }
                        }
                    }
                )
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Smooth continuous Story Progress Bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (i in 0 until slideCount) {
                    val fill = when {
                        i < currentSlide -> 1f
                        i == currentSlide -> slideProgress
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(fgColor.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill)
                                .background(fgColor)
                        )
                    }
                }
            }

            // Pause & Close Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = { isPaused = !isPaused }) {
                    Icon(
                        imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = "Pause/Resume",
                        tint = fgColor
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close Recap", tint = fgColor)
                }
            }

            // Directional slide + scale + fade transition
            AnimatedContent(
                targetState = currentSlide,
                transitionSpec = {
                    val forward = targetState >= initialState
                    val slideIn = slideInHorizontally(
                        animationSpec = tween(360, easing = FastOutSlowInEasing),
                        initialOffsetX = { fullWidth -> if (forward) (fullWidth * 0.16f).toInt() else -(fullWidth * 0.16f).toInt() }
                    )
                    val slideOut = slideOutHorizontally(
                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                        targetOffsetX = { fullWidth -> if (forward) -(fullWidth * 0.12f).toInt() else (fullWidth * 0.12f).toInt() }
                    )
                    (slideIn + fadeIn(tween(300)) + scaleIn(initialScale = 0.96f, animationSpec = tween(360, easing = FastOutSlowInEasing))) togetherWith
                        (slideOut + fadeOut(tween(180)) + scaleOut(targetScale = 0.97f, animationSpec = tween(240)))
                },
                label = "recapSlide",
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { slide ->
                when (slide) {
                    0 -> RecapIntroSlide(year = recap.year, fg = fgColor, sub = subColor, cardBg = cardBg)
                    1 -> RecapMinutesSlide(recap = recap, fg = fgColor, sub = subColor, cardBg = cardBg)
                    2 -> RecapMonthSlide(recap = recap, fg = fgColor, sub = subColor)
                    3 -> RecapClockSlide(recap = recap, fg = fgColor, sub = subColor, cardBg = cardBg)
                    4 -> RecapStreakSlide(recap = recap, fg = fgColor, sub = subColor, cardBg = cardBg, grayscale = grayscale)
                    5 -> RecapGenresSlide(recap = recap, fg = fgColor, sub = subColor, cardBg = cardBg)
                    6 -> RecapTopAlbumsSlide(recap = recap, fg = fgColor, sub = subColor, cardBg = cardBg, grayscale = grayscale)
                    7 -> RecapTopArtistsSlide(recap = recap, fg = fgColor, sub = subColor, cardBg = cardBg, grayscale = grayscale)
                    8 -> RecapTopSongsSlide(recap = recap, fg = fgColor, sub = subColor, cardBg = cardBg, grayscale = grayscale)
                    else -> RecapSummarySlide(
                        recap = recap,
                        fg = fgColor,
                        sub = subColor,
                        cardBg = cardBg,
                        grayscale = grayscale,
                        onShare = { ShareCardRenderer.saveAndShareInsightsCard(context, summary) },
                        onPlayTop = {
                            val ids = recap.topSongs.map { it.songId }
                            val byId = allSongs.associateBy { it.id }
                            val list = ids.mapNotNull { byId[it] }
                            if (list.isNotEmpty()) {
                                onPlayTopSongs(list)
                                onClose()
                            }
                        },
                        onWatchAgain = {
                            currentSlide = 0
                            slideProgress = 0f
                            isPaused = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StaggeredEnter(
    delayMs: Int,
    offsetYPx: Float = 42f,
    scaleFrom: Float = 0.94f,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    val p = progress.value
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * offsetYPx
            val s = scaleFrom + (1f - scaleFrom) * p
            scaleX = s
            scaleY = s
        }
    ) {
        content()
    }
}

@Composable
private fun RecapIntroSlide(year: Int, fg: Color, sub: Color, cardBg: Color) {
    val infinite = rememberInfiniteTransition(label = "introInfinite")
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing)),
        label = "starSpin"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ctaPulse"
    )
    val badgeScale = remember { Animatable(0.55f) }
    LaunchedEffect(Unit) {
        badgeScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredEnter(delayMs = 0, offsetYPx = 24f) {
            Text("Monotone Recap", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = fg)
        }
        Spacer(Modifier.height(28.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(214.dp)
                .graphicsLayer {
                    scaleX = badgeScale.value
                    scaleY = badgeScale.value
                }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = rotation }
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val lobes = 10
                val path = Path()
                val samples = 120
                for (i in 0..samples) {
                    val a = (i.toDouble() / samples) * 2.0 * PI
                    val r = size.minDimension * (0.42f + 0.055f * cos(lobes * a).toFloat())
                    val x = cx + r * cos(a).toFloat()
                    val y = cy + r * sin(a).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, Color(0xFF0A43B6))
            }
            Text(year.toString(), fontFamily = DotMatrixFont, fontWeight = FontWeight.Bold, fontSize = 46.sp, color = Color.White)
        }
        Spacer(Modifier.height(28.dp))
        StaggeredEnter(delayMs = 140) {
            Text("Your year\nin music", fontFamily = DotMatrixFont, fontSize = 36.sp, lineHeight = 40.sp, color = fg, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(14.dp))
        StaggeredEnter(delayMs = 240) {
            Text("A look back at the songs, artists and moments that soundtracked your year.", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = sub, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(34.dp))
        StaggeredEnter(delayMs = 360) {
            Text(
                "Tap to continue →",
                fontFamily = SpaceMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = fg,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun RecapMinutesSlide(recap: MonotoneRecapData, fg: Color, sub: Color, cardBg: Color) {
    val countAnim = remember { Animatable(0f) }
    LaunchedEffect(recap.totalMinutes) {
        countAnim.snapTo(0f)
        countAnim.animateTo(
            targetValue = recap.totalMinutes.toFloat(),
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
        )
    }
    Column(modifier = Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
        StaggeredEnter(delayMs = 0) {
            Text("In ${recap.year} you listened for", fontFamily = SpaceMonoFont, fontSize = 15.sp, color = sub)
        }
        Spacer(Modifier.height(10.dp))
        StaggeredEnter(delayMs = 80, scaleFrom = 0.85f) {
            Text("%,d".format(countAnim.value.toInt()), fontFamily = DotMatrixFont, fontSize = 58.sp, color = fg)
        }
        StaggeredEnter(delayMs = 150) {
            Text("minutes", fontFamily = DotMatrixFont, fontSize = 32.sp, color = fg)
        }
        Spacer(Modifier.height(14.dp))
        StaggeredEnter(delayMs = 260) {
            Text("That's about ${recap.nonstopDays} day${if (recap.nonstopDays == 1) "" else "s"} of nonstop music.", fontFamily = SpaceMonoFont, fontSize = 13.sp, color = sub)
        }
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f)) {
                StaggeredEnter(delayMs = 340, offsetYPx = 54f) {
                    RecapMiniStatCard("Daily average", "${recap.dailyAvgMinutes}m", fg, sub, cardBg, Modifier.fillMaxWidth())
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                StaggeredEnter(delayMs = 430, offsetYPx = 54f) {
                    RecapMiniStatCard("Days with music", "${recap.activeDays}", fg, sub, cardBg, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun RecapMonthSlide(recap: MonotoneRecapData, fg: Color, sub: Color) {
    val maxMs = recap.monthlyMs.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val labels = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
    val barAnims = remember(recap.monthlyMs) { List(12) { Animatable(0f) } }

    LaunchedEffect(recap.monthlyMs) {
        barAnims.forEachIndexed { idx, anim ->
            anim.snapTo(0f)
            launch {
                delay(idx * 45L)
                val target = (recap.monthlyMs[idx].toFloat() / maxMs.toFloat()).coerceIn(0.05f, 1f)
                anim.animateTo(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
        StaggeredEnter(delayMs = 0) {
            Text("Your biggest month", fontFamily = SpaceMonoFont, fontSize = 15.sp, color = sub)
        }
        Spacer(Modifier.height(8.dp))
        StaggeredEnter(delayMs = 100) {
            Text(recap.biggestMonthName, fontFamily = DotMatrixFont, fontSize = 40.sp, color = fg)
        }
        StaggeredEnter(delayMs = 180) {
            Text("${formatHm(recap.biggestMonthMs)} of listening", fontFamily = SpaceMonoFont, fontSize = 13.sp, color = sub)
        }
        Spacer(Modifier.height(40.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(210.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            recap.monthlyMs.forEachIndexed { idx, _ ->
                val isTop = idx == recap.biggestMonthIdx
                val frac = barAnims[idx].value.coerceIn(0.04f, 1f)
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .width(12.dp)
                            .fillMaxHeight(frac * 0.85f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isTop) fg else fg.copy(alpha = 0.28f))
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        labels[idx],
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        fontWeight = if (isTop) FontWeight.Bold else FontWeight.Normal,
                        color = if (isTop) fg else sub
                    )
                }
            }
        }
    }
}

@Composable
private fun RecapClockSlide(recap: MonotoneRecapData, fg: Color, sub: Color, cardBg: Color) {
    val maxH = recap.hourlyMs.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val sweepAnim = remember { Animatable(0f) }
    val infinite = rememberInfiniteTransition(label = "clockBreath")
    val centerPulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "centerPulse"
    )

    LaunchedEffect(Unit) {
        sweepAnim.snapTo(0f)
        sweepAnim.animateTo(1f, tween(durationMillis = 1200, easing = FastOutSlowInEasing))
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredEnter(delayMs = 0) {
            Text("Your listening clock", fontFamily = SpaceMonoFont, fontSize = 15.sp, color = sub)
        }
        Spacer(Modifier.height(26.dp))
        Box(modifier = Modifier.size(226.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val inner = size.minDimension * 0.22f
                val maxLen = size.minDimension * 0.24f
                val sweep = sweepAnim.value
                for (h in 0 until 24) {
                    val delayGate = ((sweep * 28f) - h).coerceIn(0f, 1f)
                    if (delayGate <= 0f) continue
                    val angle = ((h / 24.0) * 2.0 * PI - PI / 2.0).toFloat()
                    val ratio = (recap.hourlyMs[h].toFloat() / maxH.toFloat()).coerceIn(0.08f, 1f)
                    val endR = inner + maxLen * ratio * delayGate
                    val sx = cx + inner * cos(angle)
                    val sy = cy + inner * sin(angle)
                    val ex = cx + endR * cos(angle)
                    val ey = cy + endR * sin(angle)
                    drawLine(
                        color = if (h == recap.peakHour) fg else fg.copy(alpha = 0.30f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (h == recap.peakHour) 11f else 6f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(
                    color = fg.copy(alpha = 0.22f),
                    radius = inner * 0.72f * centerPulse,
                    center = Offset(cx, cy)
                )
            }
            Text("00", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = sub, modifier = Modifier.align(Alignment.TopCenter))
            Text("12", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = sub, modifier = Modifier.align(Alignment.BottomCenter))
            Text("18", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = sub, modifier = Modifier.align(Alignment.CenterStart))
            Text("06", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = sub, modifier = Modifier.align(Alignment.CenterEnd))
        }
        Spacer(Modifier.height(28.dp))
        StaggeredEnter(delayMs = 240, scaleFrom = 0.88f) {
            Text(recap.listenerType, fontFamily = DotMatrixFont, fontSize = 30.sp, color = fg, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(10.dp))
        StaggeredEnter(delayMs = 360) {
            Text(
                "Favorite day: ${recap.favoriteDay}",
                fontFamily = SpaceMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = fg,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun RecapStreakSlide(recap: MonotoneRecapData, fg: Color, sub: Color, cardBg: Color, grayscale: Boolean) {
    val streakAnim = remember { Animatable(0f) }
    LaunchedEffect(recap.longestStreakDays) {
        streakAnim.snapTo(0f)
        streakAnim.animateTo(
            targetValue = recap.longestStreakDays.toFloat(),
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
        )
    }
    Column(modifier = Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
        StaggeredEnter(delayMs = 0) {
            Text("Your longest streak", fontFamily = SpaceMonoFont, fontSize = 15.sp, color = sub)
        }
        Spacer(Modifier.height(8.dp))
        StaggeredEnter(delayMs = 80, scaleFrom = 0.82f) {
            Text("${streakAnim.value.toInt()}", fontFamily = DotMatrixFont, fontSize = 64.sp, color = fg)
        }
        StaggeredEnter(delayMs = 160) {
            Text("days in a row", fontFamily = DotMatrixFont, fontSize = 26.sp, color = fg)
        }
        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f)) {
                StaggeredEnter(delayMs = 260, offsetYPx = 50f) {
                    RecapMiniStatCard("Longest session", formatHm(recap.longestSessionMs), fg, sub, cardBg, Modifier.fillMaxWidth())
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                StaggeredEnter(delayMs = 340, offsetYPx = 50f) {
                    RecapMiniStatCard("Biggest day", "${recap.biggestDayLabel}\n${formatHm(recap.biggestDayMs)}", fg, sub, cardBg, Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        StaggeredEnter(delayMs = 420, offsetYPx = 58f) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonochromeArtwork(albumId = recap.firstSongAlbumId, grayscale = grayscale, thumbnailSizePx = 120, cornerRadius = 8.dp, modifier = Modifier.size(44.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("First song of the year", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = sub)
                    Text(recap.firstSongTitle, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (recap.firstSongArtist.isNotBlank()) {
                        Text(recap.firstSongArtist, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapGenresSlide(recap: MonotoneRecapData, fg: Color, sub: Color, cardBg: Color) {
    Column(modifier = Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
        StaggeredEnter(delayMs = 0) {
            Text("Your top genres", fontFamily = SpaceMonoFont, fontSize = 15.sp, color = sub)
        }
        Spacer(Modifier.height(8.dp))
        StaggeredEnter(delayMs = 90, scaleFrom = 0.90f) {
            Text(recap.topGenres.firstOrNull()?.title ?: "—", fontFamily = DotMatrixFont, fontSize = 36.sp, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        StaggeredEnter(delayMs = 160) {
            Text(recap.topGenres.firstOrNull()?.subtitle ?: "", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = sub)
        }
        Spacer(Modifier.height(22.dp))
        recap.topGenres.forEachIndexed { idx, item ->
            StaggeredEnter(delayMs = 200 + idx * 75, offsetYPx = 46f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${idx + 1}", fontFamily = DotMatrixFont, fontSize = 14.sp, color = fg, modifier = Modifier.width(26.dp))
                    Text(item.title, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = fg, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.metric, fontFamily = SpaceMonoFont, fontSize = 12.sp, color = sub)
                }
            }
        }
    }
}

@Composable
private fun RecapTopAlbumsSlide(recap: MonotoneRecapData, fg: Color, sub: Color, cardBg: Color, grayscale: Boolean) {
    val top = recap.topAlbums.firstOrNull()
    val infinite = rememberInfiniteTransition(label = "albumFloat")
    val breath by infinite.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "albumBreath"
    )
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        StaggeredEnter(delayMs = 0) {
            Text("Your top albums", fontFamily = SpaceMonoFont, fontSize = 15.sp, color = sub)
        }
        Spacer(Modifier.height(14.dp))
        if (top != null) {
            StaggeredEnter(delayMs = 80, scaleFrom = 0.78f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = breath
                            scaleY = breath
                        },
                    contentAlignment = Alignment.Center
                ) {
                    MonochromeArtwork(albumId = top.albumId, grayscale = grayscale, cornerRadius = 20.dp, modifier = Modifier.size(160.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            StaggeredEnter(delayMs = 170) {
                Text(top.title, fontFamily = DotMatrixFont, fontSize = 24.sp, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            StaggeredEnter(delayMs = 230) {
                Text("${top.metric} · ${top.plays} plays", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = sub)
            }
            Spacer(Modifier.height(14.dp))
        }
        recap.topAlbums.drop(1).forEachIndexed { idx, item ->
            StaggeredEnter(delayMs = 260 + idx * 75, offsetYPx = 40f) {
                RecapListRow(idx + 2, item, fg, sub, cardBg, grayscale)
            }
        }
        Spacer(Modifier.height(10.dp))
        StaggeredEnter(delayMs = 560) {
            Text("${recap.totalAlbumsCount} albums in your rotation", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = sub)
        }
    }
}

@Composable
private fun RecapTopArtistsSlide(recap: MonotoneRecapData, fg: Color, sub: Color, cardBg: Color, grayscale: Boolean) {
    val top = recap.topArtists.firstOrNull()
    val infinite = rememberInfiniteTransition(label = "artistFloat")
    val breath by infinite.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "artistBreath"
    )
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        StaggeredEnter(delayMs = 0) {
            Text("Your top artist", fontFamily = SpaceMonoFont, fontSize = 15.sp, color = sub)
        }
        Spacer(Modifier.height(14.dp))
        if (top != null) {
            StaggeredEnter(delayMs = 80, scaleFrom = 0.78f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = breath
                            scaleY = breath
                        },
                    contentAlignment = Alignment.Center
                ) {
                    MonochromeArtwork(albumId = top.albumId, grayscale = grayscale, cornerRadius = 75.dp, modifier = Modifier.size(150.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            StaggeredEnter(delayMs = 170) {
                Text(top.title, fontFamily = DotMatrixFont, fontSize = 28.sp, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            StaggeredEnter(delayMs = 230) {
                Text("${top.metric} · ${top.subtitle}", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = sub)
            }
            Spacer(Modifier.height(14.dp))
        }
        recap.topArtists.drop(1).forEachIndexed { idx, item ->
            StaggeredEnter(delayMs = 260 + idx * 75, offsetYPx = 40f) {
                RecapListRow(idx + 2, item, fg, sub, cardBg, grayscale)
            }
        }
        Spacer(Modifier.height(10.dp))
        StaggeredEnter(delayMs = 560) {
            Text("You listened to ${recap.totalArtistsCount} different artists", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = sub)
        }
    }
}

@Composable
private fun RecapTopSongsSlide(recap: MonotoneRecapData, fg: Color, sub: Color, cardBg: Color, grayscale: Boolean) {
    val top = recap.topSongs.firstOrNull()
    val infinite = rememberInfiniteTransition(label = "vinylSpin")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "discRotation"
    )
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        StaggeredEnter(delayMs = 0) {
            Text("Your top song", fontFamily = SpaceMonoFont, fontSize = 15.sp, color = sub)
        }
        Spacer(Modifier.height(14.dp))
        if (top != null) {
            StaggeredEnter(delayMs = 80, scaleFrom = 0.80f) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(
                        modifier = Modifier
                            .size(164.dp)
                            .graphicsLayer {
                                translationX = 28f
                                rotationZ = spin
                            }
                    ) {
                        drawCircle(Color.Black.copy(alpha = 0.72f), radius = size.minDimension / 2f)
                        drawCircle(Color.White.copy(alpha = 0.14f), radius = size.minDimension * 0.36f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
                        drawCircle(Color.White.copy(alpha = 0.10f), radius = size.minDimension * 0.25f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
                        drawCircle(fg.copy(alpha = 0.35f), radius = size.minDimension * 0.08f)
                    }
                    MonochromeArtwork(albumId = top.albumId, grayscale = grayscale, cornerRadius = 18.dp, modifier = Modifier.size(148.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            StaggeredEnter(delayMs = 170) {
                Text(top.title, fontFamily = DotMatrixFont, fontSize = 22.sp, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            StaggeredEnter(delayMs = 230) {
                Text("${top.subtitle} · ${top.plays} plays · ${top.metric}", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = sub)
            }
            Spacer(Modifier.height(14.dp))
        }
        recap.topSongs.drop(1).forEachIndexed { idx, item ->
            StaggeredEnter(delayMs = 260 + idx * 75, offsetYPx = 40f) {
                RecapListRow(idx + 2, item, fg, sub, cardBg, grayscale)
            }
        }
        Spacer(Modifier.height(10.dp))
        StaggeredEnter(delayMs = 560) {
            Text("You played ${recap.totalSongsCount} different songs", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = sub)
        }
    }
}

@Composable
private fun RecapSummarySlide(
    recap: MonotoneRecapData,
    fg: Color,
    sub: Color,
    cardBg: Color,
    grayscale: Boolean,
    onShare: () -> Unit,
    onPlayTop: () -> Unit,
    onWatchAgain: () -> Unit
) {
    val countAnim = remember { Animatable(0f) }
    LaunchedEffect(recap.totalMinutes) {
        countAnim.snapTo(0f)
        countAnim.animateTo(recap.totalMinutes.toFloat(), tween(900, easing = FastOutSlowInEasing))
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredEnter(delayMs = 0) {
            Text("Your year at a glance", fontFamily = SpaceMonoFont, fontSize = 14.sp, color = sub)
        }
        Spacer(Modifier.height(14.dp))
        StaggeredEnter(delayMs = 80, scaleFrom = 0.90f, offsetYPx = 50f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(cardBg)
                    .padding(20.dp)
            ) {
                Text("Monotone Recap", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = fg)
                Spacer(Modifier.height(8.dp))
                Text("My ${recap.year} in music", fontFamily = DotMatrixFont, fontSize = 26.sp, color = fg)
                Spacer(Modifier.height(12.dp))
                Text("Minutes listened", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = sub)
                Text("%,d".format(countAnim.value.toInt()), fontFamily = DotMatrixFont, fontSize = 36.sp, color = fg)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecapSummaryTile("Top artist", recap.topArtists.firstOrNull()?.title ?: "—", recap.topArtists.firstOrNull()?.albumId ?: 0L, fg, sub, grayscale, Modifier.weight(1f))
                    RecapSummaryTile("Top song", recap.topSongs.firstOrNull()?.title ?: "—", recap.topSongs.firstOrNull()?.albumId ?: 0L, fg, sub, grayscale, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    RecapSummaryTile("Top genre", recap.topGenres.firstOrNull()?.title ?: "—", 0L, fg, sub, grayscale, Modifier.weight(1f))
                    RecapSummaryTile("Top album", recap.topAlbums.firstOrNull()?.title ?: "—", recap.topAlbums.firstOrNull()?.albumId ?: 0L, fg, sub, grayscale, Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        StaggeredEnter(delayMs = 260, offsetYPx = 40f) {
            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E1628)),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Share", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        StaggeredEnter(delayMs = 340, offsetYPx = 40f) {
            Button(
                onClick = onPlayTop,
                colors = ButtonDefaults.buttonColors(containerColor = fg.copy(alpha = 0.14f), contentColor = fg),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Play top songs", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        StaggeredEnter(delayMs = 420) {
            Row(
                modifier = Modifier.clickable(onClick = onWatchAgain).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Watch again", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = fg)
            }
        }
    }
}

@Composable
private fun RecapMiniStatCard(label: String, value: String, fg: Color, sub: Color, bg: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(14.dp)
    ) {
        Text(label, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = sub)
        Spacer(Modifier.height(4.dp))
        Text(value, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = fg)
    }
}

@Composable
private fun RecapListRow(rank: Int, item: RecapRankItem, fg: Color, sub: Color, bg: Color, grayscale: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$rank", fontFamily = DotMatrixFont, fontSize = 13.sp, color = fg, modifier = Modifier.width(20.dp))
        MonochromeArtwork(albumId = item.albumId, grayscale = grayscale, thumbnailSizePx = 96, cornerRadius = 6.dp, modifier = Modifier.size(34.dp))
        Spacer(Modifier.width(10.dp))
        Text(item.title, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = fg, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(8.dp))
        Text(item.metric, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = sub)
    }
}

@Composable
private fun RecapSummaryTile(label: String, value: String, albumId: Long, fg: Color, sub: Color, grayscale: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(fg.copy(alpha = 0.08f))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (albumId > 0L) {
            MonochromeArtwork(albumId = albumId, grayscale = grayscale, thumbnailSizePx = 96, cornerRadius = 6.dp, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
        }
        Column {
            Text(label, fontFamily = SpaceMonoFont, fontSize = 9.sp, color = sub)
            Text(value, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
