package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AppSettings
import com.example.data.DynamicIslandSettings
import com.example.data.StorageHealth
import com.example.data.cloud.CloudSyncStatus
import com.example.live.LiveSessionCoordinator
import com.example.ui.screens.settings.AppearanceCard
import com.example.ui.screens.settings.CloudAccountSyncCard
import com.example.ui.screens.settings.DefaultSlotsEditorDialog
import com.example.ui.screens.settings.DeveloperDetailsCard
import com.example.ui.screens.settings.DynamicIslandCard
import com.example.ui.screens.settings.HelpAndTourCard
import com.example.ui.screens.settings.ImportBackupModeDialog
import com.example.ui.screens.settings.LiveNotificationCard
import com.example.ui.screens.settings.LobbyTimingsCard
import com.example.ui.screens.settings.MapPresetsEditorDialog
import com.example.ui.screens.settings.OverlayUnlockGuideDialog
import com.example.ui.screens.settings.ScoringCard
import com.example.ui.screens.settings.ScoringTableEditorDialog
import com.example.ui.screens.settings.SquadIdentityCard
import com.example.ui.screens.settings.VaultStorageCard
import com.google.firebase.auth.FirebaseUser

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
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var showScoringDialog by remember { mutableStateOf(false) }
    var showMapPresetsDialog by remember { mutableStateOf(false) }
    var showSlotsDialog by remember { mutableStateOf(false) }
    var showOverlayUnlockDialog by remember { mutableStateOf(false) }
    var overlayGranted by remember { mutableStateOf(LiveSessionCoordinator.canDrawOverlays(context)) }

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
        if (granted) onShowMessage("Overlay permission granted! Dynamic Island ready.")
    }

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
        item(key = "header") {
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
        item(key = "cloud") {
            CloudAccountSyncCard(
                currentUser = currentUser,
                settings = settings,
                storageHealth = storageHealth,
                cloudSyncStatus = cloudSyncStatus,
                onUpdateSettings = onUpdateSettings,
                onPickDriveFolder = { folderPicker.launch(null) },
                onExportBackupZip = onExportBackupZip,
                onSyncCloudNow = onSyncCloudNow,
                onPullFromCloud = onPullFromCloud,
                onRetryCloudAuth = onRetryCloudAuth,
                onSignOut = onSignOut,
                onShowMessage = onShowMessage
            )
        }
        item(key = "squad") {
            SquadIdentityCard(
                settings = settings,
                onPickLogo = {
                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onUpdateSettings = onUpdateSettings,
                onAddCustomMap = onAddCustomMap,
                onRemoveCustomMap = onRemoveCustomMap,
                onShowMessage = onShowMessage
            )
        }
        item(key = "appearance") {
            AppearanceCard(settings = settings, onUpdateSettings = onUpdateSettings)
        }
        item(key = "timings") {
            LobbyTimingsCard(
                settings = settings,
                onUpdateSettings = onUpdateSettings,
                onEditTimings = { showSlotsDialog = true },
                onEditMaps = { showMapPresetsDialog = true }
            )
        }
        item(key = "scoring") {
            ScoringCard(
                settings = settings,
                onEditTable = { showScoringDialog = true },
                onRecalculateAll = onRecalculateAll
            )
        }
        item(key = "island") {
            DynamicIslandCard(
                islandSettings = settings.islandSettings,
                overlayGranted = overlayGranted,
                onUpdateIslandLive = onUpdateIslandLive,
                onCommitIsland = onCommitIsland,
                onOpenOverlaySettings = {
                    runCatching {
                        overlayLauncher.launch(LiveSessionCoordinator.buildOverlayPermissionIntent(context))
                    }.onFailure {
                        LiveSessionCoordinator.openAppInfoSettings(context)
                    }
                },
                onTestOverlay = onTestOverlay,
                onOpenUnlockGuide = { showOverlayUnlockDialog = true }
            )
        }
        item(key = "notification") {
            LiveNotificationCard(settings = settings, onUpdateSettings = onUpdateSettings)
        }
        item(key = "vault") {
            VaultStorageCard(
                storageHealth = storageHealth,
                onForceSave = onForceSave,
                onPickFolder = { folderPicker.launch(null) },
                onRestoreFromStorage = onRestoreFromStorage,
                onPickImportBackup = {
                    importPicker.launch(
                        arrayOf(
                            "application/json",
                            "application/zip",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "*/*"
                        )
                    )
                },
                onExportBackupJson = onExportBackupJson,
                onExportBackupZip = onExportBackupZip,
                onExportExcelAll = onExportExcelAll,
                onOpenPdfStudio = onOpenPdfStudio,
                onExportCsvAll = onExportCsvAll,
                onClearCache = onClearCache,
                onOpenSmartDelete = onOpenSmartDelete
            )
        }
        item(key = "help") { HelpAndTourCard(onReplayTutorial = onReplayTutorial) }
        item(key = "developer") { DeveloperDetailsCard(onShowMessage = onShowMessage) }
        item(key = "spacer") { Spacer(Modifier.height(12.dp)) }
    }

    if (showOverlayUnlockDialog) {
        OverlayUnlockGuideDialog(
            onOpenAppInfo = {
                showOverlayUnlockDialog = false
                LiveSessionCoordinator.openAppInfoSettings(context)
            },
            onDismiss = { showOverlayUnlockDialog = false }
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
        ImportBackupModeDialog(
            uri = uri,
            onImport = { chosen, overwrite ->
                pendingImportUri = null
                onImportBackup(chosen, overwrite)
            },
            onDismiss = { pendingImportUri = null }
        )
    }
}
