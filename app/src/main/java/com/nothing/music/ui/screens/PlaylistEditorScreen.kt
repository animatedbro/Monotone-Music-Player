package com.nothing.music.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.NothingRed
import com.nothing.music.ui.theme.SpaceMonoFont

private enum class PlaylistCoverMode(val label: String, val icon: ImageVector) {
    AUTOMATIC("Automatic", Icons.Default.AutoAwesome),
    MOSAIC("Mosaic", Icons.Default.GridView),
    SPOTLIGHT("Spotlight", Icons.Default.TrackChanges),
    SIGNAL("Signal", Icons.Default.Radar),
    ARTWORK("Artwork", Icons.Default.Image),
    PHOTO("Photo", Icons.Default.PhotoLibrary)
}

@Composable
fun PlaylistEditorScreen(
    allSongs: List<SongEntity>,
    grayscale: Boolean,
    initialName: String = "",
    initialSongs: List<SongEntity> = emptyList(),
    initialCoverUri: String? = null,
    isEditingExisting: Boolean = false,
    onSave: (name: String, coverUri: String?, songs: List<SongEntity>) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalNothingColors.current
    var name by remember { mutableStateOf(initialName) }
    var coverMode by remember {
        mutableStateOf(
            when {
                !initialCoverUri.isNullOrBlank() && initialCoverUri.startsWith("content://media/external/audio/albumart/") -> PlaylistCoverMode.ARTWORK
                !initialCoverUri.isNullOrBlank() -> PlaylistCoverMode.PHOTO
                else -> PlaylistCoverMode.AUTOMATIC
            }
        )
    }
    var customPhotoUri by remember { mutableStateOf(initialCoverUri) }
    var selectedArtworkAlbumId by remember {
        mutableStateOf<Long?>(initialSongs.firstOrNull()?.albumId)
    }
    val selectedSongs = remember { mutableStateListOf<SongEntity>().apply { addAll(initialSongs) } }
    var showAddSongs by remember { mutableStateOf(false) }
    var isSaved by remember { mutableStateOf(isEditingExisting) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            customPhotoUri = uri.toString()
            coverMode = PlaylistCoverMode.PHOTO
            isSaved = false
        }
    }

    val canSave = name.isNotBlank()
    val totalMinutes = remember(selectedSongs.size, selectedSongs.toList()) {
        (selectedSongs.sumOf { it.durationMs } / 60_000L).toInt()
    }
    val artistCount = remember(selectedSongs.size, selectedSongs.toList()) {
        selectedSongs.map { it.artist.trim().lowercase() }.filter { it.isNotBlank() }.distinct().size
    }
    val metaLine = if (selectedSongs.isEmpty()) {
        "0 tracks"
    } else {
        "${selectedSongs.size} ${if (selectedSongs.size == 1) "track" else "tracks"} · $totalMinutes min · $artistCount ${if (artistCount == 1) "artist" else "artists"}"
    }

    val statusText = when {
        name.isBlank() -> "Give it a name to save"
        isSaved -> "All changes saved"
        else -> "Unsaved changes"
    }

    val resolveCoverUri: () -> String? = {
        when (coverMode) {
            PlaylistCoverMode.PHOTO -> customPhotoUri
            PlaylistCoverMode.ARTWORK -> {
                val aid = selectedArtworkAlbumId ?: selectedSongs.firstOrNull()?.albumId
                if (aid != null && aid > 0L) "content://media/external/audio/albumart/$aid" else null
            }
            else -> null
        }
    }

    val distinctAlbumIds = remember(selectedSongs.size, selectedSongs.toList()) {
        selectedSongs.map { it.albumId }.filter { it > 0L }.distinct()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Main Editor Screen
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceElevated)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    if (isSaved || isEditingExisting) "Edit playlist" else "New playlist",
                    fontFamily = DotMatrixFont,
                    fontSize = 22.sp,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                val saveBg by animateColorAsState(
                    targetValue = if (canSave && !isSaved) colors.invertedBg else colors.surfaceElevated,
                    animationSpec = tween(220),
                    label = "saveBtnBg"
                )
                val saveFg by animateColorAsState(
                    targetValue = if (canSave && !isSaved) colors.invertedText else colors.textMuted,
                    animationSpec = tween(220),
                    label = "saveBtnFg"
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(saveBg)
                        .clickable(enabled = canSave) {
                            onSave(name.trim(), resolveCoverUri(), selectedSongs.toList())
                            isSaved = true
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Save",
                        fontFamily = SpaceMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = saveFg
                    )
                }
            }

            val scrollState = rememberScrollState()
            var draggingIdx by remember { mutableIntStateOf(-1) }
            var dragY by remember { mutableFloatStateOf(0f) }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(6.dp))

                // Centered Live Cover Preview
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = Triple(coverMode, selectedArtworkAlbumId ?: distinctAlbumIds.firstOrNull() ?: 0L, customPhotoUri),
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220))) togetherWith
                                (fadeOut(tween(150)) + scaleOut(targetScale = 0.96f, animationSpec = tween(150)))
                        },
                        label = "coverPreview"
                    ) { (mode, heroAlbumId, photoUri) ->
                        PlaylistCoverPreview(
                            mode = mode,
                            playlistName = name.ifBlank { "Untitled" },
                            albumIds = distinctAlbumIds,
                            heroAlbumId = heroAlbumId,
                            customPhotoUri = photoUri,
                            grayscale = grayscale
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Playlist name input
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        isSaved = false
                    },
                    placeholder = {
                        Text(
                            "Playlist name",
                            fontFamily = SpaceMonoFont,
                            fontSize = 15.sp,
                            color = colors.textMuted
                        )
                    },
                    label = if (name.isNotEmpty()) {
                        {
                            Text(
                                "Playlist name",
                                fontFamily = SpaceMonoFont,
                                fontSize = 11.sp
                            )
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    textStyle = TextStyle(
                        fontFamily = SpaceMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = colors.textPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.textPrimary,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        cursorColor = colors.textPrimary,
                        focusedLabelColor = colors.textPrimary,
                        unfocusedLabelColor = colors.textSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                // Metadata + status line
                Text(
                    metaLine,
                    fontFamily = SpaceMonoFont,
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (canSave && !isSaved) NothingRed else colors.textMuted)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        statusText,
                        fontFamily = SpaceMonoFont,
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }

                Spacer(Modifier.height(22.dp))

                // Cover Style Chips
                Text(
                    "Cover",
                    fontFamily = DotMatrixFont,
                    fontSize = 20.sp,
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlaylistCoverMode.entries.forEach { mode ->
                        val active = coverMode == mode
                        val chipBg by animateColorAsState(
                            targetValue = if (active) colors.invertedBg else colors.surfaceElevated,
                            animationSpec = tween(180),
                            label = "chipBg_${mode.name}"
                        )
                        val chipFg by animateColorAsState(
                            targetValue = if (active) colors.invertedText else colors.textPrimary,
                            animationSpec = tween(180),
                            label = "chipFg_${mode.name}"
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(22.dp))
                                .background(chipBg)
                                .border(1.dp, if (active) Color.Transparent else colors.border, RoundedCornerShape(22.dp))
                                .clickable {
                                    if (mode == PlaylistCoverMode.PHOTO) {
                                        photoPicker.launch("image/*")
                                    } else {
                                        coverMode = mode
                                        if (mode == PlaylistCoverMode.ARTWORK && selectedArtworkAlbumId == null) {
                                            selectedArtworkAlbumId = selectedSongs.firstOrNull()?.albumId
                                        }
                                        isSaved = false
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                mode.icon,
                                contentDescription = null,
                                tint = chipFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                mode.label,
                                fontFamily = SpaceMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = chipFg
                            )
                        }
                    }
                }

                // Inline Artwork Picker Strip (when Artwork mode is active and tracks exist)
                AnimatedVisibility(
                    visible = coverMode == PlaylistCoverMode.ARTWORK && selectedSongs.isNotEmpty(),
                    enter = fadeIn(tween(220)) + expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy)),
                    exit = fadeOut(tween(150)) + shrinkVertically()
                ) {
                    Column(modifier = Modifier.padding(top = 14.dp)) {
                        Text(
                            "Choose the artwork",
                            fontFamily = SpaceMonoFont,
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(selectedSongs, key = { "art_${it.id}" }) { song ->
                                val picked = selectedArtworkAlbumId == song.albumId
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (picked) 2.5.dp else 0.dp,
                                            color = if (picked) colors.invertedBg else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            selectedArtworkAlbumId = song.albumId
                                            isSaved = false
                                        }
                                ) {
                                    MonochromeArtwork(
                                        albumId = song.albumId,
                                        grayscale = grayscale,
                                        thumbnailSizePx = 160,
                                        cornerRadius = 12.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))

                // Songs section header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Songs",
                            fontFamily = DotMatrixFont,
                            fontSize = 20.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            if (selectedSongs.isEmpty()) "Add songs from your library. You can reorder them any time."
                            else "Hold handle to reorder",
                            fontFamily = SpaceMonoFont,
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                            .clickable { showAddSongs = true }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = "Add songs",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Add songs",
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colors.textPrimary
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Reorderable Song List
                selectedSongs.forEachIndexed { idx, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (draggingIdx == idx) colors.surfaceElevated else Color.Transparent)
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${idx + 1}",
                            fontFamily = SpaceMonoFont,
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                            modifier = Modifier.width(24.dp)
                        )
                        MonochromeArtwork(
                            albumId = song.albumId,
                            grayscale = grayscale,
                            thumbnailSizePx = 120,
                            cornerRadius = 10.dp,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                fontFamily = SpaceMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                song.artist,
                                fontFamily = SpaceMonoFont,
                                fontSize = 11.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.Default.DragHandle,
                            contentDescription = "Reorder",
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(20.dp)
                                .pointerInput(selectedSongs.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { draggingIdx = idx; dragY = 0f },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragY += dragAmount.y
                                            if (dragY > 88f && draggingIdx < selectedSongs.lastIndex) {
                                                val moved = selectedSongs.removeAt(draggingIdx)
                                                selectedSongs.add(draggingIdx + 1, moved)
                                                draggingIdx++
                                                dragY = 0f
                                                isSaved = false
                                            } else if (dragY < -88f && draggingIdx > 0) {
                                                val moved = selectedSongs.removeAt(draggingIdx)
                                                selectedSongs.add(draggingIdx - 1, moved)
                                                draggingIdx--
                                                dragY = 0f
                                                isSaved = false
                                            }
                                        },
                                        onDragEnd = { draggingIdx = -1; dragY = 0f },
                                        onDragCancel = { draggingIdx = -1; dragY = 0f }
                                    )
                                }
                        )
                        IconButton(
                            onClick = {
                                selectedSongs.removeAt(idx)
                                isSaved = false
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Default.RemoveCircleOutline,
                                contentDescription = "Remove",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(48.dp))
            }
        }

        // Full-Screen Add Songs Picker Overlay
        AnimatedVisibility(
            visible = showAddSongs,
            enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(260, easing = FastOutSlowInEasing)) + fadeIn(tween(220)),
            exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(180))
        ) {
            AddSongsPickerOverlay(
                allSongs = allSongs,
                selectedSongs = selectedSongs,
                grayscale = grayscale,
                onToggleSong = { song ->
                    val existingIdx = selectedSongs.indexOfFirst { it.id == song.id }
                    if (existingIdx >= 0) {
                        selectedSongs.removeAt(existingIdx)
                    } else {
                        selectedSongs.add(song)
                        if (selectedArtworkAlbumId == null && song.albumId > 0L) {
                            selectedArtworkAlbumId = song.albumId
                        }
                    }
                    isSaved = false
                },
                onDone = { showAddSongs = false }
            )
        }
    }
}

@Composable
private fun PlaylistCoverPreview(
    mode: PlaylistCoverMode,
    playlistName: String,
    albumIds: List<Long>,
    heroAlbumId: Long,
    customPhotoUri: String?,
    grayscale: Boolean
) {
    val colors = LocalNothingColors.current
    val sizeDp = 166.dp

    if (mode == PlaylistCoverMode.PHOTO && !customPhotoUri.isNullOrBlank()) {
        MonochromeArtwork(
            albumId = 0L,
            customUri = customPhotoUri,
            grayscale = grayscale,
            cornerRadius = 24.dp,
            modifier = Modifier.size(sizeDp)
        )
        return
    }

    if (albumIds.isEmpty() && heroAlbumId <= 0L) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.border, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension * 0.44f
                for (i in 1..4) {
                    drawCircle(
                        color = colors.textMuted.copy(alpha = 0.22f),
                        radius = maxR * (i / 4f),
                        center = c,
                        style = Stroke(width = 1.5f)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.background.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        return
    }

    when (mode) {
        PlaylistCoverMode.AUTOMATIC -> {
            if (albumIds.size >= 4) {
                Column(
                    modifier = Modifier
                        .size(sizeDp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Row(modifier = Modifier.weight(1f)) {
                        MonochromeArtwork(albumId = albumIds[0], grayscale = grayscale, cornerRadius = 0.dp, modifier = Modifier.weight(1f).fillMaxSize())
                        MonochromeArtwork(albumId = albumIds[1], grayscale = grayscale, cornerRadius = 0.dp, modifier = Modifier.weight(1f).fillMaxSize())
                    }
                    Row(modifier = Modifier.weight(1f)) {
                        MonochromeArtwork(albumId = albumIds[2], grayscale = grayscale, cornerRadius = 0.dp, modifier = Modifier.weight(1f).fillMaxSize())
                        MonochromeArtwork(albumId = albumIds[3], grayscale = grayscale, cornerRadius = 0.dp, modifier = Modifier.weight(1f).fillMaxSize())
                    }
                }
            } else {
                MonochromeArtwork(
                    albumId = albumIds.firstOrNull() ?: heroAlbumId,
                    grayscale = grayscale,
                    cornerRadius = 24.dp,
                    modifier = Modifier.size(sizeDp)
                )
            }
        }
        PlaylistCoverMode.MOSAIC, PlaylistCoverMode.ARTWORK -> {
            MonochromeArtwork(
                albumId = heroAlbumId.takeIf { it > 0L } ?: albumIds.firstOrNull() ?: 0L,
                grayscale = grayscale,
                cornerRadius = 24.dp,
                modifier = Modifier.size(sizeDp)
            )
        }
        PlaylistCoverMode.SPOTLIGHT -> {
            Box(
                modifier = Modifier
                    .size(sizeDp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF4F2B6B), Color(0xFF191923))
                        )
                    )
                    .padding(14.dp)
            ) {
                MonochromeArtwork(
                    albumId = heroAlbumId.takeIf { it > 0L } ?: albumIds.firstOrNull() ?: 0L,
                    grayscale = grayscale,
                    cornerRadius = 12.dp,
                    modifier = Modifier.size(92.dp).align(Alignment.TopStart)
                )
                Text(
                    playlistName,
                    fontFamily = SpaceMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }
        PlaylistCoverMode.SIGNAL -> {
            Box(
                modifier = Modifier
                    .size(sizeDp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF5D2A5E), Color(0xFF1D1027))
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width * 0.25f, size.height * 0.25f)
                    for (i in 1..5) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.14f),
                            radius = size.minDimension * (0.20f * i),
                            center = c,
                            style = Stroke(width = 2f)
                        )
                    }
                }
                Text(
                    playlistName,
                    fontFamily = SpaceMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)
                )
            }
        }
        PlaylistCoverMode.PHOTO -> {
            MonochromeArtwork(
                albumId = heroAlbumId,
                grayscale = grayscale,
                cornerRadius = 24.dp,
                modifier = Modifier.size(sizeDp)
            )
        }
    }
}

@Composable
private fun AddSongsPickerOverlay(
    allSongs: List<SongEntity>,
    selectedSongs: List<SongEntity>,
    grayscale: Boolean,
    onToggleSong: (SongEntity) -> Unit,
    onDone: () -> Unit
) {
    val colors = LocalNothingColors.current
    var query by remember { mutableStateOf("") }
    val selectedIds = remember(selectedSongs.size) { selectedSongs.map { it.id }.toSet() }
    val filtered = remember(allSongs, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allSongs
        else allSongs.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceElevated)
                    .clickable { onDone() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Add songs", fontFamily = DotMatrixFont, fontSize = 22.sp, color = colors.textPrimary)
                Text(
                    "${selectedSongs.size} ${if (selectedSongs.size == 1) "track" else "tracks"}",
                    fontFamily = SpaceMonoFont,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
            }
            Text(
                "Done",
                fontFamily = SpaceMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = colors.textPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onDone() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        // Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surfaceElevated)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        "Search your library",
                        fontFamily = SpaceMonoFont,
                        fontSize = 13.sp,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = SpaceMonoFont,
                        fontSize = 13.sp,
                        color = colors.textPrimary
                    ),
                    cursorBrush = SolidColor(colors.textPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Clear",
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { query = "" }
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            items(filtered, key = { it.id }, contentType = { "picker_song" }) { song ->
                val isSelected = song.id in selectedIds
                val btnBg by animateColorAsState(
                    targetValue = if (isSelected) colors.invertedBg else Color.Transparent,
                    animationSpec = tween(160),
                    label = "pickBg_${song.id}"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleSong(song) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonochromeArtwork(
                        albumId = song.albumId,
                        grayscale = grayscale,
                        thumbnailSizePx = 120,
                        cornerRadius = 10.dp,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            song.title,
                            fontFamily = SpaceMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            song.artist,
                            fontFamily = SpaceMonoFont,
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(btnBg)
                            .border(
                                width = if (isSelected) 0.dp else 1.5.dp,
                                color = colors.textSecondary.copy(alpha = 0.7f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.Check else Icons.Default.Add,
                            contentDescription = if (isSelected) "Remove" else "Add",
                            tint = if (isSelected) colors.invertedText else colors.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
