package com.nothing.music.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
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
import com.nothing.music.data.db.PlaylistEntity
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.NothingOutlinedCard
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@Composable
fun PlaylistsScreen(vm: MainViewModel) {
    val colors = LocalNothingColors.current
    val playlists by vm.playlists.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val recentlyPlayed by vm.recentlyPlayed.collectAsState()
    val allSongs by vm.allSongs.collectAsState()
    val settings by vm.settings.collectAsState()
    val currentSongId by vm.currentSongId.collectAsState()
    val isPlaying by vm.isPlayingFlow.collectAsState()

    var openPlaylistId by remember { mutableStateOf<Long?>(null) }
    var openBuiltIn by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var coverTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var tagTarget by remember { mutableStateOf<SongEntity?>(null) }
    var playlistTarget by remember { mutableStateOf<SongEntity?>(null) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val pl = coverTarget
        if (uri != null && pl != null) {
            vm.updatePlaylistCover(pl, uri.toString())
        }
        coverTarget = null
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()

        when {
            openBuiltIn == "FAVORITES" -> {
                GroupSongsDetailView(
                    title = "FAVORITES",
                    subtitle = "${favorites.size} TRACKS",
                    songs = favorites,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    grayscale = settings.grayscaleArtwork,
                    onBack = { openBuiltIn = null },
                    onPlayAll = { vm.playSongs(favorites, 0) },
                    onShuffle = { vm.playSongs(favorites, 0, shuffle = true) },
                    onSongClick = { idx -> vm.playSongs(favorites, idx) },
                    onPlayNext = { vm.playNext(it) },
                    onAddToQueue = { vm.addToQueue(it) },
                    onToggleFavorite = { vm.toggleFavorite(it) },
                    onAddToPlaylist = { playlistTarget = it },
                    onEditTags = { tagTarget = it }
                )
            }

            openBuiltIn == "RECENTLY_PLAYED" -> {
                GroupSongsDetailView(
                    title = "RECENTLY PLAYED",
                    subtitle = "${recentlyPlayed.size} TRACKS",
                    songs = recentlyPlayed,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    grayscale = settings.grayscaleArtwork,
                    onBack = { openBuiltIn = null },
                    onPlayAll = { vm.playSongs(recentlyPlayed, 0) },
                    onShuffle = { vm.playSongs(recentlyPlayed, 0, shuffle = true) },
                    onSongClick = { idx -> vm.playSongs(recentlyPlayed, idx) },
                    onPlayNext = { vm.playNext(it) },
                    onAddToQueue = { vm.addToQueue(it) },
                    onToggleFavorite = { vm.toggleFavorite(it) },
                    onAddToPlaylist = { playlistTarget = it },
                    onEditTags = { tagTarget = it }
                )
            }

            openPlaylistId != null -> {
                PlaylistDetailPage(
                    playlistId = openPlaylistId!!,
                    vm = vm,
                    allSongs = allSongs,
                    grayscale = settings.grayscaleArtwork,
                    currentSongId = currentSongId,
                    onBack = { openPlaylistId = null }
                )
            }

            else -> {
                var draggingIdx by remember { mutableIntStateOf(-1) }
                var dragY by remember { mutableFloatStateOf(0f) }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PLAYLISTS", fontFamily = DotMatrixFont, fontSize = 22.sp, color = colors.textPrimary)
                        IconButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = "New Playlist", tint = colors.textPrimary)
                        }
                    }
                    NothingHairlineDivider()

                    LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 160.dp)) {
                        // Built-in cards
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                NothingOutlinedCard(
                                    modifier = Modifier.weight(1f),
                                    onClick = { openBuiltIn = "FAVORITES" }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Icon(Icons.Default.Favorite, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.height(10.dp))
                                        Text("FAVORITES", fontFamily = DotMatrixFont, fontSize = 15.sp, color = colors.textPrimary)
                                        Text("${favorites.size} ${if (favorites.size == 1) "TRACK" else "TRACKS"}", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                                    }
                                }
                                NothingOutlinedCard(
                                    modifier = Modifier.weight(1f),
                                    onClick = { openBuiltIn = "RECENTLY_PLAYED" }
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Icon(Icons.Default.History, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.height(10.dp))
                                        Text("RECENT", fontFamily = DotMatrixFont, fontSize = 15.sp, color = colors.textPrimary)
                                        Text("${recentlyPlayed.size} ${if (recentlyPlayed.size == 1) "TRACK" else "TRACKS"}", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                "CUSTOM PLAYLISTS",
                                fontFamily = SpaceMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.4.sp,
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        itemsIndexed(playlists, key = { _, item -> item.playlist.id }) { idx, item ->
                            var menuOpen by remember { mutableStateOf(false) }
                            NothingOutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                onClick = { openPlaylistId = item.playlist.id }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.DragHandle,
                                        contentDescription = "Reorder",
                                        tint = colors.textMuted,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .pointerInput(playlists.size) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = { draggingIdx = idx; dragY = 0f },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragY += dragAmount.y
                                                        if (dragY > 80f && draggingIdx < playlists.lastIndex) {
                                                            val mutable = playlists.map { it.playlist }.toMutableList()
                                                            val moved = mutable.removeAt(draggingIdx)
                                                            mutable.add(draggingIdx + 1, moved)
                                                            vm.reorderPlaylists(mutable)
                                                            draggingIdx++
                                                            dragY = 0f
                                                        } else if (dragY < -80f && draggingIdx > 0) {
                                                            val mutable = playlists.map { it.playlist }.toMutableList()
                                                            val moved = mutable.removeAt(draggingIdx)
                                                            mutable.add(draggingIdx - 1, moved)
                                                            vm.reorderPlaylists(mutable)
                                                            draggingIdx--
                                                            dragY = 0f
                                                        }
                                                    },
                                                    onDragEnd = { draggingIdx = -1; dragY = 0f },
                                                    onDragCancel = { draggingIdx = -1; dragY = 0f }
                                                )
                                            }
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    MonochromeArtwork(
                                        albumId = 0L,
                                        customUri = item.playlist.coverUri,
                                        grayscale = settings.grayscaleArtwork,
                                        seed = item.playlist.patternSeed,
                                        modifier = Modifier.size(52.dp),
                                        cornerRadius = 10.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.playlist.name,
                                            fontFamily = DotMatrixFont,
                                            fontSize = 16.sp,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${item.songCount} TRACKS · ${formatDuration(item.totalDurationMs)}",
                                            fontFamily = SpaceMonoFont,
                                            fontSize = 10.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Box {
                                        IconButton(onClick = { menuOpen = true }) {
                                            Icon(Icons.Default.MoreVert, contentDescription = null, tint = colors.textSecondary)
                                        }
                                        DropdownMenu(
                                            expanded = menuOpen,
                                            onDismissRequest = { menuOpen = false },
                                            modifier = Modifier.background(colors.surfaceElevated).border(1.dp, colors.border)
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("RENAME", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                                onClick = { menuOpen = false; renameTarget = item.playlist }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("CHANGE COVER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                                onClick = { menuOpen = false; coverTarget = item.playlist; coverPicker.launch("image/*") }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("USE DOT PATTERN COVER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary) },
                                                onClick = { menuOpen = false; vm.updatePlaylistCover(item.playlist, null) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("DELETE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textSecondary) },
                                                onClick = { menuOpen = false; vm.deletePlaylist(item.playlist) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (openPlaylistId == null && openBuiltIn == null) {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = colors.invertedBg,
                contentColor = colors.invertedText,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 148.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create Playlist")
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = colors.surface,
            title = { Text("NEW PLAYLIST", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("NAME", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) vm.createPlaylist(name)
                    showCreateDialog = false
                }) { Text("CREATE", fontFamily = SpaceMonoFont, color = colors.textPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("CANCEL", fontFamily = SpaceMonoFont, color = colors.textSecondary) }
            }
        )
    }

    renameTarget?.let { pl ->
        var name by remember { mutableStateOf(pl.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = colors.surface,
            title = { Text("RENAME PLAYLIST", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.renamePlaylist(pl, name); renameTarget = null }) {
                    Text("SAVE", fontFamily = SpaceMonoFont, color = colors.textPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("CANCEL", fontFamily = SpaceMonoFont, color = colors.textSecondary) }
            }
        )
    }

    playlistTarget?.let { s ->
        AddToPlaylistDialog(
            playlists = playlists,
            onSelectPlaylist = { vm.addSongsToPlaylist(it, listOf(s)) },
            onCreateNew = { vm.createPlaylist(it, initialSongs = listOf(s)) },
            onDismiss = { playlistTarget = null }
        )
    }

    tagTarget?.let { s ->
        TagEditorDialog(songs = listOf(s), vm = vm, onDismiss = { tagTarget = null })
    }
}

@Composable
private fun PlaylistDetailPage(
    playlistId: Long,
    vm: MainViewModel,
    allSongs: List<SongEntity>,
    grayscale: Boolean,
    currentSongId: Long?,
    onBack: () -> Unit
) {
    val colors = LocalNothingColors.current
    val playlist by vm.observePlaylist(playlistId).collectAsState(initial = null)
    val songs by vm.observePlaylistSongs(playlistId).collectAsState(initial = emptyList())
    var showAddPicker by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    val multiSelect = selectedIds.isNotEmpty()
    var draggingIdx by remember { mutableIntStateOf(-1) }
    var dragY by remember { mutableFloatStateOf(0f) }

    val totalDuration = songs.sumOf { it.durationMs }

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
                Text(playlist?.name ?: "PLAYLIST", fontFamily = DotMatrixFont, fontSize = 20.sp, color = colors.textPrimary, maxLines = 1)
                Text("${songs.size} TRACKS · ${formatDuration(totalDuration)}", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
            }
            if (multiSelect) {
                IconButton(onClick = {
                    selectedIds.forEach { vm.removeSongFromPlaylist(playlistId, it) }
                    selectedIds.clear()
                }) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove selected", tint = colors.textPrimary)
                }
                IconButton(onClick = { selectedIds.clear() }) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", tint = colors.textSecondary)
                }
            } else {
                IconButton(onClick = { showAddPicker = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add songs", tint = colors.textPrimary)
                }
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
                    .clickable { if (songs.isNotEmpty()) vm.playSongs(songs, 0) }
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
                    .clickable { if (songs.isNotEmpty()) vm.playSongs(songs, 0, shuffle = true) }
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
                val isSel = song.id in selectedIds
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = {
                        if (it != SwipeToDismissBoxValue.Settled) {
                            vm.removeSongFromPlaylist(playlistId, song.id)
                            true
                        } else false
                    }
                )
                SwipeToDismissBox(state = dismissState, backgroundContent = {}) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSel) colors.surfaceElevated else colors.background)
                            .clickable {
                                if (multiSelect) {
                                    if (isSel) selectedIds.remove(song.id) else selectedIds.add(song.id)
                                } else {
                                    vm.playSongs(songs, idx)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.DragHandle,
                            contentDescription = "Reorder",
                            tint = colors.textMuted,
                            modifier = Modifier
                                .size(20.dp)
                                .pointerInput(songs.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { draggingIdx = idx; dragY = 0f },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragY += dragAmount.y
                                            if (dragY > 70f && draggingIdx < songs.lastIndex) {
                                                val m = songs.toMutableList()
                                                val moved = m.removeAt(draggingIdx)
                                                m.add(draggingIdx + 1, moved)
                                                vm.reorderPlaylistSongs(playlistId, m)
                                                draggingIdx++
                                                dragY = 0f
                                            } else if (dragY < -70f && draggingIdx > 0) {
                                                val m = songs.toMutableList()
                                                val moved = m.removeAt(draggingIdx)
                                                m.add(draggingIdx - 1, moved)
                                                vm.reorderPlaylistSongs(playlistId, m)
                                                draggingIdx--
                                                dragY = 0f
                                            }
                                        },
                                        onDragEnd = { draggingIdx = -1; dragY = 0f },
                                        onDragCancel = { draggingIdx = -1; dragY = 0f }
                                    )
                                }
                        )
                        Spacer(Modifier.width(8.dp))
                        MonochromeArtwork(
                            albumId = song.albumId,
                            grayscale = grayscale,
                            modifier = Modifier.size(42.dp),
                            cornerRadius = 8.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                fontFamily = SpaceMonoFont,
                                fontWeight = if (currentSongId == song.id) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${song.artist} · ${formatDuration(song.durationMs)}",
                                fontFamily = SpaceMonoFont,
                                fontSize = 10.sp,
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = {
                            if (isSel) selectedIds.remove(song.id) else selectedIds.add(song.id)
                        }) {
                            Icon(
                                if (isSel) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = "Select",
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                NothingHairlineDivider()
            }
        }
    }

    if (showAddPicker) {
        var search by remember { mutableStateOf("") }
        val picked = remember { mutableStateListOf<SongEntity>() }
        val filtered = remember(search, allSongs) {
            if (search.isBlank()) allSongs else allSongs.filter {
                it.title.contains(search, true) || it.artist.contains(search, true)
            }
        }
        AlertDialog(
            onDismissRequest = { showAddPicker = false },
            containerColor = colors.surface,
            title = { Text("ADD SONGS", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = {
                Column(modifier = Modifier.height(380.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("SEARCH LIBRARY...", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn {
                        items(filtered.take(80), key = { it.id }) { s ->
                            val checked = picked.any { it.id == s.id }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) picked.removeAll { it.id == s.id } else picked.add(s)
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(s.title, fontFamily = SpaceMonoFont, fontSize = 12.sp, color = colors.textPrimary, maxLines = 1)
                                    Text(s.artist, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
                                }
                            }
                            NothingHairlineDivider()
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (picked.isNotEmpty()) vm.addSongsToPlaylist(playlistId, picked.toList())
                    showAddPicker = false
                }) { Text("ADD (${picked.size})", fontFamily = SpaceMonoFont, color = colors.textPrimary) }
            },
            dismissButton = {
                TextButton(onClick = { showAddPicker = false }) { Text("CANCEL", fontFamily = SpaceMonoFont, color = colors.textSecondary) }
            }
        )
    }
}
