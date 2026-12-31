package com.nothing.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.rememberAmbientAlbumColor
import com.nothing.music.ui.theme.tactilePress
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.abs
import kotlin.random.Random

private val PlayfulFont = FontFamily.SansSerif

private sealed class PlayfulHeroSlide {
    data class TrackSlide(
        val eyebrow: String,
        val song: SongEntity,
        val queue: List<SongEntity>,
        val subtitle: String
    ) : PlayfulHeroSlide()

    data class ArtistSlide(
        val eyebrow: String,
        val artistName: String,
        val heroSong: SongEntity
    ) : PlayfulHeroSlide()

    data class GachaSlide(
        val heroSong: SongEntity
    ) : PlayfulHeroSlide()
}

private sealed class PlayfulMixedItem {
    data class SongItem(val song: SongEntity) : PlayfulMixedItem()
    data class ArtistItem(val name: String, val coverSong: SongEntity, val count: Int) : PlayfulMixedItem()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayfulHomeView(
    vm: MainViewModel,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenBeta: () -> Unit
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val currentSong by vm.currentSongFlow.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlayingFlow.collectAsStateWithLifecycle()
    val recent by vm.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by vm.mostPlayed.collectAsStateWithLifecycle()
    val recentlyAdded by vm.recentlyAdded.collectAsStateWithLifecycle()
    val allSongs by vm.allSongs.collectAsStateWithLifecycle()

    val grayscale = settings.grayscaleArtwork

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    var showGreetingText by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1800L)
        showGreetingText = true
    }

    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val moodChips = remember {
        listOf("Workout", "Feel good", "Energize", "On repeat", "Favorites", "Recent", "All")
    }
    var selectedMood by remember { mutableStateOf("All") }
    var showRecapBanner by remember { mutableStateOf(true) }

    val filteredSongs = remember(selectedMood, allSongs, recent, mostPlayed) {
        when (selectedMood) {
            "On repeat" -> mostPlayed.ifEmpty { allSongs }
            "Favorites" -> allSongs.filter { it.isFavorite }.ifEmpty { allSongs }
            "Recent" -> recent.ifEmpty { allSongs }
            "Workout", "Energize" -> allSongs.sortedByDescending { it.playCount }.ifEmpty { allSongs }
            "Feel good" -> allSongs.shuffled(Random(selectedMood.hashCode())).ifEmpty { allSongs }
            else -> allSongs
        }
    }

    val totalMinutesListened = remember(allSongs) {
        val ms = allSongs.sumOf { it.durationMs * it.playCount.coerceAtLeast(if (it.lastPlayedAt > 0L) 1 else 0) }
        (ms / 60_000L).coerceAtLeast(1L)
    }

    val artistGroups = remember(allSongs) {
        allSongs
            .filter { it.artist.isNotBlank() }
            .groupBy { it.artist }
            .entries
            .sortedByDescending { (_, list) -> list.sumOf { it.playCount } * 10 + list.size }
    }

    // Build dynamic Hero Pager slides
    val heroSlides = remember(filteredSongs, mostPlayed, recentlyAdded, artistGroups) {
        val list = mutableListOf<PlayfulHeroSlide>()
        val source = filteredSongs.ifEmpty { allSongs }
        if (source.isNotEmpty()) {
            val discoverSong = recentlyAdded.firstOrNull() ?: source.first()
            list.add(
                PlayfulHeroSlide.TrackSlide(
                    eyebrow = "Discover",
                    song = discoverSong,
                    queue = source,
                    subtitle = discoverSong.artist
                )
            )
            val repeatSong = mostPlayed.firstOrNull() ?: source.getOrElse(1) { source.first() }
            list.add(
                PlayfulHeroSlide.TrackSlide(
                    eyebrow = "On repeat",
                    song = repeatSong,
                    queue = mostPlayed.ifEmpty { source },
                    subtitle = "${repeatSong.artist}${if (repeatSong.playCount > 0) " • ${repeatSong.playCount} plays" else ""}"
                )
            )
            artistGroups.take(2).forEach { (artistName, artistSongs) ->
                list.add(
                    PlayfulHeroSlide.ArtistSlide(
                        eyebrow = "Because you listen",
                        artistName = artistName,
                        heroSong = artistSongs.first()
                    )
                )
            }
            list.add(PlayfulHeroSlide.GachaSlide(heroSong = source.last()))
        }
        list
    }

    val pagerState = rememberPagerState(pageCount = { heroSlides.size.coerceAtLeast(1) })
    val activeHeroSong = when (val slide = heroSlides.getOrNull(pagerState.currentPage)) {
        is PlayfulHeroSlide.TrackSlide -> slide.song
        is PlayfulHeroSlide.ArtistSlide -> slide.heroSong
        is PlayfulHeroSlide.GachaSlide -> slide.heroSong
        null -> allSongs.firstOrNull()
    }
    val rawHeroTint = rememberAmbientAlbumColor(
        albumId = activeHeroSong?.albumId ?: 0L,
        seedText = activeHeroSong?.artist ?: "Playful"
    )
    val topAmbientTint by animateColorAsState(
        targetValue = lerp(Color(0xFF141216), rawHeroTint, 0.50f),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "playfulTopTint"
    )
    val midAmbientTint by animateColorAsState(
        targetValue = lerp(Color(0xFF0E0D10), rawHeroTint, 0.24f),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "playfulMidTint"
    )
    val ctaPillTint by animateColorAsState(
        targetValue = lerp(Color.White, rawHeroTint, 0.26f),
        animationSpec = tween(480, easing = FastOutSlowInEasing),
        label = "playfulCtaTint"
    )

    // Deduplicated rows: track used artists and song IDs so covers don't repeat vertically
    val keepListeningItems = remember(recent, filteredSongs, artistGroups) {
        val out = mutableListOf<PlayfulMixedItem>()
        val tracks = (recent + filteredSongs).distinctBy { it.id }.take(6)
        val artists = artistGroups.take(3)
        var ti = 0
        var ai = 0
        while (ti < tracks.size || ai < artists.size) {
            if (ti < tracks.size) out.add(PlayfulMixedItem.SongItem(tracks[ti++]))
            if (ai < artists.size && ti % 2 == 1) {
                val (name, list) = artists[ai++]
                out.add(PlayfulMixedItem.ArtistItem(name, list.first(), list.size))
            }
        }
        out
    }

    val similarSections = remember(artistGroups, allSongs, keepListeningItems) {
        val usedArtists = keepListeningItems.filterIsInstance<PlayfulMixedItem.ArtistItem>().map { it.name }.toMutableSet()
        val usedSongIds = keepListeningItems.filterIsInstance<PlayfulMixedItem.SongItem>().map { it.song.id }.toMutableSet()

        artistGroups.take(3).map { (anchorName, anchorSongs) ->
            val mixed = mutableListOf<PlayfulMixedItem>()

            // Pick fresh artists not shown in the rows immediately above when available
            val freshArtists = artistGroups.filter { it.key != anchorName && it.key !in usedArtists }.take(3)
            val artistPool = if (freshArtists.isNotEmpty()) freshArtists
            else artistGroups.filter { it.key != anchorName }.take(2)
            artistPool.forEach { (otherName, otherSongs) ->
                usedArtists.add(otherName)
                mixed.add(PlayfulMixedItem.ArtistItem(otherName, otherSongs.first(), otherSongs.size))
            }

            // Pick fresh songs not already shown above when available
            val anchorGenre = anchorSongs.firstOrNull()?.genre.orEmpty()
            val candidateSongs = (anchorSongs + allSongs.filter { anchorGenre.isNotBlank() && it.genre == anchorGenre })
                .distinctBy { it.id }
            val freshSongs = candidateSongs.filter { it.id !in usedSongIds }.take(5)
            val finalSongs = if (freshSongs.size >= 2) freshSongs else candidateSongs.take(5)
            finalSongs.forEach {
                usedSongIds.add(it.id)
                mixed.add(PlayfulMixedItem.SongItem(it))
            }

            anchorName to mixed
        }
    }

    val songMixes = remember(filteredSongs, mostPlayed) {
        (filteredSongs.shuffled(Random(2026)) + mostPlayed).distinctBy { it.id }.take(12)
    }

    val recapCoverSong = mostPlayed.firstOrNull() ?: currentSong ?: allSongs.firstOrNull()

    val listState = rememberLazyListState()
    val headerScrollAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 260f).coerceIn(0f, 1f)
        }
    }
    val smoothHeaderAlpha by animateFloatAsState(
        targetValue = headerScrollAlpha,
        animationSpec = tween(180),
        label = "playfulHeaderAlpha"
    )

    // Single uninterrupted ambient background gradient flowing from top behind hero all the way down
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to topAmbientTint,
                    0.38f to midAmbientTint,
                    0.75f to Color(0xFF0C0C0E),
                    1.0f to Color(0xFF09090B)
                )
            )
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 172.dp)
        ) {
            // 1. Full-bleed Seamless Fading Hero Pager
            item(key = "playful_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(430.dp)
                ) {
                    if (heroSlides.isNotEmpty()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val slide = heroSlides[page]
                            val slideSong = when (slide) {
                                is PlayfulHeroSlide.TrackSlide -> slide.song
                                is PlayfulHeroSlide.ArtistSlide -> slide.heroSong
                                is PlayfulHeroSlide.GachaSlide -> slide.heroSong
                            }
                            val slideTint = rememberAmbientAlbumColor(slideSong.albumId, slideSong.artist)
                            val slidePillTint = remember(slideTint) { lerp(Color.White, slideTint, 0.24f) }

                            val pageOffset = (
                                (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            ).coerceIn(-1f, 1f)
                            val zoomScale = 1f + abs(pageOffset) * 0.06f

                            Box(modifier = Modifier.fillMaxSize()) {
                                if (slide is PlayfulHeroSlide.GachaSlide) {
                                    // Custom playful split Gacha graphic composition (tilted artwork tile + Roll pill)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                compositingStrategy = CompositingStrategy.Offscreen
                                            }
                                            .drawWithContent {
                                                drawContent()
                                                drawRect(
                                                    brush = Brush.verticalGradient(
                                                        0.0f to Color.Black,
                                                        0.52f to Color.Black,
                                                        0.82f to Color.Black.copy(alpha = 0.35f),
                                                        1.0f to Color.Transparent
                                                    ),
                                                    blendMode = BlendMode.DstIn
                                                )
                                            }
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        lerp(Color(0xFF1F1C28), slideTint, 0.45f),
                                                        Color(0xFF131218)
                                                    )
                                                )
                                            )
                                    ) {
                                        // Soft pastel Play triangle watermark behind tilted tile
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = slidePillTint.copy(alpha = 0.28f),
                                            modifier = Modifier
                                                .size(210.dp)
                                                .align(Alignment.CenterStart)
                                                .padding(start = 16.dp, top = 28.dp)
                                                .rotate(-12f)
                                        )
                                        // Tilted rounded cover card peeking from upper-right
                                        Box(
                                            modifier = Modifier
                                                .size(196.dp)
                                                .align(Alignment.CenterEnd)
                                                .padding(end = 10.dp, top = 36.dp)
                                                .rotate(9f)
                                                .clip(RoundedCornerShape(26.dp))
                                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
                                        ) {
                                            MonochromeArtwork(
                                                albumId = slideSong.albumId,
                                                customUri = null,
                                                grayscale = grayscale,
                                                seed = slideSong.id.toInt(),
                                                cornerRadius = 26.dp,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                } else {
                                    // Artwork fades smoothly to transparent via DstIn mask (zero seam!)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                scaleX = zoomScale
                                                scaleY = zoomScale
                                                translationX = -pageOffset * 36f
                                                compositingStrategy = CompositingStrategy.Offscreen
                                            }
                                            .drawWithContent {
                                                drawContent()
                                                drawRect(
                                                    brush = Brush.verticalGradient(
                                                        0.0f to Color.Black,
                                                        0.42f to Color.Black,
                                                        0.66f to Color.Black.copy(alpha = 0.72f),
                                                        0.84f to Color.Black.copy(alpha = 0.25f),
                                                        0.96f to Color.Black.copy(alpha = 0.04f),
                                                        1.0f to Color.Transparent
                                                    ),
                                                    blendMode = BlendMode.DstIn
                                                )
                                            }
                                    ) {
                                        MonochromeArtwork(
                                            albumId = slideSong.albumId,
                                            customUri = null,
                                            grayscale = grayscale,
                                            seed = slideSong.id.toInt(),
                                            cornerRadius = 0.dp,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                // Gentle top vignette for crisp greeting legibility
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .align(Alignment.TopCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Black.copy(alpha = 0.45f),
                                                1.0f to Color.Transparent
                                            )
                                        )
                                )

                                // Hero bottom-left copy + artwork-tinted pill CTA
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 18.dp)
                                ) {
                                    when (slide) {
                                        is PlayfulHeroSlide.TrackSlide -> {
                                            val isThisPlaying = currentSong?.id == slide.song.id && isPlaying
                                            Text(
                                                text = slide.eyebrow,
                                                fontFamily = PlayfulFont,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White.copy(alpha = 0.80f)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = slide.song.title,
                                                fontFamily = PlayfulFont,
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = slide.subtitle,
                                                fontFamily = PlayfulFont,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Normal,
                                                color = Color.White.copy(alpha = 0.76f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.clickable {
                                                    if (slide.song.artist.isNotBlank()) {
                                                        onOpenArtist(slide.song.artist)
                                                    }
                                                }
                                            )
                                            Spacer(Modifier.height(14.dp))
                                            PlayfulHeroPillButton(
                                                label = if (isThisPlaying) "Pause" else "Play",
                                                icon = if (isThisPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                containerColor = slidePillTint,
                                                onClick = {
                                                    if (currentSong?.id == slide.song.id) vm.togglePlayPause()
                                                    else {
                                                        val startIdx = slide.queue.indexOfFirst { it.id == slide.song.id }.coerceAtLeast(0)
                                                        vm.playSongs(slide.queue, startIdx)
                                                    }
                                                }
                                            )
                                        }
                                        is PlayfulHeroSlide.ArtistSlide -> {
                                            Text(
                                                text = slide.eyebrow,
                                                fontFamily = PlayfulFont,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White.copy(alpha = 0.80f)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = slide.artistName,
                                                fontFamily = PlayfulFont,
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(14.dp))
                                            PlayfulHeroPillButton(
                                                label = "View",
                                                trailingChevron = true,
                                                containerColor = slidePillTint,
                                                onClick = { onOpenArtist(slide.artistName) }
                                            )
                                        }
                                        is PlayfulHeroSlide.GachaSlide -> {
                                            Text(
                                                text = "Gacha",
                                                fontFamily = PlayfulFont,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White.copy(alpha = 0.80f)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "Pick a track",
                                                fontFamily = PlayfulFont,
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Spacer(Modifier.height(14.dp))
                                            PlayfulHeroPillButton(
                                                label = "Roll",
                                                icon = Icons.Default.Casino,
                                                containerColor = ctaPillTint,
                                                onClick = {
                                                    if (allSongs.isNotEmpty()) {
                                                        val idx = Random.nextInt(allSongs.size)
                                                        vm.playSongs(allSongs, idx)
                                                        onOpenNowPlaying()
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Scan your library to start listening",
                                fontFamily = PlayfulFont,
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }

            // 2. Sleek Mood Filter Chips Row
            item(key = "playful_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    moodChips.forEach { chip ->
                        val active = selectedMood == chip
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .background(
                                    if (active) Color.White.copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.09f)
                                )
                                .border(
                                    0.75.dp,
                                    Color.White.copy(alpha = if (active) 0.34f else 0.12f),
                                    RoundedCornerShape(17.dp)
                                )
                                .clickable { selectedMood = chip }
                                .padding(horizontal = 15.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chip,
                                fontFamily = PlayfulFont,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // 3. Compact Dismissible Recap Banner Card
            item(key = "playful_recap") {
                AnimatedVisibility(
                    visible = showRecapBanner && allSongs.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.09f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                            .tactilePress(pressedScale = 0.98f) { onOpenStats() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MonochromeArtwork(
                            albumId = recapCoverSong?.albumId ?: 0L,
                            customUri = null,
                            grayscale = grayscale,
                            seed = (recapCoverSong?.id ?: 0L).toInt(),
                            cornerRadius = 12.dp,
                            modifier = Modifier.size(46.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your $currentYear Recap is here!",
                                fontFamily = PlayfulFont,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${totalMinutesListened}m listened",
                                fontFamily = PlayfulFont,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                        IconButton(
                            onClick = { showRecapBanner = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 4. "Keep listening" Mixed Horizontal Carousel
            if (keepListeningItems.isNotEmpty()) {
                item(key = "playful_keep_listening") {
                    Column(modifier = Modifier.padding(top = 18.dp)) {
                        Text(
                            text = "Keep listening",
                            fontFamily = PlayfulFont,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(keepListeningItems) { _, item ->
                                when (item) {
                                    is PlayfulMixedItem.SongItem -> {
                                        val isCurrent = currentSong?.id == item.song.id
                                        PlayfulSquareTrackCard(
                                            song = item.song,
                                            grayscale = grayscale,
                                            isCurrent = isCurrent,
                                            isPlaying = isCurrent && isPlaying,
                                            subtitle = "${item.song.artist} • ${formatDuration(item.song.durationMs)}",
                                            onClick = {
                                                val list = filteredSongs.ifEmpty { allSongs }
                                                val idx = list.indexOfFirst { it.id == item.song.id }.coerceAtLeast(0)
                                                vm.playSongs(list, idx)
                                            }
                                        )
                                    }
                                    is PlayfulMixedItem.ArtistItem -> {
                                        PlayfulCircleArtistCard(
                                            name = item.name,
                                            coverSong = item.coverSong,
                                            count = item.count,
                                            grayscale = grayscale,
                                            onClick = { onOpenArtist(item.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Deduplicated "Similar to <Artist>" Mixed Horizontal Carousels
            similarSections.forEachIndexed { sIdx, (artistName, items) ->
                item(key = "playful_similar_$sIdx") {
                    Column(modifier = Modifier.padding(top = 24.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenArtist(artistName) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Similar to",
                                    fontFamily = PlayfulFont,
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                                Text(
                                    text = artistName,
                                    fontFamily = PlayfulFont,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open artist",
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(items) { _, item ->
                                when (item) {
                                    is PlayfulMixedItem.ArtistItem -> {
                                        PlayfulCircleArtistCard(
                                            name = item.name,
                                            coverSong = item.coverSong,
                                            count = item.count,
                                            grayscale = grayscale,
                                            showCountSubtitle = false,
                                            onClick = { onOpenArtist(item.name) }
                                        )
                                    }
                                    is PlayfulMixedItem.SongItem -> {
                                        val isCurrent = currentSong?.id == item.song.id
                                        PlayfulSquareTrackCard(
                                            song = item.song,
                                            grayscale = grayscale,
                                            isCurrent = isCurrent,
                                            isPlaying = isCurrent && isPlaying,
                                            subtitle = if (item.song.playCount > 0) "${item.song.playCount} plays" else item.song.artist,
                                            onClick = {
                                                val list = allSongs
                                                val idx = list.indexOfFirst { it.id == item.song.id }.coerceAtLeast(0)
                                                vm.playSongs(list, idx)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. "Song mixes" Horizontal Carousel
            if (songMixes.isNotEmpty()) {
                item(key = "playful_song_mixes") {
                    Column(modifier = Modifier.padding(top = 24.dp)) {
                        Text(
                            text = "Song mixes",
                            fontFamily = PlayfulFont,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(songMixes) { idx, song ->
                                val isCurrent = currentSong?.id == song.id
                                PlayfulSquareTrackCard(
                                    song = song,
                                    grayscale = grayscale,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && isPlaying,
                                    sizeDp = 152,
                                    subtitle = song.artist,
                                    onClick = { vm.playSongs(songMixes, idx) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sticky Top Greeting Bar: starts as "♪ Monotone", crossfades to "♪ Good afternoon",
        // and fades in a soft translucent backdrop as you scroll!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(topAmbientTint.copy(alpha = smoothHeaderAlpha * 0.88f))
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    AnimatedContent(
                        targetState = if (showGreetingText) greeting else "Monotone",
                        transitionSpec = {
                            (fadeIn(tween(420)) + slideInVertically { it / 3 }) togetherWith
                                (fadeOut(tween(320)) + slideOutVertically { -it / 3 })
                        },
                        label = "playfulHeaderTitle"
                    ) { titleText ->
                        Text(
                            text = titleText,
                            fontFamily = PlayfulFont,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = "Settings",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayfulHeroPillButton(
    label: String,
    icon: ImageVector? = null,
    trailingChevron: Boolean = false,
    containerColor: Color = Color.White.copy(alpha = 0.88f),
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(containerColor.copy(alpha = 0.92f))
            .tactilePress(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF121216),
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = label,
            fontFamily = PlayfulFont,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF121216)
        )
        if (trailingChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF121216),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PlayfulSquareTrackCard(
    song: SongEntity,
    grayscale: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    subtitle: String,
    sizeDp: Int = 140,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(sizeDp.dp)
            .tactilePress(pressedScale = 0.95f, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            MonochromeArtwork(
                albumId = song.albumId,
                customUri = null,
                grayscale = grayscale,
                seed = song.id.toInt(),
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrent) {
                // Full-card dark translucent scrim behind dancing white equalizer
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.50f)),
                    contentAlignment = Alignment.Center
                ) {
                    PlayfulMiniEqualizer(isPlaying = isPlaying)
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.44f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            fontFamily = PlayfulFont,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            fontFamily = PlayfulFont,
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.66f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlayfulCircleArtistCard(
    name: String,
    coverSong: SongEntity,
    count: Int,
    grayscale: Boolean,
    showCountSubtitle: Boolean = true,
    sizeDp: Int = 140,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(sizeDp.dp)
            .tactilePress(pressedScale = 0.95f, onClick = onClick)
    ) {
        MonochromeArtwork(
            albumId = coverSong.albumId,
            customUri = null,
            grayscale = grayscale,
            seed = coverSong.id.toInt(),
            cornerRadius = (sizeDp / 2).dp,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = name,
            fontFamily = PlayfulFont,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showCountSubtitle) {
            Text(
                text = "$count ${if (count == 1) "song" else "songs"}",
                fontFamily = PlayfulFont,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.66f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayfulMiniEqualizer(isPlaying: Boolean) {
    val t = rememberInfiniteTransition(label = "playfulEq")
    val b1 by t.animateFloat(0.25f, 1.0f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "pb1")
    val b2 by t.animateFloat(0.85f, 0.30f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "pb2")
    val b3 by t.animateFloat(0.35f, 0.92f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "pb3")

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(18.dp)
    ) {
        listOf(if (isPlaying) b1 else 0.4f, if (isPlaying) b2 else 0.7f, if (isPlaying) b3 else 0.5f).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height((18f * frac).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White)
            )
        }
    }
}
