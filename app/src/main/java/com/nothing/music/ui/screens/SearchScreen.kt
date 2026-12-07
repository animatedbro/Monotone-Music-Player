package com.nothing.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@Composable
fun SearchScreen(vm: MainViewModel) {
    val colors = LocalNothingColors.current
    val query by vm.searchQuery.collectAsState()
    val results by vm.searchResults.collectAsState()
    val history by vm.searchHistory.collectAsState()
    val settings by vm.settings.collectAsState()
    val currentSongId by vm.currentSongId.collectAsState()
    val isPlaying by vm.isPlayingFlow.collectAsState()
    val playlists by vm.playlists.collectAsState()

    var filter by remember { mutableStateOf("ALL") }
    var groupDetail by remember { mutableStateOf<GroupDetail?>(null) }
    var playlistTarget by remember { mutableStateOf<SongEntity?>(null) }
    var tagTarget by remember { mutableStateOf<SongEntity?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()

        if (groupDetail != null) {
            val d = groupDetail!!
            GroupSongsDetailView(
                title = d.title,
                subtitle = d.subtitle,
                songs = d.songs,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                grayscale = settings.grayscaleArtwork,
                onBack = { groupDetail = null },
                onPlayAll = { vm.playSongs(d.songs, 0) },
                onShuffle = { vm.playSongs(d.songs, 0, shuffle = true) },
                onSongClick = { idx -> vm.playSongs(d.songs, idx) },
                onPlayNext = { vm.playNext(it) },
                onAddToQueue = { vm.addToQueue(it) },
                onToggleFavorite = { vm.toggleFavorite(it) },
                onAddToPlaylist = { playlistTarget = it },
                onEditTags = { tagTarget = it }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    "SEARCH",
                    fontFamily = DotMatrixFont,
                    fontSize = 22.sp,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { vm.updateSearchQuery(it) },
                    placeholder = { Text("SONGS, ALBUMS, ARTISTS, GENRES...", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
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
                    items(listOf("ALL", "SONGS", "ALBUMS", "ARTISTS", "GENRES")) { chip ->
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
                        if (history.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("RECENT SEARCHES", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                                    TextButton(onClick = { vm.clearSearchHistory() }) {
                                        Text("CLEAR ALL", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                                    }
                                }
                            }
                            items(history) { h ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { vm.updateSearchQuery(h.query) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.History, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Text(h.query, fontFamily = SpaceMonoFont, fontSize = 13.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { vm.deleteSearchHistoryItem(h.query) }) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = colors.textMuted, modifier = Modifier.size(14.dp))
                                    }
                                }
                                NothingHairlineDivider()
                            }
                        }
                    } else {
                        if ((filter == "ALL" || filter == "ARTISTS") && results.artists.isNotEmpty()) {
                            item { SectionLabel("ARTISTS") }
                            items(results.artists) { artist ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            vm.commitSearchHistory(query)
                                            groupDetail = GroupDetail(artist.name, "${artist.songs.size} TRACKS", artist.songs)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(artist.name, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                    Text("${artist.songs.size}", fontFamily = DotMatrixFont, fontSize = 13.sp, color = colors.textSecondary)
                                }
                                NothingHairlineDivider()
                            }
                        }

                        if ((filter == "ALL" || filter == "ALBUMS") && results.albums.isNotEmpty()) {
                            item { SectionLabel("ALBUMS") }
                            items(results.albums) { album ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            vm.commitSearchHistory(query)
                                            groupDetail = GroupDetail(album.name, album.artist, album.songs)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MonochromeArtwork(albumId = album.albumId, grayscale = settings.grayscaleArtwork, thumbnailSizePx = 128, modifier = Modifier.size(40.dp), cornerRadius = 8.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(album.name, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.textPrimary)
                                        Text(album.artist, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                                    }
                                }
                                NothingHairlineDivider()
                            }
                        }

                        if ((filter == "ALL" || filter == "GENRES") && results.genres.isNotEmpty()) {
                            item { SectionLabel("GENRES") }
                            items(results.genres) { genre ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            vm.commitSearchHistory(query)
                                            groupDetail = GroupDetail(genre.name, "${genre.songs.size} TRACKS", genre.songs)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(genre.name, fontFamily = SpaceMonoFont, fontSize = 13.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                    Text("${genre.songs.size} TRACKS", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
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
