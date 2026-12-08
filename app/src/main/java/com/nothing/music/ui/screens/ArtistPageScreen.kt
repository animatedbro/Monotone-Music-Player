package com.nothing.music.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.NothingOutlinedCard
import com.nothing.music.ui.components.springBounceClickable
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@Composable
fun ArtistPageScreen(
    artistName: String,
    songs: List<SongEntity>,
    currentSongId: Long?,
    isPlaying: Boolean,
    grayscale: Boolean,
    isPinned: Boolean,
    artistImagePath: String? = null,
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
    onEditTags: (SongEntity) -> Unit
) {
    val colors = LocalNothingColors.current
    val featuredSong = remember(songs) {
        songs.maxByOrNull { it.playCount * 10 + (if (it.isFavorite) 25 else 0) } ?: songs.firstOrNull()
    }
    val albums = remember(songs) { songs.groupBy { it.album }.entries.toList() }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()
        LazyColumn(contentPadding = PaddingValues(bottom = 160.dp)) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                    }
                    Text("ARTIST // PROFILE", fontFamily = SpaceMonoFont, fontSize = 10.sp, letterSpacing = 1.4.sp, color = colors.textSecondary)
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = "Pin Artist",
                            tint = if (isPinned) colors.textPrimary else colors.textMuted
                        )
                    }
                }
            }

            // Custom Dot-Matrix Artist Monogram Logo + Name
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val initials = artistName.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension * 0.42f
                            for (i in 0 until 16) {
                                val a = (i / 16.0) * 2.0 * Math.PI
                                drawCircle(
                                    color = colors.border,
                                    radius = 1.5.dp.toPx(),
                                    center = Offset(
                                        size.width / 2f + (r * kotlin.math.cos(a)).toFloat(),
                                        size.height / 2f + (r * kotlin.math.sin(a)).toFloat()
                                    )
                                )
                            }
                        }
                        if (!artistImagePath.isNullOrBlank()) {
                            MonochromeArtwork(
                                albumId = 0L,
                                customUri = artistImagePath,
                                grayscale = grayscale,
                                thumbnailSizePx = 240,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 46.dp
                            )
                        } else {
                            Text(initials.ifBlank { "A" }, fontFamily = DotMatrixFont, fontSize = 28.sp, color = colors.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        artistName,
                        fontFamily = DotMatrixFont,
                        fontSize = 26.sp,
                        color = colors.textPrimary,
                        maxLines = 2
                    )
                    Text(
                        "${songs.size} TRACKS · ${albums.size} ALBUMS",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.invertedBg)
                                .springBounceClickable(onClick = onPlayAll)
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = colors.invertedText, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PLAY", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.invertedText)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                .springBounceClickable(onClick = onShuffle)
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SHUFFLE", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.textPrimary)
                        }
                        if (featuredSong != null) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .springBounceClickable { onStartStation(featuredSong) }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Radio, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("STATION", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.textPrimary)
                            }
                        }
                    }
                }
            }

            // Curated Featured Card
            if (featuredSong != null) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "FEATURED RELEASE",
                        fontFamily = SpaceMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    NothingOutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        onClick = { onSongClick(songs.indexOf(featuredSong).coerceAtLeast(0)) }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            MonochromeArtwork(
                                albumId = featuredSong.albumId,
                                grayscale = grayscale,
                                thumbnailSizePx = 180,
                                modifier = Modifier.size(64.dp),
                                cornerRadius = 12.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("TOP PICK", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = colors.textMuted)
                                Text(featuredSong.title, fontFamily = DotMatrixFont, fontSize = 17.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(featuredSong.album, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textSecondary, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Albums Row
            if (albums.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "ALBUMS",
                        fontFamily = SpaceMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(albums) { (albumName, albumSongs) ->
                            Column(
                                modifier = Modifier
                                    .width(116.dp)
                                    .clickable {
                                        val firstIdx = songs.indexOf(albumSongs.first()).coerceAtLeast(0)
                                        onSongClick(firstIdx)
                                    }
                            ) {
                                MonochromeArtwork(
                                    albumId = albumSongs.first().albumId,
                                    grayscale = grayscale,
                                    thumbnailSizePx = 180,
                                    modifier = Modifier.size(116.dp),
                                    cornerRadius = 12.dp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(albumName, fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${albumSongs.size} TRACKS", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = colors.textSecondary)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    NothingHairlineDivider()
                }
            }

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
