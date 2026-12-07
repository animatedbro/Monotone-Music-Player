package com.nothing.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.nothing.music.data.prefs.SortField
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.NothingSegmentedControl
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont
import kotlinx.coroutines.launch

data class GroupDetail(val title: String, val subtitle: String, val songs: List<SongEntity>)

@Composable
fun LibraryScreen(
    vm: MainViewModel,
    onOpenStats: () -> Unit
) {
    val colors = LocalNothingColors.current
    val settings by vm.settings.collectAsState()
    val currentSongId by vm.currentSongId.collectAsState()
    val isPlaying by vm.isPlayingFlow.collectAsState()
    val sortedSongs by vm.sortedSongs.collectAsState()
    val allSongs by vm.allSongs.collectAsState()
    val playlists by vm.playlists.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("SONGS", "ALBUMS", "ARTISTS", "GENRES", "FOLDERS")
    var sortMenuOpen by remember { mutableStateOf(false) }

    var groupDetail by remember { mutableStateOf<GroupDetail?>(null) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    val selectionMode = selectedIds.isNotEmpty()

    var playlistTargetSongs by remember { mutableStateOf<List<SongEntity>?>(null) }
    var tagEditSongs by remember { mutableStateOf<List<SongEntity>?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()

        if (groupDetail != null) {
            val detail = groupDetail!!
            GroupSongsDetailView(
                title = detail.title,
                subtitle = detail.subtitle,
                songs = detail.songs,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                grayscale = settings.grayscaleArtwork,
                onBack = { groupDetail = null },
                onPlayAll = { vm.playSongs(detail.songs, 0, shuffle = false) },
                onShuffle = { vm.playSongs(detail.songs, 0, shuffle = true) },
                onSongClick = { idx -> vm.playSongs(detail.songs, idx) },
                onPlayNext = { vm.playNext(it) },
                onAddToQueue = { vm.addToQueue(it) },
                onToggleFavorite = { vm.toggleFavorite(it) },
                onAddToPlaylist = { playlistTargetSongs = listOf(it) },
                onEditTags = { tagEditSongs = listOf(it) }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header or multi-select bar
                if (selectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.invertedBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedIds.clear() }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = colors.invertedText)
                            }
                            Text(
                                "${selectedIds.size} SELECTED",
                                fontFamily = DotMatrixFont,
                                fontSize = 16.sp,
                                color = colors.invertedText
                            )
                        }
                        Row {
                            IconButton(onClick = {
                                val chosen = allSongs.filter { it.id in selectedIds }
                                playlistTargetSongs = chosen
                            }) {
                                Icon(Icons.Default.PlaylistAdd, contentDescription = "Add to playlist", tint = colors.invertedText)
                            }
                            IconButton(onClick = {
                                val chosen = allSongs.filter { it.id in selectedIds }
                                tagEditSongs = chosen
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Batch edit tags", tint = colors.invertedText)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("LIBRARY // ${allSongs.size}", fontFamily = DotMatrixFont, fontSize = 22.sp, color = colors.textPrimary)
                            IconButton(onClick = onOpenStats) {
                                Icon(Icons.Default.BarChart, contentDescription = "Stats", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                            }
                        }
                        Box {
                            Row(
                                modifier = Modifier
                                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                    .clickable { sortMenuOpen = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(settings.sortField.name, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textPrimary)
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    if (settings.sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuOpen,
                                onDismissRequest = { sortMenuOpen = false },
                                modifier = Modifier.background(colors.surfaceElevated).border(1.dp, colors.border)
                            ) {
                                SortField.entries.forEach { field ->
                                    DropdownMenuItem(
                                        text = { Text(field.name, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                        onClick = {
                                            sortMenuOpen = false
                                            val asc = if (settings.sortField == field) !settings.sortAscending else true
                                            vm.setSort(field, asc)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    NothingSegmentedControl(
                        items = tabs,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it }
                    )
                }
                Spacer(Modifier.height(10.dp))
                NothingHairlineDivider()

                when (selectedTab) {
                    0 -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(bottom = 160.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(sortedSongs, key = { _, s -> s.id }) { idx, song ->
                                    val isSel = song.id in selectedIds
                                    SongRow(
                                        song = song,
                                        isCurrent = currentSongId == song.id,
                                        isPlaying = isPlaying,
                                        grayscale = settings.grayscaleArtwork,
                                        selected = isSel,
                                        selectionMode = selectionMode,
                                        onClick = {
                                            if (selectionMode) {
                                                if (isSel) selectedIds.remove(song.id) else selectedIds.add(song.id)
                                            } else {
                                                vm.playSongs(sortedSongs, idx)
                                            }
                                        },
                                        onLongClick = {
                                            if (isSel) selectedIds.remove(song.id) else selectedIds.add(song.id)
                                        },
                                        onPlayNext = { vm.playNext(song) },
                                        onAddToQueue = { vm.addToQueue(song) },
                                        onToggleFavorite = { vm.toggleFavorite(song) },
                                        onAddToPlaylist = { playlistTargetSongs = listOf(song) },
                                        onEditTags = { tagEditSongs = listOf(song) },
                                        onExcludeFolder = { vm.addExcludedFolder(song.folderPath) }
                                    )
                                    NothingHairlineDivider()
                                }
                            }

                            // Alphabet Fast Scroller
                            if (sortedSongs.size > 15 && settings.sortField == SortField.TITLE) {
                                val letters = ('A'..'Z').toList() + '#'
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 4.dp, bottom = 120.dp)
                                        .pointerInput(sortedSongs) {
                                            detectVerticalDragGestures { change, _ ->
                                                change.consume()
                                                val idx = ((change.position.y / size.height) * letters.size)
                                                    .toInt().coerceIn(0, letters.lastIndex)
                                                val ch = letters[idx]
                                                val target = sortedSongs.indexOfFirst {
                                                    val c = it.title.firstOrNull()?.uppercaseChar() ?: '#'
                                                    if (ch == '#') !c.isLetter() else c >= ch
                                                }
                                                if (target >= 0) {
                                                    scope.launch { listState.scrollToItem(target) }
                                                }
                                            }
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    letters.forEach { ch ->
                                        Text(
                                            text = ch.toString(),
                                            fontFamily = SpaceMonoFont,
                                            fontSize = 8.sp,
                                            color = colors.textMuted,
                                            modifier = Modifier.clickable {
                                                val target = sortedSongs.indexOfFirst {
                                                    val c = it.title.firstOrNull()?.uppercaseChar() ?: '#'
                                                    if (ch == '#') !c.isLetter() else c >= ch
                                                }
                                                if (target >= 0) scope.launch { listState.scrollToItem(target) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        val albums = remember(allSongs) {
                            allSongs.groupBy { it.album }.entries.sortedBy { it.key.lowercase() }
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
                            itemsIndexed(albums) { _, (album, list) ->
                                GroupRow(
                                    title = album,
                                    subtitle = "${list.first().artist} · ${list.size} TRACKS",
                                    albumId = list.first().albumId,
                                    grayscale = settings.grayscaleArtwork,
                                    onClick = { groupDetail = GroupDetail(album, list.first().artist, list) }
                                )
                                NothingHairlineDivider()
                            }
                        }
                    }

                    2 -> {
                        val artists = remember(allSongs) {
                            allSongs.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() }
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
                            itemsIndexed(artists) { _, (artist, list) ->
                                GroupRow(
                                    title = artist,
                                    subtitle = "${list.size} TRACKS",
                                    albumId = list.first().albumId,
                                    grayscale = settings.grayscaleArtwork,
                                    onClick = { groupDetail = GroupDetail(artist, "${list.size} TRACKS", list) }
                                )
                                NothingHairlineDivider()
                            }
                        }
                    }

                    3 -> {
                        val genres = remember(allSongs) {
                            allSongs.groupBy { it.genre }.entries.sortedBy { it.key.lowercase() }
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
                            itemsIndexed(genres) { _, (genre, list) ->
                                GroupRow(
                                    title = genre,
                                    subtitle = "${list.size} TRACKS",
                                    albumId = 0L,
                                    grayscale = settings.grayscaleArtwork,
                                    onClick = { groupDetail = GroupDetail(genre, "${list.size} TRACKS", list) }
                                )
                                NothingHairlineDivider()
                            }
                        }
                    }

                    4 -> {
                        val folders = remember(allSongs) {
                            allSongs.groupBy { it.folderPath.ifBlank { "Root" } }.entries.sortedBy { it.key.lowercase() }
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
                            itemsIndexed(folders) { _, (folder, list) ->
                                val shortName = folder.substringAfterLast("/").ifBlank { folder }
                                GroupRow(
                                    title = shortName,
                                    subtitle = "${list.size} TRACKS · $folder",
                                    albumId = 0L,
                                    grayscale = settings.grayscaleArtwork,
                                    onClick = { groupDetail = GroupDetail(shortName, folder, list) }
                                )
                                NothingHairlineDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    playlistTargetSongs?.let { target ->
        AddToPlaylistDialog(
            playlists = playlists,
            onSelectPlaylist = { pid -> vm.addSongsToPlaylist(pid, target); selectedIds.clear() },
            onCreateNew = { name -> vm.createPlaylist(name, initialSongs = target); selectedIds.clear() },
            onDismiss = { playlistTargetSongs = null }
        )
    }

    tagEditSongs?.let { target ->
        TagEditorDialog(
            songs = target,
            vm = vm,
            onDismiss = { tagEditSongs = null; selectedIds.clear() }
        )
    }
}

@Composable
private fun GroupRow(
    title: String,
    subtitle: String,
    albumId: Long,
    grayscale: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MonochromeArtwork(
            albumId = albumId,
            grayscale = grayscale,
            seed = title.hashCode(),
            thumbnailSizePx = 144,
            modifier = Modifier.size(48.dp),
            cornerRadius = 10.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = SpaceMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontFamily = SpaceMonoFont,
                fontSize = 10.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GroupSongsDetailView(
    title: String,
    subtitle: String,
    songs: List<SongEntity>,
    currentSongId: Long?,
    isPlaying: Boolean,
    grayscale: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onSongClick: (Int) -> Unit,
    onPlayNext: (SongEntity) -> Unit,
    onAddToQueue: (SongEntity) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onAddToPlaylist: (SongEntity) -> Unit,
    onEditTags: (SongEntity) -> Unit
) {
    val colors = LocalNothingColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontFamily = DotMatrixFont, fontSize = 20.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle.uppercase(), fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.invertedBg)
                    .clickable(onClick = onPlayAll)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = colors.invertedText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("PLAY", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.invertedText)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                    .clickable(onClick = onShuffle)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Shuffle, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("SHUFFLE", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.textPrimary)
            }
        }
        Spacer(Modifier.height(8.dp))
        NothingHairlineDivider()
        LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
            itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                SongRow(
                    song = song,
                    isCurrent = currentSongId == song.id,
                    isPlaying = isPlaying,
                    grayscale = grayscale,
                    onClick = { onSongClick(idx) },
                    onPlayNext = { onPlayNext(song) },
                    onAddToQueue = { onAddToQueue(song) },
                    onToggleFavorite = { onToggleFavorite(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                    onEditTags = { onEditTags(song) }
                )
                NothingHairlineDivider()
            }
        }
    }
}
