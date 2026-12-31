package com.nothing.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.formatDuration
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.ui.theme.rememberAmbientAlbumColor
import com.nothing.music.ui.theme.tactilePress
import java.util.Calendar
import kotlin.random.Random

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
        val heroSong: SongEntity,
        val songs: List<SongEntity>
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
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val moodChips = remember {
        listOf("All", "Workout", "Feel good", "Energize", "On repeat", "Favorites", "Recent")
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

    // Build dynamic Hero Pager slides (Discover / On repeat / Artist / Pick a track)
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
                val lead = artistSongs.first()
                list.add(
                    PlayfulHeroSlide.ArtistSlide(
                        eyebrow = "Because you listen",
                        artistName = artistName,
                        heroSong = lead,
                        songs = artistSongs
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
    val animatedTint by animateColorAsState(
        targetValue = lerp(Color(0xFF141316), rawHeroTint, 0.42f),
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "playfulHeroTint"
    )

    // Build "Keep listening" mixed row (tracks + circular artist avatars)
    val keepListeningItems = remember(recent, filteredSongs, artistGroups) {
        val out = mutableListOf<PlayfulMixedItem>()
        val tracks = (recent + filteredSongs).distinctBy { it.id }.take(8)
        val artists = artistGroups.take(4)
        var ti = 0
        var ai = 0
        while (ti < tracks.size || ai < artists.size) {
            if (ti < tracks.size) {
                out.add(PlayfulMixedItem.SongItem(tracks[ti++]))
            }
            if (ai < artists.size && ti % 2 == 1) {
                val (name, list) = artists[ai++]
                out.add(PlayfulMixedItem.ArtistItem(name, list.first(), list.size))
            }
        }
        out
    }

    // Build up to 3 "Similar to <Artist>" rows
    val similarSections = remember(artistGroups, allSongs) {
        artistGroups.take(3).mapIndexed { idx, (anchorName, anchorSongs) ->
            val mixed = mutableListOf<PlayfulMixedItem>()
            // Other artists as circular avatars
            artistGroups
                .filter { it.key != anchorName }
                .drop(idx)
                .take(3)
                .forEach { (otherName, otherSongs) ->
                    mixed.add(PlayfulMixedItem.ArtistItem(otherName, otherSongs.first(), otherSongs.size))
                }
            // Related tracks as rounded-square cards
            (anchorSongs + allSongs.filter { it.genre.isNotBlank() && it.genre == anchorSongs.first().genre })
                .distinctBy { it.id }
                .take(5)
                .forEach { mixed.add(PlayfulMixedItem.SongItem(it)) }
            anchorName to mixed
        }
    }

    // Build "Song mixes" row
    val songMixes = remember(filteredSongs, mostPlayed) {
        (filteredSongs.shuffled(Random(2026)) + mostPlayed).distinctBy { it.id }.take(12)
    }

    val recapCoverSong = mostPlayed.firstOrNull() ?: currentSong ?: allSongs.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to animatedTint,
                    0.48f to lerp(Color(0xFF0E0D10), animatedTint, 0.28f),
                    1.0f to Color(0xFF0B0B0D)
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp)
        ) {
            // 1. Full-bleed Hero Pager with Greeting & Profile Header
            item(key = "playful_hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(410.dp)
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

                            Box(modifier = Modifier.fillMaxSize()) {
                                MonochromeArtwork(
                                    albumId = slideSong.albumId,
                                    customUri = null,
                                    grayscale = grayscale,
                                    seed = slideSong.id.toInt(),
                                    cornerRadius = 0.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                                // Smooth feathered bottom scrim matching video
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Black.copy(alpha = 0.44f),
                                                0.22f to Color.Transparent,
                                                0.52f to Color.Transparent,
                                                0.82f to lerp(Color(0xFF121114), slideTint, 0.40f).copy(alpha = 0.86f),
                                                1.0f to animatedTint
                                            )
                                        )
                                )
                                // Bottom-left hero copy + frosted pill CTA
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 22.dp)
                                ) {
                                    when (slide) {
                                        is PlayfulHeroSlide.TrackSlide -> {
                                            val isThisPlaying = currentSong?.id == slide.song.id && isPlaying
                                            Text(
                                                text = slide.eyebrow,
                                                fontSize = 12.sp,
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = slide.song.title,
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = slide.subtitle,
                                                fontSize = 13.sp,
                                                color = Color.White.copy(alpha = 0.74f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(12.dp))
                                            PlayfulHeroPillButton(
                                                label = if (isThisPlaying) "Pause" else "Play",
                                                icon = if (isThisPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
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
                                                fontSize = 12.sp,
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = slide.artistName,
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(12.dp))
                                            PlayfulHeroPillButton(
                                                label = "View",
                                                trailingChevron = true,
                                                onClick = {
                                                    vm.playSongs(slide.songs, 0)
                                                    onOpenNowPlaying()
                                                }
                                            )
                                        }
                                        is PlayfulHeroSlide.GachaSlide -> {
                                            Text(
                                                text = "Gacha",
                                                fontSize = 12.sp,
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "Pick a track",
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Spacer(Modifier.height(12.dp))
                                            PlayfulHeroPillButton(
                                                label = "Roll",
                                                icon = Icons.Default.Casino,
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
                            modifier = Modifier
                                .fillMaxSize()
                                .background(animatedTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Scan your library to start listening",
                                fontFamily = SpaceMonoFont,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }

                    // Top floating greeting bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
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
                            Text(
                                text = greeting,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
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

            // 2. Horizontal Mood Filter Chips Row
            item(key = "playful_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    moodChips.forEach { chip ->
                        val active = selectedMood == chip
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (active) Color.White.copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.08f)
                                )
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = if (active) 0.35f else 0.12f),
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { selectedMood = chip }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chip,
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
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.08f))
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
                            modifier = Modifier.size(48.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your $currentYear Recap is here!",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${totalMinutesListened}m listened",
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

            // 4. "Keep listening" Mixed Horizontal Carousel (Squares + Circles)
            if (keepListeningItems.isNotEmpty()) {
                item(key = "playful_keep_listening") {
                    Column(modifier = Modifier.padding(top = 18.dp)) {
                        Text(
                            text = "Keep listening",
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
                                            onClick = {
                                                val artistSongs = allSongs.filter { it.artist == item.name }
                                                if (artistSongs.isNotEmpty()) vm.playSongs(artistSongs, 0)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // NOTE: The "MUSIC TO RING IN THE NEW YEAR! / Year end bangers" stacked card section
            // from the user's excluded photo is intentionally omitted.

            // 5. "Similar to <Artist>" Mixed Horizontal Carousels
            similarSections.forEachIndexed { sIdx, (artistName, items) ->
                item(key = "playful_similar_$sIdx") {
                    Column(modifier = Modifier.padding(top = 24.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Similar to",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                                Text(
                                    text = artistName,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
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
                                            onClick = {
                                                val artistSongs = allSongs.filter { it.artist == item.name }
                                                if (artistSongs.isNotEmpty()) vm.playSongs(artistSongs, 0)
                                            }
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
                                    sizeDp = 156,
                                    subtitle = song.artist,
                                    onClick = { vm.playSongs(songMixes, idx) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayfulHeroPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    trailingChevron: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(Color.White.copy(alpha = 0.86f))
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
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                if (isCurrent) {
                    PlayfulMiniEqualizer(isPlaying = isPlaying)
                } else {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.65f),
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
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showCountSubtitle) {
            Text(
                text = "$count ${if (count == 1) "song" else "songs"}",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlayfulMiniEqualizer(isPlaying: Boolean) {
    val t = rememberInfiniteTransition(label = "playfulEq")
    val b1 by t.animateFloat(0.25f, 1.0f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "yb1")
    val b2 by t.animateFloat(0.85f, 0.30f, infiniteRepeatable(tween(360), RepeatMode.Reverse), label = "yb2")
    val b3 by t.animateFloat(0.35f, 0.92f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "yb3")

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(14.dp)
    ) {
        listOf(if (isPlaying) b1 else 0.4f, if (isPlaying) b2 else 0.7f, if (isPlaying) b3 else 0.5f).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((14f * frac).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Color.White)
            )
        }
    }
}
