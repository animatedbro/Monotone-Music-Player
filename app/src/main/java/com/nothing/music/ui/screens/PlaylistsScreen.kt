package com.nothing.music.ui.screens

import com.nothing.music.ui.theme.MonotonePredictiveBackHandler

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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import com.nothing.music.ui.theme.SpaceMonoFont

@Composable
fun PlaylistsScreen(vm: MainViewModel) {
    val colors = LocalNothingColors.current
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val recentlyPlayed by vm.recentlyPlayed.collectAsStateWithLifecycle()
    val allSongs by vm.allSongs.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val currentSongId by vm.currentSongId.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlayingFlow.collectAsStateWithLifecycle()

    var openPlaylistId by remember { mutableStateOf<Long?>(null) }
    var openBuiltIn by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var coverTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var tagTarget by remember { mutableStateOf<SongEntity?>(null) }
    var playlistTarget by remember { mutableStateOf<SongEntity?>(null) }

    MonotonePredictiveBackHandler(enabled = showCreateDialog || renameTarget != null || coverTarget != null || tagTarget != null || playlistTarget != null || openPlaylistId != null || openBuiltIn != null) {
        when {
            showCreateDialog -> showCreateDialog = false
            renameTarget != null -> renameTarget = null
            coverTarget != null -> coverTarget = null
            tagTarget != null -> tagTarget = null
            playlistTarget != null -> playlistTarget = null
            openPlaylistId != null -> openPlaylistId = null
            openBuiltIn != null -> openBuiltIn = null
        }
    }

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

                Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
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

        if (openPlaylistId == null && openBuiltIn == null && !showCreateDialog) {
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
        PlaylistEditorScreen(
            allSongs = allSongs,
            grayscale = settings.grayscaleArtwork,
            onSave = { newName, coverUri, pickedSongs ->
                vm.createPlaylist(newName, coverUri, pickedSongs)
                vm.showMessage("PLAYLIST SAVED")
                showCreateDialog = false
            },
            onClose = { showCreateDialog = false }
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
    val playlist by vm.observePlaylist(playlistId).collectAsStateWithLifecycle(initialValue = null)
    val songs by vm.observePlaylistSongs(playlistId).collectAsStateWithLifecycle(initialValue = emptyList())
    var showEditor by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableIntStateOf(0) } // 0 = Custom order, 1 = Title, 2 = Artist
    var topMenuOpen by remember { mutableStateOf(false) }

    MonotonePredictiveBackHandler(enabled = showEditor || showSearch) {
        when {
            showEditor -> showEditor = false
            showSearch -> { showSearch = false; searchQuery = "" }
        }
    }

    val sortLabels = listOf("Custom order", "Title A–Z", "Artist")
    val displayedSongs = remember(songs, searchQuery, sortMode) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) songs else songs.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
        when (sortMode) {
            1 -> filtered.sortedBy { it.title.lowercase() }
            2 -> filtered.sortedBy { it.artist.lowercase() }
            else -> filtered
        }
    }

    val totalMin = remember(songs) { (songs.sumOf { it.durationMs } / 60_000L).toInt() }
    val heroAlbumId = songs.firstOrNull()?.albumId ?: 0L
    val coverUri = playlist?.coverUri

    val listState = rememberLazyListState()
    val headerCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 340
        }
    }
    val heroParallax by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset * 0.35f else 220f
        }
    }
    val heroAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                (1f - (listState.firstVisibleItemScrollOffset / 520f)).coerceIn(0f, 1f)
            } else 0f
        }
    }
    val collapsedBgAlpha by animateFloatAsState(
        targetValue = if (headerCollapsed) 1f else 0f,
        animationSpec = tween(220),
        label = "playlistTopBarAlpha"
    )

    val bgBase = Color(0xFF0A0A0C)

    Box(modifier = Modifier.fillMaxSize().background(bgBase)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp)
        ) {
            // Full-bleed Hero Header
            item(key = "pl_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                        .graphicsLayer {
                            translationY = -heroParallax
                            alpha = heroAlpha
                        }
                ) {
                    MonochromeArtwork(
                        albumId = heroAlbumId,
                        customUri = coverUri,
                        grayscale = grayscale,
                        seed = playlist?.patternSeed ?: 0,
                        cornerRadius = 0.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black.copy(alpha = 0.30f),
                                        0.40f to Color.Transparent,
                                        0.76f to bgBase.copy(alpha = 0.85f),
                                        1.0f to bgBase
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Text(
                            "PLAYLIST",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.6.sp,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            playlist?.name ?: "Playlist",
                            fontFamily = DotMatrixFont,
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${songs.size} ${if (songs.size == 1) "track" else "tracks"}${if (totalMin > 0) " · $totalMin min" else ""}",
                            fontFamily = SpaceMonoFont,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
            }

            // Action row + Custom order chip
            item(key = "pl_actions") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // White PLAY pill
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(28.dp))
                                .background(Color.White)
                                .clickable { if (displayedSongs.isNotEmpty()) vm.playSongs(displayedSongs, 0) }
                                .padding(horizontal = 26.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Play",
                                tint = Color(0xFF0E0E10),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "PLAY",
                                fontFamily = SpaceMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color(0xFF0E0E10)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        // Circular Shuffle button
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable { if (displayedSongs.isNotEmpty()) vm.playSongs(displayedSongs, 0, shuffle = true) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Shuffle,
                                contentDescription = "Shuffle",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Sort / Custom order chip
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { sortMode = (sortMode + 1) % sortLabels.size }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            sortLabels[sortMode],
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.90f)
                        )
                    }

                    // Inline Search Bar when Search icon tapped
                    AnimatedVisibility(visible = showSearch, enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text("Search in playlist", fontFamily = SpaceMonoFont, fontSize = 13.sp, color = Color.White.copy(alpha = 0.5f))
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(fontFamily = SpaceMonoFont, fontSize = 13.sp, color = Color.White),
                                    cursorBrush = SolidColor(Color.White),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = Color.White.copy(alpha = 0.75f),
                                    modifier = Modifier.size(18.dp).clickable { searchQuery = "" }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                }
            }

            if (displayedSongs.isEmpty()) {
                item(key = "pl_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (songs.isEmpty()) "No songs yet" else "No matching songs",
                            fontFamily = DotMatrixFont,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        Spacer(Modifier.height(8.dp))
                        if (songs.isEmpty()) {
                            Text(
                                "Edit playlist to add tracks from your library",
                                fontFamily = SpaceMonoFont,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable { showEditor = true }
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add songs", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(displayedSongs, key = { _, s -> "pl_${s.id}" }, contentType = { _, _ -> "playlist_track" }) { idx, song ->
                    val isCurrent = currentSongId == song.id
                    var menuOpen by remember { mutableStateOf(false) }
                    val subtitle = listOf(song.artist, song.album).filter { it.isNotBlank() && it != "Unknown Album" }.joinToString(" · ")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.playSongs(displayedSongs, idx) }
                            .padding(horizontal = 20.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                            MonochromeArtwork(
                                albumId = song.albumId,
                                grayscale = grayscale,
                                thumbnailSizePx = 128,
                                cornerRadius = 10.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Equalizer,
                                        contentDescription = "Playing",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                fontFamily = SpaceMonoFont,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                subtitle,
                                fontFamily = SpaceMonoFont,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.62f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "Options",
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (menuOpen) {
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                    modifier = Modifier.background(Color(0xFF1A1A1F))
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("PLAY NEXT", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                        onClick = { menuOpen = false; vm.playNext(song) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("ADD TO QUEUE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                        onClick = { menuOpen = false; vm.addToQueue(song) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (song.isFavorite) "REMOVE FAVORITE" else "FAVORITE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                        onClick = { menuOpen = false; vm.toggleFavorite(song) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("REMOVE FROM PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                        onClick = { menuOpen = false; vm.removeSongFromPlaylist(playlistId, song.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Top Bar (Back + mini cover pill when scrolled, Search & Menu on right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBase.copy(alpha = collapsedBgAlpha * 0.94f))
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (headerCollapsed) 0.14f else 0.20f))
                    .clickable(onClick = onBack)
                    .padding(horizontal = if (headerCollapsed) 10.dp else 9.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                if (headerCollapsed) {
                    Spacer(Modifier.width(8.dp))
                    MonochromeArtwork(
                        albumId = heroAlbumId,
                        customUri = coverUri,
                        grayscale = grayscale,
                        thumbnailSizePx = 80,
                        cornerRadius = 6.dp,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            if (headerCollapsed) {
                Spacer(Modifier.width(12.dp))
                Text(
                    playlist?.name ?: "",
                    fontFamily = SpaceMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(8.dp))
            Box {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable { topMenuOpen = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(19.dp))
                }
                if (topMenuOpen) {
                    DropdownMenu(
                        expanded = topMenuOpen,
                        onDismissRequest = { topMenuOpen = false },
                        modifier = Modifier.background(Color(0xFF1A1A1F))
                    ) {
                        DropdownMenuItem(
                            text = { Text("EDIT PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                            onClick = { topMenuOpen = false; showEditor = true }
                        )
                        DropdownMenuItem(
                            text = { Text("ADD SONGS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                            onClick = { topMenuOpen = false; showEditor = true }
                        )
                        playlist?.let { pl ->
                            DropdownMenuItem(
                                text = { Text("DELETE PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f)) },
                                onClick = {
                                    topMenuOpen = false
                                    vm.deletePlaylist(pl)
                                    onBack()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Full-Screen Playlist Editor when editing this playlist
        if (showEditor && playlist != null) {
            val pl = playlist!!
            PlaylistEditorScreen(
                allSongs = allSongs,
                grayscale = grayscale,
                initialName = pl.name,
                initialSongs = songs,
                initialCoverUri = pl.coverUri,
                isEditingExisting = true,
                onSave = { newName, newCoverUri, newSongs ->
                    if (newName != pl.name) vm.renamePlaylist(pl, newName)
                    if (newCoverUri != pl.coverUri) vm.updatePlaylistCover(pl, newCoverUri)
                    // Sync song additions/removals/order
                    val newIds = newSongs.map { it.id }.toSet()
                    val oldIds = songs.map { it.id }.toSet()
                    songs.filter { it.id !in newIds }.forEach { vm.removeSongFromPlaylist(playlistId, it.id) }
                    val added = newSongs.filter { it.id !in oldIds }
                    if (added.isNotEmpty()) vm.addSongsToPlaylist(playlistId, added)
                    vm.reorderPlaylistSongs(playlistId, newSongs)
                    vm.showMessage("PLAYLIST UPDATED")
                    showEditor = false
                },
                onClose = { showEditor = false }
            )
        }
    }
}
