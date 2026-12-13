package com.nothing.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.NothingMotion
import com.nothing.music.ui.theme.NothingRed
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.ui.theme.rememberReducedMotion
import com.nothing.music.ui.theme.tactilePress
import kotlin.math.abs
import kotlin.math.absoluteValue

private data class ArtistDynamicPalette(
    val topBg: Color,
    val bottomBg: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val watermarkText: Color,
    val pillBg: Color,
    val pillText: Color,
    val cardBorder: Color,
    val sheetBg: Color
)

private fun buildVibrantArtistPalette(artistName: String): ArtistDynamicPalette {
    val swatches = listOf(
        Color(0xFFE048FF) to Color(0xFFB52FE8), // Vivid Magenta / Orchid
        Color(0xFF6B5CE7) to Color(0xFF483D8B), // Electric Indigo
        Color(0xFFFF4B6E) to Color(0xFFD62851), // Vibrant Coral Red
        Color(0xFF00B4D8) to Color(0xFF0077B6), // Deep Cyan Blue
        Color(0xFF2EC4B6) to Color(0xFF159A8C), // Emerald Teal
        Color(0xFFFF7A2F) to Color(0xFFD94E1F)  // Warm Tangerine
    )
    val idx = (artistName.hashCode().absoluteValue) % swatches.size
    val (top, bottom) = swatches[idx]
    return ArtistDynamicPalette(
        topBg = top,
        bottomBg = bottom,
        primaryText = Color.White,
        secondaryText = Color.White.copy(alpha = 0.80f),
        watermarkText = Color.White.copy(alpha = 0.14f),
        pillBg = Color(0xFF141414),
        pillText = Color.White,
        cardBorder = Color.White.copy(alpha = 0.25f),
        sheetBg = Color(0xFF121212)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistPageScreen(
    artistName: String,
    songs: List<SongEntity>,
    currentSongId: Long?,
    isPlaying: Boolean,
    grayscale: Boolean,
    isPinned: Boolean,
    dynamicColor: Boolean = false,
    artistImagePath: String? = null,
    albumArtOverrides: Map<String, String> = emptyMap(),
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onStartStation: (SongEntity) -> Unit,
    onSongClick: (Int) -> Unit,
    onPlayNext: (SongEntity) -> Unit,
    onAddToQueue: (SongEntity) -> Unit,
    onToggleFavorite: (SongEntity) -> Unit,
    onAddToPlaylist: (SongEntity) -> Unit,
    onEditTags: (SongEntity) -> Unit,
    onPlayAlbum: (List<SongEntity>) -> Unit = { albumSongs ->
        if (albumSongs.isNotEmpty()) {
            val idx = songs.indexOf(albumSongs.first()).coerceAtLeast(0)
            onSongClick(idx)
        }
    }
) {
    val appColors = LocalNothingColors.current
    val reducedMotion = rememberReducedMotion()

    val palette = remember(dynamicColor, artistName, appColors) {
        if (dynamicColor) {
            buildVibrantArtistPalette(artistName)
        } else {
            ArtistDynamicPalette(
                topBg = appColors.background,
                bottomBg = appColors.background,
                primaryText = appColors.textPrimary,
                secondaryText = appColors.textSecondary,
                watermarkText = appColors.textPrimary.copy(alpha = 0.08f),
                pillBg = appColors.invertedBg,
                pillText = appColors.invertedText,
                cardBorder = appColors.border,
                sheetBg = appColors.surface
            )
        }
    }

    val featuredSong = remember(songs) {
        songs.maxByOrNull { it.playCount * 10 + (if (it.isFavorite) 25 else 0) } ?: songs.firstOrNull()
    }
    val albums = remember(songs) {
        songs.groupBy { it.album.ifBlank { "Single" } }.entries.toList()
    }
    val primaryGenre = remember(songs) {
        songs.mapNotNull { it.genre.takeIf { g -> g.isNotBlank() && !g.equals("Unknown", true) } }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key ?: "ARTIST"
    }

    var stickerMode by remember { mutableStateOf(true) }
    var showColumns by remember { mutableStateOf(false) }
    var selectedAlbumForSongs by remember { mutableStateOf<Map.Entry<String, List<SongEntity>>?>(null) }

    val pagerState = rememberPagerState(pageCount = { albums.size.coerceAtLeast(1) })
    val currentAlbumEntry = albums.getOrNull(pagerState.currentPage)
    val counterText = if (albums.isNotEmpty()) {
        "%02d/%02d".format(pagerState.currentPage + 1, albums.size)
    } else "00/00"

    val stickerTilt by animateFloatAsState(
        targetValue = if (stickerMode && !reducedMotion) -4f else 0f,
        animationSpec = if (reducedMotion) tween(0) else NothingMotion.SnappyControlSpring,
        label = "stickerTilt"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.topBg, palette.bottomBg)))
    ) {
        if (!dynamicColor) {
            DotGridBackground()
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 160.dp)
        ) {
            // Top Bar: Back, Live Counter (01/09), Art Icon, Sticker Toggle, Pin
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                    }
                    Text(
                        text = counterText,
                        fontFamily = SpaceMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.2.sp,
                        color = palette.primaryText
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            if (currentAlbumEntry != null) selectedAlbumForSongs = currentAlbumEntry
                        }) {
                            Icon(Icons.Default.Image, contentDescription = "View Album Songs", tint = palette.primaryText, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            text = "Sticker",
                            fontFamily = SpaceMonoFont,
                            fontWeight = if (stickerMode) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp,
                            color = palette.primaryText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .tactilePress { stickerMode = !stickerMode }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        IconButton(onClick = onTogglePin) {
                            Icon(
                                Icons.Default.PushPin,
                                contentDescription = "Pin Artist",
                                tint = if (isPinned) NothingRed else palette.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Hero Header: Watermark Genre + Bold Artist Name + Waveform Line + Sticker Photo & PLAY
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = primaryGenre.uppercase(),
                            fontFamily = DotMatrixFont,
                            fontSize = 46.sp,
                            color = palette.watermarkText,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.align(Alignment.CenterStart)
                        )
                        Text(
                            text = artistName.uppercase(),
                            fontFamily = DotMatrixFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                            color = palette.primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterStart)
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    // Subtle horizontal waveform/hairline with + glyph
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                        ) {
                            val midY = size.height / 2f
                            drawLine(
                                color = palette.secondaryText.copy(alpha = 0.55f),
                                start = Offset(0f, midY),
                                end = Offset(size.width * 0.35f, midY - 2.dp.toPx()),
                                strokeWidth = 1.2.dp.toPx()
                            )
                            drawLine(
                                color = palette.secondaryText.copy(alpha = 0.55f),
                                start = Offset(size.width * 0.35f, midY - 2.dp.toPx()),
                                end = Offset(size.width * 0.65f, midY + 2.dp.toPx()),
                                strokeWidth = 1.2.dp.toPx()
                            )
                            drawLine(
                                color = palette.secondaryText.copy(alpha = 0.55f),
                                start = Offset(size.width * 0.65f, midY + 2.dp.toPx()),
                                end = Offset(size.width, midY),
                                strokeWidth = 1.2.dp.toPx()
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("+", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = palette.secondaryText)
                    }

                    Spacer(Modifier.height(14.dp))

                    // Sticker Artist Photo (Left) + PLAY & Show Columns (Right)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .graphicsLayer {
                                    rotationZ = stickerTilt
                                }
                                .then(
                                    if (stickerMode) {
                                        Modifier
                                            .shadow(10.dp, RoundedCornerShape(18.dp))
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Color.White)
                                            .padding(4.dp)
                                    } else Modifier
                                )
                        ) {
                            MonochromeArtwork(
                                albumId = featuredSong?.albumId ?: 0L,
                                customUri = artistImagePath,
                                fallbackUri = featuredSong?.album?.let { albumArtOverrides[it] },
                                grayscale = if (dynamicColor) false else grayscale,
                                seed = artistName.hashCode(),
                                thumbnailSizePx = 320,
                                cornerRadius = 15.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.pillBg)
                                    .tactilePress(onClick = onPlayAll)
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.pillText, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "PLAY",
                                    fontFamily = SpaceMonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    letterSpacing = 1.sp,
                                    color = palette.pillText
                                )
                            }

                            Text(
                                text = if (showColumns) "Hide Columns" else "Show Columns",
                                fontFamily = SpaceMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = palette.primaryText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .tactilePress { showColumns = !showColumns }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Album Carousel Showcase
            if (albums.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(26.dp))
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 82.dp),
                        pageSpacing = 16.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val (albumName, albumSongs) = albums[page]
                        val firstSong = albumSongs.first()
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                        val cardScale = (1f - (pageOffset * 0.14f)).coerceIn(0.84f, 1f)
                        val cardAlpha = (1f - (pageOffset * 0.25f)).coerceIn(0.72f, 1f)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                    alpha = cardAlpha
                                }
                                .clip(RoundedCornerShape(24.dp))
                                .tactilePress(pressedScale = 0.96f) {
                                    selectedAlbumForSongs = albums[page]
                                }
                        ) {
                            MonochromeArtwork(
                                albumId = firstSong.albumId,
                                fallbackUri = albumArtOverrides[albumName],
                                grayscale = if (dynamicColor) false else grayscale,
                                seed = albumName.hashCode(),
                                thumbnailSizePx = 512,
                                cornerRadius = 24.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Centered Album Title, Genre & PLAY ALBUM Pill
                item {
                    val activeAlbum = currentAlbumEntry
                    if (activeAlbum != null) {
                        val (albumName, albumSongs) = activeAlbum
                        val albumGenre = albumSongs.firstOrNull()?.genre?.takeIf { it.isNotBlank() } ?: primaryGenre
                        val yearStr = albumSongs.firstOrNull()?.year?.takeIf { it > 0 }?.let { " · $it" } ?: ""
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = albumName,
                                fontFamily = DotMatrixFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                lineHeight = 25.sp,
                                color = palette.primaryText,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "$albumGenre · ${albumSongs.size} TRACKS$yearStr",
                                fontFamily = SpaceMonoFont,
                                fontSize = 12.sp,
                                color = palette.secondaryText,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(palette.pillBg)
                                    .tactilePress { onPlayAlbum(albumSongs) }
                                    .padding(horizontal = 28.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.pillText, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "PLAY ALBUM",
                                    fontFamily = SpaceMonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    letterSpacing = 1.sp,
                                    color = palette.pillText
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Columns: Shuffle / Station + Full Artist Tracklist
            item {
                AnimatedVisibility(
                    visible = showColumns,
                    enter = if (reducedMotion) fadeIn(tween(0)) else (expandVertically(NothingMotion.enterTween(260)) + fadeIn(NothingMotion.enterTween(260))),
                    exit = if (reducedMotion) fadeOut(tween(0)) else (shrinkVertically(NothingMotion.exitTween(180)) + fadeOut(NothingMotion.exitTween(180)))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                                    .tactilePress(onClick = onShuffle)
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Shuffle, contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SHUFFLE", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = palette.primaryText)
                            }
                            if (featuredSong != null) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                                        .tactilePress { onStartStation(featuredSong) }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Radio, contentDescription = null, tint = palette.primaryText, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("STATION", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = palette.primaryText)
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "ALL TRACKS (${songs.size})",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp,
                            color = palette.secondaryText
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }

            if (showColumns) {
                itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                    SongRow(
                        song = song,
                        isCurrent = song.id == currentSongId,
                        isPlaying = isPlaying,
                        grayscale = if (dynamicColor) false else grayscale,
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

    // Album Songs Sheet when user clicks an album card
    val clickedAlbum = selectedAlbumForSongs
    if (clickedAlbum != null) {
        val (albumName, albumSongs) = clickedAlbum
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedAlbumForSongs = null },
            sheetState = sheetState,
            containerColor = palette.sheetBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonochromeArtwork(
                        albumId = albumSongs.first().albumId,
                        fallbackUri = albumArtOverrides[albumName],
                        grayscale = if (dynamicColor) false else grayscale,
                        seed = albumName.hashCode(),
                        thumbnailSizePx = 240,
                        cornerRadius = 14.dp,
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = albumName,
                            fontFamily = DotMatrixFont,
                            fontSize = 18.sp,
                            color = palette.primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$artistName · ${albumSongs.size} TRACKS",
                            fontFamily = SpaceMonoFont,
                            fontSize = 10.sp,
                            color = palette.secondaryText
                        )
                    }
                    IconButton(onClick = { selectedAlbumForSongs = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = palette.secondaryText)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.pillBg)
                            .tactilePress {
                                selectedAlbumForSongs = null
                                onPlayAlbum(albumSongs)
                            }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.pillText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PLAY ALBUM", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = palette.pillText)
                    }
                }
                Spacer(Modifier.height(12.dp))
                NothingHairlineDivider()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    itemsIndexed(albumSongs, key = { _, s -> s.id }) { _, albumSong ->
                        val active = albumSong.id == currentSongId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val globalIdx = songs.indexOfFirst { it.id == albumSong.id }.coerceAtLeast(0)
                                    selectedAlbumForSongs = null
                                    onSongClick(globalIdx)
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "%02d".format(albumSong.trackNumber.takeIf { it > 0 } ?: (albumSongs.indexOf(albumSong) + 1)),
                                fontFamily = DotMatrixFont,
                                fontSize = 13.sp,
                                color = if (active) NothingRed else palette.secondaryText,
                                modifier = Modifier.width(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = albumSong.title,
                                    fontFamily = SpaceMonoFont,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp,
                                    color = if (active) NothingRed else palette.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatDuration(albumSong.durationMs),
                                    fontFamily = SpaceMonoFont,
                                    fontSize = 10.sp,
                                    color = palette.secondaryText
                                )
                            }
                        }
                        NothingHairlineDivider()
                    }
                }
            }
        }
    }
}
