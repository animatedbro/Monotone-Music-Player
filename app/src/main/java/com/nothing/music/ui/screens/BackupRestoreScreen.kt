package com.nothing.music.ui.screens

import com.nothing.music.ui.theme.MonotonePredictiveBackHandler

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nothing.music.data.backup.BackupPreview
import com.nothing.music.data.backup.BackupSection
import com.nothing.music.data.backup.RecentBackupInfo
import com.nothing.music.ui.MainViewModel
import com.nothing.music.ui.theme.LocalNothingColors
import com.nothing.music.ui.theme.NothingRed
import com.nothing.music.ui.theme.SpaceMonoFont
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BackupRoute { HUB, EXPORT, IMPORT, RESTORE_SELECT }

@Composable
fun BackupRestoreScreen(
    vm: MainViewModel,
    onBack: () -> Unit
) {
    val colors = LocalNothingColors.current
    val recentBackups by vm.recentBackups.collectAsStateWithLifecycle()

    var route by remember { mutableStateOf(BackupRoute.HUB) }
    var showInfoBanner by remember { mutableStateOf(true) }
    var exportSelection by remember { mutableStateOf(BackupSection.entries.toSet()) }
    var restorePreview by remember { mutableStateOf<BackupPreview?>(null) }
    var restoreSelection by remember { mutableStateOf<Set<BackupSection>>(emptySet()) }

    LaunchedEffect(Unit) {
        vm.refreshRecentBackups()
    }

    MonotonePredictiveBackHandler(enabled = true) {
        when (route) {
            BackupRoute.RESTORE_SELECT -> route = BackupRoute.IMPORT
            BackupRoute.EXPORT, BackupRoute.IMPORT -> route = BackupRoute.HUB
            BackupRoute.HUB -> onBack()
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && exportSelection.isNotEmpty()) {
            vm.exportBackup(uri, exportSelection) {
                route = BackupRoute.HUB
            }
        }
    }

    val browseBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.inspectBackupUri(uri) { preview ->
                if (preview != null) {
                    restorePreview = preview
                    restoreSelection = preview.availableSections.keys.toSet()
                    route = BackupRoute.RESTORE_SELECT
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
            
    ) {
        AnimatedContent(
            targetState = route,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "backupRoute"
        ) { currentRoute ->
            when (currentRoute) {
                BackupRoute.HUB -> BackupHubView(
                    showInfoBanner = showInfoBanner,
                    onDismissBanner = { showInfoBanner = false },
                    onBack = onBack,
                    onOpenExport = { route = BackupRoute.EXPORT },
                    onOpenImport = {
                        vm.refreshRecentBackups()
                        route = BackupRoute.IMPORT
                    },
                    accentColor = NothingRed
                )

                BackupRoute.EXPORT -> BackupExportView(
                    selected = exportSelection,
                    onToggle = { section ->
                        exportSelection = if (section in exportSelection) exportSelection - section else exportSelection + section
                    },
                    onSelectAll = { exportSelection = BackupSection.entries.toSet() },
                    onDeselectAll = { exportSelection = emptySet() },
                    onClose = { route = BackupRoute.HUB },
                    onExport = {
                        createBackupLauncher.launch(vm.suggestedBackupFileName())
                    }
                )

                BackupRoute.IMPORT -> BackupImportView(
                    recentBackups = recentBackups,
                    onClose = { route = BackupRoute.HUB },
                    onPickRecent = { info ->
                        vm.inspectLocalBackupFile(info.file) { preview ->
                            if (preview != null) {
                                restorePreview = preview
                                restoreSelection = preview.availableSections.keys.toSet()
                                route = BackupRoute.RESTORE_SELECT
                            }
                        }
                    },
                    onDeleteRecent = { info -> vm.deleteRecentBackup(info.file) },
                    onBrowseFile = {
                        browseBackupLauncher.launch(arrayOf("*/*"))
                    }
                )

                BackupRoute.RESTORE_SELECT -> {
                    val preview = restorePreview
                    if (preview == null) {
                        LaunchedEffect(Unit) { route = BackupRoute.IMPORT }
                    } else {
                        BackupRestoreSelectView(
                            preview = preview,
                            selected = restoreSelection,
                            onToggle = { section ->
                                restoreSelection = if (section in restoreSelection) restoreSelection - section else restoreSelection + section
                            },
                            onSelectAll = { restoreSelection = preview.availableSections.keys.toSet() },
                            onDeselectAll = { restoreSelection = emptySet() },
                            onClose = { route = BackupRoute.IMPORT },
                            onRestore = {
                                vm.restoreBackupPreview(preview, restoreSelection) {
                                    restorePreview = null
                                    route = BackupRoute.HUB
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupHubView(
    showInfoBanner: Boolean,
    onDismissBanner: () -> Unit,
    onBack: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenImport: () -> Unit,
    accentColor: Color
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1A1F))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Backup & Restore",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = (-0.5).sp
            )
        }

        item {
            AnimatedVisibility(
                visible = showInfoBanner,
                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF162133))
                        .border(1.dp, Color(0xFF284266), RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.UploadFile,
                        contentDescription = null,
                        tint = Color(0xFFDCEBFF),
                        modifier = Modifier.size(22.dp).padding(top = 2.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "How backup works",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Choose sections, export a .mntn file, and import it later on any device. Restore only replaces the sections you select.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Color(0xFFB7C9E2)
                        )
                    }
                    IconButton(
                        onClick = onDismissBanner,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color(0xFFB7C9E2), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        item {
            Text(
                text = "Create Backup",
                fontFamily = SpaceMonoFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = accentColor.copy(alpha = 0.9f),
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            ActionCard(
                icon = Icons.Default.Save,
                title = "Export Backup",
                subtitle = "All ${BackupSection.entries.size} sections available. Creates a portable .mntn backup file.",
                buttonLabel = "Select & Export",
                onClick = onOpenExport
            )
        }

        item {
            Text(
                text = "Restore Backup",
                fontFamily = SpaceMonoFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = accentColor.copy(alpha = 0.9f),
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            ActionCard(
                icon = Icons.Default.Restore,
                title = "Import Backup",
                subtitle = "Browse or pick from recent backups. Selected data will replace current data.",
                buttonLabel = "Select & Restore",
                onClick = onOpenImport
            )
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    buttonLabel: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF141419))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(26.dp))
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF23232A)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, fontSize = 13.sp, lineHeight = 18.sp, color = Color.White.copy(alpha = 0.65f))
            }
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF2C2C35),
                contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text(buttonLabel, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BackupExportView(
    selected: Set<BackupSection>,
    onToggle: (BackupSection) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onClose: () -> Unit,
    onExport: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        BackupTopHeader(title = "Export Backup", onClose = onClose)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1A1C24))
                        .padding(18.dp)
                ) {
                    Text(
                        "Choose exactly what you want to include in the backup package.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${selected.size} of ${BackupSection.entries.size} sections selected",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFAEC6FF)
                    )
                }
            }

            items(BackupSection.entries, key = { it.key }) { section ->
                SectionToggleCard(
                    section = section,
                    checked = section in selected,
                    countBadge = null,
                    onClick = { onToggle(section) }
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }

        BackupBottomActionBar(
            primaryLabel = "Export Backup",
            primaryIcon = Icons.Default.Save,
            primaryEnabled = selected.isNotEmpty(),
            onSelectAll = onSelectAll,
            onDeselectAll = onDeselectAll,
            onPrimaryClick = onExport
        )
    }
}

@Composable
private fun BackupImportView(
    recentBackups: List<RecentBackupInfo>,
    onClose: () -> Unit,
    onPickRecent: (RecentBackupInfo) -> Unit,
    onDeleteRecent: (RecentBackupInfo) -> Unit,
    onBrowseFile: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        BackupTopHeader(title = "Import Backup", onClose = onClose)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1A1C24))
                        .padding(18.dp)
                ) {
                    Text(
                        "Select a .mntn backup file to inspect. You'll choose which sections to restore in the next step.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            item {
                Text(
                    "Recent Backups",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFAEC6FF),
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                )
            }

            if (recentBackups.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF141419))
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(20.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No recent backups yet.\nTap Browse for file to import from storage.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Color.White.copy(alpha = 0.55f)
                        )
                    }
                }
            } else {
                items(recentBackups, key = { it.file.absolutePath }) { info ->
                    RecentBackupCard(
                        info = info,
                        onClick = { onPickRecent(info) },
                        onDelete = { onDeleteRecent(info) }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF101014))
                
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Button(
                onClick = onBrowseFile,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Browse for file", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BackupRestoreSelectView(
    preview: BackupPreview,
    selected: Set<BackupSection>,
    onToggle: (BackupSection) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onClose: () -> Unit,
    onRestore: () -> Unit
) {
    val entries = preview.availableSections.entries.toList()
    Column(modifier = Modifier.fillMaxSize()) {
        BackupTopHeader(title = "Restore Backup", onClose = onClose)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1A1C24))
                        .padding(18.dp)
                ) {
                    Text(
                        preview.displayName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${formatDateTime(preview.exportedAt)} · ${formatSize(preview.fileSizeBytes)} · v${preview.appVersion} · schema v${preview.schemaVersion}",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${selected.size} of ${entries.size} sections selected — replaces only selected sections.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFAEC6FF)
                    )
                }
            }

            items(entries, key = { it.key.key }) { (section, count) ->
                SectionToggleCard(
                    section = section,
                    checked = section in selected,
                    countBadge = if (section == BackupSection.SETTINGS || section == BackupSection.EQUALIZER) null else "$count",
                    onClick = { onToggle(section) }
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }

        BackupBottomActionBar(
            primaryLabel = "Restore Selected",
            primaryIcon = Icons.Default.Restore,
            primaryEnabled = selected.isNotEmpty(),
            onSelectAll = onSelectAll,
            onDeselectAll = onDeselectAll,
            onPrimaryClick = onRestore
        )
    }
}

@Composable
private fun BackupTopHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A1A1F))
                .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = title,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun SectionToggleCard(
    section: BackupSection,
    checked: Boolean,
    countBadge: String?,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF8EA8D8) else Color.White.copy(alpha = 0.08f),
        animationSpec = tween(160),
        label = "sectionBorder"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) Color.White else Color(0xFF2B2B33),
        animationSpec = tween(160),
        label = "switchTrack"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF121218))
            .border(1.5.dp, borderColor, RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF242632)),
            contentAlignment = Alignment.Center
        ) {
            Icon(sectionIcon(section), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    section.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (!countBadge.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        countBadge,
                        fontFamily = SpaceMonoFont,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFAEC6FF),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF232C3F))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                section.description,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = Color.White.copy(alpha = 0.62f)
            )
        }
        Spacer(Modifier.width(12.dp))
        // Custom pill switch with checkmark matching reference UI
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(50))
                .background(trackColor)
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (checked) Color(0xFF1A2540) else Color(0xFF6B6B76)),
                contentAlignment = Alignment.Center
            ) {
                if (checked) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun RecentBackupCard(
    info: RecentBackupInfo,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF141419))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF232633)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.UploadFile, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                info.fileName,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "${formatDateTime(info.exportedAt)} · ${formatSize(info.sizeBytes)}",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${info.moduleCount} modules · v${info.appVersion} · schema v${info.schemaVersion}",
                fontFamily = SpaceMonoFont,
                fontSize = 10.sp,
                color = Color(0xFFAEC6FF).copy(alpha = 0.85f)
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete backup", tint = Color.White.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun BackupBottomActionBar(
    primaryLabel: String,
    primaryIcon: ImageVector,
    primaryEnabled: Boolean,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onPrimaryClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF101014))
            
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0xFF232633))
                .clickable { onSelectAll() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.SelectAll, contentDescription = "Select all", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0xFF1D1D24))
                .clickable { onDeselectAll() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Deselect, contentDescription = "Deselect all", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onPrimaryClick,
            enabled = primaryEnabled,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black,
                disabledContainerColor = Color(0xFF2B2B33),
                disabledContentColor = Color.White.copy(alpha = 0.35f)
            ),
            modifier = Modifier.height(48.dp)
        ) {
            Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(primaryLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun sectionIcon(section: BackupSection): ImageVector = when (section) {
    BackupSection.PLAYLISTS -> Icons.Default.QueueMusic
    BackupSection.SETTINGS -> Icons.Default.Settings
    BackupSection.FAVORITES -> Icons.Default.FavoriteBorder
    BackupSection.SAVED_LYRICS -> Icons.Default.Lyrics
    BackupSection.SEARCH_HISTORY -> Icons.Default.Search
    BackupSection.ENGAGEMENT_STATS -> Icons.Default.ShowChart
    BackupSection.PLAYBACK_HISTORY -> Icons.Default.History
    BackupSection.ARTIST_IMAGES -> Icons.Default.PersonOutline
    BackupSection.EQUALIZER -> Icons.Default.Equalizer
    BackupSection.PINNED_ITEMS -> Icons.Default.PushPin
}

private fun formatDateTime(ts: Long): String {
    if (ts <= 0L) return "Unknown date"
    return SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault()).format(Date(ts))
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024L) return "${bytes} B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}
