package com.nothing.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.domain.SmartShuffleEngine
import com.nothing.music.playback.RepeatState
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<SongEntity>,
    currentIndex: Int,
    allSongs: List<SongEntity> = emptyList(),
    grayscale: Boolean,
    normalShuffle: Boolean = false,
    smartShuffle: Boolean = false,
    repeatState: RepeatState = RepeatState.OFF,
    autoPlayEnabled: Boolean = true,
    onToggleShuffle: () -> Unit = {},
    onToggleSmartShuffle: () -> Unit = {},
    onCycleRepeat: () -> Unit = {},
    onToggleAutoPlay: () -> Unit = {},
    onAddToQueue: (SongEntity) -> Unit = {},
    onJumpTo: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onClearRest: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalNothingColors.current
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }

    val recommendations = remember(queue, allSongs) {
        val current = queue.getOrNull(currentIndex)
        val inQueue = queue.map { it.id }.toSet()
        SmartShuffleEngine.buildSmartQueue(allSongs.filter { it.id !in inQueue }, current).take(6)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(540.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("QUEUE // ${queue.size}", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary)
                TextButton(onClick = onClearRest) {
                    Text("CLEAR REST", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textSecondary)
                }
            }

            // Quick Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickChip("SHUFFLE", normalShuffle, onToggleShuffle)
                QuickChip("SMART", smartShuffle, onToggleSmartShuffle)
                QuickChip(
                    when (repeatState) {
                        RepeatState.OFF -> "RPT OFF"
                        RepeatState.ALL -> "RPT ALL"
                        RepeatState.ONE -> "RPT ONE"
                    },
                    repeatState != RepeatState.OFF,
                    onCycleRepeat
                )
                QuickChip("AUTOPLAY", autoPlayEnabled, onToggleAutoPlay)
            }

            NothingHairlineDivider(dotted = true)

            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                itemsIndexed(queue, key = { idx, s -> "${s.id}_$idx" }) { index, song ->
                    val isCurrent = index == currentIndex
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value != SwipeToDismissBoxValue.Settled && !isCurrent) {
                                onRemove(index)
                                true
                            } else false
                        }
                    )
                    SwipeToDismissBox(
                        state = dismissState,
                        backgroundContent = {},
                        enableDismissFromStartToEnd = !isCurrent,
                        enableDismissFromEndToStart = !isCurrent
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isCurrent) colors.surfaceElevated else colors.surface)
                                .clickable { onJumpTo(index) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.DragHandle,
                                contentDescription = "Reorder",
                                tint = colors.textMuted,
                                modifier = Modifier
                                    .size(20.dp)
                                    .pointerInput(index) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { draggingIndex = index; dragAccumulatedY = 0f },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragAccumulatedY += dragAmount.y
                                                val threshold = 70f
                                                if (dragAccumulatedY > threshold && draggingIndex < queue.lastIndex) {
                                                    onMove(draggingIndex, draggingIndex + 1)
                                                    draggingIndex++
                                                    dragAccumulatedY = 0f
                                                } else if (dragAccumulatedY < -threshold && draggingIndex > 0) {
                                                    onMove(draggingIndex, draggingIndex - 1)
                                                    draggingIndex--
                                                    dragAccumulatedY = 0f
                                                }
                                            },
                                            onDragEnd = { draggingIndex = -1; dragAccumulatedY = 0f },
                                            onDragCancel = { draggingIndex = -1; dragAccumulatedY = 0f }
                                        )
                                    }
                            )
                            Spacer(Modifier.width(10.dp))
                            MonochromeArtwork(albumId = song.albumId, grayscale = grayscale, thumbnailSizePx = 128, modifier = Modifier.size(40.dp), cornerRadius = 8.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(song.title, fontFamily = SpaceMonoFont, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${song.artist} · ${formatDuration(song.durationMs)}", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
                            }
                            if (!isCurrent) {
                                IconButton(onClick = { onRemove(index) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = colors.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    NothingHairlineDivider()
                }

                if (recommendations.isNotEmpty()) {
                    item {
                        Text(
                            "POST-QUEUE // RECOMMENDED",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    items(recommendations, key = { "rec_${it.id}" }) { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAddToQueue(rec) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MonochromeArtwork(albumId = rec.albumId, grayscale = grayscale, thumbnailSizePx = 128, modifier = Modifier.size(36.dp), cornerRadius = 8.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, fontFamily = SpaceMonoFont, fontSize = 12.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(rec.artist, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
                            }
                            Icon(Icons.Default.Add, contentDescription = "Queue", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        NothingHairlineDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickChip(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = LocalNothingColors.current
    Text(
        text = label,
        fontFamily = SpaceMonoFont,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        fontSize = 9.sp,
        color = if (active) colors.invertedText else colors.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) colors.invertedBg else colors.surfaceElevated)
            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    )
}
