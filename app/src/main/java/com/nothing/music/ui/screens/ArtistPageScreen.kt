package com.nothing.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.NothingRed
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.ui.theme.rememberReducedMotion
import com.nothing.music.ui.theme.tactilePress
import kotlin.math.absoluteValue

private data class ArtistSurfacePalette(
    val background: Color,
    val cardSurface: Color,
    val activeTrackSurface: Color,
    val accent: Color,
    val primaryInk: Color,
    val secondaryInk: Color,
    val pillFill: Color,
    val topBarBg: Color
)

private fun buildArtistSurfacePalette(
    artistName: String,
    dynamicColor: Boolean
): ArtistSurfacePalette {
    val swatches = listOf(
        Color(0xFF1A252C) to Color(0xFF64B5D6), // Slate Teal (reference vibe)
        Color(0xFF261C2E) to Color(0xFFB785E8), // Deep Orchid
        Color(0xFF2A1C1E) to Color(0xFFE57C8A), // Dusty Rose
        Color(0xFF1A2622) to Color(0xFF68C7A8), // Deep Emerald
        Color(0xFF26211A) to Color(0xFFE2A86B), // Warm Bronze
        Color(0xFF1C212E) to Color(0xFF7FA4E6)  // Midnight Cobalt
    )
    val idx = artistName.hashCode().absoluteValue % swatches.size
    val (tintedCard, accent) = if (dynamicColor) swatches[idx] else swatches[0]
    return ArtistSurfacePalette(
        background = Color(0xFF0E1113),
        cardSurface = tintedCard,
        activeTrackSurface = tintedCard.copy(alpha = 0.85f),
        accent = accent,
        primaryInk = Color.White,
        secondaryInk = Color.White.copy(alpha = 0.68f),
        pillFill = Color.White.copy(alpha = 0.14f),
        topBarBg = Color(0xFF0E1113)
    )
}

private data class ArtistRelease(
    val name: String,
    val songs: List<SongEntity>,
    val year: Int,
    val albumId: Long,
    val customArt: String?
) {
    val isSingleOrEp: Boolean get() = songs.size <= 3
    val typeLabel: String
        get() = when {
            songs.size <= 1 -> "Single"
            songs.size <= 3 -> "EP"
            else -> "Album"
        }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    },
    onOpenAlbum: ((albumName: String, artistName: String, albumSongs: List<SongEntity>) -> Unit)? = null
) {
    @Suppress("UNUSED_VARIABLE")
    val appColors = LocalNothingColors.current
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current

    val palette = remember(artistName, dynamicColor) {
        buildArtistSurfacePalette(artistName, dynamicColor)
    }

    val listState = rememberLazyListState()
    var showTopMenu by remember { mutableStateOf(false) }
    var selectedRelease by remember { mutableStateOf<ArtistRelease?>(null) }
    var activeMenuSong by remember { mutableStateOf<SongEntity?>(null) }

    // Group releases strictly from real offline library data
    val allReleases = remember(songs, albumArtOverrides) {
        songs.groupBy { it.album.ifBlank { "Unknown Album" } }
            .map { (albumName, albumSongs) ->
                val sortedTracks = albumSongs.sortedWith(
                    compareBy<SongEntity> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                        .thenBy { it.title.lowercase() }
                )
                ArtistRelease(
                    name = albumName,
                    songs = sortedTracks,
                    year = sortedTracks.maxOfOrNull { it.year } ?: 0,
                    albumId = sortedTracks.firstOrNull()?.albumId ?: 0L,
                    customArt = albumArtOverrides[albumName]
                )
            }
            .sortedWith(compareByDescending<ArtistRelease> { it.year }.thenByDescending { it.songs.size })
    }

    val latestRelease = remember(allReleases) {
        allReleases.firstOrNull()
    }
    val albums = remember(allReleases) {
        allReleases.filter { !it.isSingleOrEp }
    }
    val singlesAndEps = remember(allReleases) {
        allReleases.filter { it.isSingleOrEp }
    }

    // Popular tracks: ranked by real local play count, then favorite status, then title
    val popularTracks = remember(songs) {
        songs.sortedWith(
            compareByDescending<SongEntity> { it.playCount }
                .thenByDescending { it.isFavorite }
                .thenBy { it.title.lowercase() }
        )
    }
    val popularPages = remember(popularTracks) {
        popularTracks.chunked(4)
    }
    val pagerState = rememberPagerState(pageCount = { popularPages.size.coerceAtLeast(1) })

    // Offline library summary stats
    val totalPlays = remember(songs) { songs.sumOf { it.playCount } }
    val totalMinutes = remember(songs) { (songs.sumOf { it.durationMs } / 60000L).coerceAtLeast(0L) }
    val heroArtModel = remember(artistImagePath, latestRelease, songs) {
        artistImagePath?.takeIf { it.isNotBlank() }
            ?: latestRelease?.customArt?.takeIf { it.isNotBlank() }
            ?: latestRelease?.albumId?.takeIf { it > 0L }?.let { "content://media/external/audio/albumart/$it" }
            ?: songs.firstOrNull()?.albumId?.takeIf { it > 0L }?.let { "content://media/external/audio/albumart/$it" }
    }

    // Collapse progress drives the sticky top bar transition and hero parallax
    val collapsePx = with(density) { 230.dp.toPx() }
    val collapseProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / collapsePx).coerceIn(0f, 1f)
        }
    }
    val heroParallaxY by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) -collapsePx * 0.45f
            else -listState.firstVisibleItemScrollOffset * 0.35f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        // Full-bleed Parallax Hero Artwork (fades out gently as user scrolls)
        if (heroArtModel != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp)
                    .graphicsLayer {
                        translationY = if (reducedMotion) 0f else heroParallaxY
                        alpha = (1f - collapseProgress * 0.95f).coerceIn(0f, 1f)
                    }
            ) {
                AsyncImage(
                    model = heroArtModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Top scrim for button readability + deep bottom fade into #0E1113 canvas
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.42f),
                                0.25f to Color.Black.copy(alpha = 0.08f),
                                0.56f to Color.Black.copy(alpha = 0.45f),
                                0.84f to palette.background.copy(alpha = 0.90f),
                                1.0f to palette.background
                            )
                        )
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to palette.cardSurface,
                            1.0f to palette.background
                        )
                    )
            )
        }

        // Main Scrollable Content
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 128.dp)
        ) {
            // 1. Hero Identity + Action Row
            item(key = "hero_identity") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 188.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = artistName,
                        fontSize = 33.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.primaryInk,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 37.sp,
                        modifier = Modifier.graphicsLayer {
                            alpha = (1f - collapseProgress * 1.4f).coerceIn(0f, 1f)
                        }
                    )

                    Spacer(Modifier.height(8.dp))

                    // Offline Stats Stack (matching video's clean centered stack)
                    if (totalPlays > 0) {
                        Text(
                            text = "$totalPlays local ${if (totalPlays == 1) "play" else "plays"}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.secondaryInk,
                            textAlign = TextAlign.Center
                        )
                    }
                    Text(
                        text = buildString {
                            append("${songs.size} ${if (songs.size == 1) "track" else "tracks"}")
                            append(" · ${allReleases.size} ${if (allReleases.size == 1) "release" else "releases"}")
                            if (totalMinutes > 0L) append(" · ${totalMinutes}m")
                        },
                        fontSize = 13.sp,
                        color = palette.secondaryInk.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(18.dp))

                    // 3-Element Centered Action Row: [Shuffle]  [  PLAY  ]  [Pin/Follow]
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Shuffle Circle
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(palette.pillFill)
                                .tactilePress { onShuffle() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = palette.primaryInk,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // Primary White Stadium Pill PLAY Button
                        Row(
                            modifier = Modifier
                                .height(50.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .tactilePress { onPlayAll() }
                                .padding(horizontal = 30.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color(0xFF111111),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "PLAY",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF111111),
                                letterSpacing = 0.8.sp
                            )
                        }

                        // Pin / Follow Circle
                        val pinBg = if (isPinned) palette.accent else palette.pillFill
                        val pinTint = if (isPinned) Color(0xFF0E1113) else palette.primaryInk
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(pinBg)
                                .tactilePress { onTogglePin() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Rounded.PersonAdd,
                                contentDescription = if (isPinned) "Unpin Artist" else "Pin Artist",
                                tint = pinTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }

            // 2. Latest Release Card (matching video's rounded dark-slate hero card)
            if (latestRelease != null) {
                item(key = "latest_release") {
                    Spacer(Modifier.height(22.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(palette.cardSurface, palette.cardSurface.copy(alpha = 0.78f))
                                )
                            )
                            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                            .clickable { if (onOpenAlbum != null) onOpenAlbum(latestRelease.name, artistName, latestRelease.songs) else selectedRelease = latestRelease }
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            MonochromeArtwork(
                                albumId = latestRelease.albumId,
                                customUri = latestRelease.customArt,
                                grayscale = grayscale,
                                seed = latestRelease.name.hashCode(),
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .size(92.dp)
                                    .shadow(8.dp, RoundedCornerShape(14.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NewReleases,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Latest release",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accent
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = latestRelease.name,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.primaryInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 23.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = buildString {
                                        append(latestRelease.typeLabel)
                                        if (latestRelease.year > 0) append(" · ${latestRelease.year}")
                                        else append(" · ${latestRelease.songs.size} ${if (latestRelease.songs.size == 1) "track" else "tracks"}")
                                    },
                                    fontSize = 12.sp,
                                    color = palette.secondaryInk
                                )
                            }
                        }
                    }
                }
            }

            // 3. Popular Tracks (4-row HorizontalPager with right-edge peek)
            if (popularTracks.isNotEmpty()) {
                item(key = "popular_header") {
                    Spacer(Modifier.height(26.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Popular tracks",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primaryInk
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(palette.accent.copy(alpha = 0.24f))
                                .tactilePress { onPlayAll() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play popular tracks",
                                tint = palette.primaryInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "popular_pager") {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = if (popularPages.size > 1) 42.dp else 16.dp
                        ),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { pageIdx ->
                        val pageSongs = popularPages[pageIdx]
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            pageSongs.forEachIndexed { localIdx, song ->
                                val rank = pageIdx * 4 + localIdx + 1
                                val isCurrent = song.id == currentSongId
                                val origIdx = songs.indexOf(song).coerceAtLeast(0)
                                ArtistPopularTrackRow(
                                    rank = rank,
                                    song = song,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && isPlaying,
                                    grayscale = grayscale,
                                    customArt = albumArtOverrides[song.album],
                                    palette = palette,
                                    onClick = { onSongClick(origIdx) },
                                    onMoreClick = { activeMenuSong = song }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Albums Horizontal Carousel
            if (albums.isNotEmpty()) {
                item(key = "albums_section") {
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = "Albums",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.primaryInk,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(albums, key = { "album_${it.name}" }) { release ->
                            ArtistReleaseCard(
                                release = release,
                                grayscale = grayscale,
                                palette = palette,
                                onClick = { if (onOpenAlbum != null) onOpenAlbum(release.name, artistName, release.songs) else selectedRelease = release }
                            )
                        }
                    }
                }
            }

            // 5. Singles & EPs Horizontal Carousel (matches video's peek below Albums)
            if (singlesAndEps.isNotEmpty()) {
                item(key = "singles_section") {
                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = "Singles and EPs",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.primaryInk,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(singlesAndEps, key = { "single_${it.name}" }) { release ->
                            ArtistReleaseCard(
                                release = release,
                                grayscale = grayscale,
                                palette = palette,
                                onClick = { if (onOpenAlbum != null) onOpenAlbum(release.name, artistName, release.songs) else selectedRelease = release }
                            )
                        }
                    }
                }
            }
        }

        // Sticky Collapsing Top Bar (transparent over hero → solid dark header with title on scroll)
        val headerBgAlpha = ((collapseProgress - 0.35f) / 0.45f).coerceIn(0f, 1f)
        val headerTitleAlpha = ((collapseProgress - 0.55f) / 0.35f).coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.topBarBg.copy(alpha = headerBgAlpha))
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.32f * (1f - headerBgAlpha)))
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = palette.primaryInk,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Text(
                    text = artistName,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            alpha = headerTitleAlpha
                            translationY = if (reducedMotion) 0f else (1f - headerTitleAlpha) * 14f
                        }
                )

                Box {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.32f * (1f - headerBgAlpha)))
                            .clickable { showTopMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            tint = palette.primaryInk,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showTopMenu,
                        onDismissRequest = { showTopMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("PLAY ALL", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showTopMenu = false; onPlayAll() }
                        )
                        DropdownMenuItem(
                            text = { Text("SHUFFLE", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                            onClick = { showTopMenu = false; onShuffle() }
                        )
                        songs.firstOrNull()?.let { firstSong ->
                            DropdownMenuItem(
                                text = { Text("START STATION", fontFamily = SpaceMonoFont, fontSize = 11.sp) },
                                onClick = { showTopMenu = false; onStartStation(firstSong) }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isPinned) "UNPIN ARTIST" else "PIN ARTIST",
                                    fontFamily = SpaceMonoFont,
                                    fontSize = 11.sp
                                )
                            },
                            onClick = { showTopMenu = false; onTogglePin() }
                        )
                    }
                }
            }
            if (headerBgAlpha > 0.92f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(Color.White.copy(alpha = 0.10f))
                )
            }
        }
    }

    // Track Overflow Action Sheet
    activeMenuSong?.let { song ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeMenuSong = null },
            sheetState = sheetState,
            containerColor = Color(0xFF171B1E),
            contentColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 14.dp)
                ) {
                    MonochromeArtwork(
                        albumId = song.albumId,
                        customUri = albumArtOverrides[song.album],
                        grayscale = grayscale,
                        seed = song.id.toInt(),
                        cornerRadius = 10.dp,
                        modifier = Modifier.size(48.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${song.album} · ${formatDuration(song.durationMs)}",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                ArtistActionSheetRow("Play next") { activeMenuSong = null; onPlayNext(song) }
                ArtistActionSheetRow("Add to queue") { activeMenuSong = null; onAddToQueue(song) }
                ArtistActionSheetRow(if (song.isFavorite) "Remove from favorites" else "Add to favorites") {
                    activeMenuSong = null; onToggleFavorite(song)
                }
                ArtistActionSheetRow("Add to playlist") { activeMenuSong = null; onAddToPlaylist(song) }
                ArtistActionSheetRow("Start station") { activeMenuSong = null; onStartStation(song) }
                ArtistActionSheetRow("Edit tags") { activeMenuSong = null; onEditTags(song) }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Release / Album Detail Sheet
    selectedRelease?.let { release ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedRelease = null },
            sheetState = sheetState,
            containerColor = Color(0xFF14181B),
            contentColor = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MonochromeArtwork(
                        albumId = release.albumId,
                        customUri = release.customArt,
                        grayscale = grayscale,
                        seed = release.name.hashCode(),
                        cornerRadius = 14.dp,
                        modifier = Modifier.size(72.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = release.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(release.typeLabel)
                                if (release.year > 0) append(" · ${release.year}")
                                append(" · ${release.songs.size} ${if (release.songs.size == 1) "track" else "tracks"}")
                            },
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable {
                                selectedRelease = null
                                onPlayAlbum(release.songs)
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play release",
                            tint = Color(0xFF111111),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "PLAY",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111111)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height((release.songs.size * 58).coerceAtMost(380).dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    itemsIndexed(release.songs, key = { _, s -> "rel_${s.id}" }) { idx, track ->
                        val isCurrent = track.id == currentSongId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) palette.activeTrackSurface else Color.Transparent)
                                .clickable {
                                    val origIdx = songs.indexOf(track).coerceAtLeast(0)
                                    selectedRelease = null
                                    onSongClick(origIdx)
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}",
                                fontSize = 13.sp,
                                color = if (isCurrent) palette.accent else Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.width(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    fontSize = 14.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatDuration(track.durationMs),
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.58f)
                                )
                            }
                            if (isCurrent && isPlaying) {
                                EqualizerBarsIndicator(color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistPopularTrackRow(
    rank: Int,
    song: SongEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    grayscale: Boolean,
    customArt: String?,
    palette: ArtistSurfacePalette,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val bgColor = if (isCurrent) palette.activeTrackSurface else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$rank",
            fontSize = 13.sp,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = if (isCurrent) palette.primaryInk else palette.secondaryInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(24.dp)
        )
        Spacer(Modifier.width(8.dp))
        MonochromeArtwork(
            albumId = song.albumId,
            customUri = customArt,
            grayscale = grayscale,
            seed = song.id.toInt(),
            cornerRadius = 8.dp,
            modifier = Modifier.size(46.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                color = palette.primaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildString {
                    if (song.playCount > 0) {
                        append("${song.playCount} ${if (song.playCount == 1) "play" else "plays"} · ")
                    }
                    append(formatDuration(song.durationMs))
                },
                fontSize = 12.sp,
                color = palette.secondaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (isCurrent) {
            EqualizerBarsIndicator(
                color = if (isPlaying) palette.primaryInk else palette.secondaryInk,
                isAnimating = isPlaying,
                modifier = Modifier
                    .clickable { onMoreClick() }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            )
        } else {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Track options",
                    tint = palette.secondaryInk.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ArtistReleaseCard(
    release: ArtistRelease,
    grayscale: Boolean,
    palette: ArtistSurfacePalette,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(160.dp)
            .tactilePress(onClick = onClick)
    ) {
        MonochromeArtwork(
            albumId = release.albumId,
            customUri = release.customArt,
            grayscale = grayscale,
            seed = release.name.hashCode(),
            cornerRadius = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .shadow(6.dp, RoundedCornerShape(14.dp))
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = release.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.primaryInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = buildString {
                if (release.year > 0) append("${release.year}")
                else append("${release.songs.size} ${if (release.songs.size == 1) "track" else "tracks"}")
            },
            fontSize = 12.sp,
            color = palette.secondaryInk,
            maxLines = 1
        )
    }
}

@Composable
private fun ArtistActionSheetRow(
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White
        )
    }
}

@Composable
private fun EqualizerBarsIndicator(
    color: Color,
    isAnimating: Boolean = true,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "artist_eq")
    val h1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            tween(420, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "eq1"
    )
    val h2 by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            tween(510, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "eq2"
    )
    val h3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            tween(380, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "eq3"
    )
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val bars = if (isAnimating) listOf(h1, h2, h3) else listOf(0.45f, 0.72f, 0.38f)
        bars.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(frac.coerceIn(0.2f, 1f))
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}
