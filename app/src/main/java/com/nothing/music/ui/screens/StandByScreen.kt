package com.nothing.music.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import com.nothing.music.ui.theme.NothingMotion
import com.nothing.music.ui.theme.rememberReducedMotion
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotMatrixPlayButton
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.SpaceMonoFont
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun StandByScreen(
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
    val settings by vm.settings.collectAsStateWithLifecycle()
    val song = playback.currentSong

    var timeStr by remember { mutableStateOf(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))) }
    var shiftDp by remember { mutableIntStateOf(0) }
    val reducedMotion = rememberReducedMotion()
    val animatedOffset by animateIntOffsetAsState(
        targetValue = IntOffset(shiftDp, shiftDp),
        animationSpec = tween(if (reducedMotion) 0 else 1200, easing = NothingMotion.EaseInOutSmooth),
        label = "standbyBurnIn"
    )

    LaunchedEffect(Unit) {
        while (true) {
            timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            shiftDp = ((shiftDp + 3) % 12) - 6
            delay(30_000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp)
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 16.dp)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Exit StandBy", tint = Color(0xFF777777))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset { animatedOffset },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = timeStr,
                fontFamily = DotMatrixFont,
                fontSize = 56.sp,
                color = Color.White
            )
            Spacer(Modifier.height(24.dp))
            MonochromeArtwork(
                albumId = song?.albumId ?: 0L,
                grayscale = settings.grayscaleArtwork,
                seed = (song?.id ?: 0L).toInt(),
                cornerRadius = 24.dp,
                modifier = Modifier.size(180.dp)
            )
            Spacer(Modifier.height(20.dp))
            AnimatedContent(
                targetState = song,
                contentKey = { it?.id ?: -1L },
                transitionSpec = {
                    fadeIn(tween(if (reducedMotion) 0 else 320, easing = NothingMotion.EaseOutExpo)) togetherWith
                        fadeOut(tween(if (reducedMotion) 0 else 200))
                },
                label = "standbyTrack"
            ) { targetSong ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = targetSong?.title ?: "MONOTONE",
                        fontFamily = DotMatrixFont,
                        fontSize = 20.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = targetSong?.artist ?: "STANDBY MODE",
                        fontFamily = SpaceMonoFont,
                        fontSize = 12.sp,
                        color = Color(0xFF888888),
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.previous() }) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                DotMatrixPlayButton(isPlaying = playback.isPlaying, onClick = { vm.togglePlayPause() }, size = 64.dp)
                IconButton(onClick = { vm.next() }) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}
