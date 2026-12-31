package com.nothing.music.ui.screens

import com.nothing.music.ui.theme.MonotonePredictiveBackHandler

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut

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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import coil.compose.AsyncImage
import com.nothing.music.data.prefs.AlbumScreenStyle
import com.nothing.music.ui.components.formatDuration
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.graphicsLayer
import com.nothing.music.ui.theme.rememberAmbientAlbumColor
import com.nothing.music.ui.theme.rememberNowPlayingTones
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.ui.theme.tactilePress
import kotlinx.coroutines.launch

data class GroupDetail(val title: String, val subtitle: String, val songs: List<SongEntity>, val isAlbum: Boolean = false)

@Composable
fun LibraryScreen(
    vm: MainViewModel,
    onOpenStats: () -> Unit
) {
    val colors = LocalNothingColors.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val currentSongId by vm.currentSongId.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlayingFlow.collectAsStateWithLifecycle()
    val sortedSongs by vm.sortedSongs.collectAsStateWithLifecycle()
    val allSongs by vm.allSongs.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val pinnedItems by vm.pinnedItems.collectAsStateWithLifecycle()

    val tabs = settings.libraryTabsOrder
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val activeTabName = tabs.getOrElse(selectedTab) { "SONGS" }
    var sortMenuOpen by remember { mutableStateOf(false) }

    var savedGroupTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var savedGroupSubtitle by rememberSaveable { mutableStateOf("") }
    var savedGroupIsAlbum by rememberSaveable { mutableStateOf(false) }
    var savedGroupSongIds by rememberSaveable { mutableStateOf<String?>(null) }
    val groupDetail = remember(allSongs, savedGroupTitle, savedGroupSubtitle, savedGroupIsAlbum, savedGroupSongIds) {
        val t = savedGroupTitle ?: return@remember null
        val ids = savedGroupSongIds?.split(',')?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        val matched = if (ids.isEmpty()) emptyList() else allSongs.filter { it.id in ids }
        if (matched.isNotEmpty()) GroupDetail(t, savedGroupSubtitle, matched, savedGroupIsAlbum) else null
    }
    fun setGroupDetail(value: GroupDetail?) {
        if (value == null) {
            savedGroupTitle = null
            savedGroupSubtitle = ""
            savedGroupIsAlbum = false
            savedGroupSongIds = null
        } else {
            savedGroupTitle = value.title
            savedGroupSubtitle = value.subtitle
            savedGroupIsAlbum = value.isAlbum
            savedGroupSongIds = value.songs.joinToString(",") { it.id.toString() }
        }
    }
    var openArtistName by rememberSaveable { mutableStateOf<String?>(null) }
    var savedGenreName by rememberSaveable { mutableStateOf<String?>(null) }
    var savedGenreSongIds by rememberSaveable { mutableStateOf<String?>(null) }
    val openGenreDetail = remember(allSongs, settings.genreCoverAlbumIds, savedGenreName, savedGenreSongIds) {
        val name = savedGenreName ?: return@remember null
        val ids = savedGenreSongIds?.split(',')?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        val matched = if (ids.isEmpty()) emptyList() else allSongs.filter { it.id in ids }
        if (matched.isNotEmpty()) buildGenreCardItem(name, matched, settings.genreCoverAlbumIds, preserveOrder = true) else null
    }
    fun setOpenGenreDetail(value: GenreCardItem?) {
        if (value == null) {
            savedGenreName = null
            savedGenreSongIds = null
        } else {
            savedGenreName = value.name
            savedGenreSongIds = value.songs.joinToString(",") { it.id.toString() }
        }
    }
    var lastGenreDetail by remember { mutableStateOf<GenreCardItem?>(null) }
    val selectedIds = remember { mutableStateListOf<Long>() }
    val selectionMode = selectedIds.isNotEmpty()

    var playlistTargetSongs by remember { mutableStateOf<List<SongEntity>?>(null) }
    var tagEditSongs by remember { mutableStateOf<List<SongEntity>?>(null) }

    val listState = rememberLazyListState()
    val albumGridState = rememberLazyGridState()
    val artistGridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()

    MonotonePredictiveBackHandler(enabled = openArtistName != null || groupDetail != null || selectionMode) {
        when {
            groupDetail != null -> setGroupDetail(null)
            openArtistName != null -> openArtistName = null
            selectionMode -> selectedIds.clear()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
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
                                                    "ALBUM" -> if (matched.isNotEmpty()) setGroupDetail(GroupDetail(pin.title, pin.subtitle, matched, isAlbum = true))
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
                                    itemsIndexed(
                                        items = sortedSongs,
                                        key = { _, s -> s.id },
                                        contentType = { _, _ -> "song" }
                                    ) { idx, song ->
                                        val isSel = selectionMode && song.id in selectedIds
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
                            LazyVerticalGrid(
                                state = albumGridState,
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 188.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                items(albums, key = { (album, _) -> "album_card_$album" }) { (album, list) ->
                                    val yr = list.first().year.takeIf { it > 0 }?.let { " · $it" } ?: ""
                                    LibraryMediaCard(
                                        title = album,
                                        subtitle = "${list.first().artist}$yr",
                                        trackCount = list.size,
                                        albumId = list.first().albumId,
                                        grayscale = settings.grayscaleArtwork,
                                        onClick = { setGroupDetail(GroupDetail(album, list.first().artist, list, isAlbum = true)) }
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
                            LazyVerticalGrid(
                                state = artistGridState,
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 188.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                items(artists, key = { (artist, _) -> "artist_card_$artist" }) { (artist, list) ->
                                    val albumCount = list.map { it.album }.distinct().size
                                    val subtitle = if (albumCount > 1) "$albumCount albums" else "1 album"
                                    LibraryMediaCard(
                                        title = artist,
                                        subtitle = subtitle,
                                        trackCount = list.size,
                                        albumId = list.first().albumId,
                                        grayscale = settings.grayscaleArtwork,
                                        onClick = { openArtistName = artist }
                                    )
                                }
                            }
                        }

                        "GENRES" -> {
                            val genres = remember(allSongs, settings.genreCoverAlbumIds) { buildGenreItems(allSongs, settings.genreCoverAlbumIds) }
                            GenreCardGrid(
                                genres = genres,
                                onGenreClick = { item ->
                                    lastGenreDetail = item
                                    setOpenGenreDetail(item)
                                }
                            )
                        }

                        "FOLDERS" -> {
                            val folders = remember(allSongs) { allSongs.groupBy { it.folderPath.ifBlank { "Root" } }.entries.sortedBy { it.key.lowercase() } }
                            LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
                                itemsIndexed(folders, key = { _, (folder, _) -> "folder_$folder" }, contentType = { _, _ -> "folder" }) { _, (folder, list) ->
                                    val shortName = folder.substringAfterLast("/").ifBlank { folder }
                                    GroupRow(
                                        title = shortName,
                                        subtitle = "${list.size} TRACKS · $folder",
                                        albumId = 0L,
                                        grayscale = settings.grayscaleArtwork,
                                        onClick = { setGroupDetail(GroupDetail(shortName, folder, list)) }
                                    )
                                    NothingHairlineDivider()
                                }
                            }
                        }
                    }
                }

        // Keep Library tab scroll positions alive underneath Artist / Album overlays
        if (openArtistName != null) {
            Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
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
                    onPlayAlbum = { albumSongs -> vm.playSongs(albumSongs, 0, isAlbumPlayback = true) },
                    onOpenAlbum = { albName, albArtist, albSongs ->
                        setGroupDetail(GroupDetail(albName, albArtist, albSongs, isAlbum = true))
                    }
                )
            }
        }
        if (groupDetail != null) {
            Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
                val detail = groupDetail!!
                val primaryArtist = detail.songs.firstOrNull()?.artist ?: ""
                var albumArtistImg by remember(primaryArtist) { mutableStateOf<String?>(null) }
                LaunchedEffect(detail.isAlbum, primaryArtist) {
                    if (detail.isAlbum && primaryArtist.isNotBlank()) {
                        albumArtistImg = vm.loadArtistImage(primaryArtist)
                    }
                }
                GroupSongsDetailView(
                    title = detail.title,
                    subtitle = detail.subtitle,
                    songs = detail.songs,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    grayscale = settings.grayscaleArtwork,
                    isAlbum = detail.isAlbum,
                    albumStyle = settings.albumScreenStyle,
                    artistImagePath = albumArtistImg,
                    onBack = { setGroupDetail(null) },
                    onPlayAll = { vm.playSongs(detail.songs, 0, isAlbumPlayback = detail.isAlbum) },
                    onShuffle = { vm.playSongs(detail.songs, 0, shuffle = true, isAlbumPlayback = detail.isAlbum) },
                    onSongClick = { idx -> vm.playSongs(detail.songs, idx, isAlbumPlayback = detail.isAlbum) },
                    onPlayNext = { vm.playNext(it) },
                    onAddToQueue = { vm.addToQueue(it) },
                    onToggleFavorite = { vm.toggleFavorite(it) },
                    onAddToPlaylist = { playlistTargetSongs = listOf(it) },
                    onEditTags = { tagEditSongs = listOf(it) }
                )
            }
        }

        // Smooth container-transform expand/collapse overlay for GenreDetailScreen
        AnimatedVisibility(
            visible = openGenreDetail != null,
            enter = scaleIn(
                initialScale = 0.88f,
                animationSpec = tween(260, easing = FastOutSlowInEasing)
            ) + fadeIn(tween(220)),
            exit = scaleOut(
                targetScale = 0.88f,
                animationSpec = tween(200, easing = FastOutSlowInEasing)
            ) + fadeOut(tween(180))
        ) {
            MonotonePredictiveBackHandler(enabled = openGenreDetail != null) { setOpenGenreDetail(null) }
            val rawActiveGenre = openGenreDetail ?: lastGenreDetail
            val activeGenre = remember(rawActiveGenre, settings.genreCoverAlbumIds) {
                rawActiveGenre?.let { buildGenreCardItem(it.name, it.songs, settings.genreCoverAlbumIds, preserveOrder = true) }
            }
            if (activeGenre != null) {
                GenreDetailScreen(
                    item = activeGenre,
                    currentSongId = currentSongId ?: -1L,
                    isPlaying = isPlaying,
                    onBack = { setOpenGenreDetail(null) },
                    onPlayAll = { vm.playSongs(activeGenre.songs, 0) },
                    onShuffle = { vm.playSongs(activeGenre.songs, 0, shuffle = true) },
                    onSongClick = { idx -> vm.playSongs(activeGenre.songs, idx) },
                    onPlayNext = { vm.playNext(it) },
                    onAddToQueue = { vm.addToQueue(it) },
                    onToggleFavorite = { vm.toggleFavorite(it) },
                    onAddToPlaylist = { playlistTargetSongs = listOf(it) },
                    onEditTags = { tagEditSongs = listOf(it) },
                    onChangeCover = { albumId -> vm.setGenreCoverAlbumId(activeGenre.name, albumId) }
                )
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

    // Single-pass O(N) precomputed jump table for instant zero-lag fast-scrolling
    val letterIndexMap = remember(itemKeys) {
        val map = HashMap<Char, Int>(28)
        for (i in itemKeys.indices) {
            val raw = itemKeys[i].firstOrNull()?.uppercaseChar() ?: '#'
            val ch = if (raw in 'A'..'Z') raw else '#'
            if (!map.containsKey(ch)) {
                map[ch] = i
            }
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
    isAlbum: Boolean = false,
    albumStyle: AlbumScreenStyle = AlbumScreenStyle.DEFAULT,
    artistImagePath: String? = null,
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
    if (isAlbum && albumStyle == AlbumScreenStyle.AMBIENT) {
        AmbientAlbumDetailView(
            title = title,
            songs = songs,
            currentSongId = currentSongId,
            isPlaying = isPlaying,
            grayscale = grayscale,
            onBack = onBack,
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onSongClick = onSongClick,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = onAddToPlaylist,
            onEditTags = onEditTags
        )
        return
    }
    if (isAlbum && albumStyle == AlbumScreenStyle.IMMERSIVE) {
        ImmersiveAlbumDetailView(
            title = title,
            songs = songs,
            currentSongId = currentSongId,
            isPlaying = isPlaying,
            grayscale = grayscale,
            artistImagePath = artistImagePath,
            onBack = onBack,
            onPlayAll = onPlayAll,
            onShuffle = onShuffle,
            onSongClick = onSongClick,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onToggleFavorite = onToggleFavorite,
            onAddToPlaylist = onAddToPlaylist,
            onEditTags = onEditTags
        )
        return
    }
    val colors = LocalNothingColors.current
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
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


@Composable
private fun ImmersiveAlbumDetailView(
    title: String,
    songs: List<SongEntity>,
    currentSongId: Long?,
    isPlaying: Boolean,
    grayscale: Boolean,
    artistImagePath: String?,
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
    val firstSong = songs.firstOrNull()
    val artistName = firstSong?.artist?.ifBlank { "Unknown Artist" } ?: "Unknown Artist"
    val year = firstSong?.year?.takeIf { it > 0 }?.toString()
    val releaseType = if (songs.size <= 6) "EP" else "Album"
    val metaLine = listOfNotNull(artistName, releaseType, year).joinToString(" · ")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    MonochromeArtwork(
                        albumId = firstSong?.albumId ?: 0L,
                        grayscale = grayscale,
                        seed = (firstSong?.id ?: 0L).toInt(),
                        cornerRadius = 0.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.45f),
                                    0.35f to Color.Transparent,
                                    0.72f to Color.Black.copy(alpha = 0.80f),
                                    1.0f to Color.Black
                                )
                            )
                    )
                    // Top Bar: Back + Shuffle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = onShuffle) {
                            Icon(
                                Icons.Default.Shuffle,
                                contentDescription = "Shuffle",
                                tint = Color.White
                            )
                        }
                    }

                    // Centered bold album title overlapping fade edge
                    Text(
                        text = title,
                        fontFamily = DotMatrixFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (!artistImagePath.isNullOrBlank()) {
                            AsyncImage(
                                model = artistImagePath,
                                contentDescription = artistName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF262626)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = artistName.take(1).uppercase(),
                                    fontFamily = SpaceMonoFont,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = metaLine,
                            fontFamily = SpaceMonoFont,
                            fontSize = 12.sp,
                            color = Color(0xFFD0D0D0),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    // Action row: circular dark Shuffle button + large white circular Play button (NO Sample this, NO Save, NO Share)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1F1F1F))
                                .clickable(onClick = onShuffle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Shuffle,
                                contentDescription = "Shuffle Album",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onPlayAll),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Play Album",
                                tint = Color.Black,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                }
            }

            itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                val isCurrent = currentSongId == song.id
                var menuOpen by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) Color(0xFF1A1A1A) else Color.Transparent)
                        .clickable { onSongClick(idx) }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.width(34.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Default.Equalizer,
                                contentDescription = "Playing",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = (idx + 1).toString(),
                                fontFamily = SpaceMonoFont,
                                fontSize = 14.sp,
                                color = Color(0xFFB5B5B5)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            fontFamily = SpaceMonoFont,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        val sub = "${song.artist} · ${formatDuration(song.durationMs)}" +
                            if (song.playCount > 0) " · ${song.playCount} plays" else ""
                        Text(
                            text = sub,
                            fontFamily = SpaceMonoFont,
                            fontSize = 11.sp,
                            color = Color(0xFF9E9E9E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "Options",
                                tint = Color(0xFFB5B5B5),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            modifier = Modifier.background(Color(0xFF1A1A1A)).border(1.dp, Color(0xFF333333))
                        ) {
                            DropdownMenuItem(
                                text = { Text("PLAY NEXT", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { menuOpen = false; onPlayNext(song) }
                            )
                            DropdownMenuItem(
                                text = { Text("ADD TO QUEUE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { menuOpen = false; onAddToQueue(song) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (song.isFavorite) "UNFAVORITE" else "FAVORITE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { menuOpen = false; onToggleFavorite(song) }
                            )
                            DropdownMenuItem(
                                text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { menuOpen = false; onAddToPlaylist(song) }
                            )
                            DropdownMenuItem(
                                text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                onClick = { menuOpen = false; onEditTags(song) }
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun AmbientAlbumDetailView(
    title: String,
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
    val firstSong = songs.firstOrNull()
    val albumId = firstSong?.albumId ?: 0L
    val artistName = firstSong?.artist?.ifBlank { "Unknown Artist" } ?: "Unknown Artist"
    val year = firstSong?.year?.takeIf { it > 0 }?.toString()
    val totalMin = remember(songs) { (songs.sumOf { it.durationMs } / 60_000L).toInt() }
    val releaseType = if (songs.size <= 6) "EP" else "Album"
    val metaLine = listOfNotNull(
        releaseType,
        year,
        "${songs.size} ${if (songs.size == 1) "track" else "tracks"}",
        if (totalMin > 0) "$totalMin min" else null
    ).joinToString(" · ")

    val rawAmbient = rememberAmbientAlbumColor(albumId, seedText = title)
    val bgTop by animateColorAsState(
        targetValue = rawAmbient,
        animationSpec = tween(420),
        label = "ambientAlbumBgTop"
    )
    val bgBottom = bgTop

    val listState = rememberLazyListState()
    val headerCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 360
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
    val isAlbumPlaying = remember(songs, currentSongId, isPlaying) {
        isPlaying && currentSongId != null && songs.any { it.id == currentSongId }
    }
    val isFav = firstSong?.isFavorite == true
    val playCorner by animateDpAsState(
        targetValue = if (isAlbumPlaying) 34.dp else 20.dp,
        animationSpec = tween(260),
        label = "playMorphCorner"
    )
    val collapsedAlpha by animateFloatAsState(
        targetValue = if (headerCollapsed) 1f else 0f,
        animationSpec = tween(220),
        label = "collapsedHeaderAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgTop, bgBottom, bgBottom)
                )
            )
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 188.dp)
        ) {
            item(key = "ambient_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(390.dp)
                        .graphicsLayer {
                            translationY = -heroParallax
                            alpha = heroAlpha
                        }
                ) {
                    MonochromeArtwork(
                        albumId = albumId,
                        grayscale = grayscale,
                        cornerRadius = 0.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Multi-stop vertical gradient fade into dominant album color
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black.copy(alpha = 0.24f),
                                        0.32f to Color.Transparent,
                                        0.62f to bgTop.copy(alpha = 0.65f),
                                        0.84f to bgTop.copy(alpha = 0.95f),
                                        1.0f to bgTop
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 29.sp,
                            lineHeight = 33.sp,
                            letterSpacing = (-0.5).sp,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            artistName,
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item(key = "ambient_meta") {
                Text(
                    metaLine,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 14.dp)
                )
            }

            item(key = "ambient_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Favorite rounded-square button
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = if (isFav) 0.28f else 0.16f))
                            .clickable { firstSong?.let(onToggleFavorite) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    // Solid white Play/Pause button (morphs rounded-square -> circle when playing)
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(playCorner))
                            .background(Color.White)
                            .clickable(onClick = onPlayAll),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isAlbumPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play",
                            tint = bgTop,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    // Shuffle rounded-square button
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(onClick = onShuffle),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            item(key = "ambient_blurb") {
                val typeWord = if (songs.size <= 6) "EP" else "album"
                val relPhrase = if (!year.isNullOrBlank()) ", released in $year" else ""
                Text(
                    text = "$title is an $typeWord by $artistName$relPhrase. It contains ${songs.size} ${if (songs.size == 1) "track" else "tracks"}.",
                    fontFamily = SpaceMonoFont,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 18.dp)
                )
            }

            itemsIndexed(songs, key = { _, s -> "amb_${s.id}" }, contentType = { _, _ -> "ambient_track" }) { idx, song ->
                val isCurrent = currentSongId == song.id
                var menuOpen by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isCurrent) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSongClick(idx) }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.width(28.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (isCurrent) {
                            Icon(
                                Icons.Default.Equalizer,
                                contentDescription = "Playing",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                "${idx + 1}",
                                fontFamily = SpaceMonoFont,
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.62f)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            song.title,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 15.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isCurrent) {
                            Text(
                                song.artist,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        formatDuration(song.durationMs),
                        fontFamily = SpaceMonoFont,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "Options",
                                tint = Color.White.copy(alpha = 0.8f),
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
                                    onClick = { menuOpen = false; onPlayNext(song) }
                                )
                                DropdownMenuItem(
                                    text = { Text("ADD TO QUEUE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { menuOpen = false; onAddToQueue(song) }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (song.isFavorite) "REMOVE FAVORITE" else "FAVORITE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { menuOpen = false; onToggleFavorite(song) }
                                )
                                DropdownMenuItem(
                                    text = { Text("ADD TO PLAYLIST", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { menuOpen = false; onAddToPlaylist(song) }
                                )
                                DropdownMenuItem(
                                    text = { Text("EDIT TAGS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White) },
                                    onClick = { menuOpen = false; onEditTags(song) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Top Bar (morphs to pill with mini cover on scroll)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgTop.copy(alpha = collapsedAlpha * 0.92f))
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = if (headerCollapsed) 0.34f else 0.42f))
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
                        albumId = albumId,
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
                    title,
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
        }
    }
}

@Composable
private fun LibraryMediaCard(
    title: String,
    subtitle: String,
    trackCount: Int,
    albumId: Long,
    grayscale: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tactilePress(pressedScale = 0.94f) { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF1A1A20))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
        ) {
            MonochromeArtwork(
                albumId = albumId,
                grayscale = grayscale,
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.38f))
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "$trackCount",
                    fontFamily = SpaceMonoFont,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.58f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
