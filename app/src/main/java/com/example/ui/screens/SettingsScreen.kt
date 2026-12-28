package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.example.data.AccentPreset
import com.example.data.AppSettings
import com.example.data.DynamicIslandSettings
import com.example.data.FreeFireDefaults
import com.example.data.IslandPreset
import com.example.data.StorageHealth
import com.example.data.ThemeMode
import com.example.data.cloud.CloudSyncStatus
import com.example.live.LiveSessionCoordinator
import com.example.ui.components.AccountCloudIcons
import com.example.ui.components.TeamLogoAvatar
import com.example.ui.components.VaultBackupIcons
import com.google.firebase.auth.FirebaseUser
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    storageHealth: StorageHealth,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onUpdateIslandLive: (DynamicIslandSettings) -> Unit,
    onCommitIsland: (DynamicIslandSettings) -> Unit,
    onUpdateLogo: (Uri?) -> Unit,
    onAddCustomMap: (String) -> Unit,
    onRemoveCustomMap: (String) -> Unit,
    onRecalculateAll: () -> Unit,
    onConnectFolder: (Uri) -> Unit,
    onForceSave: () -> Unit,
    onRestoreFromStorage: () -> Unit,
    onExportBackupJson: () -> Unit,
    onExportBackupZip: () -> Unit,
    onImportBackup: (Uri, Boolean) -> Unit,
    onExportCsvAll: () -> Unit,
    onExportExcelAll: () -> Unit,
    onClearCache: () -> Unit,
    onOpenPdfStudio: () -> Unit,
    onOpenSmartDelete: () -> Unit,
    onReplayTutorial: () -> Unit,
    onTestOverlay: () -> Unit,
    onShowMessage: (String) -> Unit,
    currentUser: FirebaseUser? = null,
    cloudSyncStatus: CloudSyncStatus = CloudSyncStatus(),
    onSyncCloudNow: () -> Unit = {},
    onPullFromCloud: () -> Unit = {},
    onRetryCloudAuth: () -> Unit = {},
    onSignOut: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues()
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var teamInput by remember(settings.defaultTeamName) { mutableStateOf(settings.defaultTeamName) }
    var defaultPlayersInput by remember(settings.defaultPlayerNames) {
        mutableStateOf(settings.defaultPlayerNames.joinToString(", "))
    }
    var newMapInput by remember { mutableStateOf("") }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var showScoringDialog by remember { mutableStateOf(false) }
    var showMapPresetsDialog by remember { mutableStateOf(false) }
    var showSlotsDialog by remember { mutableStateOf(false) }
    var showOverlayUnlockDialog by remember { mutableStateOf(false) }
    var overlayGranted by remember { mutableStateOf(LiveSessionCoordinator.canDrawOverlays(context)) }
    var draftIsland by remember { mutableStateOf(settings.islandSettings) }
    var isSlidingIsland by remember { mutableStateOf(false) }

    LaunchedEffect(settings.islandSettings) {
        if (!isSlidingIsland) {
            draftIsland = settings.islandSettings
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = LiveSessionCoordinator.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onUpdateLogo(uri)
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onConnectFolder(uri)
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImportUri = uri
    }
    val overlayLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val granted = LiveSessionCoordinator.canDrawOverlays(context)
        overlayGranted = granted
        if (granted) {
            onShowMessage("Overlay permission granted! Dynamic Island ready.")
        }
    }

    val lastSavedText = remember(storageHealth.lastAutoSaveMillis) {
        if (storageHealth.lastAutoSaveMillis <= 0L) "Not saved yet"
        else SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.ENGLISH).format(Date(storageHealth.lastAutoSaveMillis))
    }
    val storageKb = (storageHealth.totalBytesUsed / 1024.0)
    val storageFormatted = if (storageKb >= 1024.0) "%.2f MB".format(Locale.ENGLISH, storageKb / 1024.0) else "%.1f KB".format(Locale.ENGLISH, storageKb)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "Theme, Scoring, Storage Vault, Notification & Dynamic Island",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // ---- Cloud Account & Google Drive Sync ----
        item {
            SettingsCard(title = "Cloud Account & Drive Sync", icon = AccountCloudIcons.GoogleCloudShield) {
                if (currentUser == null) {
                    val diag = com.example.data.cloud.FirebaseSafety.lastDiagnosticMessage
                        ?: "Google Sign-In is not configured in this APK build."
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Google Account Not Connected",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = diag,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    StorageActionHintRow(
                        icon = AccountCloudIcons.AutoSyncOrbit,
                        accentColor = Color(0xFF1A73E8),
                        title = "Retry Google Connection",
                        hint = "Re-check Firebase config & open Google Sign-In",
                        buttonLabel = "Retry",
                        testTag = "settings_retry_cloud_button",
                        onClick = onRetryCloudAuth
                    )
                    StorageActionHintRow(
                        icon = AccountCloudIcons.DriveFolderLink,
                        accentColor = Color(0xFFD97706),
                        title = "Google Drive / Folder",
                        hint = "Pick Google Drive or local folder (${storageHealth.displayPath})",
                        buttonLabel = "Drive",
                        testTag = "settings_drive_folder_button",
                        onClick = { folderPicker.launch(null) }
                    )
                    StorageActionHintRow(
                        icon = AccountCloudIcons.CloudUploadZip,
                        accentColor = Color(0xFF0284C7),
                        title = "Backup .ZIP to Drive",
                        hint = "Export full archive with screenshots to save in Google Drive",
                        buttonLabel = "Upload",
                        testTag = "settings_drive_upload_zip_button",
                        onClick = onExportBackupZip
                    )
                } else {
                    val cloudLastSync = remember(cloudSyncStatus.lastSyncMillis) {
                        if (cloudSyncStatus.lastSyncMillis <= 0L) "Not synced yet"
                        else SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(cloudSyncStatus.lastSyncMillis))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = currentUser.displayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        if (!currentUser.email.isNullOrBlank()) {
                            Text(
                                text = currentUser.email.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "ID: ${currentUser.uid.take(12)}… • Cloud: ${cloudSyncStatus.syncedLobbyCount} lobbies • $cloudLastSync",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    SettingSwitchRow("Automatic Cloud Sync", settings.autoCloudSyncEnabled) { v ->
                        onUpdateSettings { it.copy(autoCloudSyncEnabled = v) }
                    }

                    if (!cloudSyncStatus.lastError.isNullOrBlank()) {
                        Text(
                            text = cloudSyncStatus.lastError,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    StorageActionHintRow(
                        icon = AccountCloudIcons.GoogleCloudShield,
                        accentColor = Color(0xFF1A73E8),
                        title = "Copy Account ID",
                        hint = "Unique Firebase identity linked to your Google account",
                        buttonLabel = "Copy",
                        testTag = "settings_copy_uid_button",
                        onClick = {
                            clipboard.setText(AnnotatedString(currentUser.uid))
                            onShowMessage("Copied Account ID")
                        }
                    )
                    StorageActionHintRow(
                        icon = AccountCloudIcons.AutoSyncOrbit,
                        accentColor = Color(0xFF0F766E),
                        title = if (cloudSyncStatus.isSyncing) "Syncing Cloud..." else "Sync Now",
                        hint = "Two-way sync of lobbies & matches with your Google account",
                        buttonLabel = "Sync",
                        testTag = "settings_cloud_sync_now_button",
                        onClick = onSyncCloudNow
                    )
                    StorageActionHintRow(
                        icon = AccountCloudIcons.CloudRestoreDown,
                        accentColor = Color(0xFF4F46E5),
                        title = "Restore from Cloud",
                        hint = "Pull & merge saved lobbies from your Firebase account",
                        buttonLabel = "Pull",
                        testTag = "settings_cloud_pull_button",
                        onClick = onPullFromCloud
                    )
                    StorageActionHintRow(
                        icon = AccountCloudIcons.DriveFolderLink,
                        accentColor = Color(0xFFD97706),
                        title = "Google Drive / Folder",
                        hint = "Choose Google Drive or local folder (${storageHealth.displayPath})",
                        buttonLabel = "Drive",
                        testTag = "settings_drive_folder_button",
                        onClick = { folderPicker.launch(null) }
                    )
                    StorageActionHintRow(
                        icon = AccountCloudIcons.CloudUploadZip,
                        accentColor = Color(0xFF0284C7),
                        title = "Backup .ZIP to Drive",
                        hint = "Export full archive with screenshots to save in Google Drive",
                        buttonLabel = "Upload",
                        testTag = "settings_drive_upload_zip_button",
                        onClick = onExportBackupZip
                    )
                    StorageActionHintRow(
                        icon = AccountCloudIcons.AccountSwitchExit,
                        accentColor = MaterialTheme.colorScheme.error,
                        title = "Sign Out",
                        hint = "Switch or disconnect your signed-in Google account",
                        buttonLabel = "Exit",
                        testTag = "settings_sign_out_button",
                        isDestructive = true,
                        onClick = onSignOut
                    )
                }
            }
        }

        // ---- Team Identity & Custom Maps ----
        item {
            SettingsCard(title = "Default Squad Identity", icon = Icons.Rounded.SportsEsports) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.clickable {
                        logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        TeamLogoAvatar(settings.teamLogoPath, settings.defaultTeamName.ifBlank { "FF" }, sizeDp = 52)
                    }
                    OutlinedButton(onClick = {
                        logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("Update Logo") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = teamInput,
                        onValueChange = { teamInput = it },
                        label = { Text("Default Team Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(onClick = {
                        val clean = teamInput.trim()
                        onUpdateSettings { cur ->
                            val recents = if (clean.isNotBlank()) (listOf(clean) + cur.recentTeamNames).distinct().take(10) else cur.recentTeamNames
                            cur.copy(defaultTeamName = clean, recentTeamNames = recents)
                        }
                        onShowMessage("Saved default team name")
                    }) { Text("Save") }
                }
                Text("Default Player Names (auto-fills new lobbies)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = defaultPlayersInput,
                        onValueChange = { defaultPlayersInput = it },
                        placeholder = { Text("Player1, Player2, Player3, Player4") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("settings_default_players_input")
                    )
                    FilledTonalButton(
                        onClick = {
                            val parsed = defaultPlayersInput
                                .split(",", ";", "\n")
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                                .distinct()
                                .take(8)
                            onUpdateSettings { it.copy(defaultPlayerNames = parsed) }
                            onShowMessage(
                                if (parsed.isEmpty()) "Cleared default player names"
                                else "Saved ${parsed.size} default player names"
                            )
                        },
                        modifier = Modifier.testTag("settings_save_default_players_button")
                    ) { Text("Save") }
                }
                if (settings.defaultPlayerNames.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        settings.defaultPlayerNames.forEach { p ->
                            InputChip(
                                selected = false,
                                onClick = {
                                    val updated = settings.defaultPlayerNames.filterNot { it == p }
                                    onUpdateSettings { it.copy(defaultPlayerNames = updated) }
                                },
                                label = { Text(p) },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove $p", modifier = Modifier.size(14.dp))
                                }
                            )
                        }
                    }
                }
                Text("Free Fire Maps (Official + Custom)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    settings.allMaps.forEach { map ->
                        val isCustom = map !in FreeFireDefaults.MAPS
                        InputChip(
                            selected = false,
                            onClick = { if (isCustom) onRemoveCustomMap(map) },
                            label = { Text(map) },
                            trailingIcon = if (isCustom) {
                                { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp)) }
                            } else null
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newMapInput,
                        onValueChange = { newMapInput = it },
                        label = { Text("Add Custom Map") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(onClick = {
                        if (newMapInput.isNotBlank()) {
                            onAddCustomMap(newMapInput.trim())
                            newMapInput = ""
                        }
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // ---- Theme & Accent ----
        item {
            SettingsCard(title = "Appearance", icon = Icons.Rounded.Palette) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                            label = { Text(mode.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Text(
                    "Accent color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.accentPreset == preset,
                            onClick = { onUpdateSettings { it.copy(accentPreset = preset) } },
                            label = { Text(preset.label) },
                            leadingIcon = {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(Color(preset.primaryHex)))
                            }
                        )
                    }
                }
            }
        }

        // ---- Default Lobby Timings & Editable Map Rotation Presets ----
        item {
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
                        onClick = { showSlotsDialog = true },
                        modifier = Modifier.weight(1f).testTag("settings_customize_slots_button")
                    ) {
                        Text("Edit Timings")
                    }
                    OutlinedButton(
                        onClick = { showMapPresetsDialog = true },
                        modifier = Modifier.weight(1f).testTag("settings_edit_map_presets_button")
                    ) {
                        Text("Edit Maps")
                    }
                }
            }
        }

        // ---- Official 12-Team Scoring Settings ----
        item {
            SettingsCard(title = "12-Team Free Fire Scoring", icon = Icons.Rounded.SportsEsports) {
                Text(
                    "#1=${settings.scoring.placementPointsForRank(1)}  #2=${settings.scoring.placementPointsForRank(2)}  #3=${settings.scoring.placementPointsForRank(3)}  #4=${settings.scoring.placementPointsForRank(4)}  ...  #10=${settings.scoring.placementPointsForRank(10)}  |  Kill=${settings.scoring.killPointValue} pt",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { showScoringDialog = true }, modifier = Modifier.weight(1f)) {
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

        // ---- Dynamic Island / Live Pill Calibrator ----
        item {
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
                // Live visual phone bezel preview around punch-hole cutout (driven by local draft at 60fps)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF141210))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.TopCenter
                ) {
                    // Simulated front camera cutout
                    Box(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF2D2A27))
                    )
                    // Calibrated live pill preview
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

                // 1-Tap Device Presets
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
                        onClick = {
                            runCatching {
                                overlayLauncher.launch(LiveSessionCoordinator.buildOverlayPermissionIntent(context))
                            }.onFailure {
                                LiveSessionCoordinator.openAppInfoSettings(context)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("settings_grant_overlay_button")
                    ) { Text(if (overlayGranted) "Overlay Settings" else "Grant Overlay", maxLines = 1, softWrap = false) }
                    FilledTonalButton(
                        onClick = onTestOverlay,
                        modifier = Modifier.weight(1f).testTag("settings_test_island_button")
                    ) { Text("Launch Pill", maxLines = 1, softWrap = false) }
                }
                if (!overlayGranted) {
                    TextButton(
                        onClick = { showOverlayUnlockDialog = true },
                        modifier = Modifier.testTag("settings_overlay_unlock_guide_button")
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Switch locked / greyed out? Unlock Guide", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // ---- Notification Panel Appearance ----
        item {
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

        // ---- Persistent Storage Vault & Distinct Backup / Export Actions ----
        item {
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
                        Text(
                            "Save Now",
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { folderPicker.launch(null) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(0.95f)
                    ) {
                        Icon(VaultBackupIcons.VaultSafe, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Folder",
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onRestoreFromStorage,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(VaultBackupIcons.AutoSyncCloud, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Restore",
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                StorageActionHintRow(
                    icon = VaultBackupIcons.ImportZip,
                    accentColor = Color(0xFF0284C7),
                    title = "Import Backup (.zip)",
                    hint = "Restore from .zip, .json, or .xlsx archive",
                    buttonLabel = "Import",
                    testTag = "settings_import_button",
                    onClick = {
                        importPicker.launch(
                            arrayOf(
                                "application/json",
                                "application/zip",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "*/*"
                            )
                        )
                    }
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
                    onClick = { folderPicker.launch(null) }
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

        // ---- Help & Replay Tutorial ----
        item {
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

        // ---- Developer Details ----
        item {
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
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:imlokesh7x@gmail.com"))
                            context.startActivity(intent)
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
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://instagram.com/lokesh_jaat_7"))
                            context.startActivity(intent)
                        }.onFailure {
                            onShowMessage("Instagram: @lokesh_jaat_7")
                        }
                    }
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showOverlayUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showOverlayUnlockDialog = false },
            title = { Text("Unlock Display Over Other Apps") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Android 13+ locks overlay permission for apps installed outside the Play Store (\"Restricted settings\"). Follow these quick steps to unlock it:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "1. Tap \"Open App Info\" below.\n2. Tap the 3-dot menu (⋮) in the top-right corner.\n3. Tap \"Allow restricted settings\".\n4. Return here, tap \"Grant Overlay\", and toggle ON.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        "Note: Dynamic Island is completely optional — FF ScrimLog works 100% without it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showOverlayUnlockDialog = false
                    LiveSessionCoordinator.openAppInfoSettings(context)
                }) { Text("Open App Info") }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayUnlockDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSlotsDialog) {
        DefaultSlotsEditorDialog(
            slots = settings.dailySlots,
            onSave = { updated ->
                onUpdateSettings { it.copy(dailySlots = updated) }
                showSlotsDialog = false
                onShowMessage("Default daily slots updated")
            },
            onDismiss = { showSlotsDialog = false }
        )
    }

    if (showMapPresetsDialog) {
        MapPresetsEditorDialog(
            settings = settings,
            onSave = { updatedPresets ->
                onUpdateSettings { it.copy(mapPresets = updatedPresets) }
                showMapPresetsDialog = false
                onShowMessage("Map rotation presets updated")
            },
            onDismiss = { showMapPresetsDialog = false }
        )
    }

    if (showScoringDialog) {
        ScoringTableEditorDialog(
            settings = settings,
            onSave = { newCfg ->
                onUpdateSettings { it.copy(scoring = newCfg) }
                showScoringDialog = false
                onShowMessage("Scoring table updated")
            },
            onDismiss = { showScoringDialog = false }
        )
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text("Import Backup Mode") },
            text = { Text("Choose how to import this FF ScrimLog backup:") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImportUri = null
                    onImportBackup(uri, false)
                }) { Text("Smart Merge") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingImportUri = null
                    onImportBackup(uri, true)
                }) { Text("Overwrite All", color = MaterialTheme.colorScheme.error) }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {}
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(valueText, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range
        )
    }
}

@Composable
private fun ScoringTableEditorDialog(
    settings: AppSettings,
    onSave: (com.example.data.ScoringConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var killVal by remember { mutableStateOf(settings.scoring.killPointValue.toString()) }
    var benchmark by remember { mutableStateOf(settings.scoring.logicalBenchmarkPtsPerMatch.toInt().toString()) }
    var mapState by remember { mutableStateOf(settings.scoring.placementPoints.toMutableMap()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("12-Team Free Fire Scoring") },
        text = {
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = killVal,
                            onValueChange = { killVal = it.filter(Char::isDigit) },
                            label = { Text("Pts / Kill") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = benchmark,
                            onValueChange = { benchmark = it.filter(Char::isDigit) },
                            label = { Text("Index Bench") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                items(12) { idx ->
                    val rank = idx + 1
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (rank == 1) "#1 (Booyah!)" else "#$rank",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = (mapState[rank] ?: 0).toString(),
                            onValueChange = { txt ->
                                val next = mapState.toMutableMap()
                                next[rank] = txt.filter(Char::isDigit).toIntOrNull() ?: 0
                                mapState = next
                            },
                            singleLine = true,
                            modifier = Modifier.width(88.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    settings.scoring.copy(
                        placementPoints = mapState.toMap(),
                        killPointValue = (killVal.toIntOrNull() ?: 1).coerceAtLeast(0),
                        logicalBenchmarkPtsPerMatch = (benchmark.toDoubleOrNull() ?: 20.0).coerceAtLeast(5.0)
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MapPresetsEditorDialog(
    settings: AppSettings,
    onSave: (com.example.data.MapPresetConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var sixMaps by remember { mutableStateOf(settings.mapPresets.sixMatchMaps.toMutableList()) }
    var fourMaps by remember { mutableStateOf(settings.mapPresets.fourMatchMaps.toMutableList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editable Map Presets") },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { Text("6-Match Lobby (e.g., 6:00 PM / 9:00 PM)", style = MaterialTheme.typography.titleSmall) }
                items(6) { idx ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("M${idx + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(34.dp))
                        OutlinedTextField(
                            value = sixMaps.getOrElse(idx) { "Random" },
                            onValueChange = { txt ->
                                val next = sixMaps.toMutableList()
                                while (next.size <= idx) next.add("Random")
                                next[idx] = txt
                                sixMaps = next
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("4-Match Lobby (e.g., 3:00 PM)", style = MaterialTheme.typography.titleSmall)
                }
                items(4) { idx ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("M${idx + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(34.dp))
                        OutlinedTextField(
                            value = fourMaps.getOrElse(idx) { "Random" },
                            onValueChange = { txt ->
                                val next = fourMaps.toMutableList()
                                while (next.size <= idx) next.add("Random")
                                next[idx] = txt
                                fourMaps = next
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    com.example.data.MapPresetConfig(
                        sixMatchMaps = sixMaps.map { it.trim().ifBlank { "Random" } },
                        fourMatchMaps = fourMaps.map { it.trim().ifBlank { "Random" } }
                    )
                )
            }) { Text("Save Presets") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StorageActionHintRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    title: String,
    hint: String,
    buttonLabel: String,
    testTag: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val accent = if (isDestructive) MaterialTheme.colorScheme.error else accentColor
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDestructive) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(
                onClick = onClick,
                shape = RoundedCornerShape(50),
                colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                    containerColor = accent.copy(alpha = 0.14f),
                    contentColor = accent
                ),
                modifier = Modifier.testTag(testTag)
            ) {
                Text(buttonLabel, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun DeveloperInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    label: String,
    value: String,
    onClick: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
                else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (onClick != null) accent else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun DefaultSlotsEditorDialog(
    slots: List<com.example.data.DailyLobbySlotPreset>,
    onSave: (List<com.example.data.DailyLobbySlotPreset>) -> Unit,
    onDismiss: () -> Unit
) {
    var draftSlots by remember { mutableStateOf(slots) }
    var newTimeInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize Lobby Timings") },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        "Each lobby holds 6 matches by default. Adjust the match count or add custom lobby timings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(draftSlots.size) { idx ->
                    val slot = draftSlots[idx]
                    val pal = com.example.ui.theme.lobbyAccentPalette(slot.accentKey, slot.timeLabel)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = pal.container,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${slot.timeLabel} Lobby", style = MaterialTheme.typography.titleSmall, color = pal.primary)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = slot.enabled,
                                        onCheckedChange = { on ->
                                            draftSlots = draftSlots.toMutableList().also {
                                                it[idx] = slot.copy(enabled = on)
                                            }
                                        }
                                    )
                                    if (draftSlots.size > 1) {
                                        IconButton(onClick = {
                                            draftSlots = draftSlots.filterIndexed { i, _ -> i != idx }
                                        }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove slot", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Matches:", style = MaterialTheme.typography.labelSmall)
                                listOf(4, 6, 8).forEach { count ->
                                    FilterChip(
                                        selected = slot.matchCount == count,
                                        onClick = {
                                            draftSlots = draftSlots.toMutableList().also {
                                                it[idx] = slot.copy(matchCount = count)
                                            }
                                        },
                                        label = { Text("${count}M") }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                com.example.ui.theme.LobbyFrameColorKeys.forEach { key ->
                                    val swatch = com.example.ui.theme.lobbyAccentPalette(key, slot.timeLabel)
                                    val selected = slot.accentKey == key
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(swatch.primary)
                                            .then(
                                                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                else Modifier
                                            )
                                            .clickable {
                                                draftSlots = draftSlots.toMutableList().also {
                                                    it[idx] = slot.copy(accentKey = key)
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newTimeInput,
                            onValueChange = { newTimeInput = it },
                            label = { Text("Add Custom Time (e.g. 11:00 PM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = {
                            val clean = newTimeInput.trim()
                            if (clean.isNotEmpty()) {
                                val usedKeys = draftSlots.map { it.accentKey }.toSet()
                                val nextColor = com.example.ui.theme.LobbyFrameColorKeys.firstOrNull { it !in usedKeys } ?: "EMERALD"
                                draftSlots = draftSlots + com.example.data.DailyLobbySlotPreset(
                                    timeLabel = clean,
                                    lobbyTitle = "$clean Lobby",
                                    matchCount = 6,
                                    accentKey = nextColor
                                )
                                newTimeInput = ""
                            }
                        }) { Text("Add") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(draftSlots) }) { Text("Save Timings") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
