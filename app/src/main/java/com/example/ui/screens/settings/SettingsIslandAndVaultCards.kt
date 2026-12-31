package com.example.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.DynamicIslandSettings
import com.example.data.IslandPreset
import com.example.data.StorageHealth
import com.example.ui.components.VaultBackupIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun LobbyTimingsCard(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onEditTimings: () -> Unit,
    onEditMaps: () -> Unit
) {
    SettingsCard(title = "Lobby Timings & Map Presets", icon = Icons.Rounded.SportsEsports) {
        SettingSwitchRow("Show Default Lobby Timings on Calendar", settings.autoShowDailySlots) { v ->
            onUpdateSettings { it.copy(autoShowDailySlots = v) }
        }
        Text(
            settings.dailySlots.joinToString(" • ") { "${it.timeLabel} (${it.matchCount}M)" },
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            "6-Match Lobby: " + settings.mapPresets.sixMatchMaps.mapIndexed { i, m -> "M${i + 1} $m" }.joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "4-Match Lobby: " + settings.mapPresets.fourMatchMaps.mapIndexed { i, m -> "M${i + 1} $m" }.joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = onEditTimings,
                modifier = Modifier.weight(1f).testTag("settings_customize_slots_button")
            ) { Text("Edit Timings") }
            OutlinedButton(
                onClick = onEditMaps,
                modifier = Modifier.weight(1f).testTag("settings_edit_map_presets_button")
            ) { Text("Edit Maps") }
        }
    }
}

@Composable
internal fun ScoringCard(
    settings: AppSettings,
    onEditTable: () -> Unit,
    onRecalculateAll: () -> Unit
) {
    SettingsCard(title = "12-Team Free Fire Scoring", icon = Icons.Rounded.SportsEsports) {
        Text(
            "#1=${settings.scoring.placementPointsForRank(1)}  #2=${settings.scoring.placementPointsForRank(2)}  #3=${settings.scoring.placementPointsForRank(3)}  #4=${settings.scoring.placementPointsForRank(4)}  ...  #10=${settings.scoring.placementPointsForRank(10)}  |  Kill=${settings.scoring.killPointValue} pt",
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onEditTable, modifier = Modifier.weight(1f)) {
                Text("Edit Table")
            }
            OutlinedButton(onClick = onRecalculateAll, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Recalculate All")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DynamicIslandCard(
    islandSettings: DynamicIslandSettings,
    overlayGranted: Boolean,
    onUpdateIslandLive: (DynamicIslandSettings) -> Unit,
    onCommitIsland: (DynamicIslandSettings) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onTestOverlay: () -> Unit,
    onOpenUnlockGuide: () -> Unit
) {
    var draftIsland by remember { mutableStateOf(islandSettings) }
    var isSlidingIsland by remember { mutableStateOf(false) }

    LaunchedEffect(islandSettings) {
        if (!isSlidingIsland) {
            draftIsland = islandSettings
        }
    }

    val island = draftIsland
    SettingsCard(title = "Dynamic Island (Optional)", icon = Icons.Rounded.Layers) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Optional floating pill near your camera cutout.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = if (overlayGranted) Color(0xFF15803D).copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
            ) {
                Text(
                    if (overlayGranted) "Allowed" else "Permission Off",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (overlayGranted) Color(0xFF15803D) else MaterialTheme.colorScheme.error
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF141210))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2D2A27))
            )
            Box(
                modifier = Modifier
                    .offset(
                        x = (island.offsetX * 0.42f).coerceIn(-96f, 96f).dp,
                        y = island.offsetY.coerceIn(0f, 58f).dp
                    )
                    .size(
                        width = (island.pillWidthDp * 0.82f).coerceIn(96f, 220f).dp,
                        height = island.pillHeightDp.coerceIn(24f, 54f).dp
                    )
                    .clip(RoundedCornerShape(island.cornerRadiusDp.coerceIn(6f, 32f).dp))
                    .background(Color.Black.copy(alpha = island.opacity.coerceIn(0.45f, 1f)))
                    .border(
                        1.dp,
                        Color(0xFF4A3D32),
                        RoundedCornerShape(island.cornerRadiusDp.coerceIn(6f, 32f).dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF6D00)))
                    Text("6PM • M3 • 42 pts", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Text(
                "Live Cutout Preview • ${island.preset.label}",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
            )
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            IslandPreset.entries.filter { it != IslandPreset.CUSTOM }.forEach { preset ->
                FilterChip(
                    selected = island.preset == preset,
                    onClick = {
                        val next = draftIsland.copy(
                            preset = preset,
                            offsetX = preset.offsetX,
                            offsetY = preset.offsetY,
                            pillWidthDp = preset.pillWidthDp,
                            pillHeightDp = preset.pillHeightDp,
                            cornerRadiusDp = preset.cornerRadiusDp
                        )
                        draftIsland = next
                        isSlidingIsland = false
                        onCommitIsland(next)
                    },
                    label = { Text(preset.label, fontSize = 11.5.sp) }
                )
            }
        }

        LabeledSlider(
            label = "Horizontal Offset X",
            valueText = "${island.offsetX.toInt()} dp",
            value = island.offsetX.coerceIn(-140f, 140f),
            range = -140f..140f,
            onValueChange = { v ->
                isSlidingIsland = true
                val next = draftIsland.copy(offsetX = v, preset = IslandPreset.CUSTOM)
                draftIsland = next
                onUpdateIslandLive(next)
            },
            onValueChangeFinished = {
                isSlidingIsland = false
                onCommitIsland(draftIsland)
            }
        )
        LabeledSlider(
            label = "Vertical Offset Y",
            valueText = "${island.offsetY.toInt()} dp",
            value = island.offsetY.coerceIn(0f, 56f),
            range = 0f..56f,
            onValueChange = { v ->
                isSlidingIsland = true
                val next = draftIsland.copy(offsetY = v, preset = IslandPreset.CUSTOM)
                draftIsland = next
                onUpdateIslandLive(next)
            },
            onValueChangeFinished = {
                isSlidingIsland = false
                onCommitIsland(draftIsland)
            }
        )
        LabeledSlider(
            label = "Pill Width",
            valueText = "${island.pillWidthDp.toInt()} dp",
            value = island.pillWidthDp.coerceIn(120f, 260f),
            range = 120f..260f,
            onValueChange = { v ->
                isSlidingIsland = true
                val next = draftIsland.copy(pillWidthDp = v, preset = IslandPreset.CUSTOM)
                draftIsland = next
                onUpdateIslandLive(next)
            },
            onValueChangeFinished = {
                isSlidingIsland = false
                onCommitIsland(draftIsland)
            }
        )
        LabeledSlider(
            label = "Pill Height",
            valueText = "${island.pillHeightDp.toInt()} dp",
            value = island.pillHeightDp.coerceIn(24f, 54f),
            range = 24f..54f,
            onValueChange = { v ->
                isSlidingIsland = true
                val next = draftIsland.copy(pillHeightDp = v, preset = IslandPreset.CUSTOM)
                draftIsland = next
                onUpdateIslandLive(next)
            },
            onValueChangeFinished = {
                isSlidingIsland = false
                onCommitIsland(draftIsland)
            }
        )
        LabeledSlider(
            label = "Corner Radius",
            valueText = "${island.cornerRadiusDp.toInt()} dp",
            value = island.cornerRadiusDp.coerceIn(8f, 32f),
            range = 8f..32f,
            onValueChange = { v ->
                isSlidingIsland = true
                val next = draftIsland.copy(cornerRadiusDp = v, preset = IslandPreset.CUSTOM)
                draftIsland = next
                onUpdateIslandLive(next)
            },
            onValueChangeFinished = {
                isSlidingIsland = false
                onCommitIsland(draftIsland)
            }
        )
        LabeledSlider(
            label = "Opacity",
            valueText = "${(island.opacity * 100).toInt()}%",
            value = island.opacity.coerceIn(0.5f, 1f),
            range = 0.5f..1f,
            onValueChange = { v ->
                isSlidingIsland = true
                val next = draftIsland.copy(opacity = v)
                draftIsland = next
                onUpdateIslandLive(next)
            },
            onValueChangeFinished = {
                isSlidingIsland = false
                onCommitIsland(draftIsland)
            }
        )
        SettingSwitchRow("Enable Dynamic Island Overlay", island.enabled) { v ->
            val next = draftIsland.copy(enabled = v)
            draftIsland = next
            onCommitIsland(next)
        }
        SettingSwitchRow("Auto-dim pill while in-game", island.autoDimInGame) { v ->
            val next = draftIsland.copy(autoDimInGame = v)
            draftIsland = next
            onCommitIsland(next)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onOpenOverlaySettings,
                modifier = Modifier.weight(1f).testTag("settings_grant_overlay_button")
            ) { Text(if (overlayGranted) "Overlay Settings" else "Grant Overlay", maxLines = 1, softWrap = false) }
            FilledTonalButton(
                onClick = onTestOverlay,
                modifier = Modifier.weight(1f).testTag("settings_test_island_button")
            ) { Text("Launch Pill", maxLines = 1, softWrap = false) }
        }
        if (!overlayGranted) {
            TextButton(
                onClick = onOpenUnlockGuide,
                modifier = Modifier.testTag("settings_overlay_unlock_guide_button")
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Switch locked / greyed out? Unlock Guide", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
internal fun LiveNotificationCard(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
    val n = settings.notificationSettings
    SettingsCard(title = "Live Notification Customizer", icon = Icons.Rounded.NotificationsActive) {
        SettingSwitchRow("Expanded Notification Layout", n.expandedLayout) { v ->
            onUpdateSettings { it.copy(notificationSettings = it.notificationSettings.copy(expandedLayout = v)) }
        }
        SettingSwitchRow("Show Total Points", n.showTotalPoints) { v ->
            onUpdateSettings { it.copy(notificationSettings = it.notificationSettings.copy(showTotalPoints = v)) }
        }
        SettingSwitchRow("Show Kill Points / Kills", n.showKillPoints) { v ->
            onUpdateSettings { it.copy(notificationSettings = it.notificationSettings.copy(showKillPoints = v)) }
        }
        SettingSwitchRow("Show Placement Points", n.showPlacementPoints) { v ->
            onUpdateSettings { it.copy(notificationSettings = it.notificationSettings.copy(showPlacementPoints = v)) }
        }
        SettingSwitchRow("Show Current Match #", n.showCurrentMatchNumber) { v ->
            onUpdateSettings { it.copy(notificationSettings = it.notificationSettings.copy(showCurrentMatchNumber = v)) }
        }
        SettingSwitchRow("Show Booyah Count", n.showBooyahCount) { v ->
            onUpdateSettings { it.copy(notificationSettings = it.notificationSettings.copy(showBooyahCount = v)) }
        }
        SettingSwitchRow("Show Active Team Name", n.showTeamName) { v ->
            onUpdateSettings { it.copy(notificationSettings = it.notificationSettings.copy(showTeamName = v)) }
        }
        SettingSwitchRow("Haptic Feedback on Save", n.hapticOnSave) { v ->
            onUpdateSettings { it.copy(notificationSettings = it.notificationSettings.copy(hapticOnSave = v)) }
        }
    }
}

@Composable
internal fun VaultStorageCard(
    storageHealth: StorageHealth,
    onForceSave: () -> Unit,
    onPickFolder: () -> Unit,
    onRestoreFromStorage: () -> Unit,
    onPickImportBackup: () -> Unit,
    onExportBackupJson: () -> Unit,
    onExportBackupZip: () -> Unit,
    onExportExcelAll: () -> Unit,
    onOpenPdfStudio: () -> Unit,
    onExportCsvAll: () -> Unit,
    onClearCache: () -> Unit,
    onOpenSmartDelete: () -> Unit
) {
    val lastSavedText = remember(storageHealth.lastAutoSaveMillis) {
        if (storageHealth.lastAutoSaveMillis <= 0L) "Not saved yet"
        else SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.ENGLISH).format(Date(storageHealth.lastAutoSaveMillis))
    }
    val storageFormatted = remember(storageHealth.totalBytesUsed) {
        val kb = storageHealth.totalBytesUsed / 1024.0
        if (kb >= 1024.0) "%.2f MB".format(Locale.ENGLISH, kb / 1024.0)
        else "%.1f KB".format(Locale.ENGLISH, kb)
    }

    SettingsCard(title = "Vault Storage & Backups", icon = VaultBackupIcons.VaultSafe) {
        Text(storageHealth.displayPath, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
        Text(
            "Used: $storageFormatted (${storageHealth.totalFilesCount} files) • Last save: $lastSavedText",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalButton(
                onClick = onForceSave,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(1.22f)
            ) {
                Icon(VaultBackupIcons.FloppyDiskPlus, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save Now", fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onPickFolder,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(0.95f)
            ) {
                Icon(VaultBackupIcons.VaultSafe, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Folder", fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onRestoreFromStorage,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(VaultBackupIcons.AutoSyncCloud, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Restore", fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }

        StorageActionHintRow(
            icon = VaultBackupIcons.ImportZip,
            accentColor = Color(0xFF0284C7),
            title = "Import Backup (.zip)",
            hint = "Restore from .zip, .json, or .xlsx archive",
            buttonLabel = "Import",
            testTag = "settings_import_button",
            onClick = onPickImportBackup
        )
        StorageActionHintRow(
            icon = VaultBackupIcons.ExportData,
            accentColor = Color(0xFFD97706),
            title = "Export Data (.json)",
            hint = "Lightweight export of lobbies, matches & settings",
            buttonLabel = ".JSON",
            testTag = "settings_export_json_button",
            onClick = onExportBackupJson
        )
        StorageActionHintRow(
            icon = VaultBackupIcons.VaultSafe,
            accentColor = Color(0xFF0F766E),
            title = "Vault Storage",
            hint = "Pick or relink your secure Documents/FF_Scrim_Log folder",
            buttonLabel = "Vault",
            testTag = "settings_vault_storage_button",
            onClick = onPickFolder
        )
        StorageActionHintRow(
            icon = VaultBackupIcons.AutoSyncCloud,
            accentColor = Color(0xFF4F46E5),
            title = "Auto-Backup / Sync",
            hint = "Sync latest index & match records to your vault folder now",
            buttonLabel = "Sync",
            testTag = "settings_auto_sync_button",
            onClick = onForceSave
        )
        StorageActionHintRow(
            icon = VaultBackupIcons.FloppyDiskPlus,
            accentColor = Color(0xFF6D28D9),
            title = "Manual Backup Create",
            hint = "Create full .zip archive including all match screenshots",
            buttonLabel = ".ZIP",
            testTag = "settings_export_zip_button",
            onClick = onExportBackupZip
        )
        StorageActionHintRow(
            icon = Icons.Rounded.GridOn,
            accentColor = Color(0xFF15803D),
            title = "Export to Excel",
            hint = "Spreadsheet (.xlsx) with Summary, Lobbies & Matches",
            buttonLabel = ".XLSX",
            testTag = "settings_export_excel_button",
            onClick = onExportExcelAll
        )
        StorageActionHintRow(
            icon = Icons.Rounded.PictureAsPdf,
            accentColor = Color(0xFFBE123C),
            title = "PDF Export Studio",
            hint = "Minimal match results with single team name & line graph",
            buttonLabel = "PDF",
            testTag = "settings_pdf_studio_button",
            onClick = onOpenPdfStudio
        )
        StorageActionHintRow(
            icon = Icons.Rounded.ViewAgenda,
            accentColor = Color(0xFF0E7490),
            title = "Export CSV Table",
            hint = "Plain .csv rows for Google Sheets & Excel",
            buttonLabel = ".CSV",
            testTag = "settings_export_csv_button",
            onClick = onExportCsvAll
        )
        StorageActionHintRow(
            icon = VaultBackupIcons.BroomClean,
            accentColor = Color(0xFFEA580C),
            title = "Clear Cache",
            hint = "Sweep temporary exported PDF/PNG/ZIP cache files",
            buttonLabel = "Sweep",
            testTag = "settings_clear_cache_button",
            onClick = onClearCache
        )
        StorageActionHintRow(
            icon = Icons.Rounded.AutoDelete,
            accentColor = MaterialTheme.colorScheme.error,
            title = "Smart Delete Scrims",
            hint = "Safely remove empty, old, yearly, or all scrims (5s Undo included)",
            buttonLabel = "Delete",
            testTag = "settings_smart_delete_button",
            isDestructive = true,
            onClick = onOpenSmartDelete
        )
    }
}

@Composable
internal fun HelpAndTourCard(onReplayTutorial: () -> Unit) {
    SettingsCard(title = "Help & Quick Tour", icon = Icons.Rounded.HelpOutline) {
        StorageActionHintRow(
            icon = Icons.Rounded.PlayCircleOutline,
            accentColor = MaterialTheme.colorScheme.primary,
            title = "Replay Tutorial",
            hint = "Walk through Calendar, Batch Scan, Vault Management, PDF Export & Dynamic Island",
            buttonLabel = "Replay",
            testTag = "settings_replay_tutorial_button",
            onClick = onReplayTutorial
        )
    }
}

@Composable
internal fun DeveloperDetailsCard(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    SettingsCard(title = "Developer Details", icon = Icons.Rounded.Code) {
        DeveloperInfoRow(
            icon = Icons.Rounded.Person,
            accent = Color(0xFF0284C7),
            label = "Developed by",
            value = "Lokesh",
            onClick = null
        )
        DeveloperInfoRow(
            icon = Icons.Rounded.Email,
            accent = Color(0xFF15803D),
            label = "Email",
            value = "imlokesh7x@gmail.com",
            onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:imlokesh7x@gmail.com")))
                }.onFailure {
                    onShowMessage("Email: imlokesh7x@gmail.com")
                }
            }
        )
        DeveloperInfoRow(
            icon = Icons.Rounded.CameraAlt,
            accent = Color(0xFFE1306C),
            label = "Instagram",
            value = "@lokesh_jaat_7",
            onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://instagram.com/lokesh_jaat_7")))
                }.onFailure {
                    onShowMessage("Instagram: @lokesh_jaat_7")
                }
            }
        )
    }
}
