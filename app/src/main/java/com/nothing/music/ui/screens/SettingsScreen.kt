package com.nothing.music.ui.screens

import com.nothing.music.ui.theme.MonotonePredictiveBackHandler

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nothing.music.BuildConfig
import com.nothing.music.data.prefs.AlbumScreenStyle
import com.nothing.music.data.prefs.AutoMixLength
import com.nothing.music.data.prefs.HapticIntensity
import com.nothing.music.data.prefs.HapticMode
import com.nothing.music.data.prefs.HomeScreenStyle
import com.nothing.music.data.prefs.LyricsStyle
import com.nothing.music.data.prefs.NowPlayingStyle
import com.nothing.music.data.prefs.PinAction
import com.nothing.music.data.prefs.ThemeMode
import com.nothing.music.data.prefs.TransitionMode
import com.nothing.music.data.update.UpdateState
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.components.DotGridBackground
import com.nothing.music.ui.components.NothingHairlineDivider
import com.nothing.music.ui.components.NothingOutlinedCard
import com.nothing.music.ui.components.NothingSegmentedControl
import com.nothing.music.ui.theme.DotMatrixFont
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.NothingRed
import com.nothing.music.ui.theme.SpaceMonoFont
import com.nothing.music.widget.WidgetStateStore
import com.nothing.music.widget.WidgetThemeOption
import com.nothing.music.widget.WidgetUpdater

private enum class SettingsSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val keywords: String
) {
    APPEARANCE(
        title = "Appearance & Design",
        subtitle = "Theme, dynamic color, artwork & tabs",
        icon = Icons.Rounded.Palette,
        tint = Color(0xFF7C8CFF),
        keywords = "appearance theme sys dark light amoled dynamic color material you grayscale artwork backdrop rotate library tabs ui"
    ),
    STYLES(
        title = "Screen Styles",
        subtitle = "Home, now playing, album & lyrics",
        icon = Icons.Rounded.Style,
        tint = Color(0xFFE57A9E),
        keywords = "styles screen home screen default immersive now playing spatial vinyl pixel glass liquid apple moody material album lyrics layout"
    ),
    AUDIO(
        title = "Player & Audio",
        subtitle = "Spatial audio, crossfade, AutoMix & EQ",
        icon = Icons.Rounded.GraphicEq,
        tint = Color(0xFF4FB8A8),
        keywords = "audio player spatial atmos virtualizer transition standard crossfade automix camelot bpm analyze gapless autoplay speed equalizer eq cast"
    ),
    HAPTICS_LYRICS(
        title = "Lyrics & Haptics",
        subtitle = "Vibration, clicks, LRCLIB & text size",
        icon = Icons.Rounded.Lyrics,
        tint = Color(0xFFF0A259),
        keywords = "lyrics haptics feedback vibration full mix vocals light medium strong mechanical click sound lrclib auto fetch pronunciation romanize font size bulk fetch"
    ),
    CANVAS(
        title = "Canvas Loops",
        subtitle = "Looping visuals & local video folder",
        icon = Icons.Rounded.Movie,
        tint = Color(0xFF9B7CE8),
        keywords = "canvas loops looping visuals video local mp4 webm folder rescan clear matched"
    ),
    WIDGETS(
        title = "Widgets",
        subtitle = "Widget Studio, theme look & refresh",
        icon = Icons.Rounded.Widgets,
        tint = Color(0xFF5FA8E8),
        keywords = "widgets studio default look theme sys blk wht trn adpt adaptive refresh catalog"
    ),
    LIBRARY(
        title = "Library & Folders",
        subtitle = "Pin action, multi-artist & scan folders",
        icon = Icons.Rounded.FolderOpen,
        tint = Color(0xFF66B86C),
        keywords = "library folders pins pin default action play shuffle open multi artist parsing feat add folder force rescan excluded restore"
    ),
    ARTWORK(
        title = "Artwork & Cache",
        subtitle = "Deezer artist images & cache cleanup",
        icon = Icons.Rounded.Image,
        tint = Color(0xFFD9806C),
        keywords = "artwork deezer artist images online cache clear"
    ),
    BACKUP_STATS(
        title = "Backup & Stats",
        subtitle = "Export .mntn, daily mixes & stats reset",
        icon = Icons.Rounded.Backup,
        tint = Color(0xFF8AA2B5),
        keywords = "backup restore mntn export import daily mixes regenerate reset listening stats"
    ),
    UPDATES_ABOUT(
        title = "App & Updates",
        subtitle = "Version, GitHub updates & formats",
        icon = Icons.Rounded.Info,
        tint = NothingRed,
        keywords = "updates github apk download install check version about formats decoders ffmpeg midi flac alac wav ape aac ogg opus mka amr wma ac3 dts spatializer"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: MainViewModel,
    onBack: () -> Unit
) {
    val colors = LocalNothingColors.current
    val context = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val canvasMatchedCount by vm.canvasMatchedCount.collectAsStateWithLifecycle()
    val allSongs by vm.allSongs.collectAsStateWithLifecycle()
    val analyzedCount by vm.analyzedSongCount.collectAsStateWithLifecycle()
    val bulkProgress by vm.bulkLyricsProgress.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()

    var activeSection by remember { mutableStateOf<SettingsSection?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showEq by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showBeta by remember { mutableStateOf(false) }
    var showBackupRestore by remember { mutableStateOf(false) }
    var showWidgetStudio by remember { mutableStateOf(false) }
    var activeStylePicker by remember { mutableStateOf<String?>(null) }

    val canvasFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            vm.setCanvasFolderUri(uri.toString())
        }
    }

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

    MonotonePredictiveBackHandler(
        enabled = showEq || showBeta || showResetConfirm || showBackupRestore || showWidgetStudio || activeSection != null
    ) {
        when {
            showEq -> showEq = false
            showBeta -> showBeta = false
            showResetConfirm -> showResetConfirm = false
            showBackupRestore -> showBackupRestore = false
            showWidgetStudio -> showWidgetStudio = false
            activeSection != null -> activeSection = null
        }
    }

    val activeWidgetCount = remember(showWidgetStudio) { WidgetStateStore.getActiveWidgets(context).size }
    val studioProgressMode = remember(showWidgetStudio) { WidgetStateStore.getProgressMode(context) }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        DotGridBackground()
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header with smooth animated title transition
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (activeSection != null) activeSection = null else onBack()
                    }
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textPrimary
                    )
                }
                AnimatedContent(
                    targetState = activeSection,
                    transitionSpec = {
                        val entering = targetState != null
                        if (entering) {
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 6 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 8 } + fadeOut(tween(140)))
                        } else {
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 8 } + fadeIn(tween(200))) togetherWith
                                (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { it / 6 } + fadeOut(tween(140)))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = "settings_header_title"
                ) { section ->
                    Text(
                        text = section?.title?.uppercase() ?: "SETTINGS",
                        fontFamily = DotMatrixFont,
                        fontSize = if (section != null) 18.sp else 22.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activeSection == null) {
                    OutlinedButton(onClick = { showBeta = true }) {
                        Text("BETA", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textPrimary)
                    }
                }
            }
            NothingHairlineDivider()

            // Animated navigation between Hub and Section Sub-Pages
            AnimatedContent(
                targetState = activeSection,
                transitionSpec = {
                    val forward = targetState != null
                    if (forward) {
                        (slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { (it * 0.28f).toInt() } + fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -(it * 0.14f).toInt() } + fadeOut(tween(160)))
                    } else {
                        (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -(it * 0.14f).toInt() } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { (it * 0.28f).toInt() } + fadeOut(tween(160)))
                    }
                },
                modifier = Modifier.weight(1f),
                label = "settings_page_transition"
            ) { section ->
                if (section == null) {
                    SettingsHubView(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        activeWidgetCount = activeWidgetCount,
                        totalWidgetCount = WidgetStateStore.catalog.size,
                        canvasEnabled = settings.canvasEnabled,
                        canvasMatchedCount = canvasMatchedCount,
                        nowPlayingStyleLabel = settings.nowPlayingStyle.name,
                        themeModeLabel = settings.themeMode.name,
                        updateAvailable = updateState is UpdateState.Available,
                        onOpenSection = { activeSection = it },
                        onOpenWidgetStudio = { showWidgetStudio = true }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            when (section) {
                                SettingsSection.APPEARANCE -> {
                                    SettingsSectionCard {
                                        SubSectionLabel("THEME MODE")
                                        Spacer(Modifier.height(6.dp))
                                        NothingSegmentedControl(
                                            items = listOf("SYS", "DARK", "LIGHT", "AMOLED"),
                                            selectedIndex = settings.themeMode.ordinal,
                                            onSelect = { vm.setThemeMode(ThemeMode.entries[it]) }
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        SettingsInnerDivider()
                                        ToggleRow("DYNAMIC COLOR (MATERIAL YOU)", settings.dynamicColor) { vm.setDynamicColor(it) }
                                        ToggleRow("COLOR ARTWORK (ORIGINAL)", !settings.grayscaleArtwork) { vm.setGrayscaleArtwork(!it) }
                                        ToggleRow("ART-DRIVEN NOW PLAYING BACKDROP", settings.artDrivenBackdrop) { vm.setArtDrivenBackdrop(it) }
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = {
                                                val rotated = settings.libraryTabsOrder.drop(1) + settings.libraryTabsOrder.first()
                                                vm.setLibraryTabsOrder(rotated)
                                                vm.showMessage("TAB ORDER: ${rotated.joinToString(" · ")}")
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                "ROTATE LIBRARY TABS (${settings.libraryTabsOrder.first()})",
                                                fontFamily = SpaceMonoFont,
                                                fontSize = 10.sp,
                                                color = colors.textPrimary
                                            )
                                        }
                                    }
                                }

                                SettingsSection.STYLES -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        StyleCategoryCard(
                                            icon = Icons.Rounded.Home,
                                            title = "Home Screen Style",
                                            subtitle = "Switch between Monotone's dot-matrix home and the full-bleed Immersive feed.",
                                            selectedLabel = settings.homeScreenStyle.name.lowercase().replaceFirstChar { it.uppercase() },
                                            onClick = { activeStylePicker = "HOME" }
                                        )
                                        StyleCategoryCard(
                                            icon = Icons.Rounded.PlayCircle,
                                            title = "Now Playing Style",
                                            subtitle = "Choose the player layout, backdrop, and controls shown during playback.",
                                            selectedLabel = settings.nowPlayingStyle.name.lowercase().replaceFirstChar { it.uppercase() },
                                            onClick = { activeStylePicker = "NOW_PLAYING" }
                                        )
                                        StyleCategoryCard(
                                            icon = Icons.Rounded.Album,
                                            title = "Album Screen Style",
                                            subtitle = "Pick how album detail headers and artwork are presented.",
                                            selectedLabel = settings.albumScreenStyle.name.lowercase().replaceFirstChar { it.uppercase() },
                                            onClick = { activeStylePicker = "ALBUM" }
                                        )
                                        StyleCategoryCard(
                                            icon = Icons.Rounded.Lyrics,
                                            title = "Lyrics Screen Style",
                                            subtitle = "Choose between classic dot-matrix lyrics and the ambient backdrop.",
                                            selectedLabel = settings.lyricsStyle.name.lowercase().replaceFirstChar { it.uppercase() },
                                            onClick = { activeStylePicker = "LYRICS" }
                                        )
                                    }
                                }

                                SettingsSection.AUDIO -> {
                                    SettingsSectionCard {
                                        ToggleRow("SPATIAL AUDIO (ATMOS / VIRTUALIZER)", settings.spatialAudioEnabled) { vm.setSpatialAudio(it) }
                                        SettingsInnerDivider()
                                        Spacer(Modifier.height(6.dp))
                                        SubSectionLabel("SONG TRANSITION MODE")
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
                                                SubSectionLabel("TRANSITION LENGTH")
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
                                        Spacer(Modifier.height(6.dp))
                                        SettingsInnerDivider()
                                        ToggleRow("GAPLESS PLAYBACK", settings.gaplessEnabled) { vm.setGapless(it) }
                                        ToggleRow("AUTOPLAY SIMILAR TRACKS", settings.autoPlayEnabled) { vm.setAutoPlay(it) }
                                        Spacer(Modifier.height(6.dp))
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
                                }

                                SettingsSection.HAPTICS_LYRICS -> {
                                    SettingsSectionCard {
                                        SubSectionLabel("HAPTICS & SOUND")
                                        Spacer(Modifier.height(4.dp))
                                        ToggleRow("HAPTIC FEEDBACK", settings.hapticsEnabled) { vm.setHaptics(it) }
                                        ToggleRow("MUSIC HAPTICS (PHONE VIBRATION)", settings.musicHapticsEnabled) { vm.setMusicHaptics(it) }
                                        if (settings.musicHapticsEnabled) {
                                            Spacer(Modifier.height(4.dp))
                                            SubSectionLabel("HAPTIC MIX")
                                            Spacer(Modifier.height(4.dp))
                                            NothingSegmentedControl(
                                                items = listOf("FULL MIX", "VOCALS ONLY"),
                                                selectedIndex = settings.hapticMode.ordinal,
                                                onSelect = { vm.setHapticMode(HapticMode.entries[it]) }
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            SubSectionLabel("HAPTIC INTENSITY")
                                            Spacer(Modifier.height(4.dp))
                                            NothingSegmentedControl(
                                                items = listOf("LIGHT", "MEDIUM", "STRONG"),
                                                selectedIndex = settings.hapticIntensity.ordinal,
                                                onSelect = { vm.setHapticIntensity(HapticIntensity.entries[it]) }
                                            )
                                            Spacer(Modifier.height(6.dp))
                                        }
                                        ToggleRow("MECHANICAL CLICK SOUND", settings.clickSoundEnabled) { vm.setClickSound(it) }
                                        SettingsInnerDivider()
                                        Spacer(Modifier.height(6.dp))
                                        SubSectionLabel("LYRICS")
                                        Spacer(Modifier.height(4.dp))
                                        ToggleRow("AUTO-FETCH LRCLIB LYRICS", settings.autoFetchLyrics) { vm.setAutoFetchLyrics(it) }
                                        ToggleRow("SHOW ENGLISH TRANSLATION", settings.showTranslation) { vm.setShowTranslation(it) }
                                        ToggleRow("SHOW PRONUNCIATION (ROMANIZE)", settings.showPronunciation) { vm.setShowPronunciation(it) }
                                        Spacer(Modifier.height(6.dp))
                                        Text("LYRICS TEXT SIZE: ${settings.lyricsFontSizeSp.toInt()}SP", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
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
                                }

                                SettingsSection.CANVAS -> {
                                    SettingsSectionCard {
                                        ToggleRow("CANVAS LOOPING VISUALS", settings.showCanvasVisuals) { vm.setShowCanvasVisuals(it) }
                                        SettingsInnerDivider()
                                        ToggleRow("CANVAS VIDEO LOOPS (LOCAL)", settings.canvasEnabled) { vm.setCanvasEnabled(it) }
                                        if (settings.canvasEnabled) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                val folderStatus = if (settings.canvasFolderUri.isNullOrBlank()) {
                                                    "No folder selected (.mp4 / .webm)"
                                                } else {
                                                    "Matched $canvasMatchedCount local video(s)"
                                                }
                                                Text(
                                                    folderStatus,
                                                    fontFamily = SpaceMonoFont,
                                                    fontSize = 10.sp,
                                                    color = colors.textSecondary
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    TextButton(onClick = { canvasFolderLauncher.launch(null) }) {
                                                        Text(
                                                            if (settings.canvasFolderUri.isNullOrBlank()) "PICK FOLDER" else "CHANGE FOLDER",
                                                            fontFamily = SpaceMonoFont,
                                                            fontSize = 10.sp,
                                                            color = colors.textPrimary
                                                        )
                                                    }
                                                    if (!settings.canvasFolderUri.isNullOrBlank()) {
                                                        TextButton(onClick = { vm.rescanCanvasFolder() }) {
                                                            Text("RESCAN", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textPrimary)
                                                        }
                                                        TextButton(onClick = { vm.clearCanvasMappings(); vm.setCanvasFolderUri(null) }) {
                                                            Text("CLEAR", fontFamily = SpaceMonoFont, fontSize = 10.sp, color = NothingRed)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "LOCAL .MP4 / .WEBM LOOPS PLAY BEHIND IMMERSIVE, GLASS, MOODY & SPATIAL NOW PLAYING SCREENS.",
                                            fontFamily = SpaceMonoFont,
                                            fontSize = 9.sp,
                                            color = colors.textSecondary,
                                            lineHeight = 14.sp
                                        )
                                    }
                                }

                                SettingsSection.WIDGETS -> {
                                    SettingsSectionCard {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(colors.background)
                                                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                                                .clickable { showWidgetStudio = true }
                                                .padding(horizontal = 14.dp, vertical = 14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "WIDGET STUDIO",
                                                    fontFamily = DotMatrixFont,
                                                    fontSize = 15.sp,
                                                    color = colors.textPrimary
                                                )
                                                Text(
                                                    "$activeWidgetCount ACTIVE · ${studioProgressMode.label.uppercase()} UPDATES · ${WidgetStateStore.catalog.size} STYLES",
                                                    fontFamily = SpaceMonoFont,
                                                    fontSize = 9.sp,
                                                    color = colors.textSecondary
                                                )
                                            }
                                            Text(
                                                "OPEN ->",
                                                fontFamily = SpaceMonoFont,
                                                fontSize = 10.sp,
                                                color = NothingRed
                                            )
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        var defaultWidgetTheme by remember { mutableStateOf(WidgetStateStore.getDefaultTheme(context)) }
                                        SubSectionLabel("DEFAULT WIDGET LOOK")
                                        Spacer(Modifier.height(6.dp))
                                        NothingSegmentedControl(
                                            items = listOf("SYS", "BLK", "WHT", "TRN", "ADPT"),
                                            selectedIndex = defaultWidgetTheme.ordinal.coerceIn(0, WidgetThemeOption.entries.lastIndex),
                                            onSelect = { idx ->
                                                val opt = WidgetThemeOption.entries[idx]
                                                defaultWidgetTheme = opt
                                                WidgetStateStore.setDefaultTheme(context, opt)
                                                WidgetUpdater.refreshAll(context)
                                            }
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        OutlinedButton(
                                            onClick = {
                                                WidgetUpdater.refreshAll(context)
                                                vm.showMessage("WIDGETS REFRESHED")
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("REFRESH ALL WIDGETS", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "OPEN WIDGET STUDIO TO ADD, CUSTOMIZE, AND TUNE PROGRESS BAR UPDATES FOR ALL ${WidgetStateStore.catalog.size} MONOTONE WIDGETS.",
                                            fontFamily = SpaceMonoFont,
                                            fontSize = 9.sp,
                                            color = colors.textSecondary,
                                            lineHeight = 14.sp
                                        )
                                    }
                                }

                                SettingsSection.LIBRARY -> {
                                    SettingsSectionCard {
                                        SubSectionLabel("PIN DEFAULT ACTION")
                                        Spacer(Modifier.height(6.dp))
                                        NothingSegmentedControl(
                                            items = listOf("PLAY", "SHUFFLE", "OPEN"),
                                            selectedIndex = settings.pinDefaultAction.ordinal,
                                            onSelect = { vm.setPinDefaultAction(PinAction.entries[it]) }
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        ToggleRow("MULTI-ARTIST PARSING (; / FEAT.)", settings.multiArtistParsing) { vm.setMultiArtistParsing(it) }
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { folderPicker.launch(null) }, modifier = Modifier.weight(1f)) {
                                                Text("ADD FOLDER", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                                            }
                                            OutlinedButton(onClick = { vm.scanLibrary() }, modifier = Modifier.weight(1f)) {
                                                Text("FORCE RESCAN", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                                            }
                                        }
                                        if (settings.scanFolders.isNotEmpty()) {
                                            Spacer(Modifier.height(10.dp))
                                            SubSectionLabel("SCAN FOLDERS")
                                            settings.scanFolders.forEach { folder ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(folder.takeLast(36), fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textSecondary, modifier = Modifier.weight(1f))
                                                    IconButton(onClick = { vm.removeScanFolder(folder) }) {
                                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = colors.textMuted)
                                                    }
                                                }
                                            }
                                        }
                                        if (settings.excludedFolders.isNotEmpty()) {
                                            Spacer(Modifier.height(8.dp))
                                            SubSectionLabel("EXCLUDED FOLDERS")
                                            settings.excludedFolders.forEach { ex ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(ex.takeLast(36), fontFamily = SpaceMonoFont, fontSize = 10.sp, color = colors.textMuted, modifier = Modifier.weight(1f))
                                                    IconButton(onClick = { vm.removeExcludedFolder(ex) }) {
                                                        Icon(Icons.Rounded.Delete, contentDescription = "Restore", tint = colors.textMuted)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                SettingsSection.ARTWORK -> {
                                    SettingsSectionCard {
                                        ToggleRow("DEEZER ARTIST IMAGES (ONLINE CACHE)", settings.autoFetchArtistArt) { vm.setAutoFetchArtistArt(it) }
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(onClick = { vm.clearArtistArtCache() }, modifier = Modifier.fillMaxWidth()) {
                                            Text("CLEAR ARTIST ARTWORK CACHE", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
                                        }
                                    }
                                }

                                SettingsSection.BACKUP_STATS -> {
                                    SettingsSectionCard {
                                        OutlinedButton(
                                            onClick = { showBackupRestore = true },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("BACKUP & RESTORE (.MNTN)", fontFamily = SpaceMonoFont, fontSize = 11.sp, color = colors.textPrimary)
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
                                }

                                SettingsSection.UPDATES_ABOUT -> {
                                    SettingsSectionCard {
                                        SubSectionLabel("IN-APP UPDATES")
                                        Spacer(Modifier.height(6.dp))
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
                                                            Text(
                                                                "DOWNLOAD & INSTALL (${(u.assetSizeBytes / 1048576L).coerceAtLeast(1)} MB)",
                                                                fontFamily = SpaceMonoFont,
                                                                fontSize = 11.sp,
                                                                color = colors.textPrimary
                                                            )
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
                                        Spacer(Modifier.height(10.dp))
                                        SettingsInnerDivider()
                                        Spacer(Modifier.height(8.dp))
                                        SubSectionLabel("ABOUT // FORMATS")
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "MONOTONE v${BuildConfig.VERSION_NAME}\n" +
                                                "OFFLINE-FIRST MONOCHROME PLAYER.\n" +
                                                "DECODERS: MEDIA3 EXOPLAYER + MIDI + JELLYFIN FFMPEG (MP3, FLAC, ALAC, WAV, APE, AAC, M4A, OGG, OPUS, MKA, AMR, MIDI, WMA, AC3, DTS).\n" +
                                                "SPATIAL AUDIO USES ANDROID SPATIALIZER ON COMPATIBLE HARDWARE & VIRTUALIZER FALLBACK.",
                                            fontFamily = SpaceMonoFont,
                                            fontSize = 10.sp,
                                            color = colors.textSecondary,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(88.dp))
                        }
                    }
                }
            }
        }
    }

    if (activeStylePicker != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val (sheetTitle, options, selectedIdx, onPick) = when (activeStylePicker) {
            "HOME" -> Quad(
                "Home Screen Style",
                listOf(
                    "Default" to "Classic Monotone dot-matrix home",
                    "Immersive" to "Full-bleed hero, Orbit grid & carousels",
                    "Moody" to "Dark canvas, emerald pills & pastel mixes",
                    "Playful" to "Adaptive hero pager, mood chips & mixes"
                ),
                settings.homeScreenStyle.ordinal,
                { idx: Int -> vm.setHomeScreenStyle(HomeScreenStyle.entries[idx]) }
            )
            "NOW_PLAYING" -> Quad(
                "Now Playing Style",
                listOf(
                    "Default" to "Classic monochrome card player",
                    "Immersive" to "Full-bleed art & optional Canvas video",
                    "Vinyl" to "Spinning record, tonearm & sleeve animation",
                    "Pixel" to "Warm pastel tonal pills & wavy seekbar",
                    "Glass" to "Frosted liquid glass & live volume slider",
                    "Moody" to "Adaptive dark gradient & green scrub accent",
                    "Material" to "Expressive tonal morphing buttons & wavy bar",
                    "Spatial" to "Full-bleed canvas, sparkle bar & inline queue"
                ),
                settings.nowPlayingStyle.ordinal,
                { idx: Int -> vm.setNowPlayingStyle(NowPlayingStyle.entries[idx]) }
            )
            "ALBUM" -> Quad(
                "Album Screen Style",
                listOf(
                    "Default" to "Classic album header & track list",
                    "Immersive" to "Edge-to-edge album artwork header",
                    "Ambient" to "Soft color-tinted ambient backdrop"
                ),
                settings.albumScreenStyle.ordinal,
                { idx: Int -> vm.setAlbumScreenStyle(AlbumScreenStyle.entries[idx]) }
            )
            else -> Quad(
                "Lyrics Screen Style",
                listOf(
                    "Default" to "Minimal monochrome synced lyrics",
                    "Ambient" to "Full-bleed blurred artwork behind lyrics"
                ),
                settings.lyricsStyle.ordinal,
                { idx: Int -> vm.setLyricsStyle(LyricsStyle.entries[idx]) }
            )
        }
        ModalBottomSheet(
            onDismissRequest = { activeStylePicker = null },
            sheetState = sheetState,
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = sheetTitle,
                    fontFamily = DotMatrixFont,
                    fontSize = 20.sp,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
                )
                options.forEachIndexed { idx, (label, desc) ->
                    val isSelected = idx == selectedIdx
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSelected) colors.invertedBg else colors.background.copy(alpha = 0.6f))
                            .border(
                                1.dp,
                                if (isSelected) colors.invertedBg else colors.border.copy(alpha = 0.55f),
                                RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                onPick(idx)
                                activeStylePicker = null
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                fontFamily = SpaceMonoFont,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) colors.invertedText else colors.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = desc,
                                fontFamily = SpaceMonoFont,
                                fontSize = 10.sp,
                                color = if (isSelected) colors.invertedText.copy(alpha = 0.78f) else colors.textSecondary
                            )
                        }
                        if (isSelected) {
                            Spacer(Modifier.width(10.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = colors.invertedText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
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

    if (showBackupRestore) {
        BackupRestoreScreen(vm = vm, onBack = { showBackupRestore = false })
    }

    if (showWidgetStudio) {
        WidgetStudioScreen(
            onBack = { showWidgetStudio = false },
            onShowMessage = { vm.showMessage(it) }
        )
    }

    if (showEq) {
        val playback by vm.playbackState.collectAsStateWithLifecycle()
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
private fun SettingsHubView(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    activeWidgetCount: Int,
    totalWidgetCount: Int,
    canvasEnabled: Boolean,
    canvasMatchedCount: Int,
    nowPlayingStyleLabel: String,
    themeModeLabel: String,
    updateAvailable: Boolean,
    onOpenSection: (SettingsSection) -> Unit,
    onOpenWidgetStudio: () -> Unit
) {
    val colors = LocalNothingColors.current
    val trimmed = searchQuery.trim().lowercase()
    val filteredSections = remember(trimmed) {
        if (trimmed.isEmpty()) emptyList()
        else SettingsSection.entries.filter {
            it.title.lowercase().contains(trimmed) ||
                it.subtitle.lowercase().contains(trimmed) ||
                it.keywords.contains(trimmed)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Rounded Search Settings pill bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border.copy(alpha = 0.7f), RoundedCornerShape(25.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = "Search settings",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            "Search settings",
                            fontFamily = SpaceMonoFont,
                            fontSize = 13.sp,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.textPrimary,
                            fontFamily = SpaceMonoFont,
                            fontSize = 13.sp
                        ),
                        cursorBrush = SolidColor(colors.textPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (trimmed.isNotEmpty()) {
            item {
                if (filteredSections.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "NO SETTINGS FOUND",
                            fontFamily = SpaceMonoFont,
                            fontSize = 12.sp,
                            color = colors.textMuted
                        )
                    }
                } else {
                    SettingsGroupCard {
                        filteredSections.forEachIndexed { idx, sec ->
                            SettingsHubRow(
                                icon = sec.icon,
                                tint = sec.tint,
                                title = sec.title,
                                subtitle = sec.subtitle,
                                badge = if (sec == SettingsSection.UPDATES_ABOUT && updateAvailable) "NEW" else null,
                                onClick = { onOpenSection(sec) }
                            )
                            if (idx < filteredSections.lastIndex) {
                                SettingsRowDivider()
                            }
                        }
                    }
                }
            }
        } else {
            // Group 1: Look and feel
            item {
                GroupLabel("LOOK AND FEEL")
                Spacer(Modifier.height(8.dp))
                SettingsGroupCard {
                    SettingsHubRow(
                        icon = SettingsSection.APPEARANCE.icon,
                        tint = SettingsSection.APPEARANCE.tint,
                        title = SettingsSection.APPEARANCE.title,
                        subtitle = "$themeModeLabel theme · dynamic color & tabs",
                        onClick = { onOpenSection(SettingsSection.APPEARANCE) }
                    )
                    SettingsRowDivider()
                    SettingsHubRow(
                        icon = SettingsSection.STYLES.icon,
                        tint = SettingsSection.STYLES.tint,
                        title = SettingsSection.STYLES.title,
                        subtitle = "$nowPlayingStyleLabel player · album & lyrics",
                        onClick = { onOpenSection(SettingsSection.STYLES) }
                    )
                }
            }

            // Group 2: Studios (2-column quick cards like Levyra)
            item {
                GroupLabel("STUDIOS")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StudioQuickCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Widgets,
                        tint = Color(0xFF5FA8E8),
                        title = "Widget Studio",
                        subtitle = "$activeWidgetCount active · $totalWidgetCount styles",
                        onClick = onOpenWidgetStudio
                    )
                    StudioQuickCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.AutoAwesome,
                        tint = Color(0xFF9B7CE8),
                        title = "Canvas Loops",
                        subtitle = if (canvasEnabled) "$canvasMatchedCount matched" else "Off · local video",
                        onClick = { onOpenSection(SettingsSection.CANVAS) }
                    )
                }
            }

            // Group 3: Listening
            item {
                GroupLabel("LISTENING")
                Spacer(Modifier.height(8.dp))
                SettingsGroupCard {
                    SettingsHubRow(
                        icon = SettingsSection.AUDIO.icon,
                        tint = SettingsSection.AUDIO.tint,
                        title = SettingsSection.AUDIO.title,
                        subtitle = SettingsSection.AUDIO.subtitle,
                        onClick = { onOpenSection(SettingsSection.AUDIO) }
                    )
                    SettingsRowDivider()
                    SettingsHubRow(
                        icon = SettingsSection.HAPTICS_LYRICS.icon,
                        tint = SettingsSection.HAPTICS_LYRICS.tint,
                        title = SettingsSection.HAPTICS_LYRICS.title,
                        subtitle = SettingsSection.HAPTICS_LYRICS.subtitle,
                        onClick = { onOpenSection(SettingsSection.HAPTICS_LYRICS) }
                    )
                }
            }

            // Group 4: Library and content
            item {
                GroupLabel("LIBRARY AND CONTENT")
                Spacer(Modifier.height(8.dp))
                SettingsGroupCard {
                    SettingsHubRow(
                        icon = SettingsSection.LIBRARY.icon,
                        tint = SettingsSection.LIBRARY.tint,
                        title = SettingsSection.LIBRARY.title,
                        subtitle = SettingsSection.LIBRARY.subtitle,
                        onClick = { onOpenSection(SettingsSection.LIBRARY) }
                    )
                    SettingsRowDivider()
                    SettingsHubRow(
                        icon = SettingsSection.ARTWORK.icon,
                        tint = SettingsSection.ARTWORK.tint,
                        title = SettingsSection.ARTWORK.title,
                        subtitle = SettingsSection.ARTWORK.subtitle,
                        onClick = { onOpenSection(SettingsSection.ARTWORK) }
                    )
                    SettingsRowDivider()
                    SettingsHubRow(
                        icon = SettingsSection.WIDGETS.icon,
                        tint = SettingsSection.WIDGETS.tint,
                        title = SettingsSection.WIDGETS.title,
                        subtitle = SettingsSection.WIDGETS.subtitle,
                        onClick = { onOpenSection(SettingsSection.WIDGETS) }
                    )
                    SettingsRowDivider()
                    SettingsHubRow(
                        icon = SettingsSection.BACKUP_STATS.icon,
                        tint = SettingsSection.BACKUP_STATS.tint,
                        title = SettingsSection.BACKUP_STATS.title,
                        subtitle = SettingsSection.BACKUP_STATS.subtitle,
                        onClick = { onOpenSection(SettingsSection.BACKUP_STATS) }
                    )
                }
            }

            // Group 5: System
            item {
                GroupLabel("SYSTEM")
                Spacer(Modifier.height(8.dp))
                SettingsGroupCard {
                    SettingsHubRow(
                        icon = SettingsSection.UPDATES_ABOUT.icon,
                        tint = SettingsSection.UPDATES_ABOUT.tint,
                        title = SettingsSection.UPDATES_ABOUT.title,
                        subtitle = "v${BuildConfig.VERSION_NAME} · updates & formats",
                        badge = if (updateAvailable) "NEW" else null,
                        onClick = { onOpenSection(SettingsSection.UPDATES_ABOUT) }
                    )
                }
                Spacer(Modifier.height(80.dp))
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    val colors = LocalNothingColors.current
    Text(
        text = text,
        fontFamily = SpaceMonoFont,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.2.sp,
        color = colors.textSecondary,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun SubSectionLabel(text: String) {
    val colors = LocalNothingColors.current
    Text(
        text = text,
        fontFamily = SpaceMonoFont,
        fontSize = 10.sp,
        color = colors.textSecondary
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalNothingColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.65f), RoundedCornerShape(22.dp)),
        content = content
    )
}

@Composable
private fun SettingsSectionCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalNothingColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
            .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        content = content
    )
}

@Composable
private fun SettingsHubRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    val colors = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = if (colors.isDark) 0.18f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontFamily = SpaceMonoFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = badge,
                        fontFamily = SpaceMonoFont,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(NothingRed)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontFamily = SpaceMonoFont,
                fontSize = 10.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun StudioQuickCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = LocalNothingColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = if (colors.isDark) 0.18f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
        Column {
            Text(
                text = title,
                fontFamily = SpaceMonoFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontFamily = SpaceMonoFont,
                fontSize = 9.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsRowDivider() {
    val colors = LocalNothingColors.current
    HorizontalDivider(
        modifier = Modifier.padding(start = 66.dp, end = 14.dp),
        thickness = 0.6.dp,
        color = colors.divider.copy(alpha = 0.65f)
    )
}

@Composable
private fun SettingsInnerDivider() {
    val colors = LocalNothingColors.current
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 8.dp),
        thickness = 0.6.dp,
        color = colors.divider.copy(alpha = 0.65f)
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalNothingColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontFamily = SpaceMonoFont,
            fontSize = 11.sp,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun StyleCategoryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selectedLabel: String,
    onClick: () -> Unit
) {
    val colors = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textPrimary.copy(alpha = 0.85f),
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = SpaceMonoFont,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                fontFamily = SpaceMonoFont,
                fontSize = 10.sp,
                color = colors.textSecondary,
                lineHeight = 14.sp
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.invertedBg.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                    .border(0.8.dp, colors.border.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = selectedLabel,
                    fontFamily = SpaceMonoFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
            }
        }
    }
}
