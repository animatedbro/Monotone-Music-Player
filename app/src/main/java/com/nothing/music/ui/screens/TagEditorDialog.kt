package com.nothing.music.ui.screens

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.db.SongEntity
import com.nothing.music.data.tags.TagEditRequest
import com.nothing.music.data.tags.TagEditResult
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont
import kotlinx.coroutines.launch

@Composable
fun TagEditorDialog(
    songs: List<SongEntity>,
    vm: MainViewModel,
    onDismiss: () -> Unit
) {
    val colors = LocalNothingColors.current
    val scope = rememberCoroutineScope()
    val isBatch = songs.size > 1
    val first = songs.firstOrNull() ?: return

    var title by remember { mutableStateOf(if (isBatch) "" else first.title) }
    var artist by remember { mutableStateOf(if (isBatch) "" else first.artist) }
    var albumArtist by remember { mutableStateOf(if (isBatch) "" else first.albumArtist) }
    var album by remember { mutableStateOf(if (isBatch) "" else first.album) }
    var genre by remember { mutableStateOf(if (isBatch) "" else first.genre) }
    var year by remember { mutableStateOf(if (isBatch || first.year <= 0) "" else first.year.toString()) }
    var track by remember { mutableStateOf(if (isBatch || first.trackNumber <= 0) "" else first.trackNumber.toString()) }
    var lyrics by remember { mutableStateOf("") }
    var pickedArtUri by remember { mutableStateOf<Uri?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(first.id) {
        if (!isBatch) {
            lyrics = vm.readEmbeddedLyrics(first)
        }
    }

    val artPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) pickedArtUri = uri
    }

    fun buildRequest() = TagEditRequest(
        title = title.takeIf { !isBatch && it.isNotBlank() },
        artist = artist.takeIf { it.isNotBlank() },
        albumArtist = albumArtist.takeIf { it.isNotBlank() },
        album = album.takeIf { it.isNotBlank() },
        genre = genre.takeIf { it.isNotBlank() },
        year = year.takeIf { it.isNotBlank() },
        trackNumber = track.takeIf { !isBatch && it.isNotBlank() },
        lyrics = lyrics.takeIf { !isBatch && it.isNotBlank() },
        artworkUri = pickedArtUri
    )

    val writePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            scope.launch {
                saving = true
                when (val r = vm.applyTagEdits(songs, buildRequest())) {
                    is TagEditResult.Success -> {
                        vm.showMessage("UPDATED ${r.updatedCount} FILE(S)")
                        onDismiss()
                    }
                    is TagEditResult.Error -> errorMsg = r.message
                    is TagEditResult.NeedsPermission -> errorMsg = "Write permission still denied."
                }
                saving = false
            }
        } else {
            errorMsg = "Write permission cancelled."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = if (isBatch) "BATCH TAGS (${songs.size})" else "EDIT METADATA",
                fontFamily = DotMatrixFont,
                fontSize = 18.sp,
                color = colors.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isBatch) {
                    Text(
                        "LEAVE FIELDS BLANK TO KEEP EXISTING VALUES.",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textSecondary
                    )
                }
                if (!isBatch) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("TITLE", fontFamily = SpaceMonoFont, fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("ARTIST", fontFamily = SpaceMonoFont, fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = albumArtist,
                    onValueChange = { albumArtist = it },
                    label = { Text("ALBUM ARTIST", fontFamily = SpaceMonoFont, fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("ALBUM", fontFamily = SpaceMonoFont, fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("GENRE", fontFamily = SpaceMonoFont, fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = year,
                        onValueChange = { year = it.filter(Char::isDigit) },
                        label = { Text("YEAR", fontFamily = SpaceMonoFont, fontSize = 10.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isBatch) {
                        OutlinedTextField(
                            value = track,
                            onValueChange = { track = it.filter(Char::isDigit) },
                            label = { Text("TRACK #", fontFamily = SpaceMonoFont, fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedButton(
                    onClick = { artPicker.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (pickedArtUri != null) "ARTWORK SELECTED ✓" else "PICK COVER ARTWORK",
                        fontFamily = SpaceMonoFont,
                        fontSize = 11.sp,
                        color = colors.textPrimary
                    )
                }
                if (!isBatch) {
                    OutlinedTextField(
                        value = lyrics,
                        onValueChange = { lyrics = it },
                        label = { Text("EMBEDDED LYRICS", fontFamily = SpaceMonoFont, fontSize = 10.sp) },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (errorMsg != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = errorMsg!!,
                        fontFamily = SpaceMonoFont,
                        fontSize = 11.sp,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(4.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    scope.launch {
                        saving = true
                        errorMsg = null
                        when (val r = vm.applyTagEdits(songs, buildRequest())) {
                            is TagEditResult.Success -> {
                                vm.showMessage("UPDATED ${r.updatedCount} FILE(S)")
                                onDismiss()
                            }
                            is TagEditResult.NeedsPermission -> {
                                writePermissionLauncher.launch(
                                    IntentSenderRequest.Builder(r.intentSender).build()
                                )
                            }
                            is TagEditResult.Error -> errorMsg = r.message
                        }
                        saving = false
                    }
                }
            ) {
                Text(if (saving) "SAVING..." else "SAVE", fontFamily = SpaceMonoFont, color = colors.textPrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", fontFamily = SpaceMonoFont, color = colors.textSecondary)
            }
        }
    )
}
