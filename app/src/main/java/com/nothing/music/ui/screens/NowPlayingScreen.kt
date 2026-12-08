package com.nothing.music.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.domain.SmartShuffleEngine
import com.nothing.music.playback.RepeatState
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.CanvasLoopVisual
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.DotMatrixPlayButton
import com.nothing.music.ui.components.DottedSeekBar
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.components.rememberTapFeedback
import com.nothing.music.ui.components.springBounceClickable
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingScreen(
    vm: MainViewModel,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onMinimize: () -> Unit,
    onOpenLyrics: () -> Unit
) {
    val colors = LocalNothingColors.current
    val context = LocalContext.current
    val playback by vm.playbackState.collectAsState()
    val settings by vm.settings.collectAsState()
    val playlists by vm.playlists.collectAsState()
    val allSongs by vm.allSongs.collectAsState()
    val tap = rememberTapFeedback(settings.hapticsEnabled, settings.clickSoundEnabled)

    val song = playback.currentSong
    var showQueue by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSmartInfo by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showAddPlaylist by remember { mutableStateOf(false) }
    var showTagEditor by remember { mutableStateOf(false) }

    val isLossless = remember(song?.path, song?.mimeType) {
        val ext = song?.path?.substringAfterLast(".", "")?.lowercase() ?: ""
        ext in setOf("flac", "wav", "alac", "ape", "aiff", "wv") ||
            (song?.mimeType?.contains("flac", true) == true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 28f) onMinimize()
                }
            }
    ) {
        DotGridBackground()
        if (settings.showCanvasVisuals) {
            CanvasLoopVisual(isPlaying = playback.isPlaying, modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { tap(); onMinimize() }) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize", tint = colors.textPrimary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (playback.smartShuffle) "NOW PLAYING // SMART" else "NOW PLAYING",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        color = colors.textSecondary
                    )
                    if (isLossless || settings.spatialAudioEnabled) {
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isLossless) {
                                Text("LOSSLESS", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 8.sp, color = colors.textPrimary)
                            }
                            if (settings.spatialAudioEnabled) {
                                Text(
                                    if (playback.isSpatialAudioHardwareSupported) "SPATIAL // ATMOS" else "SPATIAL",
                                    fontFamily = SpaceMonoFont,
                                    fontSize = 8.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        tap()
                        runCatching { context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS)) }
                            .onFailure { vm.showMessage("CAST SETTINGS UNAVAILABLE") }
                    }) {
                        Icon(Icons.Default.Cast, contentDescription = "Cast / Output", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                    }
                    Box {
                        IconButton(onClick = { tap(); showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = colors.textPrimary)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(colors.surfaceElevated).border(1.dp, colors.border)
                        ) {
                            if (song != null) {
                                DropdownMenuItem(
                                    text = { Text("START STATION", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                    onClick = { showMenu = false; vm.startStation(song) }
                                )
                                DropdownMenuItem(
                                    text = { Text("PIN SONG", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                    onClick = { showMenu = false; vm.pinItem("SONG:${song.id}", "SONG", song.id, song.title, song.artist, song.albumId) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("A-B LOOP (${if (playback.abLoopEndMs != null) "ACTIVE" else if (playback.abLoopStartMs != null) "SET B" else "OFF"})", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                onClick = { showMenu = false; vm.toggleAbLoop() }
                            )
                            DropdownMenuItem(
                                text = { Text("SPEED (${playback.playbackSpeed}x)", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                onClick = { showMenu = false; showSpeedDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("SLEEP TIMER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                onClick = { showMenu = false; showSleepDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                onClick = { showMenu = false; showEq = true }
                            )
                            if (song != null) {
                                DropdownMenuItem(
                                    text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                    onClick = { showMenu = false; showAddPlaylist = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                    onClick = { showMenu = false; showTagEditor = true }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(0.5f))

            with(sharedTransitionScope) {
                MonochromeArtwork(
                    albumId = song?.albumId ?: 0L,
                    grayscale = settings.grayscaleArtwork,
                    seed = (song?.id ?: 0L).toInt(),
                    cornerRadius = 22.dp,
                    modifier = Modifier
                        .sharedElement(
                            state = rememberSharedContentState(key = "artwork"),
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                        .fillMaxWidth(0.86f)
                        .aspectRatio(1f)
                )
            }

            Spacer(Modifier.weight(0.6f))

            // Title + Artist (Swipe right = skip next, swipe left = previous) + Favorite
            var titleSwipeX by remember { mutableFloatStateOf(0f) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { titleSwipeX = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                titleSwipeX += dragAmount
                            },
                            onDragEnd = {
                                if (titleSwipeX > 65f) {
                                    tap(); vm.next()
                                } else if (titleSwipeX < -65f) {
                                    tap(); vm.previous()
                                }
                                titleSwipeX = 0f
                            }
                        )
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song?.title ?: "NO TRACK SELECTED",
                        fontFamily = DotMatrixFont,
                        fontSize = 22.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = listOfNotNull(song?.artist, song?.album).joinToString(" · ").ifBlank { "—" },
                        fontFamily = SpaceMonoFont,
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (song != null) {
                    IconButton(onClick = { tap(); vm.toggleFavorite(song) }) {
                        Icon(
                            imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = colors.textPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            DottedSeekBar(
                positionMs = playback.positionMs,
                durationMs = playback.durationMs,
                isPlaying = playback.isPlaying,
                hapticsEnabled = settings.hapticsEnabled,
                onSeek = { vm.seekTo(it) }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatDuration(playback.positionMs), fontFamily = DotMatrixFont, fontSize = 12.sp, color = colors.textSecondary)
                if (playback.sleepTimerRemainingSec != null) {
                    Text(
                        text = "SLEEP ${playback.sleepTimerRemainingSec!! / 60}:${"%02d".format(playback.sleepTimerRemainingSec!! % 60)}",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textPrimary
                    )
                }
                Text(formatDuration(playback.durationMs), fontFamily = DotMatrixFont, fontSize = 12.sp, color = colors.textSecondary)
            }

            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { tap(); vm.toggleNormalShuffle() }) {
                    Icon(Icons.Default.Shuffle, contentDescription = "Shuffle", tint = if (playback.normalShuffle) colors.textPrimary else colors.textMuted)
                }
                Box(
                    modifier = Modifier.size(48.dp).springBounceClickable { tap(); vm.previous() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = colors.textPrimary, modifier = Modifier.size(32.dp))
                }
                DotMatrixPlayButton(
                    isPlaying = playback.isPlaying,
                    onClick = { tap(); vm.togglePlayPause() },
                    size = 72.dp
                )
                Box(
                    modifier = Modifier.size(48.dp).springBounceClickable { tap(); vm.next() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = colors.textPrimary, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = { tap(); vm.cycleRepeatMode() }) {
                    Icon(
                        imageVector = if (playback.repeatState == RepeatState.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (playback.repeatState == RepeatState.OFF) colors.textMuted else colors.textPrimary
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (playback.smartShuffle) colors.invertedBg else colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                        .springBounceClickable { tap(); vm.toggleSmartShuffle() }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = if (playback.smartShuffle) colors.invertedText else colors.textSecondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SMART", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = if (playback.smartShuffle) colors.invertedText else colors.textSecondary)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.Info, contentDescription = "Smart shuffle info", tint = if (playback.smartShuffle) colors.invertedText else colors.textMuted, modifier = Modifier.size(14.dp).clickable { showSmartInfo = true })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .springBounceClickable { tap(); onOpenLyrics() }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lyrics, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LYRICS", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textPrimary)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .springBounceClickable { tap(); showQueue = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("QUEUE", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textPrimary)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showQueue) {
        QueueSheet(
            queue = playback.queue,
            currentIndex = playback.currentIndex,
            allSongs = allSongs,
            grayscale = settings.grayscaleArtwork,
            normalShuffle = playback.normalShuffle,
            smartShuffle = playback.smartShuffle,
            repeatState = playback.repeatState,
            autoPlayEnabled = settings.autoPlayEnabled,
            onToggleShuffle = { vm.toggleNormalShuffle() },
            onToggleSmartShuffle = { vm.toggleSmartShuffle() },
            onCycleRepeat = { vm.cycleRepeatMode() },
            onToggleAutoPlay = { vm.setAutoPlay(!settings.autoPlayEnabled) },
            onAddToQueue = { vm.addToQueue(it) },
            onJumpTo = { vm.jumpToQueueIndex(it) },
            onRemove = { vm.removeFromQueue(it) },
            onMove = { f, t -> vm.moveQueueItem(f, t) },
            onClearRest = { vm.clearQueueExceptCurrent() },
            onDismiss = { showQueue = false }
        )
    }

    if (showSmartInfo) {
        AlertDialog(
            onDismissRequest = { showSmartInfo = false },
            containerColor = colors.surface,
            title = { Text("SMART SHUFFLE LOGIC", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = { Text(SmartShuffleEngine.EXPLANATION_TEXT, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textSecondary, lineHeight = 17.sp) },
            confirmButton = { TextButton(onClick = { showSmartInfo = false }) { Text("GOT IT", fontFamily = SpaceMonoFont, color = colors.textPrimary) } }
        )
    }

    if (showSleepDialog) {
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            containerColor = colors.surface,
            title = { Text("SLEEP TIMER", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "OFF", 15 to "15 MINUTES", 30 to "30 MINUTES", 45 to "45 MINUTES", 60 to "60 MINUTES").forEach { (mins, label) ->
                        Text(
                            text = label,
                            fontFamily = SpaceMonoFont,
                            fontSize = 12.sp,
                            color = colors.textPrimary,
                            modifier = Modifier.fillMaxWidth().border(1.dp, colors.border, RoundedCornerShape(8.dp)).clickable { vm.setSleepTimer(mins); showSleepDialog = false }.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showSpeedDialog) {
        var speed by remember { mutableStateOf(playback.playbackSpeed) }
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = colors.surface,
            title = { Text("PLAYBACK SPEED // ${"%.2f".format(speed)}x", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = {
                Slider(
                    value = speed,
                    onValueChange = { speed = (it * 20).toInt() / 20f; vm.setPlaybackSpeed(speed) },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = colors.textPrimary, activeTrackColor = colors.textPrimary)
                )
            },
            confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("DONE", fontFamily = SpaceMonoFont, color = colors.textPrimary) } }
        )
    }

    if (showEq) {
        EqualizerSheet(vm = vm, initialEnabled = settings.eqEnabled, initialBands = settings.eqBands, audioSessionId = playback.audioSessionId, onDismiss = { showEq = false })
    }

    if (showAddPlaylist && song != null) {
        AddToPlaylistDialog(
            playlists = playlists,
            onSelectPlaylist = { vm.addSongsToPlaylist(it, listOf(song)) },
            onCreateNew = { vm.createPlaylist(it, initialSongs = listOf(song)) },
            onDismiss = { showAddPlaylist = false }
        )
    }

    if (showTagEditor && song != null) {
        TagEditorDialog(songs = listOf(song), vm = vm, onDismiss = { showTagEditor = false })
    }
}
