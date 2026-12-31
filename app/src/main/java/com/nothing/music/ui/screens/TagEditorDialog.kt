package com.nothing.music.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.tags.CustomTagField
import com.nothing.music.data.tags.TagEditRequest
import com.nothing.music.data.tags.TagEditResult
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.MonochromeArtwork
import com.nothing.music.ui.theme.SpaceMonoFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.unit.IntOffset
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val EditorBg = Color(0xFF141620)
private val EditorCard = Color(0xFF212432)
private val EditorFieldBg = Color(0xFF232635)
private val EditorInnerCard = Color(0xFF1A1D28)
private val EditorAccent = Color(0xFFC8D3F5)
private val EditorAccentText = Color(0xFF141826)
private val EditorDanger = Color(0xFF932929)
private val EditorMuted = Color(0xFFA0A5B8)
private val EditorBorder = Color(0xFF33384C)

@Composable
fun TagEditorDialog(
    songs: List<SongEntity>,
    vm: MainViewModel,
    onDismiss: () -> Unit
) {
    if (songs.isEmpty()) return
    val isBatch = songs.size > 1
    val first = songs.first()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loadingMeta by remember { mutableStateOf(!isBatch) }
    var title by remember { mutableStateOf(if (isBatch) "" else first.title) }
    var artist by remember { mutableStateOf(if (isBatch) "" else first.artist) }
    var album by remember { mutableStateOf(if (isBatch) "" else first.album) }
    var albumArtist by remember { mutableStateOf(if (isBatch) "" else first.albumArtist) }
    var genre by remember { mutableStateOf(if (isBatch) "" else first.genre) }
    var composer by remember { mutableStateOf("") }
    var trackNumber by remember { mutableStateOf(if (isBatch || first.trackNumber <= 0) "" else first.trackNumber.toString()) }
    var discNumber by remember { mutableStateOf("") }
    var replayGainTrack by remember { mutableStateOf("") }
    var replayGainAlbum by remember { mutableStateOf("") }
    var lyrics by remember { mutableStateOf("") }

    var rating by remember { mutableStateOf<Int?>(null) }
    var initialRating by remember { mutableStateOf<Int?>(null) }
    val customFields = remember { mutableStateListOf<CustomTagField>() }
    val removedCustomKeys = remember { mutableSetOf<String>() }

    var originalCoverBytes by remember { mutableStateOf<ByteArray?>(null) }
    var croppedCoverBytes by remember { mutableStateOf<ByteArray?>(null) }
    var deleteArtwork by remember { mutableStateOf(false) }
    var cropSourceUri by remember { mutableStateOf<Uri?>(null) }

    var showInfoDialog by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var pendingRequest by remember { mutableStateOf<TagEditRequest?>(null) }

    // Load full real TagLib metadata for single-song editing
    LaunchedEffect(first.id, isBatch) {
        if (!isBatch) {
            loadingMeta = true
            val snap = vm.readTagMetadata(first)
            title = snap.title
            artist = snap.artist
            album = snap.album
            albumArtist = snap.albumArtist
            genre = snap.genre
            composer = snap.composer
            trackNumber = snap.trackNumber
            discNumber = snap.discNumber
            replayGainTrack = snap.replayGainTrack
            replayGainAlbum = snap.replayGainAlbum
            lyrics = snap.lyrics
            rating = snap.rating
            initialRating = snap.rating
            customFields.clear()
            customFields.addAll(snap.customFields)
            originalCoverBytes = snap.coverArtBytes
            loadingMeta = false
        }
    }

    val previewBitmap = remember(croppedCoverBytes, originalCoverBytes, deleteArtwork) {
        if (deleteArtwork) null
        else {
            val bytes = croppedCoverBytes ?: originalCoverBytes
            if (bytes != null && bytes.isNotEmpty()) {
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
            } else null
        }
    }

    val hasArtChange = croppedCoverBytes != null || deleteArtwork

    val artPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            cropSourceUri = uri
        }
    }

    fun executeSave(req: TagEditRequest) {
        scope.launch {
            saving = true
            statusText = null
            statusIsError = false
            when (val res = vm.applyTagEdits(songs, req)) {
                is TagEditResult.Success -> {
                    saving = false
                    statusText = "Metadata updated successfully"
                    statusIsError = false
                    vm.showMessage("METADATA UPDATED (${res.updatedCount})")
                    delay(750L)
                    onDismiss()
                }
                is TagEditResult.NeedsPermission -> {
                    saving = false
                    pendingRequest = req
                }
                is TagEditResult.Error -> {
                    saving = false
                    statusText = res.message
                    statusIsError = true
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val req = pendingRequest
        pendingRequest = null
        if (result.resultCode == Activity.RESULT_OK && req != null) {
            executeSave(req)
        } else if (result.resultCode != Activity.RESULT_OK) {
            statusText = "Permission denied to modify audio file."
            statusIsError = true
        }
    }

    // Trigger Android's native "Allow Monotone to modify this audio file?" dialog
    LaunchedEffect(pendingRequest) {
        val req = pendingRequest ?: return@LaunchedEffect
        when (val check = vm.applyTagEdits(songs, req)) {
            is TagEditResult.NeedsPermission -> {
                permissionLauncher.launch(IntentSenderRequest.Builder(check.intentSender).build())
            }
            is TagEditResult.Success -> {
                pendingRequest = null
                saving = false
                statusText = "Metadata updated successfully"
                statusIsError = false
                vm.showMessage("METADATA UPDATED (${check.updatedCount})")
                delay(750L)
                onDismiss()
            }
            is TagEditResult.Error -> {
                pendingRequest = null
                saving = false
                statusText = check.message
                statusIsError = true
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EditorBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header: "Edit song" + Info (i) button
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBatch) "Edit ${songs.size} songs" else "Edit song",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(EditorCard)
                            .clickable { showInfoDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "File Info",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Cover Art Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(EditorCard)
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Cover art",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(18.dp))
                    Box(
                        modifier = Modifier
                            .size(188.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(EditorInnerCard),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            deleteArtwork -> {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = EditorMuted,
                                    modifier = Modifier.size(56.dp)
                                )
                            }
                            previewBitmap != null -> {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = "Cover art",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                MonochromeArtwork(
                                    albumId = first.albumId,
                                    grayscale = false,
                                    seed = first.id.toInt(),
                                    cornerRadius = 22.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Select a square image and fine-tune it so your cover art looks great across the app.",
                        fontSize = 12.sp,
                        color = EditorMuted,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    Spacer(Modifier.height(18.dp))

                    // Change cover art pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF33384D))
                            .clickable {
                                artPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Change cover art", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White)
                    }

                    if (!isBatch) {
                        Spacer(Modifier.height(10.dp))
                        // Export cover art pill
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0xFF33384D))
                                .clickable {
                                    scope.launch {
                                        val res = vm.exportCoverArt(first)
                                        statusText = res.fold(
                                            onSuccess = { "Saved to $it" },
                                            onFailure = { it.message ?: "No embedded cover art" }
                                        )
                                        statusIsError = res.isFailure
                                    }
                                },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export cover art", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    if (hasArtChange) {
                        // Reset button (matches video at 0:20 after applying new art!)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable {
                                    croppedCoverBytes = null
                                    deleteArtwork = false
                                },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = EditorAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Reset", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = EditorAccent)
                        }
                    } else {
                        // Delete cover art (red pill)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(EditorDanger)
                                .clickable {
                                    croppedCoverBytes = null
                                    deleteArtwork = true
                                },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Delete cover art", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White)
                        }
                    }
                }

                if (loadingMeta) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = EditorAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Reading tags via TagLib…", fontSize = 12.sp, color = EditorMuted)
                    }
                }

                // Title
                if (!isBatch) {
                    EditorTextField(
                        label = "Title",
                        value = title,
                        onValueChange = { title = it },
                        placeholder = "Title",
                        leadingIcon = Icons.Default.MusicNote
                    )
                }

                // Optional metadata card (Rating 0-5 + Custom fields)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(EditorCard)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Optional metadata",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = "Set a 0–5 rating or add text fields such as MOOD, COMMENT, YEAR, or BPM.",
                        fontSize = 12.sp,
                        color = EditorMuted,
                        lineHeight = 16.sp
                    )
                    Text(
                        text = "Rating (0–5)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val ratingOptions: List<Pair<Int?, String>> = listOf(
                            null to "Not set",
                            0 to "0", 1 to "1", 2 to "2", 3 to "3", 4 to "4", 5 to "5"
                        )
                        ratingOptions.forEach { (value, label) ->
                            val selected = rating == value
                            Box(
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) EditorAccent else EditorInnerCard)
                                    .border(
                                        1.dp,
                                        if (selected) EditorAccent else EditorBorder,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable { rating = value }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) EditorAccentText else Color.White
                                )
                            }
                        }
                    }

                    // Dynamic custom fields
                    customFields.forEachIndexed { idx, field ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(EditorInnerCard)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Field name", fontSize = 11.sp, color = EditorMuted)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EditorFieldBg)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                BasicTextField(
                                    value = field.key,
                                    onValueChange = { newKey ->
                                        val old = customFields[idx]
                                        if (old.key.isNotBlank() && !old.key.equals(newKey, true)) {
                                            removedCustomKeys.add(old.key.uppercase())
                                        }
                                        customFields[idx] = old.copy(key = newKey.uppercase())
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                    cursorBrush = SolidColor(EditorAccent),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { inner ->
                                        if (field.key.isEmpty()) Text("e.g. MOOD, YEAR, BPM", fontSize = 13.sp, color = EditorMuted)
                                        inner()
                                    }
                                )
                            }
                            Text("Value", fontSize = 11.sp, color = EditorMuted)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(EditorFieldBg)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                BasicTextField(
                                    value = field.value,
                                    onValueChange = { newVal ->
                                        customFields[idx] = customFields[idx].copy(value = newVal)
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                                    cursorBrush = SolidColor(EditorAccent),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { inner ->
                                        if (field.value.isEmpty()) Text("Value", fontSize = 13.sp, color = EditorMuted)
                                        inner()
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (field.key.isNotBlank()) removedCustomKeys.add(field.key.uppercase())
                                            customFields.removeAt(idx)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = EditorAccent, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Remove field", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = EditorAccent)
                                }
                            }
                        }
                    }

                    // + Add metadata field button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, EditorBorder, RoundedCornerShape(22.dp))
                            .clickable { customFields.add(CustomTagField("", "")) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = EditorAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add metadata field", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = EditorAccent)
                    }

                    Text(
                        text = "Rating and custom fields can be written to MP3, WAV, AIFF, FLAC, OGG, Opus, M4A, M4B, and MP4 files.",
                        fontSize = 11.sp,
                        color = EditorMuted,
                        lineHeight = 15.sp
                    )
                }

                // Core tag fields
                EditorTextField(
                    label = "Artist",
                    value = artist,
                    onValueChange = { artist = it },
                    placeholder = if (isBatch) "Keep unchanged" else "Artist",
                    leadingIcon = Icons.Default.Person
                )
                EditorTextField(
                    label = "Album",
                    value = album,
                    onValueChange = { album = it },
                    placeholder = if (isBatch) "Keep unchanged" else "Album",
                    leadingIcon = Icons.Default.Album
                )
                EditorTextField(
                    label = "Album artist",
                    value = albumArtist,
                    onValueChange = { albumArtist = it },
                    placeholder = if (isBatch) "Keep unchanged" else "Album artist",
                    leadingIcon = Icons.Default.Person
                )
                EditorTextField(
                    label = "Genre",
                    value = genre,
                    onValueChange = { genre = it },
                    placeholder = if (isBatch) "Keep unchanged" else "Genre",
                    leadingIcon = Icons.Default.Category
                )
                EditorTextField(
                    label = "Composer",
                    value = composer,
                    onValueChange = { composer = it },
                    placeholder = "Composer",
                    leadingIcon = Icons.Default.MusicNote
                )
                EditorTextField(
                    label = "Track number",
                    value = trackNumber,
                    onValueChange = { trackNumber = it.filter { ch -> ch.isDigit() || ch == '/' } },
                    placeholder = "Track number",
                    leadingIcon = Icons.Default.FormatListNumbered
                )
                EditorTextField(
                    label = "Disc number",
                    value = discNumber,
                    onValueChange = { discNumber = it.filter { ch -> ch.isDigit() || ch == '/' } },
                    placeholder = "Disc number",
                    leadingIcon = Icons.Default.FormatListNumbered
                )
                EditorTextField(
                    label = "ReplayGain track (dB)",
                    value = replayGainTrack,
                    onValueChange = { replayGainTrack = it },
                    placeholder = "ReplayGain track (dB)",
                    leadingIcon = Icons.Default.SwapHoriz
                )
                EditorTextField(
                    label = "ReplayGain album (dB)",
                    value = replayGainAlbum,
                    onValueChange = { replayGainAlbum = it },
                    placeholder = "ReplayGain album (dB)",
                    leadingIcon = Icons.Default.SwapHoriz
                )

                // Lyrics field with circular Search button on right
                if (!isBatch) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Lyrics", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(EditorFieldBg)
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                BasicTextField(
                                    value = lyrics,
                                    onValueChange = { lyrics = it },
                                    maxLines = 5,
                                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp, lineHeight = 20.sp),
                                    cursorBrush = SolidColor(EditorAccent),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { inner ->
                                        if (lyrics.isEmpty()) Text("Embedded lyrics or LRC", fontSize = 14.sp, color = EditorMuted)
                                        inner()
                                    }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF33384D))
                                    .clickable {
                                        scope.launch {
                                            vm.fetchLyricsForCurrent {
                                                scope.launch {
                                                    val fetched = vm.readEmbeddedLyrics(first)
                                                    if (fetched.isNotBlank()) lyrics = fetched
                                                }
                                            }
                                            statusText = "Searching lyrics…"
                                            statusIsError = false
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Fetch Lyrics", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            // Floating status toast pill
            AnimatedVisibility(
                visible = statusText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 86.dp, start = 20.dp, end = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (statusIsError) Color(0xFF4F1D1D) else Color(0xFF1F2B24))
                        .border(1.dp, if (statusIsError) Color(0xFF9E3838) else Color(0xFF36784B), RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!statusIsError) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF6BE38D), modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = statusText.orEmpty(),
                        fontSize = 12.sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Floating Bottom Pill: Cancel | Save
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0xFF282B3B))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(32.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { if (!saving) onDismiss() },
                    modifier = Modifier.height(44.dp).padding(horizontal = 8.dp)
                ) {
                    Text("Cancel", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White)
                }
                Button(
                    onClick = {
                        if (saving) return@Button
                        val req = TagEditRequest(
                            title = if (isBatch) null else title,
                            artist = artist.takeIf { !isBatch || it.isNotBlank() },
                            album = album.takeIf { !isBatch || it.isNotBlank() },
                            albumArtist = albumArtist.takeIf { !isBatch || it.isNotBlank() },
                            genre = genre.takeIf { !isBatch || it.isNotBlank() },
                            composer = composer.takeIf { !isBatch || it.isNotBlank() },
                            trackNumber = trackNumber.takeIf { !isBatch || it.isNotBlank() },
                            discNumber = discNumber.takeIf { !isBatch || it.isNotBlank() },
                            replayGainTrack = replayGainTrack.takeIf { !isBatch || it.isNotBlank() },
                            replayGainAlbum = replayGainAlbum.takeIf { !isBatch || it.isNotBlank() },
                            rating = rating,
                            ratingChanged = rating != initialRating,
                            customFields = customFields.toList(),
                            removedCustomKeys = removedCustomKeys.toSet(),
                            lyrics = if (isBatch) null else lyrics,
                            artworkBytes = croppedCoverBytes,
                            deleteArtwork = deleteArtwork
                        )
                        executeSave(req)
                    },
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EditorAccent, contentColor = EditorAccentText),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    if (saving) {
                        CircularProgressIndicator(color = EditorAccentText, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Text("Save", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    // "Adjust your cover art" interactive pinch-to-zoom & drag cropper dialog
    cropSourceUri?.let { uri ->
        CoverArtCropDialog(
            imageUri = uri,
            onDismiss = { cropSourceUri = null },
            onApply = { jpegBytes ->
                croppedCoverBytes = jpegBytes
                deleteArtwork = false
                cropSourceUri = null
            }
        )
    }

    // Info (i) modal dialog
    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = EditorCard,
            title = { Text("Audio file info", color = Color.White, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Engine: TagLib (native permanent tag writer)", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = EditorAccent)
                    Text("File: ${first.path.substringAfterLast('/')}", fontSize = 12.sp, color = Color.White)
                    if (first.path.isNotBlank()) {
                        Text("Path: ${first.path}", fontSize = 11.sp, color = EditorMuted)
                    }
                    Text("Format: ${first.mimeType.ifBlank { first.path.substringAfterLast('.', "").uppercase() }}", fontSize = 12.sp, color = Color.White)
                    Text("Size: ${"%.2f".format(first.sizeBytes / (1024f * 1024f))} MB", fontSize = 12.sp, color = Color.White)
                    Text("Changes are written directly to the audio file and rescanned to Android MediaStore so other apps see them too.", fontSize = 11.sp, color = EditorMuted)
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text("Close", color = EditorAccent)
                }
            }
        )
    }
}

@Composable
private fun EditorTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(EditorFieldBg)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = EditorMuted,
                modifier = Modifier.size(20.dp)
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                cursorBrush = SolidColor(EditorAccent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (value.isEmpty()) Text(placeholder, fontSize = 15.sp, color = EditorMuted)
                    inner()
                }
            )
        }
    }
}

@Composable
private fun CoverArtCropDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onApply: (ByteArray) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var imageBitmap by remember(imageUri) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var decodeFailed by remember(imageUri) { mutableStateOf(false) }

    var scale by remember(imageUri) { mutableFloatStateOf(1f) }
    var offset by remember(imageUri) { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var isTransforming by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var cropError by remember { mutableStateOf<String?>(null) }

    val gridAlpha by animateFloatAsState(
        targetValue = if (isTransforming) 1f else 0f,
        animationSpec = tween(durationMillis = if (isTransforming) 120 else 280),
        label = "cropGridAlpha"
    )

    LaunchedEffect(imageUri) {
        decodeFailed = false
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, imageUri)
                    ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                        decoder.isMutableRequired = true
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val maxDim = max(info.size.width, info.size.height)
                        if (maxDim > 2048) {
                            val ratio = 2048f / maxDim.toFloat()
                            decoder.setTargetSize(
                                (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                                (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                            )
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val raw = MediaStore.Images.Media.getBitmap(context.contentResolver, imageUri)
                    val maxDim = max(raw.width, raw.height)
                    if (maxDim > 2048) {
                        val ratio = 2048f / maxDim.toFloat()
                        Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * ratio).roundToInt().coerceAtLeast(1),
                            (raw.height * ratio).roundToInt().coerceAtLeast(1),
                            true
                        )
                    } else raw
                }
            }.getOrNull()
        }
        if (decoded != null) {
            bitmap = decoded
            imageBitmap = decoded.asImageBitmap()
        } else {
            decodeFailed = true
        }
    }

    fun clampOffset(rawOffset: Offset, currentScale: Float, bmp: Bitmap, vp: Float): Offset {
        if (vp <= 0f) return Offset.Zero
        val baseScale = max(vp / bmp.width.toFloat(), vp / bmp.height.toFloat())
        val maxX = ((bmp.width * baseScale * currentScale) - vp).coerceAtLeast(0f) / 2f
        val maxY = ((bmp.height * baseScale * currentScale) - vp).coerceAtLeast(0f) / 2f
        return Offset(
            rawOffset.x.coerceIn(-maxX, maxX),
            rawOffset.y.coerceIn(-maxY, maxY)
        )
    }

    Dialog(
        onDismissRequest = { if (!applying) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(EditorCard)
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Adjust your cover art",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black)
                    .clipToBounds()
                    .onSizeChanged { newSize ->
                        boxSize = newSize
                        val bmp = bitmap
                        if (bmp != null && newSize.width > 0) {
                            offset = clampOffset(offset, scale, bmp, newSize.width.toFloat())
                        }
                    }
                    // Track touch press/release to fade the 3x3 rule-of-thirds grid overlay
                    .pointerInput(imageUri) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            isTransforming = true
                            do {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            } while (event.changes.any { it.pressed })
                            isTransforming = false
                        }
                    }
                    // Double-tap toggles 1x <-> 2x zoom cleanly
                    .pointerInput(imageUri, bitmap) {
                        detectTapGestures(
                            onDoubleTap = { tapPos ->
                                val bmp = bitmap ?: return@detectTapGestures
                                val vp = boxSize.width.toFloat()
                                if (vp <= 0f) return@detectTapGestures
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    val newScale = 2f
                                    val center = Offset(vp / 2f, vp / 2f)
                                    val raw = (offset - (tapPos - center)) * newScale + (tapPos - center)
                                    scale = newScale
                                    offset = clampOffset(raw, newScale, bmp, vp)
                                }
                            }
                        )
                    }
                    // Smooth pinch-to-zoom around centroid + free pan for square, landscape & portrait images
                    .pointerInput(imageUri, bitmap) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val bmp = bitmap ?: return@detectTransformGestures
                            val vp = boxSize.width.toFloat()
                            if (vp <= 0f) return@detectTransformGestures
                            val oldScale = scale
                            val newScale = (oldScale * zoom).coerceIn(1f, 4f)
                            val scaleRatio = newScale / oldScale
                            val center = Offset(vp / 2f, vp / 2f)
                            val centroidDelta = centroid - center
                            val adjusted = (offset - centroidDelta) * scaleRatio + centroidDelta + pan
                            scale = newScale
                            offset = clampOffset(adjusted, newScale, bmp, vp)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val imgBmp = imageBitmap
                val bmp = bitmap
                when {
                    imgBmp != null && bmp != null -> {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val vp = size.width
                            val baseScale = max(vp / bmp.width.toFloat(), vp / bmp.height.toFloat())
                            val dispW = bmp.width * baseScale * scale
                            val dispH = bmp.height * baseScale * scale
                            val drawLeft = (vp - dispW) / 2f + offset.x
                            val drawTop = (vp - dispH) / 2f + offset.y

                            drawImage(
                                image = imgBmp,
                                dstOffset = IntOffset(drawLeft.roundToInt(), drawTop.roundToInt()),
                                dstSize = IntSize(dispW.roundToInt().coerceAtLeast(1), dispH.roundToInt().coerceAtLeast(1))
                            )

                            // 3x3 Rule-of-thirds grid overlay while dragging or pinching
                            if (gridAlpha > 0.01f) {
                                val lineColor = Color.White.copy(alpha = 0.45f * gridAlpha)
                                val strokePx = 1.dp.toPx()
                                val third = vp / 3f
                                drawLine(lineColor, Offset(third, 0f), Offset(third, vp), strokePx)
                                drawLine(lineColor, Offset(third * 2f, 0f), Offset(third * 2f, vp), strokePx)
                                drawLine(lineColor, Offset(0f, third), Offset(vp, third), strokePx)
                                drawLine(lineColor, Offset(0f, third * 2f), Offset(vp, third * 2f), strokePx)
                            }
                        }
                    }
                    decodeFailed -> {
                        Text(
                            text = "Could not load image",
                            fontSize = 13.sp,
                            color = EditorMuted
                        )
                    }
                    else -> {
                        CircularProgressIndicator(color = EditorAccent, strokeWidth = 2.5.dp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = cropError ?: "Use pinch and drag gestures to find the perfect framing.",
                fontSize = 12.sp,
                color = if (cropError != null) Color(0xFFFF8A80) else EditorMuted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { if (!applying) onDismiss() },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Text(
                        text = "Cancel",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Button(
                    onClick = {
                        val bmp = bitmap ?: return@Button
                        if (applying) return@Button
                        applying = true
                        cropError = null
                        val snapScale = scale
                        val snapOffset = offset
                        val snapVp = boxSize.width.toFloat()
                        scope.launch {
                            val result = withContext(Dispatchers.Default) {
                                runCatching { cropSquareJpeg(bmp, snapScale, snapOffset, snapVp) }
                            }
                            applying = false
                            result.fold(
                                onSuccess = { bytes -> onApply(bytes) },
                                onFailure = { cropError = "Failed to crop image. Try another photo." }
                            )
                        }
                    },
                    enabled = bitmap != null && !applying,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorAccent,
                        contentColor = EditorAccentText,
                        disabledContainerColor = EditorAccent.copy(alpha = 0.4f),
                        disabledContentColor = EditorAccentText.copy(alpha = 0.6f)
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    if (applying) {
                        CircularProgressIndicator(color = EditorAccentText, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Text(
                            text = "Apply cover art",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun cropSquareJpeg(src: Bitmap, scale: Float, offset: Offset, viewportPx: Float): ByteArray {
    val w = src.width.toFloat()
    val h = src.height.toFloat()
    val safeScale = scale.coerceAtLeast(1f)
    val vp = viewportPx.coerceAtLeast(1f)
    val baseScale = max(vp / w, vp / h)
    val totalScale = baseScale * safeScale
    val dispW = w * totalScale
    val dispH = h * totalScale
    val drawLeft = (vp - dispW) / 2f + offset.x
    val drawTop = (vp - dispH) / 2f + offset.y

    val srcSideF = (vp / totalScale).coerceIn(1f, min(w, h))
    val srcLeftF = ((-drawLeft) / totalScale).coerceIn(0f, (w - srcSideF).coerceAtLeast(0f))
    val srcTopF = ((-drawTop) / totalScale).coerceIn(0f, (h - srcSideF).coerceAtLeast(0f))

    val left = srcLeftF.roundToInt().coerceIn(0, (src.width - 1).coerceAtLeast(0))
    val top = srcTopF.roundToInt().coerceIn(0, (src.height - 1).coerceAtLeast(0))
    val sideInt = srcSideF.roundToInt().coerceIn(1, min(src.width - left, src.height - top))

    val cropped = Bitmap.createBitmap(src, left, top, sideInt, sideInt)
    val outSize = min(1000, sideInt)
    val scaled = if (sideInt > outSize) Bitmap.createScaledBitmap(cropped, outSize, outSize, true) else cropped
    val baos = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 90, baos)
    if (scaled !== cropped && !scaled.isRecycled) scaled.recycle()
    if (cropped !== src && !cropped.isRecycled) cropped.recycle()
    return baos.toByteArray()
}
