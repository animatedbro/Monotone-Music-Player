package com.nothing.music.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.NothingRed
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.widget.ActiveWidgetInfo
import com.nothing.music.widget.WidgetCatalogItem
import com.nothing.music.widget.WidgetConfigActivity
import com.nothing.music.widget.WidgetProgressMode
import com.nothing.music.widget.WidgetStateStore
import com.nothing.music.widget.WidgetUpdater
import kotlin.math.sin

@Composable
fun WidgetStudioScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = LocalNothingColors.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var activeWidgets by remember { mutableStateOf(WidgetStateStore.getActiveWidgets(context)) }
    var progressMode by remember { mutableStateOf(WidgetStateStore.getProgressMode(context)) }
    val snap = remember { WidgetStateStore.loadPlayback(context) }

    // Refresh pinned widgets whenever user returns from launcher or config activity
    LaunchedEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                activeWidgets = WidgetStateStore.getActiveWidgets(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
    }

    val cardBg = if (colors.isDark) Color(0xFF17181B) else Color(0xFFF3F3F6)
    val innerBg = if (colors.isDark) Color(0xFF1E2024) else Color(0xFFE9E9EE)
    val outlineCol = if (colors.isDark) Color(0xFF2B2D33) else Color(0xFFD9D9E0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Widget Studio",
                fontFamily = DotMatrixFont,
                fontSize = 24.sp,
                color = colors.textPrimary
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Section 1: On your home screen
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "On your home screen",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Tap a widget to customize it. Each one keeps its own look.",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    if (activeWidgets.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(cardBg)
                                .padding(horizontal = 18.dp, vertical = 20.dp)
                        ) {
                            Text(
                                text = "No Monotone widgets on your home screen yet.\nPick one below to add it.",
                                fontSize = 13.sp,
                                color = colors.textSecondary,
                                lineHeight = 19.sp
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(cardBg)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeWidgets.forEach { info ->
                                ActiveWidgetRow(
                                    info = info,
                                    innerBg = innerBg,
                                    textPrimary = colors.textPrimary,
                                    textSecondary = colors.textSecondary,
                                    onClick = {
                                        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
                                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, info.appWidgetId)
                                        }
                                        context.startActivity(intent)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Section 2: Progress bar updates
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Progress bar updates",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Faster updates keep the bar more precise and use a little more battery while music plays.",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        lineHeight = 17.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, outlineCol, RoundedCornerShape(22.dp)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WidgetProgressMode.entries.forEachIndexed { idx, mode ->
                            val selected = mode == progressMode
                            val segBg = if (selected) {
                                if (colors.isDark) Color(0xFF282B33) else Color(0xFFE0E2EC)
                            } else Color.Transparent
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .background(segBg)
                                    .clickable {
                                        progressMode = mode
                                        WidgetStateStore.setProgressMode(context, mode)
                                        WidgetUpdater.refreshAll(context)
                                    }
                                    .padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    text = mode.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) colors.textPrimary else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (idx < WidgetProgressMode.entries.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(42.dp)
                                        .background(outlineCol)
                                )
                            }
                        }
                    }
                }
            }

            // Section 3: Add a widget
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Add a widget",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "All ${WidgetStateStore.catalog.size} Monotone widgets with rounded art, vinyl & wavy progress.",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }

            val rows = WidgetStateStore.catalog.chunked(2)
            rows.forEach { pair ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { widgetItem ->
                            WidgetCatalogCard(
                                item = widgetItem,
                                cardBg = cardBg,
                                innerBg = innerBg,
                                textPrimary = colors.textPrimary,
                                textSecondary = colors.textSecondary,
                                trackTitle = snap.title.ifBlank { "After Hours" },
                                trackArtist = snap.artist.ifBlank { "The Weeknd" },
                                modifier = Modifier.weight(1f),
                                onAddClick = {
                                    val mgr = AppWidgetManager.getInstance(context)
                                    val provider = ComponentName(context, widgetItem.receiverClass)
                                    if (mgr.isRequestPinAppWidgetSupported) {
                                        val ok = mgr.requestPinAppWidget(provider, null, null)
                                        if (!ok) {
                                            onShowMessage("LONG-PRESS HOME SCREEN -> WIDGETS -> MONOTONE")
                                        }
                                    } else {
                                        onShowMessage("LONG-PRESS HOME SCREEN -> WIDGETS -> MONOTONE")
                                    }
                                }
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun ActiveWidgetRow(
    info: ActiveWidgetInfo,
    innerBg: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val currentTheme = remember(info.appWidgetId) {
        WidgetStateStore.getWidgetTheme(context, info.appWidgetId)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(innerBg)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = info.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${info.sizeLabel} · ${currentTheme.label}",
                fontFamily = SpaceMonoFont,
                fontSize = 10.sp,
                color = textSecondary
            )
        }
        Text(
            text = "CUSTOMIZE",
            fontFamily = SpaceMonoFont,
            fontSize = 10.sp,
            color = NothingRed
        )
    }
}

@Composable
private fun WidgetCatalogCard(
    item: WidgetCatalogItem,
    cardBg: Color,
    innerBg: Color,
    textPrimary: Color,
    textSecondary: Color,
    trackTitle: String,
    trackArtist: String,
    modifier: Modifier = Modifier,
    onAddClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(cardBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF202127), Color(0xFF131418))
                    )
                )
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            WidgetPreviewMockup(
                itemId = item.id,
                title = trackTitle,
                artist = trackArtist
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = item.title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.subtitle,
            fontSize = 11.sp,
            color = textSecondary,
            maxLines = 2,
            minLines = 2,
            lineHeight = 14.sp,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(innerBg)
                .clickable { onAddClick() },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = textPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Add",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = textPrimary
            )
        }
    }
}

@Composable
private fun WidgetPreviewMockup(
    itemId: String,
    title: String,
    artist: String
) {
    val accent = Color(0xFFFFB2A8)
    val softMint = Color(0xFFA8D8A0)
    when (itemId) {
        "np_vinyl" -> {
            // Record-style artwork player (Vinyl)
            val vinylAccent = Color(0xFFFFC596)
            Box(
                modifier = Modifier.size(106.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(100.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = size.minDimension / 2f
                    drawCircle(color = Color(0xFF1A1615), radius = outerR)
                    drawCircle(color = Color(0xFF332D2B), radius = outerR - 1f, style = Stroke(width = 1.5f))
                    val labelR = outerR * 0.54f
                    var r = labelR + 4f
                    var i = 0
                    while (r < outerR - 3f) {
                        drawCircle(
                            color = if (i % 2 == 0) Color(0xFF282220) else Color(0xFF1F1A19),
                            radius = r,
                            style = Stroke(width = 1f)
                        )
                        r += 4f
                        i++
                    }
                    drawCircle(color = vinylAccent, radius = labelR + 1.5f, style = Stroke(width = 2.5f))
                    drawCircle(color = Color(0xFF3B2428), radius = labelR)
                }
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(22.dp)
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(vinylAccent)
                        .align(Alignment.BottomEnd),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Pause, contentDescription = null, tint = Color(0xFF181514), modifier = Modifier.size(16.dp))
                }
            }
        }
        "np_small" -> {
            // Compact artwork player (Mini)
            Box(
                modifier = Modifier
                    .size(106.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF4A4E58), Color(0xFF1A1B20))
                        )
                    )
                    .padding(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.size(44.dp).align(Alignment.Center)
                )
                Text(
                    text = title,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    lineHeight = 11.sp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(end = 34.dp)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accent)
                        .align(Alignment.BottomEnd),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Pause, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                }
            }
        }
        "quick_controls" -> {
            // Slim one-row controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF281918))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF442A27)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.MusicNote, null, tint = accent, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(artist, fontSize = 7.sp, color = Color(0xFFB5B5BE), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Default.Favorite, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Pause, null, tint = Color.Black, modifier = Modifier.size(12.dp))
                }
                Spacer(Modifier.width(3.dp))
                Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
        "np_medium" -> {
            // Expressive wavy player
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF1F2A1E))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF3E523A), Color(0xFF161D15)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.GraphicEq, null, tint = softMint, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(artist, fontSize = 7.sp, color = Color(0xFFB8C9B5), maxLines = 1)
                    MiniWavyBar(color = softMint, modifier = Modifier.fillMaxWidth().height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(11.dp))
                        Box(
                            modifier = Modifier.width(26.dp).height(16.dp).clip(RoundedCornerShape(8.dp)).background(softMint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Pause, null, tint = Color.Black, modifier = Modifier.size(10.dp))
                        }
                        Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(11.dp))
                    }
                }
            }
        }
        "np_large" -> {
            // Artwork Hero
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF284644), Color(0xFF0E1818))))
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("NOW PLAYING", fontFamily = SpaceMonoFont, fontSize = 7.sp, color = Color(0xFFB0D6D2))
                    Icon(Icons.Default.Favorite, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(11.dp))
                }
                Column {
                    Text(title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                    Text(artist, fontSize = 8.sp, color = Color(0xFFB0D6D2), maxLines = 1)
                }
                MiniWavyBar(color = Color(0xFF9BE4DC), modifier = Modifier.fillMaxWidth().height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF9BE4DC)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Pause, null, tint = Color.Black, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
        "recent" -> {
            Column(
                modifier = Modifier.fillMaxWidth().padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("RECENTLY PLAYED", fontFamily = SpaceMonoFont, fontSize = 7.sp, color = Color(0xFFB5B5BE))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(Color(0xFF3E3F4B), Color(0xFF543C3C), Color(0xFF3B4B3F)).forEach { c ->
                        Box(
                            modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(8.dp)).background(c)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(Color(0xFF3C4454), Color(0xFF4B473B), Color(0xFF483B4B)).forEach { c ->
                        Box(
                            modifier = Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(8.dp)).background(c)
                        )
                    }
                }
            }
        }
        "daily_five", "monthly_top" -> {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF0E0E11)).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    if (itemId == "daily_five") "DAILY 5" else "MONTHLY TOP 5",
                    fontFamily = SpaceMonoFont,
                    fontSize = 7.sp,
                    color = Color.White
                )
                repeat(4) { idx ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("0${idx + 1}", fontFamily = SpaceMonoFont, fontSize = 7.sp, color = NothingRed)
                        Box(modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF2B2C33)))
                    }
                }
            }
        }
        "favorites_mix" -> {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0E0E11))
                    .padding(10.dp)
            ) {
                Column {
                    Text("FAVORITES", fontFamily = DotMatrixFont, fontSize = 11.sp, color = Color.White)
                    Text("MIX", fontFamily = SpaceMonoFont, fontSize = 8.sp, color = Color(0xFF8A8A94))
                }
                Box(
                    modifier = Modifier.size(32.dp).clip(CircleShape).background(NothingRed).align(Alignment.BottomEnd),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Shuffle, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
        "listening_time" -> {
            Column(
                modifier = Modifier.size(100.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF0E0E11)).padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("TODAY", fontFamily = SpaceMonoFont, fontSize = 7.sp, color = Color(0xFF8A8A94))
                    Text("42M", fontFamily = DotMatrixFont, fontSize = 18.sp, color = Color.White)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(26.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    listOf(10, 18, 12, 24, 16, 20, 14).forEachIndexed { idx, h ->
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(h.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (idx == 3) NothingRed else Color(0xFFD8D8E0))
                        )
                    }
                }
            }
        }
        else -> {
            // Wrapped Countdown
            Column(
                modifier = Modifier.size(100.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF0E0E11)).padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ECHO", fontFamily = SpaceMonoFont, fontSize = 7.sp, color = Color(0xFF8A8A94))
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(NothingRed))
                }
                Column {
                    Text("WRAPPED", fontFamily = DotMatrixFont, fontSize = 14.sp, color = Color.White)
                    Text("READY", fontFamily = SpaceMonoFont, fontSize = 8.sp, color = NothingRed)
                }
            }
        }
    }
}

@Composable
private fun MiniWavyBar(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cy = size.height / 2f
        val splitX = size.width * 0.56f
        drawLine(
            color = color.copy(alpha = 0.25f),
            start = Offset(splitX, cy),
            end = Offset(size.width, cy),
            strokeWidth = 3f,
            cap = StrokeCap.Round
        )
        val path = Path()
        var x = 0f
        while (x <= splitX) {
            val y = cy + sin((x / 18f) * 2f * Math.PI).toFloat() * (size.height * 0.28f)
            if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
            x += 2f
        }
        drawPath(path, color = color, style = Stroke(width = 3f, cap = StrokeCap.Round))
        drawCircle(color = color, radius = 4f, center = Offset(splitX, cy))
    }
}
