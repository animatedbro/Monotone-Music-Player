package com.nothing.music.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.nothing.music.ui.theme.NothingMotion
import com.nothing.music.ui.theme.rememberReducedMotion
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.lyrics.LrcLibResponse
import com.nothing.music.data.lyrics.LrcParser
import com.nothing.music.domain.LyricsTranslator
import com.nothing.music.domain.PronunciationHelper
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.CanvasLoopVisual
import com.nothing.music.ui.components.DottedLoadingIndicator
import com.nothing.music.ui.components.DottedSeekBar
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.ui.theme.rememberNowPlayingTones
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.data.prefs.LyricsStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun LyricsScreen(
    vm: MainViewModel,
    onClose: () -> Unit
) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    val playback by vm.playbackState.collectAsStateWithLifecycle()
    val lyricsEntity by vm.currentLyrics.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val currentBpm by vm.currentSongBpm.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotion()
    val song = playback.currentSong

    val syncedLines = remember(lyricsEntity?.syncedLrc) { LrcParser.parse(lyricsEntity?.syncedLrc) }
    val activeIdx = remember(syncedLines, playback.positionMs) {
        LrcParser.findActiveLineIndex(syncedLines, playback.positionMs)
    }

    val listState = rememberLazyListState()
    var autoScroll by remember { mutableStateOf(true) }
    var fetching by remember { mutableStateOf(false) }
    var showStudio by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showEditOptionsDialog by remember { mutableStateOf(false) }
    var translations by remember(song?.id, lyricsEntity?.syncedLrc, lyricsEntity?.plainLyrics) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var translating by remember { mutableStateOf(false) }

    LaunchedEffect(settings.showTranslation, song?.id, lyricsEntity?.syncedLrc, lyricsEntity?.plainLyrics) {
        if (!settings.showTranslation) {
            translating = false
            return@LaunchedEffect
        }
        val sourceLines = if (syncedLines.isNotEmpty()) {
            syncedLines.map { it.text }
        } else {
            (lyricsEntity?.plainLyrics ?: "").lines()
        }
        if (sourceLines.none { it.isNotBlank() }) return@LaunchedEffect
        translating = true
        val translated = LyricsTranslator.translateLinesToEnglish(sourceLines)
        translations = translated
        translating = false
        if (translated.isEmpty() && sourceLines.any { ln -> ln.any { ch -> ch.code > 127 } }) {
            vm.showMessage("TRANSLATION UNAVAILABLE (CHECK INTERNET)")
        }
    }
    val scope = rememberCoroutineScope()

    val userScrollDetector = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    autoScroll = false
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(activeIdx, autoScroll) {
        if (autoScroll && activeIdx >= 0 && syncedLines.isNotEmpty() && !showStudio) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    val isAmbientLyrics = settings.lyricsStyle == LyricsStyle.AMBIENT
    val (rawLyTop, rawLyBottom) = rememberNowPlayingTones(song?.albumId ?: 0L)
    var showAmbientMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (isAmbientLyrics) Brush.verticalGradient(listOf(rawLyTop, rawLyBottom))
                else Brush.verticalGradient(listOf(Color.Black, Color.Black))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (isAmbientLyrics && !showStudio) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header: small album art + title/artist + circular frosted MoreVert menu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonochromeArtwork(
                        albumId = song?.albumId ?: 0L,
                        grayscale = settings.grayscaleArtwork,
                        seed = (song?.id ?: 0L).toInt(),
                        thumbnailSizePx = 144,
                        cornerRadius = 8.dp,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song?.title ?: "LYRICS",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song?.artist ?: "",
                            fontFamily = SpaceMonoFont,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable { showAmbientMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(
                            expanded = showAmbientMenu,
                            onDismissRequest = { showAmbientMenu = false },
                            modifier = Modifier.background(Color(0xFF141414)).border(1.dp, Color(0xFF333333))
                        ) {
                            DropdownMenuItem(
                                text = { Text("TEXT SIZE (${settings.lyricsFontSizeSp.toInt()}SP)", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = {
                                    val nextSize = if (settings.lyricsFontSizeSp >= 30f) 18f else settings.lyricsFontSizeSp + 4f
                                    vm.setLyricsFontSize(nextSize)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("SEARCH LRCLIB", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { showAmbientMenu = false; showSearchDialog = true }
                            )
                            if (song != null) {
                                DropdownMenuItem(
                                    text = { Text("EDIT LYRICS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { showAmbientMenu = false; showEditOptionsDialog = true }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("CLOSE LYRICS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color(0xFFBDBDBD)) },
                                onClick = { showAmbientMenu = false; onClose() }
                            )
                        }
                    }
                }

                // Ambient Lyrics Body
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        fetching -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { DottedLoadingIndicator() }
                        }
                        syncedLines.isNotEmpty() -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 72.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(syncedLines, key = { idx, line -> "amb_${idx}_${line.timeMs}" }) { idx, line ->
                                    val isActive = idx == activeIdx
                                    val dist = abs(idx - activeIdx)
                                    val targetAlpha = when {
                                        isActive -> 1.0f
                                        dist == 1 -> 0.50f
                                        dist == 2 -> 0.28f
                                        else -> 0.14f
                                    }
                                    val animatedAlpha by animateFloatAsState(
                                        targetValue = targetAlpha,
                                        animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(220),
                                        label = "ambLyricAlpha"
                                    )
                                    val animatedScale by animateFloatAsState(
                                        targetValue = if (isActive && !reducedMotion) 1.04f else 1.0f,
                                        animationSpec = if (reducedMotion) tween(0) else NothingMotion.SnappyControlSpring,
                                        label = "ambLyricScale"
                                    )
                                    val sizeSp = settings.lyricsFontSizeSp
                                    val translatedLine = if (settings.showTranslation) translations[line.text.trim()] else null
                                    val roman = remember(line.text, settings.showPronunciation) {
                                        if (settings.showPronunciation) PronunciationHelper.romanize(line.text) else null
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                alpha = animatedAlpha
                                                scaleX = animatedScale
                                                scaleY = animatedScale
                                                transformOrigin = TransformOrigin(0f, 0.5f)
                                            }
                                            .clickable {
                                                vm.seekTo(line.timeMs)
                                                autoScroll = true
                                            }
                                    ) {
                                        Text(
                                            text = line.text,
                                            fontFamily = SpaceMonoFont,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                            fontSize = sizeSp.sp,
                                            lineHeight = (sizeSp * 1.25f).sp,
                                            color = Color.White
                                        )
                                        if (roman != null) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = roman,
                                                fontFamily = SpaceMonoFont,
                                                fontSize = (sizeSp * 0.52f).coerceAtLeast(11f).sp,
                                                color = Color.White.copy(alpha = 0.70f)
                                            )
                                        }
                                        if (translatedLine != null) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = translatedLine,
                                                fontFamily = SpaceMonoFont,
                                                fontSize = (sizeSp * 0.56f).coerceAtLeast(12f).sp,
                                                lineHeight = (sizeSp * 0.74f).coerceAtLeast(16f).sp,
                                                color = Color.White.copy(alpha = 0.88f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        !lyricsEntity?.plainLyrics.isNullOrBlank() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 24.dp, vertical = 16.dp)
                            ) {
                                val plainLines = remember(lyricsEntity?.plainLyrics) {
                                    (lyricsEntity?.plainLyrics ?: "").lines()
                                }
                                plainLines.forEach { pLine ->
                                    if (pLine.isBlank()) {
                                        Spacer(Modifier.height(10.dp))
                                    } else {
                                        Text(
                                            text = pLine,
                                            fontFamily = SpaceMonoFont,
                                            fontSize = (settings.lyricsFontSizeSp - 2f).coerceAtLeast(14f).sp,
                                            lineHeight = 26.sp,
                                            color = Color.White
                                        )
                                        val tr = if (settings.showTranslation) translations[pLine.trim()] else null
                                        if (tr != null) {
                                            Text(
                                                text = tr,
                                                fontFamily = SpaceMonoFont,
                                                fontSize = (settings.lyricsFontSizeSp * 0.56f).coerceAtLeast(12f).sp,
                                                lineHeight = 18.sp,
                                                color = Color.White.copy(alpha = 0.80f),
                                                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(32.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("NO LYRICS FOUND", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                                Spacer(Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { fetching = true; vm.fetchLyricsForCurrent { fetching = false } }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text("FETCH", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                                    }
                                    OutlinedButton(onClick = { showSearchDialog = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text("SEARCH", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                                    }
                                    OutlinedButton(onClick = { showStudio = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text("STUDIO", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Controls matching second screenshot
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    IconButton(onClick = { vm.setShowTranslation(!settings.showTranslation) }) {
                        if (translating) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                Icons.Default.Translate,
                                contentDescription = "Translate to English",
                                tint = if (settings.showTranslation) Color.White else Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    DottedSeekBar(
                        positionMs = playback.positionMs,
                        durationMs = playback.durationMs,
                        isPlaying = playback.isPlaying,
                        onSeek = { vm.seekTo(it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(formatDuration(playback.positionMs), fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                        if (settings.spatialAudioEnabled) {
                            Text(
                                if (playback.isSpatialAudioHardwareSupported) "SPATIAL // ATMOS" else "SPATIAL",
                                fontFamily = SpaceMonoFont,
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                        val rem = (playback.durationMs - playback.positionMs).coerceAtLeast(0L)
                        Text("-${formatDuration(rem)}", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.previous() }, modifier = Modifier.size(52.dp)) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        Spacer(Modifier.width(16.dp))
                        IconButton(onClick = { vm.togglePlayPause() }, modifier = Modifier.size(58.dp)) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        IconButton(onClick = { vm.next() }, modifier = Modifier.size(52.dp)) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }
                    // Bottom-left white pill Lyrics button to close back to Now Playing
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp, bottom = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .clickable(onClick = onClose)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.FormatQuote, contentDescription = "Close Lyrics", tint = Color.Black, modifier = Modifier.size(18.dp))
                    }
                }
            }
        } else {

        if (settings.showCanvasVisuals) {
            CanvasLoopVisual(isPlaying = playback.isPlaying, bpm = currentBpm, modifier = Modifier.fillMaxSize().nestedScroll(userScrollDetector))
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(song?.title ?: "LYRICS", fontFamily = DotMatrixFont, fontSize = 16.sp, color = Color.White, maxLines = 1)
                    Text(song?.artist ?: "", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color(0xFF9E9E9E), maxLines = 1)
                }
                Row {
                    IconButton(onClick = { vm.setShowTranslation(!settings.showTranslation) }) {
                        if (translating) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                Icons.Default.Translate,
                                contentDescription = "Translate to English",
                                tint = if (settings.showTranslation) Color.White else Color(0xFF666666)
                            )
                        }
                    }
                    IconButton(onClick = {
                        val nextSize = if (settings.lyricsFontSizeSp >= 30f) 18f else settings.lyricsFontSizeSp + 4f
                        vm.setLyricsFontSize(nextSize)
                    }) {
                        Text("AA", fontFamily = DotMatrixFont, fontSize = 14.sp, color = Color.White)
                    }
                    IconButton(onClick = { showSearchDialog = true }) {
                        Icon(Icons.Default.Search, contentDescription = "Search LRCLIB", tint = Color.White)
                    }
                    IconButton(onClick = { if (showStudio) showStudio = false else if (song != null) showEditOptionsDialog = true }) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Lyrics Studio",
                            tint = if (showStudio) Color.White else Color(0xFF9E9E9E)
                        )
                    }
                }
            }

            // Body
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (showStudio && song != null) {
                    LyricsStudioPanel(
                        initialText = lyricsEntity?.syncedLrc ?: lyricsEntity?.plainLyrics ?: "",
                        currentPositionMs = playback.positionMs,
                        onSaveLrc = { lrcText ->
                            vm.saveManualLyrics(song.id, lrcText)
                            showStudio = false
                        },
                        onCancel = { showStudio = false }
                    )
                } else when {
                    fetching -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            DottedLoadingIndicator()
                        }
                    }

                    syncedLines.isNotEmpty() -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 140.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(syncedLines, key = { idx, line -> "${idx}_${line.timeMs}" }) { idx, line ->
                                val isActive = idx == activeIdx
                                val dist = abs(idx - activeIdx)
                                val targetAlpha = when {
                                    isActive -> 1.0f
                                    dist == 1 -> 0.50f
                                    dist == 2 -> 0.28f
                                    else -> 0.14f
                                }
                                val animatedAlpha by animateFloatAsState(
                                    targetValue = targetAlpha,
                                    animationSpec = if (reducedMotion) tween(0) else NothingMotion.enterTween(260),
                                    label = "lyricAlpha"
                                )
                                val animatedScale by animateFloatAsState(
                                    targetValue = if (isActive && !reducedMotion) 1.06f else 1.0f,
                                    animationSpec = if (reducedMotion) tween(0) else NothingMotion.SnappyControlSpring,
                                    label = "lyricScale"
                                )
                                val sizeSp = settings.lyricsFontSizeSp
                                val translatedLine = if (settings.showTranslation) translations[line.text.trim()] else null
                                val roman = remember(line.text, settings.showPronunciation) {
                                    if (settings.showPronunciation) PronunciationHelper.romanize(line.text) else null
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            alpha = animatedAlpha
                                            scaleX = animatedScale
                                            scaleY = animatedScale
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                        }
                                        .clickable {
                                            vm.seekTo(line.timeMs)
                                            autoScroll = true
                                        }
                                ) {
                                    Text(
                                        text = line.text,
                                        fontFamily = DotMatrixFont,
                                        fontSize = sizeSp.sp,
                                        lineHeight = (sizeSp * 1.25f).sp,
                                        color = Color.White
                                    )
                                    if (roman != null) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = roman,
                                            fontFamily = SpaceMonoFont,
                                            fontSize = (sizeSp * 0.55f).coerceAtLeast(11f).sp,
                                            color = Color(0xFF9E9E9E)
                                        )
                                    }
                                    if (translatedLine != null) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = translatedLine,
                                            fontFamily = SpaceMonoFont,
                                            fontSize = (sizeSp * 0.58f).coerceAtLeast(12f).sp,
                                            lineHeight = (sizeSp * 0.76f).coerceAtLeast(16f).sp,
                                            color = Color(0xFFE0E0E0)
                                        )
                                    }
                                }
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = !autoScroll,
                            enter = if (reducedMotion) fadeIn(tween(0)) else (slideInVertically(NothingMotion.enterTween(220)) { it } + fadeIn(NothingMotion.enterTween(220))),
                            exit = if (reducedMotion) fadeOut(tween(0)) else (slideOutVertically(NothingMotion.exitTween(150)) { it } + fadeOut(NothingMotion.exitTween(150))),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .clickable {
                                        autoScroll = true
                                        scope.launch {
                                            if (activeIdx >= 0) listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SYNC", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Black)
                            }
                        }
                    }

                    !lyricsEntity?.plainLyrics.isNullOrBlank() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 36.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("PLAIN LYRICS (NOT SYNCED)", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color(0xFF9E9E9E))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "STUDIO",
                                        fontFamily = SpaceMonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color.White,
                                        modifier = Modifier
                                            .border(1.dp, Color(0xFF444444), RoundedCornerShape(8.dp))
                                            .clickable { showStudio = true }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                    Text(
                                        "FIND SYNCED",
                                        fontFamily = SpaceMonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color.Black,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White)
                                            .clickable {
                                                fetching = true
                                                vm.fetchLyricsForCurrent { fetching = false }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            val plainText = lyricsEntity?.plainLyrics ?: ""
                            plainText.lines().forEach { pLine ->
                                if (pLine.isBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                } else {
                                    Text(
                                        text = pLine,
                                        fontFamily = SpaceMonoFont,
                                        fontSize = (settings.lyricsFontSizeSp - 4f).coerceAtLeast(14f).sp,
                                        lineHeight = 26.sp,
                                        color = Color.White
                                    )
                                    val tr = if (settings.showTranslation) translations[pLine.trim()] else null
                                    if (tr != null) {
                                        Text(
                                            text = tr,
                                            fontFamily = SpaceMonoFont,
                                            fontSize = (settings.lyricsFontSizeSp * 0.56f).coerceAtLeast(12f).sp,
                                            lineHeight = 18.sp,
                                            color = Color(0xFFD0D0D0),
                                            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
                                        )
                                    }
                                }
                            }
                            if (settings.showPronunciation) {
                                val romanPlain = remember(plainText) { PronunciationHelper.romanize(plainText) }
                                if (romanPlain != null) {
                                    Spacer(Modifier.height(18.dp))
                                    Text("PRONUNCIATION", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color(0xFF9E9E9E))
                                    Spacer(Modifier.height(6.dp))
                                    Text(romanPlain, fontFamily = SpaceMonoFont, fontSize = 13.sp, color = Color(0xFFBDBDBD), lineHeight = 24.sp)
                                }
                            }
                        }
                    }

                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("NO LYRICS FOUND", fontFamily = DotMatrixFont, fontSize = 24.sp, color = Color.White, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(10.dp))
                            Text("FETCH FROM LRCLIB OR OPEN LYRICS STUDIO", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color(0xFF9E9E9E), textAlign = TextAlign.Center)
                            Spacer(Modifier.height(22.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        fetching = true
                                        vm.fetchLyricsForCurrent { fetching = false }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("FETCH", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = { showSearchDialog = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("SEARCH", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = { showStudio = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("STUDIO", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            // Minimal bottom control bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { vm.togglePlayPause() },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White)
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black
                    )
                }
                Spacer(Modifier.width(12.dp))
                DottedSeekBar(
                    positionMs = playback.positionMs,
                    durationMs = playback.durationMs,
                    isPlaying = playback.isPlaying,
                    onSeek = { vm.seekTo(it) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        }
    }

    if (showEditOptionsDialog && song != null) {
        val hasLyrics = !lyricsEntity?.syncedLrc.isNullOrBlank() || !lyricsEntity?.plainLyrics.isNullOrBlank()
        AlertDialog(
            onDismissRequest = { showEditOptionsDialog = false },
            containerColor = Color(0xFF141414),
            title = { Text("EDIT LYRICS", fontFamily = DotMatrixFont, fontSize = 18.sp, color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            showEditOptionsDialog = false
                            showStudio = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("REPLACE WITH CUSTOM LRC", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White)
                    }
                    OutlinedButton(
                        onClick = {
                            showEditOptionsDialog = false
                            showSearchDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("SEARCH LRCLIB", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White)
                    }
                    if (hasLyrics) {
                        OutlinedButton(
                            onClick = {
                                showEditOptionsDialog = false
                                vm.deleteLyrics(song.id)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("REMOVE CURRENT LYRICS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color(0xFFD71921))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showEditOptionsDialog = false }) {
                    Text("CANCEL", fontFamily = SpaceMonoFont, color = Color(0xFF9E9E9E))
                }
            }
        )
    }

    if (showSearchDialog && song != null) {
        var query by remember { mutableStateOf("${song.title} ${song.artist}") }
        var matches by remember { mutableStateOf<List<LrcLibResponse>>(emptyList()) }
        var searching by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            searching = true
            matches = vm.searchLrcLib(query)
            searching = false
        }

        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            containerColor = Color(0xFF141414),
            title = { Text("SEARCH LRCLIB", fontFamily = DotMatrixFont, fontSize = 18.sp, color = Color.White) },
            text = {
                Column(modifier = Modifier.height(340.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            scope.launch {
                                searching = true
                                matches = vm.searchLrcLib(query)
                                searching = false
                            }
                        }) { Icon(Icons.Default.Search, contentDescription = "Go", tint = Color.White) }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (searching) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { DottedLoadingIndicator() }
                    } else {
                        LazyColumn {
                            itemsIndexed(matches) { _, item ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { vm.applyLrcLibMatch(song.id, item); showSearchDialog = false }
                                        .padding(vertical = 8.dp)
                                ) {
                                    Text("${item.trackName ?: "?"} — ${item.artistName ?: "?"}", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                    Text(if (!item.syncedLyrics.isNullOrBlank()) "SYNCED LRC" else "PLAIN TEXT", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color(0xFF9E9E9E))
                                }
                                NothingHairlineDivider()
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSearchDialog = false }) { Text("CLOSE", fontFamily = SpaceMonoFont, color = Color(0xFF9E9E9E)) }
            }
        )
    }
}

@Composable
private fun LyricsStudioPanel(
    initialText: String,
    currentPositionMs: Long,
    onSaveLrc: (String) -> Unit,
    onCancel: () -> Unit
) {
    val lines = remember {
        mutableStateListOf<Pair<Long?, String>>().apply {
            val parsed = LrcParser.parse(initialText)
            if (parsed.isNotEmpty()) {
                parsed.forEach { add(it.timeMs to it.text) }
            } else {
                initialText.lines().filter { it.isNotBlank() }.forEach { add(null to it.trim()) }
            }
        }
    }
    var newLineText by remember { mutableStateOf("") }
    var showPasteDialog by remember { mutableStateOf(false) }
    var rawLrcInput by remember { mutableStateOf(initialText) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text("LYRICS STUDIO", fontFamily = DotMatrixFont, fontSize = 18.sp, color = Color.White)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showPasteDialog = true }) {
                    Text("PASTE LRC", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                }
                TextButton(onClick = onCancel) {
                    Text("CANCEL", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = Color(0xFF9E9E9E), maxLines = 1, softWrap = false)
                }
                TextButton(onClick = {
                    val out = lines.joinToString("\n") { (ts, txt) ->
                        if (ts != null) {
                            val m = ts / 60_000L
                            val s = (ts % 60_000L) / 1000L
                            val cs = (ts % 1000L) / 10L
                            "[%02d:%02d.%02d]%s".format(m, s, cs, txt)
                        } else txt
                    }
                    onSaveLrc(out)
                }) {
                    Text("SAVE LRC", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.White, maxLines = 1, softWrap = false)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newLineText,
                onValueChange = { newLineText = it },
                placeholder = { Text("ADD LYRIC LINE...", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = {
                if (newLineText.isNotBlank()) {
                    lines.add(currentPositionMs to newLineText.trim())
                    newLineText = ""
                }
            }) { Text("ADD", fontFamily = SpaceMonoFont, color = Color.White) }
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(modifier = Modifier.weight(1f)) {
            itemsIndexed(lines) { idx, (ts, text) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (ts != null) "%02d:%02d".format(ts / 60_000L, (ts % 60_000L) / 1000L) else "--:--",
                        fontFamily = DotMatrixFont,
                        fontSize = 12.sp,
                        color = Color(0xFF9E9E9E),
                        modifier = Modifier.width(48.dp)
                    )
                    Text(
                        text = text,
                        fontFamily = SpaceMonoFont,
                        fontSize = 12.sp,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { lines[idx] = currentPositionMs to text }) {
                        Icon(Icons.Default.Timer, contentDescription = "Stamp Time", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    if (idx > 0) {
                        IconButton(onClick = {
                            val item = lines.removeAt(idx)
                            lines.add(idx - 1, item)
                        }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = Color(0xFF9E9E9E), modifier = Modifier.size(16.dp))
                        }
                    }
                    if (idx < lines.lastIndex) {
                        IconButton(onClick = {
                            val item = lines.removeAt(idx)
                            lines.add(idx + 1, item)
                        }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = Color(0xFF9E9E9E), modifier = Modifier.size(16.dp))
                        }
                    }
                }
                NothingHairlineDivider()
            }
        }
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            containerColor = Color(0xFF141414),
            title = { Text("PASTE CUSTOM LRC", fontFamily = DotMatrixFont, fontSize = 18.sp, color = Color.White) },
            text = {
                OutlinedTextField(
                    value = rawLrcInput,
                    onValueChange = { rawLrcInput = it },
                    placeholder = { Text("[00:12.00]Lyric line...", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPasteDialog = false
                    if (rawLrcInput.isNotBlank()) onSaveLrc(rawLrcInput.trim())
                }) { Text("SAVE", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("CANCEL", fontFamily = SpaceMonoFont, color = Color(0xFF9E9E9E)) }
            }
        )
    }
}
