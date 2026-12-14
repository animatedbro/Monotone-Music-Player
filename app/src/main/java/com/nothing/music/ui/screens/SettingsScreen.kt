package com.nothing.music.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.prefs.HapticIntensity
import com.nothing.music.data.prefs.HapticMode
import com.nothing.music.data.prefs.PinAction
import com.nothing.music.data.prefs.ThemeMode
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.nothing.music.R
import com.nothing.music.data.prefs.AppIconStyle
import com.nothing.music.data.prefs.AutoMixLength
import com.nothing.music.data.prefs.TransitionMode
import com.nothing.music.BuildConfig
import com.nothing.music.data.update.UpdateState
import com.nothing.music.ui.MainViewModel
import com.nothing.music.widget.WidgetStateStore
import com.nothing.music.widget.WidgetThemeOption
import com.nothing.music.widget.WidgetUpdater
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.NothingOutlinedCard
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
    val allSongs by vm.allSongs.collectAsState()
    val analyzedCount by vm.analyzedSongCount.collectAsState()
    val bulkProgress by vm.bulkLyricsProgress.collectAsState()
    var showEq by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showBeta by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            vm.addScanFolder(uri)
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBackup(uri)
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Text("SETTINGS", fontFamily = DotMatrixFont, fontSize = 22.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { showBeta = true }) {
                    Text("BETA", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textPrimary)
                }
            }
            NothingHairlineDivider()

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SectionHeader("APPEARANCE & UI")
                    Spacer(Modifier.height(8.dp))
                    NothingSegmentedControl(
                        items = listOf("SYS", "DARK", "LIGHT", "AMOLED"),
                        selectedIndex = settings.themeMode.ordinal,
                        onSelect = { vm.setThemeMode(ThemeMode.entries[it]) }
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("APP ICON", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (settings.appIcon == AppIconStyle.DEFAULT) 2.dp else 1.dp,
                                    color = if (settings.appIcon == AppIconStyle.DEFAULT) colors.textPrimary else colors.border,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { vm.setAppIcon(AppIconStyle.DEFAULT) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(androidx.compose.ui.graphics.Color.Black)
                                    .border(1.dp, colors.border, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("M", fontFamily = DotMatrixFont, fontSize = 18.sp, color = androidx.compose.ui.graphics.Color.White)
                            }
                            Text("DEFAULT", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.textPrimary)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (settings.appIcon == AppIconStyle.LUMIV) 2.dp else 1.dp,
                                    color = if (settings.appIcon == AppIconStyle.LUMIV) colors.textPrimary else colors.border,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { vm.setAppIcon(AppIconStyle.LUMIV) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_alt_fg),
                                contentDescription = "Lumiv Icon",
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Text("LUMIV", fontFamily = SpaceMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = colors.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ToggleRow("DYNAMIC COLOR (MATERIAL YOU)", settings.dynamicColor) { vm.setDynamicColor(it) }
                    ToggleRow("COLOR ARTWORK (ORIGINAL)", !settings.grayscaleArtwork) { vm.setGrayscaleArtwork(!it) }
                    ToggleRow("ART-DRIVEN NOW PLAYING BACKDROP", settings.artDrivenBackdrop) { vm.setArtDrivenBackdrop(it) }
                    OutlinedButton(
                        onClick = {
                            val rotated = settings.libraryTabsOrder.drop(1) + settings.libraryTabsOrder.first()
                            vm.setLibraryTabsOrder(rotated)
                            vm.showMessage("TAB ORDER: ${rotated.joinToString(" · ")}")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ROTATE LIBRARY TABS (${settings.libraryTabsOrder.first()})", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textPrimary)
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("AUDIO & TRANSITIONS")
                    Spacer(Modifier.height(6.dp))
                    ToggleRow("SPATIAL AUDIO (ATMOS / VIRTUALIZER)", settings.spatialAudioEnabled) { vm.setSpatialAudio(it) }
                    Text("SONG TRANSITION MODE", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    NothingSegmentedControl(
                        items = listOf("STANDARD", "CROSSFADE", "AUTOMIX"),
                        selectedIndex = settings.transitionMode.ordinal,
                        onSelect = { vm.setTransitionMode(TransitionMode.entries[it]) }
                    )
                    if (settings.transitionMode == TransitionMode.CROSSFADE) {
                        Spacer(Modifier.height(8.dp))
                        Text("CROSSFADE: ${settings.crossfadeMs / 1000}S", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                        Slider(
                            value = settings.crossfadeMs.toFloat(),
                            onValueChange = { vm.setCrossfadeMs((it / 1000).toInt() * 1000) },
                            valueRange = 1000f..12000f,
                            colors = SliderDefaults.colors(thumbColor = colors.textPrimary, activeTrackColor = colors.textPrimary)
                        )
                    }
                    if (settings.transitionMode == TransitionMode.AUTOMIX) {
                        Spacer(Modifier.height(6.dp))
                        ToggleRow("AUTOMIX (SHUFFLE & PLAYLISTS)", settings.autoMixEnabled) { vm.setAutoMixEnabled(it) }
                        if (settings.autoMixEnabled) {
                            Text("TRANSITION LENGTH", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                            Spacer(Modifier.height(4.dp))
                            NothingSegmentedControl(
                                items = listOf("SHORT", "AUTO", "LONG"),
                                selectedIndex = settings.autoMixLength.ordinal,
                                onSelect = { vm.setAutoMixLength(AutoMixLength.entries[it]) }
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "ANALYZED $analyzedCount / ${allSongs.size} SONGS",
                                    fontFamily = SpaceMonoFont,
                                    fontSize = 10.sp,
                                    color = colors.textSecondary
                                )
                                OutlinedButton(onClick = { vm.triggerAutoMixReanalysis() }) {
                                    Text("RE-ANALYZE", fontFamily = SpaceMonoFont, fontSize = 9.sp, color = colors.textPrimary)
                                }
                            }
                            Text(
                                "OFFLINE BPM, KEY (CAMELOT), INTRO/OUTRO & BASS-SWAP BLENDING. OFF FOR ALBUMS & GAPLESS.",
                                fontFamily = SpaceMonoFont,
                                fontSize = 9.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                    ToggleRow("GAPLESS PLAYBACK", settings.gaplessEnabled) { vm.setGapless(it) }
                    ToggleRow("AUTOPLAY SIMILAR TRACKS", settings.autoPlayEnabled) { vm.setAutoPlay(it) }
                    Text("DEFAULT SPEED: ${"%.2f".format(settings.defaultPlaybackSpeed)}x", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                    Slider(
                        value = settings.defaultPlaybackSpeed,
                        onValueChange = { vm.setDefaultSpeed((it * 20).toInt() / 20f) },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = colors.textPrimary, activeTrackColor = colors.textPrimary)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showEq = true }, modifier = Modifier.weight(1f)) {
                            Text("EQUALIZER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS)) }
                                    .onFailure { vm.showMessage("CAST UNAVAILABLE") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("CAST / AUDIO", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                        }
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("ARTWORK & DEEZER")
                    ToggleRow("DEEZER ARTIST IMAGES (ONLINE CACHE)", settings.autoFetchArtistArt) { vm.setAutoFetchArtistArt(it) }
                    OutlinedButton(onClick = { vm.clearArtistArtCache() }, modifier = Modifier.fillMaxWidth()) {
                        Text("CLEAR ARTIST ARTWORK CACHE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("WIDGETS")
                    Spacer(Modifier.height(6.dp))
                    var defaultWidgetTheme by remember { mutableStateOf(WidgetStateStore.getDefaultTheme(context)) }
                    Text("DEFAULT WIDGET LOOK", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    NothingSegmentedControl(
                        items = listOf("SYS", "BLACK", "WHITE", "TRANS"),
                        selectedIndex = defaultWidgetTheme.ordinal,
                        onSelect = { idx ->
                            val opt = WidgetThemeOption.entries[idx]
                            defaultWidgetTheme = opt
                            WidgetStateStore.setDefaultTheme(context, opt)
                            WidgetUpdater.refreshAll(context)
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            WidgetUpdater.refreshAll(context)
                            vm.showMessage("WIDGETS REFRESHED")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("REFRESH ALL WIDGETS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "10 MONOCHROME DOT-MATRIX WIDGETS: LONG-PRESS HOME SCREEN -> WIDGETS -> MONOTONE. LONG-PRESS ANY WIDGET TO SWITCH BETWEEN SYSTEM, BLACK, WHITE, OR TRANSPARENT.",
                        fontFamily = SpaceMonoFont,
                        fontSize = 9.sp,
                        color = colors.textSecondary
                    )
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("LYRICS & HAPTICS")
                    ToggleRow("HAPTIC FEEDBACK", settings.hapticsEnabled) { vm.setHaptics(it) }
                    ToggleRow("MUSIC HAPTICS (PHONE VIBRATION)", settings.musicHapticsEnabled) { vm.setMusicHaptics(it) }
                    if (settings.musicHapticsEnabled) {
                        Text("HAPTIC MIX", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        NothingSegmentedControl(
                            items = listOf("FULL MIX", "VOCALS ONLY"),
                            selectedIndex = settings.hapticMode.ordinal,
                            onSelect = { vm.setHapticMode(HapticMode.entries[it]) }
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("HAPTIC INTENSITY", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                        Spacer(Modifier.height(4.dp))
                        NothingSegmentedControl(
                            items = listOf("LIGHT", "MEDIUM", "STRONG"),
                            selectedIndex = settings.hapticIntensity.ordinal,
                            onSelect = { vm.setHapticIntensity(HapticIntensity.entries[it]) }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    ToggleRow("MECHANICAL CLICK SOUND", settings.clickSoundEnabled) { vm.setClickSound(it) }
                    ToggleRow("AUTO-FETCH LRCLIB LYRICS", settings.autoFetchLyrics) { vm.setAutoFetchLyrics(it) }
                    ToggleRow("SHOW PRONUNCIATION (ROMANIZE)", settings.showPronunciation) { vm.setShowPronunciation(it) }
                    ToggleRow("CANVAS LOOPING VISUALS", settings.showCanvasVisuals) { vm.setShowCanvasVisuals(it) }
                    Text("LYRICS TEXT SIZE: ${settings.lyricsFontSizeSp.toInt()}SP", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                    Slider(
                        value = settings.lyricsFontSizeSp,
                        onValueChange = { vm.setLyricsFontSize(it) },
                        valueRange = 16f..34f,
                        colors = SliderDefaults.colors(thumbColor = colors.textPrimary, activeTrackColor = colors.textPrimary)
                    )
                    OutlinedButton(onClick = { vm.startBulkLyricsFetch() }, modifier = Modifier.fillMaxWidth()) {
                        Text(bulkProgress ?: "BULK FETCH LIBRARY LYRICS (ONLINE)", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("LIBRARY & PINS")
                    Spacer(Modifier.height(6.dp))
                    Text("PIN DEFAULT ACTION", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    NothingSegmentedControl(
                        items = listOf("PLAY", "SHUFFLE", "OPEN"),
                        selectedIndex = settings.pinDefaultAction.ordinal,
                        onSelect = { vm.setPinDefaultAction(PinAction.entries[it]) }
                    )
                    Spacer(Modifier.height(8.dp))
                    ToggleRow("MULTI-ARTIST PARSING (; / FEAT.)", settings.multiArtistParsing) { vm.setMultiArtistParsing(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { folderPicker.launch(null) }, modifier = Modifier.weight(1f)) {
                            Text("ADD FOLDER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                        }
                        OutlinedButton(onClick = { vm.scanLibrary() }, modifier = Modifier.weight(1f)) {
                            Text("FORCE RESCAN", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                        }
                    }
                    settings.scanFolders.forEach { folder ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(folder.takeLast(36), fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, modifier = Modifier.weight(1f))
                            IconButton(onClick = { vm.removeScanFolder(folder) }) { Icon(Icons.Default.Delete, contentDescription = "Remove", tint = colors.textMuted) }
                        }
                    }
                    if (settings.excludedFolders.isNotEmpty()) {
                        Text("EXCLUDED FOLDERS", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                        settings.excludedFolders.forEach { ex ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(ex.takeLast(36), fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textMuted, modifier = Modifier.weight(1f))
                                IconButton(onClick = { vm.removeExcludedFolder(ex) }) { Icon(Icons.Default.Delete, contentDescription = "Restore", tint = colors.textMuted) }
                            }
                        }
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("BACKUP & STATS")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { exportLauncher.launch("monotone_backup.json") }, modifier = Modifier.weight(1f)) {
                            Text("EXPORT JSON", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                        }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.weight(1f)) {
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
                    SectionHeader("IN-APP UPDATES")
                    Spacer(Modifier.height(6.dp))
                    val updateState by vm.updateState.collectAsState()
                    Text(
                        "INSTALLED: v${BuildConfig.VERSION_NAME} (BUILD ${BuildConfig.VERSION_CODE}) · PERSISTENT SIGNING KEY",
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    when (val u = updateState) {
                        is UpdateState.Idle -> {
                            OutlinedButton(onClick = { vm.checkForUpdates() }, modifier = Modifier.fillMaxWidth()) {
                                Text("CHECK FOR UPDATES", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                            }
                        }
                        is UpdateState.Checking -> {
                            OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                                Text("CHECKING GITHUB RELEASES...", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textSecondary)
                            }
                        }
                        is UpdateState.UpToDate -> {
                            OutlinedButton(onClick = { vm.checkForUpdates() }, modifier = Modifier.fillMaxWidth()) {
                                Text("UP TO DATE (${u.currentVersion}) · CHECK AGAIN", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                            }
                        }
                        is UpdateState.Available -> {
                            NothingOutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("UPDATE AVAILABLE: ${u.version}", fontFamily = DotMatrixFont, fontSize = 15.sp, color = colors.textPrimary)
                                    if (u.notes.isNotBlank()) {
                                        Text(u.notes, fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, maxLines = 4)
                                    }
                                    OutlinedButton(onClick = { vm.downloadAndInstallUpdate(u.downloadUrl) }, modifier = Modifier.fillMaxWidth()) {
                                        Text("DOWNLOAD & INSTALL (${(u.assetSizeBytes / 1048576L).coerceAtLeast(1)} MB)", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                                    }
                                }
                            }
                        }
                        is UpdateState.Downloading -> {
                            Text("DOWNLOADING APK: ${u.progressPct}%", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textPrimary)
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { u.progressPct / 100f },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                color = colors.textPrimary,
                                trackColor = colors.divider
                            )
                        }
                        is UpdateState.ReadyToInstall -> {
                            OutlinedButton(onClick = { vm.installDownloadedUpdate(u.apkFile) }, modifier = Modifier.fillMaxWidth()) {
                                Text("TAP TO INSTALL UPDATE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                            }
                        }
                        is UpdateState.Error -> {
                            Text(u.message.uppercase(), fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary)
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(onClick = { vm.checkForUpdates() }, modifier = Modifier.fillMaxWidth()) {
                                Text("RETRY UPDATE CHECK", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                            }
                        }
                    }
                }

                item {
                    NothingHairlineDivider()
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("ABOUT // FORMATS")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "MONOTONE v2.0.0\n" +
                            "OFFLINE-FIRST MONOCHROME PLAYER.\n" +
                            "DECODERS: MEDIA3 EXOPLAYER + MIDI + JELLYFIN FFMPEG (MP3, FLAC, ALAC, WAV, APE, AAC, M4A, OGG, OPUS, MKA, AMR, MIDI, WMA, AC3, DTS).\n" +
                            "SPATIAL AUDIO USES ANDROID SPATIALIZER ON COMPATIBLE HARDWARE & VIRTUALIZER FALLBACK.",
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
            text = { Text("THIS WILL CLEAR ALL MONTHLY, YEARLY, AND ALL-TIME LISTENING STATS.", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textSecondary) },
            confirmButton = { TextButton(onClick = { vm.resetStats(); showResetConfirm = false }) { Text("RESET", fontFamily = SpaceMonoFont, color = colors.textPrimary) } },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("CANCEL", fontFamily = SpaceMonoFont, color = colors.textSecondary) } }
        )
    }

    if (showBeta) {
        BetaChangelogSheet(onDismiss = { showBeta = false })
    }

    if (showEq) {
        EqualizerSheet(vm = vm, initialEnabled = settings.eqEnabled, initialBands = settings.eqBands, audioSessionId = playback.audioSessionId, onDismiss = { showEq = false })
    }
}

@Composable
private fun SectionHeader(title: String) {
    val colors = LocalNothingColors.current
    Text(text = title, fontFamily = DotMatrixFont, fontSize = 15.sp, color = colors.textPrimary)
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalNothingColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
