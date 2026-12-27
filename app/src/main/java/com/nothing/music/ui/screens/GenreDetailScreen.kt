package com.nothing.music.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.ui.theme.rememberAmbientAlbumColor
import com.nothing.music.ui.theme.tactilePress

data class GenreCardItem(
    val name: String,
    val songs: List<SongEntity>,
    val heroAlbumId: Long,
    val topArtistsSubtitle: String
)

fun buildGenreCardItem(
    name: String,
    songs: List<SongEntity>,
    coverOverrides: Map<String, Long> = emptyMap(),
    preserveOrder: Boolean = false
): GenreCardItem {
    val ranked = if (preserveOrder) songs else songs.sortedWith(
        compareByDescending<SongEntity> { it.playCount }
            .thenBy { it.title.lowercase() }
    )
    val overrideId = coverOverrides[name.trim().lowercase()]
    val validOverride = overrideId?.takeIf { id -> id > 0L && ranked.any { it.albumId == id } }
    val heroAlbumId = validOverride ?: ranked.firstOrNull { it.albumId > 0L }?.albumId ?: 0L
    val topArtists = ranked
        .map { it.artist.trim() }
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }
        .take(3)
        .joinToString(", ")
        .ifBlank { "${ranked.size} tracks" }
    return GenreCardItem(
        name = name,
        songs = ranked,
        heroAlbumId = heroAlbumId,
        topArtistsSubtitle = topArtists
    )
}

fun buildGenreItems(
    allSongs: List<SongEntity>,
    coverOverrides: Map<String, Long> = emptyMap()
): List<GenreCardItem> {
    return allSongs
        .groupBy { it.genre.ifBlank { "Unknown" } }
        .entries
        .sortedByDescending { it.value.size }
        .map { (genre, list) ->
            buildGenreCardItem(genre, list, coverOverrides)
        }
}

private fun boostAccentColor(base: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    hsv[1] = hsv[1].coerceIn(0.58f, 0.80f)
    hsv[2] = 0.94f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
fun GenreCardGrid(
    genres: List<GenreCardItem>,
    onGenreClick: (GenreCardItem) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 188.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(genres, key = { "genre_card_${it.name}" }) { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactilePress(pressedScale = 0.94f) { onGenreClick(item) }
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
                        albumId = item.heroAlbumId,
                        grayscale = false,
                        cornerRadius = 18.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle bottom scrim for polished depth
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
                    // Small track count chip
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${item.songs.size}",
                            fontFamily = SpaceMonoFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = item.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.topArtistsSubtitle,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.58f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GenreDetailScreen(
    item: GenreCardItem,
    currentSongId: Long,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onSongClick: (Int) -> Unit,
    onPlayNext: (SongEntity) -> Unit,
    onAddToQueue: (SongEntity) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onAddToPlaylist: (SongEntity) -> Unit,
    onEditTags: (SongEntity) -> Unit,
    onChangeCover: ((Long?) -> Unit)? = null
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val baseColor = rememberAmbientAlbumColor(albumId = item.heroAlbumId, seedText = item.name)
    val bgTop = remember(baseColor) { lerp(baseColor, Color(0xFF0A090C), 0.54f) }
    val bgBottom = Color(0xFF08080A)
    val rankAccent = remember(baseColor) { boostAccentColor(baseColor) }

    val heroHeightDp = 382.dp
    val collapseThresholdPx = with(density) { 220.dp.toPx() }

    val scrollPx by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) collapseThresholdPx + 200f
            else listState.firstVisibleItemScrollOffset.toFloat()
        }
    }
    val collapseFraction by remember {
        derivedStateOf { (scrollPx / collapseThresholdPx).coerceIn(0f, 1f) }
    }

    var showHeaderMenu by remember { mutableStateOf(false) }
    var showCoverPicker by remember { mutableStateOf(false) }
    val entryAnim = remember { Animatable(0f) }
    LaunchedEffect(item.name) {
        entryAnim.snapTo(0f)
        entryAnim.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to bgTop,
                        0.42f to lerp(bgTop, bgBottom, 0.28f),
                        0.68f to lerp(bgTop, bgBottom, 0.78f),
                        1.0f to bgBottom
                    )
                )
            )
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 188.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Full-bleed edge-to-edge hero bleeding under status bar
            item(key = "genre_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeightDp)
                        .clipToBounds()
                ) {
                    // Parallax hero artwork dissolved seamlessly to pure TRANSPARENT using DstIn alpha mask
                    // (eliminates any horizontal seam against the continuous screen gradient behind it)
                    MonochromeArtwork(
                        albumId = item.heroAlbumId,
                        grayscale = false,
                        cornerRadius = 0.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                translationY = scrollPx * 0.28f
                                alpha = (1f - collapseFraction * 0.65f).coerceIn(0.15f, 1f)
                            }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Black,
                                            0.38f to Color.Black,
                                            0.64f to Color.Black.copy(alpha = 0.58f),
                                            0.84f to Color.Black.copy(alpha = 0.14f),
                                            0.98f to Color.Transparent,
                                            1.0f to Color.Transparent
                                        )
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                    )

                    // Top subtle scrim for status bar icons + back button legibility
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)
                                )
                            )
                    )

                    // Soft tinted veil behind hero text only (fades back to transparent so NO bottom seam)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.48f to bgTop.copy(alpha = 0.34f),
                                        1.0f to Color.Transparent
                                    )
                                )
                            )
                    )

                    // Bottom-left hero metadata overlay
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 18.dp)
                            .graphicsLayer {
                                alpha = entryAnim.value
                                translationY = (1f - entryAnim.value) * 24f
                            }
                    ) {
                        Text(
                            text = if (item.songs.size >= 50) "TOP 50" else "TOP ${item.songs.size}",
                            fontFamily = SpaceMonoFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = item.name,
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = item.topArtistsSubtitle,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${item.songs.size} tracks",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.62f)
                        )
                    }
                }
            }

            // Action button cluster: white pill PLAY + translucent circle Shuffle
            item(key = "genre_actions") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .graphicsLayer {
                            alpha = entryAnim.value
                            translationY = (1f - entryAnim.value) * 18f
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .height(46.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .tactilePress(pressedScale = 0.94f) { onPlayAll() }
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "PLAY",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = Color.Black
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                            .tactilePress(pressedScale = 0.92f) { onShuffle() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Ranked Track List
            itemsIndexed(
                items = item.songs,
                key = { _, song -> "genre_song_${song.id}" },
                contentType = { _, _ -> "genre_song" }
            ) { index, song ->
                val isCurrent = song.id == currentSongId
                var menuOpen by remember(song.id) { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) rankAccent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSongClick(index) }
                        .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                        .graphicsLayer {
                            if (index < 12) {
                                val delayed = ((entryAnim.value - index * 0.04f) / 0.65f).coerceIn(0f, 1f)
                                alpha = delayed
                                translationY = (1f - delayed) * 16f
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${index + 1}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = rankAccent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(30.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    MonochromeArtwork(
                        albumId = song.albumId,
                        grayscale = false,
                        cornerRadius = 8.dp,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            fontSize = 15.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isCurrent) rankAccent else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = song.artist,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More",
                                tint = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Play next") },
                                onClick = { menuOpen = false; onPlayNext(song) }
                            )
                            DropdownMenuItem(
                                text = { Text("Add to queue") },
                                onClick = { menuOpen = false; onAddToQueue(song) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (song.isFavorite) "Remove favorite" else "Favorite") },
                                leadingIcon = {
                                    Icon(
                                        if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = { menuOpen = false; onToggleFavorite(song) }
                            )
                            DropdownMenuItem(
                                text = { Text("Add to playlist") },
                                onClick = { menuOpen = false; onAddToPlaylist(song) }
                            )
                            DropdownMenuItem(
                                text = { Text("Edit tags") },
                                onClick = { menuOpen = false; onEditTags(song) }
                            )
                        }
                    }
                }
            }
        }

        // Floating collapsing sticky top bar (bleeds under status bar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgTop.copy(alpha = collapseFraction * 0.94f))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.36f * (1f - collapseFraction * 0.4f)))
                        .border(1.dp, Color.White.copy(alpha = 0.12f * (1f - collapseFraction * 0.5f)), CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            alpha = collapseFraction
                            translationY = (1f - collapseFraction) * 12f
                        }
                ) {
                    MonochromeArtwork(
                        albumId = item.heroAlbumId,
                        grayscale = false,
                        cornerRadius = 50.dp,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = item.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onChangeCover != null) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.36f * (1f - collapseFraction * 0.4f)))
                            .border(1.dp, Color.White.copy(alpha = 0.12f * (1f - collapseFraction * 0.5f)), CircleShape)
                            .clickable { showHeaderMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Genre options",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = { showHeaderMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("CHANGE COVER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showHeaderMenu = false; showCoverPicker = true }
                            )
                            DropdownMenuItem(
                                text = { Text("RESET DEFAULT COVER", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showHeaderMenu = false; onChangeCover(null) }
                            )
                        }
                    }
                }
            }
        }

        if (showCoverPicker && onChangeCover != null) {
            val coverChoices = remember(item.songs) {
                item.songs.filter { it.albumId > 0L }.distinctBy { it.albumId }
            }
            AlertDialog(
                onDismissRequest = { showCoverPicker = false },
                containerColor = Color(0xFF141418),
                title = {
                    Text(
                        "CHOOSE COVER",
                        fontFamily = SpaceMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                },
                text = {
                    if (coverChoices.isEmpty()) {
                        Text(
                            "NO ALBUM ARTWORK AVAILABLE FOR THIS GENRE.",
                            fontFamily = SpaceMonoFont,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().height(320.dp)
                        ) {
                            items(coverChoices, key = { "cover_pick_${it.albumId}" }) { song ->
                                val isSelected = song.albumId == item.heroAlbumId
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onChangeCover(song.albumId)
                                            showCoverPicker = false
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) rankAccent else Color.White.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                    ) {
                                        MonochromeArtwork(
                                            albumId = song.albumId,
                                            grayscale = false,
                                            cornerRadius = 10.dp,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = song.title,
                                        fontSize = 9.sp,
                                        color = if (isSelected) rankAccent else Color.White.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onChangeCover(null); showCoverPicker = false }) {
                        Text("RESET", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f))
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showCoverPicker = false }) {
                        Text("CLOSE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = Color.White)
                    }
                }
            )
        }
    }
}
