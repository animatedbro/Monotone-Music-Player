package com.nothing.music.ui.screens

import com.nothing.music.ui.theme.MonotonePredictiveBackHandler

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.domain.StatsAggregator
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.NothingOutlinedCard
import com.nothing.music.ui.components.springBounceClickable
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

private data class CategoryTile(
    val title: String,
    val subtitle: String,
    val albumId: Long,
    val songs: List<SongEntity>
)

@Composable
fun SearchScreen(vm: MainViewModel) {
    val colors = LocalNothingColors.current
    val query by vm.searchQuery.collectAsStateWithLifecycle()
    val results by vm.searchResults.collectAsStateWithLifecycle()
    val history by vm.searchHistory.collectAsStateWithLifecycle()
    val allSongs by vm.allSongs.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val mostPlayed by vm.mostPlayed.collectAsStateWithLifecycle()
    val recentlyAdded by vm.recentlyAdded.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val currentSongId by vm.currentSongId.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlayingFlow.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val pinnedItems by vm.pinnedItems.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf("ALL") }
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
    var savedGenreName by rememberSaveable { mutableStateOf<String?>(null) }
    var savedGenreSongIds by rememberSaveable { mutableStateOf<String?>(null) }
    val openGenreItem = remember(allSongs, settings.genreCoverAlbumIds, savedGenreName, savedGenreSongIds) {
        val name = savedGenreName ?: return@remember null
        val ids = savedGenreSongIds?.split(',')?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        val matched = if (ids.isEmpty()) emptyList() else allSongs.filter { it.id in ids }
        if (matched.isNotEmpty()) buildGenreCardItem(name, matched, settings.genreCoverAlbumIds, preserveOrder = true) else null
    }
    fun setOpenGenreItem(value: GenreCardItem?) {
        if (value == null) {
            savedGenreName = null
            savedGenreSongIds = null
        } else {
            savedGenreName = value.name
            savedGenreSongIds = value.songs.joinToString(",") { it.id.toString() }
        }
    }
    var openArtistName by rememberSaveable { mutableStateOf<String?>(null) }
    var playlistTarget by remember { mutableStateOf<SongEntity?>(null) }
    var tagTarget by remember { mutableStateOf<SongEntity?>(null) }

    MonotonePredictiveBackHandler(enabled = groupDetail != null || openArtistName != null || openGenreItem != null) {
        when {
            groupDetail != null -> setGroupDetail(null)
            openArtistName != null -> openArtistName = null
            openGenreItem != null -> setOpenGenreItem(null)
        }
    }

    val categoryTiles = remember(allSongs, favorites, mostPlayed, recentlyAdded, settings.genreCoverAlbumIds) {
        val list = mutableListOf<CategoryTile>()
        if (favorites.isNotEmpty()) {
            list.add(CategoryTile("FAVORITES", "${favorites.size} TRACKS", favorites.first().albumId, favorites))
        }
        if (mostPlayed.isNotEmpty()) {
            list.add(CategoryTile("HEAVY ROTATION", "${mostPlayed.size} TRACKS", mostPlayed.first().albumId, mostPlayed))
        }
        if (recentlyAdded.isNotEmpty()) {
            list.add(CategoryTile("FRESH IMPORTS", "${recentlyAdded.size} TRACKS", recentlyAdded.first().albumId, recentlyAdded))
        }
        val rediscover = allSongs.filter { it.playCount == 0 }.take(25)
        if (rediscover.isNotEmpty()) {
            list.add(CategoryTile("DEEP CUTS", "${rediscover.size} TRACKS", rediscover.first().albumId, rediscover))
        }
        allSongs.groupBy { it.genre.ifBlank { "Unknown" } }
            .entries
            .filter { it.key != "Unknown" }
            .sortedByDescending { it.value.size }
            .take(8)
            .forEach { (genre, gSongs) ->
                list.add(CategoryTile(genre.uppercase(), "${gSongs.size} TRACKS", gSongs.firstOrNull { it.albumId > 0L }?.albumId ?: 0L, gSongs))
            }
        list.map { tile ->
            val ov = settings.genreCoverAlbumIds[tile.title.trim().lowercase()]
            val validOv = ov?.takeIf { id -> id > 0L && tile.songs.any { it.albumId == id } }
            if (validOv != null) tile.copy(albumId = validOv) else tile
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()

        Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        "SEARCH",
                        fontFamily = DotMatrixFont,
                        fontSize = 26.sp,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = { vm.updateSearchQuery(it) },
                        placeholder = { Text("SONGS, ARTISTS, ALBUMS, LYRICS...", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.textSecondary) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { vm.updateSearchQuery("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = colors.textSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { vm.commitSearchHistory(query) }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(10.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf("ALL", "SONGS", "ARTISTS", "ALBUMS", "PLAYLISTS", "LYRICS")) { chip ->
                            val active = filter == chip
                            Text(
                                text = chip,
                                fontFamily = SpaceMonoFont,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.sp,
                                color = if (active) colors.invertedText else colors.textSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) colors.invertedBg else colors.surface)
                                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                    .clickable { filter = chip }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    NothingHairlineDivider()

                    LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
                        if (query.isBlank()) {
                            // Recent Searches
                            if (history.isNotEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("RECENT SEARCHES", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.4.sp, color = colors.textSecondary)
                                        TextButton(onClick = { vm.clearSearchHistory() }) {
                                            Text("CLEAR ALL", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                                        }
                                    }
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(history) { h ->
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.surface)
                                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                                    .clickable { vm.updateSearchQuery(h.query) }
                                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.History, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(13.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(h.query, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                                                Spacer(Modifier.width(6.dp))
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Remove",
                                                    tint = colors.textMuted,
                                                    modifier = Modifier.size(13.dp).clickable { vm.deleteSearchHistoryItem(h.query) }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                }
                            }

                            // 2-Column Visual Category Tiles (Genres & Moods)
                            if (categoryTiles.isNotEmpty()) {
                                item {
                                    Text(
                                        "BROWSE // GENRES & MOODS",
                                        fontFamily = SpaceMonoFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 1.4.sp,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                                val rows = categoryTiles.chunked(2)
                                items(rows) { pair ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { tile ->
                                            NothingOutlinedCard(
                                                modifier = Modifier.weight(1f).springBounceClickable {
                                                    setOpenGenreItem(buildGenreCardItem(
                                                        name = tile.title,
                                                        songs = tile.songs,
                                                        coverOverrides = settings.genreCoverAlbumIds
                                                    ))
                                                },
                                                cornerRadius = 16.dp
                                            ) {
                                                Column {
                                                    MonochromeArtwork(
                                                        albumId = tile.albumId,
                                                        grayscale = settings.grayscaleArtwork,
                                                        thumbnailSizePx = 220,
                                                        seed = tile.title.hashCode(),
                                                        cornerRadius = 0.dp,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .aspectRatio(1.45f)
                                                    )
                                                    Column(modifier = Modifier.padding(10.dp)) {
                                                        Text(
                                                            tile.title,
                                                            fontFamily = DotMatrixFont,
                                                            fontSize = 15.sp,
                                                            color = colors.textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            tile.subtitle,
                                                            fontFamily = SpaceMonoFont,
                                                            fontSize = 9.sp,
                                                            color = colors.textSecondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            if ((filter == "ALL" || filter == "ARTISTS") && results.artists.isNotEmpty()) {
                                item { SectionLabel("ARTISTS") }
                                item {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(results.artists) { artist ->
                                            NothingOutlinedCard(
                                                modifier = Modifier.width(136.dp),
                                                onClick = {
                                                    vm.commitSearchHistory(query)
                                                    openArtistName = artist.name
                                                }
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    MonochromeArtwork(
                                                        albumId = artist.songs.first().albumId,
                                                        grayscale = settings.grayscaleArtwork,
                                                        thumbnailSizePx = 180,
                                                        seed = artist.name.hashCode(),
                                                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                                        cornerRadius = 12.dp
                                                    )
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(artist.name, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("${artist.songs.size} TRACKS", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = colors.textSecondary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if ((filter == "ALL" || filter == "ALBUMS") && results.albums.isNotEmpty()) {
                                item { SectionLabel("ALBUMS") }
                                item {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(results.albums) { album ->
                                            NothingOutlinedCard(
                                                modifier = Modifier.width(142.dp),
                                                onClick = {
                                                    vm.commitSearchHistory(query)
                                                    setGroupDetail(GroupDetail(album.name, album.artist, album.songs, isAlbum = true))
                                                }
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    MonochromeArtwork(
                                                        albumId = album.albumId,
                                                        grayscale = settings.grayscaleArtwork,
                                                        thumbnailSizePx = 180,
                                                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                                        cornerRadius = 12.dp
                                                    )
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(album.name, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(album.artist, fontFamily = SpaceMonoFont, fontSize = 9.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if ((filter == "ALL" || filter == "PLAYLISTS") && results.playlists.isNotEmpty()) {
                                item { SectionLabel("PLAYLISTS") }
                                items(results.playlists) { pl ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                vm.commitSearchHistory(query)
                                                vm.showMessage("OPENING PLAYLISTS TAB FOR ${pl.playlist.name.uppercase()}")
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MonochromeArtwork(albumId = 0L, customUri = pl.playlist.coverUri, grayscale = settings.grayscaleArtwork, seed = pl.playlist.patternSeed, thumbnailSizePx = 128, modifier = Modifier.size(42.dp), cornerRadius = 8.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pl.playlist.name, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.textPrimary)
                                            Text("${pl.songCount} TRACKS", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                                        }
                                    }
                                    NothingHairlineDivider()
                                }
                            }

                            if ((filter == "ALL" || filter == "LYRICS") && results.lyricMatches.isNotEmpty()) {
                                item { SectionLabel("LYRICS MATCHES") }
                                items(results.lyricMatches) { lm ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                vm.commitSearchHistory(query)
                                                vm.playSongs(listOf(lm.song), 0)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MonochromeArtwork(albumId = lm.song.albumId, grayscale = settings.grayscaleArtwork, thumbnailSizePx = 128, modifier = Modifier.size(40.dp), cornerRadius = 8.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(lm.song.title, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.textPrimary, maxLines = 1)
                                            Text("“${lm.snippet}”", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    NothingHairlineDivider()
                                }
                            }

                            if ((filter == "ALL" || filter == "SONGS") && results.songs.isNotEmpty()) {
                                item { SectionLabel("SONGS") }
                                itemsIndexed(results.songs, key = { _, s -> s.id }) { idx, song ->
                                    SongRow(
                                        song = song,
                                        isCurrent = currentSongId == song.id,
                                        isPlaying = isPlaying,
                                        grayscale = settings.grayscaleArtwork,
                                        onClick = {
                                            vm.commitSearchHistory(query)
                                            vm.playSongs(results.songs, idx)
                                        },
                                        onPlayNext = { vm.playNext(song) },
                                        onAddToQueue = { vm.addToQueue(song) },
                                        onToggleFavorite = { vm.toggleFavorite(song) },
                                        onAddToPlaylist = { playlistTarget = song },
                                        onEditTags = { tagTarget = song }
                                    )
                                    NothingHairlineDivider()
                                }
                            }
                        }
                    }
                }
            }
        if (openGenreItem != null) {
            Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
                val rawGenre = openGenreItem!!
                val activeGenre = remember(rawGenre, settings.genreCoverAlbumIds) {
                    buildGenreCardItem(rawGenre.name, rawGenre.songs, settings.genreCoverAlbumIds, preserveOrder = true)
                }
                GenreDetailScreen(
                    item = activeGenre,
                    currentSongId = currentSongId ?: -1L,
                    isPlaying = isPlaying,
                    onBack = { setOpenGenreItem(null) },
                    onPlayAll = { vm.playSongs(activeGenre.songs, 0) },
                    onShuffle = { vm.playSongs(activeGenre.songs, 0, shuffle = true) },
                    onSongClick = { idx -> vm.playSongs(activeGenre.songs, idx) },
                    onPlayNext = { vm.playNext(it) },
                    onAddToQueue = { vm.addToQueue(it) },
                    onToggleFavorite = { vm.toggleFavorite(it) },
                    onAddToPlaylist = { playlistTarget = it },
                    onEditTags = { tagTarget = it },
                    onChangeCover = { albumId -> vm.setGenreCoverAlbumId(activeGenre.name, albumId) }
                )
            }
        }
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
                    onAddToPlaylist = { playlistTarget = it },
                    onEditTags = { tagTarget = it },
                    onPlayAlbum = { albumSongs -> vm.playSongs(albumSongs, 0, isAlbumPlayback = true) },
                    onOpenAlbum = { albName, albArtist, albSongs ->
                        setGroupDetail(GroupDetail(albName, albArtist, albSongs, isAlbum = true))
                    }
                )
            }
        }
        if (groupDetail != null) {
            Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
                val d = groupDetail!!
                val primaryArtist = d.songs.firstOrNull()?.artist ?: ""
                var albumArtistImg by remember(primaryArtist) { mutableStateOf<String?>(null) }
                LaunchedEffect(d.isAlbum, primaryArtist) {
                    if (d.isAlbum && primaryArtist.isNotBlank()) {
                        albumArtistImg = vm.loadArtistImage(primaryArtist)
                    }
                }
                GroupSongsDetailView(
                    title = d.title,
                    subtitle = d.subtitle,
                    songs = d.songs,
                    currentSongId = currentSongId,
                    isPlaying = isPlaying,
                    grayscale = settings.grayscaleArtwork,
                    isAlbum = d.isAlbum,
                    albumStyle = settings.albumScreenStyle,
                    artistImagePath = albumArtistImg,
                    onBack = { setGroupDetail(null) },
                    onPlayAll = { vm.playSongs(d.songs, 0, isAlbumPlayback = d.isAlbum) },
                    onShuffle = { vm.playSongs(d.songs, 0, shuffle = true, isAlbumPlayback = d.isAlbum) },
                    onSongClick = { idx -> vm.playSongs(d.songs, idx, isAlbumPlayback = d.isAlbum) },
                    onPlayNext = { vm.playNext(it) },
                    onAddToQueue = { vm.addToQueue(it) },
                    onToggleFavorite = { vm.toggleFavorite(it) },
                    onAddToPlaylist = { playlistTarget = it },
                    onEditTags = { tagTarget = it }
                )
            }
        }
    }

    playlistTarget?.let { song ->
        AddToPlaylistDialog(
            playlists = playlists,
            onSelectPlaylist = { vm.addSongsToPlaylist(it, listOf(song)) },
            onCreateNew = { vm.createPlaylist(it, initialSongs = listOf(song)) },
            onDismiss = { playlistTarget = null }
        )
    }

    tagTarget?.let { song ->
        TagEditorDialog(songs = listOf(song), vm = vm, onDismiss = { tagTarget = null })
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = LocalNothingColors.current
    Text(
        text = text,
        fontFamily = SpaceMonoFont,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 1.4.sp,
        color = colors.textSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}
