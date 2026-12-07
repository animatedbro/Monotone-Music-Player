package com.nothing.music.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.prefs.ThemeMode
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.NothingSegmentedControl
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.SpaceMonoFont

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    onBack: () -> Unit
) {
    val colors = LocalNothingColors.current
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val playback by vm.playbackState.collectAsState()
    val bulkProgress by vm.bulkLyricsProgress.collectAsState()
    var showEq by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            vm.addScanFolder(uri)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) vm.exportBackup(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) vm.importBackup(uri) }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Text("SETTINGS", fontFamily = DotMatrixFont, fontSize = 22.sp, color = colors.textPrimary)
            }
            NothingHairlineDivider()

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SectionHeader("APPEARANCE")
                    Spacer(Modifier.height(8.dp))
                    NothingSegmentedControl(
                        items = listOf("SYSTEM", "DARK", "LIGHT"),
                        selectedIndex = settings.themeMode.ordinal,
                        onSelect = { vm.setThemeMode(ThemeMode.entries[it]) }
                    )
                    Spacer(Modifier.height(10.dp))
                    ToggleRow("COLOR ARTWORK (ORIGINAL)", !settings.grayscaleArtwork) { vm.setGrayscaleArtwork(!it) }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("FEEDBACK")
                    ToggleRow("HAPTIC FEEDBACK", settings.hapticsEnabled) { vm.setHaptics(it) }
                    ToggleRow("MECHANICAL CLICK SOUND", settings.clickSoundEnabled) { vm.setClickSound(it) }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("PLAYBACK & AUDIO")
                    ToggleRow("GAPLESS PLAYBACK", settings.gaplessEnabled) { vm.setGapless(it) }
                    Text(
                        "CROSSFADE: ${settings.crossfadeMs / 1000}S",
                        fontFamily = SpaceMonoFont,
                        fontSize = 11.sp,
                        color = colors.textPrimary
                    )
                    Slider(
                        value = settings.crossfadeMs.toFloat(),
                        onValueChange = { vm.setCrossfadeMs((it / 1000).toInt() * 1000) },
                        valueRange = 0f..10000f,
                        colors = SliderDefaults.colors(thumbColor = colors.textPrimary, activeTrackColor = colors.textPrimary)
                    )
                    Text(
                        "DEFAULT SPEED: ${"%.2f".format(settings.defaultPlaybackSpeed)}x",
                        fontFamily = SpaceMonoFont,
                        fontSize = 11.sp,
                        color = colors.textPrimary
                    )
                    Slider(
                        value = settings.defaultPlaybackSpeed,
                        onValueChange = { vm.setDefaultSpeed((it * 20).toInt() / 20f) },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = colors.textPrimary, activeTrackColor = colors.textPrimary)
                    )
                    OutlinedButton(onClick = { showEq = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("OPEN EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("LIBRARY FOLDERS")
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text("ADD SCAN FOLDER (SAF)", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                    }
                    settings.scanFolders.forEach { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(folder.takeLast(36), fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, modifier = Modifier.weight(1f))
                            IconButton(onClick = { vm.removeScanFolder(folder) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = colors.textMuted)
                            }
                        }
                    }
                    if (settings.excludedFolders.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("EXCLUDED FOLDERS", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                        settings.excludedFolders.forEach { ex ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(ex.takeLast(36), fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textMuted, modifier = Modifier.weight(1f))
                                IconButton(onClick = { vm.removeExcludedFolder(ex) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Restore", tint = colors.textMuted)
                                }
                            }
                        }
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("LYRICS (ONLINE OPTIONAL)")
                    ToggleRow("AUTO-FETCH FROM LRCLIB", settings.autoFetchLyrics) { vm.setAutoFetchLyrics(it) }
                    Text(
                        "LYRICS TEXT SIZE: ${settings.lyricsFontSizeSp.toInt()}SP",
                        fontFamily = SpaceMonoFont,
                        fontSize = 11.sp,
                        color = colors.textPrimary
                    )
                    Slider(
                        value = settings.lyricsFontSizeSp,
                        onValueChange = { vm.setLyricsFontSize(it) },
                        valueRange = 16f..34f,
                        colors = SliderDefaults.colors(thumbColor = colors.textPrimary, activeTrackColor = colors.textPrimary)
                    )
                    OutlinedButton(onClick = { vm.startBulkLyricsFetch() }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            bulkProgress ?: "BULK FETCH LIBRARY LYRICS (ONLINE)",
                            fontFamily = SpaceMonoFont,
                            fontSize = 11.sp,
                            color = colors.textPrimary
                        )
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("BACKUP & RESTORE")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("dot_audio_backup.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("EXPORT JSON", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("IMPORT JSON", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { vm.refreshDailyMixesNow() }, modifier = Modifier.fillMaxWidth()) {
                        Text("REGENERATE DAILY MIXES NOW", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { showResetConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("RESET LISTENING STATS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textSecondary)
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("ABOUT // FORMATS")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "MONOTONE v1.0.0\n" +
                            "OFFLINE-FIRST MONOCHROME PLAYER.\n" +
                            "DECODERS: MEDIA3 EXOPLAYER + MIDI + JELLYFIN FFMPEG (MP3, FLAC, WAV, AAC, M4A, OGG, OPUS, MKA, AMR, MIDI, WMA, APE, ALAC, AC3, DTS).\n" +
                            "ONLY OPTIONAL ONLINE FEATURE: LRCLIB LYRICS FETCH.",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textSecondary,
                        lineHeight = 16.sp
                    )
                    Spacer(Modifier.height(80.dp))
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = colors.surface,
            title = { Text("RESET STATS?", fontFamily = DotMatrixFont, fontSize = 18.sp, color = colors.textPrimary) },
            text = { Text("THIS WILL CLEAR ALL MONTHLY LISTENING TIME AND PLAY HISTORY.", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { vm.resetStats(); showResetConfirm = false }) {
                    Text("RESET", fontFamily = SpaceMonoFont, color = colors.textPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("CANCEL", fontFamily = SpaceMonoFont, color = colors.textSecondary)
                }
            }
        )
    }

    if (showEq) {
        EqualizerSheet(
            vm = vm,
            initialEnabled = settings.eqEnabled,
            initialBands = settings.eqBands,
            audioSessionId = playback.audioSessionId,
            onDismiss = { showEq = false }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    val colors = LocalNothingColors.current
    Text(
        text = title,
        fontFamily = DotMatrixFont,
        fontSize = 15.sp,
        color = colors.textPrimary
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
