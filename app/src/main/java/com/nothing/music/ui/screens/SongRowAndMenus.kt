package com.nothing.music.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.PlaylistWithCount
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.components.DotMatrixVisualizer
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    song: SongEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    grayscale: Boolean,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditTags: () -> Unit,
    onExcludeFolder: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalNothingColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(colors.surfaceElevated) else Modifier)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (selected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.padding(end = 12.dp)
            )
        }

        Box(modifier = Modifier.size(46.dp)) {
            MonochromeArtwork(
                albumId = song.albumId,
                grayscale = grayscale,
                thumbnailSizePx = 144,
                modifier = Modifier.size(46.dp),
                cornerRadius = 10.dp
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.background.copy(alpha = 0.68f)),
                    contentAlignment = Alignment.Center
                ) {
                    DotMatrixVisualizer(
                        isPlaying = isPlaying,
                        columns = 4,
                        rows = 4,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontFamily = SpaceMonoFont,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                fontSize = 14.sp,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = remember(song.id, song.artist, song.durationMs) { "${song.artist} · ${formatDuration(song.durationMs)}" },
                fontFamily = SpaceMonoFont,
                fontSize = 11.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (song.isFavorite) colors.textPrimary else colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Options",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (menuExpanded) DropdownMenu(
                expanded = true,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.border)
            ) {
                DropdownMenuItem(
                    text = { Text("PLAY NEXT", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = colors.textPrimary) },
                    onClick = { menuExpanded = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text("ADD TO QUEUE", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = colors.textPrimary) },
                    onClick = { menuExpanded = false; onAddToQueue() }
                )
                DropdownMenuItem(
                    text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = colors.textPrimary) },
                    onClick = { menuExpanded = false; onAddToPlaylist() }
                )
                DropdownMenuItem(
                    text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = colors.textPrimary) },
                    onClick = { menuExpanded = false; onEditTags() }
                )
                if (onExcludeFolder != null && song.folderPath.isNotBlank()) {
                    DropdownMenuItem(
                        text = { Text("EXCLUDE FOLDER", fontFamily = SpaceMonoFont, fontSize = 12.sp, color = colors.textSecondary) },
                        onClick = { menuExpanded = false; onExcludeFolder() }
                    )
                }
            }
        }
    }
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<PlaylistWithCount>,
    onSelectPlaylist: (Long) -> Unit,
    onCreateNew: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalNothingColors.current
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = if (showCreate) "NEW PLAYLIST" else "ADD TO PLAYLIST",
                fontFamily = DotMatrixFont,
                fontSize = 18.sp,
                color = colors.textPrimary
            )
        },
        text = {
            if (showCreate) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("PLAYLIST NAME", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCreate = true }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = colors.textPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "CREATE NEW PLAYLIST",
                                fontFamily = SpaceMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = colors.textPrimary
                            )
                        }
                        NothingHairlineDivider()
                    }
                    items(playlists, key = { it.playlist.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectPlaylist(item.playlist.id)
                                    onDismiss()
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                item.playlist.name,
                                fontFamily = SpaceMonoFont,
                                fontSize = 13.sp,
                                color = colors.textPrimary
                            )
                            Text(
                                "${item.songCount}",
                                fontFamily = DotMatrixFont,
                                fontSize = 13.sp,
                                color = colors.textSecondary
                            )
                        }
                        NothingHairlineDivider()
                    }
                }
            }
        },
        confirmButton = {
            if (showCreate) {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        onCreateNew(newName)
                        onDismiss()
                    }
                }) {
                    Text("CREATE", fontFamily = SpaceMonoFont, color = colors.textPrimary)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", fontFamily = SpaceMonoFont, color = colors.textSecondary)
            }
        }
    )
}
