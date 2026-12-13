package com.nothing.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.nothing.music.data.prefs.PinAction
import com.nothing.music.data.prefs.SortField
import com.nothing.music.domain.StatsAggregator
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.NothingOutlinedCard
import com.nothing.music.ui.components.NothingSegmentedControl
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont
import kotlinx.coroutines.launch

data class GroupDetail(val title: String, val subtitle: String, val songs: List<SongEntity>, val isAlbum: Boolean = false)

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
    val pinnedItems by vm.pinnedItems.collectAsState()

    val tabs = settings.libraryTabsOrder
    var selectedTab by remember { mutableIntStateOf(0) }
    val activeTabName = tabs.getOrElse(selectedTab) { "SONGS" }
    var sortMenuOpen by remember { mutableStateOf(false) }

    var groupDetail by remember { mutableStateOf<GroupDetail?>(null) }
    var openArtistName by remember { mutableStateOf<String?>(null) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    val selectionMode = selectedIds.isNotEmpty()

    var playlistTargetSongs by remember { mutableStateOf<List<SongEntity>?>(null) }
    var tagEditSongs by remember { mutableStateOf<List<SongEntity>?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()

        when {
            openArtistName != null -> {
                val artistName = openArtistName!!
                val artistSongs = remember(artistName, allSongs, settings.multiArtistParsing) {
                    allSongs.filter { s ->
                        StatsAggregator.splitTags(s.artist, settings.multiArtistParsing)
                            .any { it.equals(artistName, ignoreCase = true) }
                    }
                }
                val pinKey = "ARTIST:$artistName"
                val isPinned = pinnedItems.any { it.pinKey == pinKey }
                var artistImg by remember(artistName) { mutableStateOf<String?>(null) }
                var albumArtMap by remember(artistName) { mutableStateOf<Map<String, String>>(emptyMap()) }
                LaunchedEffect(artistName) {
                    artistImg = vm.loadArtistImage(artistName)
                    val resolved = mutableMapOf<String, String>()
                    artistSongs.map { it.album }.distinct().forEach { alb ->
                        vm.loadAlbumImage(artistName, alb)?.let { resolved[alb] = it }
                    }
                    albumArtMap = resolved
                }
                ArtistPageScreen(
                    artistName = artistName,
                    songs = artistSongs,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    grayscale = settings.grayscaleArtwork,
                    isPinned = isPinned,
                    dynamicColor = settings.dynamicColor,
                    artistImagePath = artistImg,
                    albumArtOverrides = albumArtMap,
                    onBack = { openArtistName = null },
                    onTogglePin = {
                        if (isPinned) vm.unpinItem(pinKey)
                        else vm.pinItem(pinKey, "ARTIST", 0L, artistName, "${artistSongs.size} TRACKS", artistSongs.firstOrNull()?.albumId ?: 0L)
                    },
                    onPlayAll = { vm.playSongs(artistSongs, 0) },
                    onShuffle = { vm.playSongs(artistSongs, 0, shuffle = true) },
                    onStartStation = { vm.startStation(it) },
                    onSongClick = { idx -> vm.playSongs(artistSongs, idx) },
                    onPlayNext = { vm.playNext(it) },
                    onAddToQueue = { vm.addToQueue(it) },
                    onToggleFavorite = { vm.toggleFavorite(it) },
                    onAddToPlaylist = { playlistTargetSongs = listOf(it) },
                    onEditTags = { tagEditSongs = listOf(it) },
                    onPlayAlbum = { albumSongs -> vm.playSongs(albumSongs, 0, isAlbumPlayback = true) }
                )
            }

            groupDetail != null -> {
                val detail = groupDetail!!
                GroupSongsDetailView(
                    title = detail.title,
                    subtitle = detail.subtitle,
                    songs = detail.songs,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    grayscale = settings.grayscaleArtwork,
                    onBack = { groupDetail = null },
                    onPlayAll = { vm.playSongs(detail.songs, 0, isAlbumPlayback = detail.isAlbum) },
                    onShuffle = { vm.playSongs(detail.songs, 0, shuffle = true, isAlbumPlayback = detail.isAlbum) },
                    onSongClick = { idx -> vm.playSongs(detail.songs, idx, isAlbumPlayback = detail.isAlbum) },
                    onPlayNext = { vm.playNext(it) },
                    onAddToQueue = { vm.addToQueue(it) },
                    onToggleFavorite = { vm.toggleFavorite(it) },
                    onAddToPlaylist = { playlistTargetSongs = listOf(it) },
                    onEditTags = { tagEditSongs = listOf(it) },
                    onPlayAlbum = { albumSongs -> vm.playSongs(albumSongs, 0, isAlbumPlayback = true) }
                )
            }

            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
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
                                Text("${selectedIds.size} SELECTED", fontFamily = DotMatrixFont, fontSize = 16.sp, color = colors.invertedText)
                            }
                            Row {
                                IconButton(onClick = { playlistTargetSongs = allSongs.filter { it.id in selectedIds } }) {
                                    Icon(Icons.Default.PlaylistAdd, contentDescription = "Add to playlist", tint = colors.invertedText)
                                }
                                IconButton(onClick = { tagEditSongs = allSongs.filter { it.id in selectedIds } }) {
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
                                    Icon(Icons.Default.BarChart, contentDescription = "Insights", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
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
                                    val shortSort = when (settings.sortField) {
                                        SortField.DATE_ADDED -> "ADDED"
                                        SortField.DURATION -> "TIME"
                                        SortField.PLAY_COUNT -> "PLAYS"
                                        else -> settings.sortField.name
                                    }
                                    Text(shortSort, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textPrimary)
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

                    // Pinned Items (Up to 6)
                    if (pinnedItems.isNotEmpty()) {
                        Text(
                            "PINNED",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 1.4.sp,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(pinnedItems, key = { it.pinKey }) { pin ->
                                NothingOutlinedCard(
                                    modifier = Modifier.width(142.dp),
                                    cornerRadius = 12.dp,
                                    onClick = {
                                        val matched = when (pin.itemType) {
                                            "SONG" -> allSongs.filter { it.id == pin.itemId }
                                            "ALBUM" -> allSongs.filter { it.album.equals(pin.title, true) }
                                            "ARTIST" -> allSongs.filter { StatsAggregator.splitTags(it.artist, settings.multiArtistParsing).any { a -> a.equals(pin.title, true) } }
                                            else -> emptyList()
                                        }
                                        when (settings.pinDefaultAction) {
                                            PinAction.PLAY -> if (matched.isNotEmpty()) vm.playSongs(matched, 0, isAlbumPlayback = pin.itemType == "ALBUM")
                                            PinAction.SHUFFLE -> if (matched.isNotEmpty()) vm.playSongs(matched, 0, shuffle = true)
                                            PinAction.OPEN -> {
                                                when (pin.itemType) {
                                                    "ARTIST" -> openArtistName = pin.title
                                                    "ALBUM" -> if (matched.isNotEmpty()) groupDetail = GroupDetail(pin.title, pin.subtitle, matched, isAlbum = true)
                                                    "SONG" -> if (matched.isNotEmpty()) vm.playSongs(matched, 0)
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        MonochromeArtwork(albumId = pin.albumId, grayscale = settings.grayscaleArtwork, thumbnailSizePx = 100, seed = pin.pinKey.hashCode(), modifier = Modifier.size(34.dp), cornerRadius = 8.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pin.title, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(pin.itemType, fontFamily = SpaceMonoFont, fontSize = 8.sp, color = colors.textMuted)
                                        }
                                        Icon(Icons.Default.Close, contentDescription = "Unpin", tint = colors.textMuted, modifier = Modifier.size(14.dp).clickable { vm.unpinItem(pin.pinKey) })
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        NothingSegmentedControl(
                            items = tabs,
                            selectedIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                            onSelect = { selectedTab = it }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    NothingHairlineDivider()

                    when (activeTabName) {
                        "SONGS" -> {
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
                                            onLongClick = { if (isSel) selectedIds.remove(song.id) else selectedIds.add(song.id) },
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

                                if (sortedSongs.size >= 10) {
                                    AlphabetFastScroller(
                                        itemKeys = remember(sortedSongs) { sortedSongs.map { it.title } },
                                        listState = listState,
                                        modifier = Modifier.align(Alignment.CenterEnd)
                                    )
                                }
                            }
                        }

                        "ALBUMS" -> {
                            val albums = remember(allSongs, settings.sortField, settings.sortAscending) {
                                val grouped = allSongs.groupBy { it.album }.entries.toList()
                                val sorted = when (settings.sortField) {
                                    SortField.ARTIST -> grouped.sortedBy { it.value.first().artist.lowercase() }
                                    SortField.YEAR -> grouped.sortedBy { it.value.first().year }
                                    SortField.DATE_ADDED -> grouped.sortedBy { it.value.maxOf { s -> s.dateAddedSec } }
                                    else -> grouped.sortedBy { it.key.lowercase() }
                                }
                                if (settings.sortAscending) sorted else sorted.reversed()
                            }
                            val albumListState = rememberLazyListState()
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                LazyColumn(state = albumListState, contentPadding = PaddingValues(bottom = 160.dp)) {
                                    itemsIndexed(albums, key = { _, (album, _) -> "album_$album" }) { _, (album, list) ->
                                        val pinKey = "ALBUM:$album"
                                        val pinned = pinnedItems.any { it.pinKey == pinKey }
                                        val yr = list.first().year.takeIf { it > 0 }?.let { " · $it" } ?: ""
                                        GroupRow(
                                            title = album,
                                            subtitle = "${list.first().artist} · ${list.size} TRACKS$yr",
                                            albumId = list.first().albumId,
                                            grayscale = settings.grayscaleArtwork,
                                            isPinned = pinned,
                                            onPinClick = {
                                                if (pinned) vm.unpinItem(pinKey)
                                                else vm.pinItem(pinKey, "ALBUM", list.first().albumId, album, list.first().artist, list.first().albumId)
                                            },
                                            onClick = { groupDetail = GroupDetail(album, list.first().artist, list, isAlbum = true) }
                                        )
                                        NothingHairlineDivider()
                                    }
                                }
                                if (albums.size >= 8) {
                                    AlphabetFastScroller(
                                        itemKeys = albums.map { it.key },
                                        listState = albumListState,
                                        modifier = Modifier.align(Alignment.CenterEnd)
                                    )
                                }
                            }
                        }

                        "ARTISTS" -> {
                            val artists = remember(allSongs, settings.multiArtistParsing) {
                                val map = linkedMapOf<String, MutableList<SongEntity>>()
                                allSongs.forEach { s ->
                                    StatsAggregator.splitTags(s.artist, settings.multiArtistParsing).forEach { a ->
                                        map.getOrPut(a) { mutableListOf() }.add(s)
                                    }
                                }
                                map.entries.sortedBy { it.key.lowercase() }
                            }
                            val artistListState = rememberLazyListState()
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                LazyColumn(state = artistListState, contentPadding = PaddingValues(bottom = 160.dp)) {
                                    itemsIndexed(artists, key = { _, (artist, _) -> "artist_$artist" }) { _, (artist, list) ->
                                        val pinKey = "ARTIST:$artist"
                                        val pinned = pinnedItems.any { it.pinKey == pinKey }
                                        GroupRow(
                                            title = artist,
                                            subtitle = "${list.size} TRACKS",
                                            albumId = list.first().albumId,
                                            grayscale = settings.grayscaleArtwork,
                                            isPinned = pinned,
                                            onPinClick = {
                                                if (pinned) vm.unpinItem(pinKey)
                                                else vm.pinItem(pinKey, "ARTIST", 0L, artist, "${list.size} TRACKS", list.first().albumId)
                                            },
                                            onClick = { openArtistName = artist }
                                        )
                                        NothingHairlineDivider()
                                    }
                                }
                                if (artists.size >= 8) {
                                    AlphabetFastScroller(
                                        itemKeys = artists.map { it.key },
                                        listState = artistListState,
                                        modifier = Modifier.align(Alignment.CenterEnd)
                                    )
                                }
                            }
                        }

                        "GENRES" -> {
                            val genres = remember(allSongs) { allSongs.groupBy { it.genre }.entries.sortedBy { it.key.lowercase() } }
                            LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
                                itemsIndexed(genres, key = { _, (genre, _) -> "genre_$genre" }) { _, (genre, list) ->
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

                        "FOLDERS" -> {
                            val folders = remember(allSongs) { allSongs.groupBy { it.folderPath.ifBlank { "Root" } }.entries.sortedBy { it.key.lowercase() } }
                            LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
                                itemsIndexed(folders, key = { _, (folder, _) -> "folder_$folder" }) { _, (folder, list) ->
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
        TagEditorDialog(songs = target, vm = vm, onDismiss = { tagEditSongs = null; selectedIds.clear() })
    }
}

@Composable
private fun GroupRow(
    title: String,
    subtitle: String,
    albumId: Long,
    grayscale: Boolean,
    isPinned: Boolean = false,
    onPinClick: (() -> Unit)? = null,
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
        MonochromeArtwork(albumId = albumId, grayscale = grayscale, thumbnailSizePx = 144, seed = title.hashCode(), modifier = Modifier.size(48.dp), cornerRadius = 10.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onPinClick != null) {
            IconButton(onClick = onPinClick) {
                Icon(Icons.Default.PushPin, contentDescription = "Pin", tint = if (isPinned) colors.textPrimary else colors.textMuted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun AlphabetFastScroller(
    itemKeys: List<String>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier
) {
    val colors = LocalNothingColors.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val letters = remember { ('A'..'Z').toList() + '#' }
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var barHeightPx by remember { mutableIntStateOf(1) }

    // O(1) precomputed jump table for buttery-smooth zero-lag scrolling
    val letterIndexMap = remember(itemKeys) {
        val map = HashMap<Char, Int>(28)
        letters.forEach { ch ->
            val target = itemKeys.indexOfFirst { key ->
                val c = key.firstOrNull()?.uppercaseChar() ?: '#'
                if (ch == '#') !c.isLetter() else c >= ch
            }
            if (target >= 0) map[ch] = target
        }
        map
    }

    fun jumpToY(y: Float) {
        val h = barHeightPx.coerceAtLeast(1)
        val idx = ((y / h.toFloat()) * letters.size).toInt().coerceIn(0, letters.lastIndex)
        val ch = letters[idx]
        if (ch != activeLetter) {
            activeLetter = ch
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            val target = letterIndexMap[ch]
            if (target != null) {
                scope.launch { listState.scrollToItem(target) }
            }
        }
    }

    Row(
        modifier = modifier.padding(end = 6.dp, bottom = 128.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (activeLetter != null) {
            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.invertedBg)
                    .border(1.dp, colors.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = activeLetter.toString(),
                    fontFamily = DotMatrixFont,
                    fontSize = 24.sp,
                    color = colors.invertedText
                )
            }
        }

        Column(
            modifier = Modifier
                .width(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated.copy(alpha = 0.90f))
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .padding(vertical = 6.dp)
                .onSizeChanged { barHeightPx = it.height }
                .pointerInput(letterIndexMap) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        jumpToY(down.position.y)
                        drag(down.id) { change ->
                            change.consume()
                            jumpToY(change.position.y)
                        }
                        activeLetter = null
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            letters.forEach { ch ->
                val isSelected = activeLetter == ch
                Text(
                    text = ch.toString(),
                    fontFamily = SpaceMonoFont,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    color = if (isSelected) colors.textPrimary else colors.textSecondary
                )
            }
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary) }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontFamily = DotMatrixFont, fontSize = 20.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle.uppercase(), fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(colors.invertedBg).clickable(onClick = onPlayAll).padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = colors.invertedText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("PLAY", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.invertedText)
            }
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).border(1.dp, colors.border, RoundedCornerShape(10.dp)).clickable(onClick = onShuffle).padding(vertical = 10.dp),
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
