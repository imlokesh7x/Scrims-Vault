package com.example.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.DisposableEffect
import com.example.data.PdfScope
import com.example.data.ScrimLobby
import com.example.data.ScrimMatch
import com.example.data.ScrimRepository
import com.example.data.cloud.CloudSyncManager
import com.google.firebase.auth.FirebaseUser
import com.example.export.ExcelExporter
import com.example.export.PdfReportGenerator
import com.example.export.ResultCardGenerator
import com.example.live.LiveSessionCoordinator
import com.example.ui.components.ExitGoodbyeDialog
import com.example.ui.components.FfScrimLogLoader
import com.example.ui.components.TutorialOverlayDialog
import com.example.ui.components.WelcomeSplashOverlay
import com.example.ui.components.motionBlur
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.HomeCalendarScreen
import com.example.ui.screens.LobbyDetailScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultFoldersScreen
import com.example.ui.sheets.AccountSheet
import com.example.ui.sheets.BatchScreenshotImportSheet
import com.example.ui.sheets.GlobalSearchSheet
import com.example.ui.sheets.LobbyEditorSheet
import com.example.ui.sheets.PdfExportStudioSheet
import com.example.ui.sheets.QuickAddEditMatchSheet
import com.example.ui.sheets.QuickLogChooserSheet
import com.example.ui.sheets.SmartDeleteSheet
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class ScrimTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    VAULT("Vault", Icons.Rounded.Folder, Icons.Outlined.Folder),
    ANALYTICS("Analytics", Icons.Rounded.Analytics, Icons.Outlined.Analytics),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

private data class PdfStudioRequest(
    val scope: PdfScope,
    val lobbies: List<ScrimLobby>,
    val label: String
)

@Composable
fun ScrimVaultMainScreen(
    repository: ScrimRepository,
    cloudSyncManager: CloudSyncManager,
    currentUser: FirebaseUser? = null,
    deepLinkLobbyId: String? = null,
    onConsumeDeepLink: () -> Unit = {},
    onRetryCloudAuth: () -> Boolean = { false },
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val initialized by repository.initialized.collectAsStateWithLifecycle()
    val settings by repository.settings.collectAsStateWithLifecycle()
    val lobbies by repository.lobbies.collectAsStateWithLifecycle()
    val storageHealth by repository.storageHealth.collectAsStateWithLifecycle()
    val liveSession by repository.liveSession.collectAsStateWithLifecycle()
    val cloudSyncStatus by cloudSyncManager.status.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(ScrimTab.HOME) }
    var selectedDateIso by remember { mutableStateOf(LocalDate.now().toString()) }
    var openedLobbyId by remember { mutableStateOf<String?>(null) }

    var showSearchSheet by remember { mutableStateOf(false) }
    var lobbySheetTarget by remember { mutableStateOf<ScrimLobby?>(null) }
    var showCreateLobbySheet by remember { mutableStateOf(false) }
    var createLobbyDateIso by remember { mutableStateOf(LocalDate.now().toString()) }

    var showSplash by remember { mutableStateOf(true) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showQuickLogChooser by remember { mutableStateOf(false) }
    var showMatchSheet by remember { mutableStateOf(false) }
    var matchSheetLobbyId by remember { mutableStateOf<String?>(null) }
    var matchSheetInitialMap by remember { mutableStateOf<String?>(null) }
    var matchSheetEditTarget by remember { mutableStateOf<ScrimMatch?>(null) }
    var pdfRequest by remember { mutableStateOf<PdfStudioRequest?>(null) }
    var showBatchScanLobbyId by remember { mutableStateOf<String?>(null) }
    var showSmartDeleteSheet by remember { mutableStateOf(false) }
    var showTutorialReplay by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val accountDriveFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            scope.launch { repository.connectSafFolder(uri) }
        }
    }

    // Wire automatic Firestore cloud sync hooks on local changes (only when signed in & cloud available)
    DisposableEffect(currentUser?.uid, repository) {
        val activeUser = currentUser
        if (activeUser == null || !cloudSyncManager.isAvailable) {
            onDispose { }
        } else {
            val uid = activeUser.uid
            repository.onLobbyMutated = { lobby ->
                if (repository.settings.value.autoCloudSyncEnabled) {
                    scope.launch { cloudSyncManager.upsertLobby(uid, lobby) }
                }
            }
            repository.onLobbyDeleted = { lobbyId ->
                if (repository.settings.value.autoCloudSyncEnabled) {
                    scope.launch { cloudSyncManager.deleteLobby(uid, lobbyId) }
                }
            }
            repository.onSettingsMutated = { updatedSettings ->
                if (updatedSettings.autoCloudSyncEnabled) {
                    scope.launch { cloudSyncManager.syncUserProfile(activeUser, updatedSettings) }
                }
            }
            onDispose {
                repository.onLobbyMutated = null
                repository.onLobbyDeleted = null
                repository.onSettingsMutated = null
            }
        }
    }

    // Initial two-way sync + real-time listener for this authenticated user
    LaunchedEffect(currentUser?.uid, initialized) {
        val activeUser = currentUser ?: return@LaunchedEffect
        if (!initialized || !cloudSyncManager.isAvailable) return@LaunchedEffect
        if (repository.settings.value.autoCloudSyncEnabled) {
            cloudSyncManager.performFullSync(
                user = activeUser,
                settings = repository.settings.value,
                localLobbies = repository.lobbies.value,
                onMergeCloudLobbies = { cloudList -> repository.mergeCloudLobbies(cloudList) }
            )
        }
        cloudSyncManager.observeCloudLobbies(activeUser.uid).collect { cloudList ->
            repository.mergeCloudLobbies(cloudList)
        }
    }

    // Handle deep link from live notification or Dynamic Island
    LaunchedEffect(deepLinkLobbyId, lobbies) {
        if (!deepLinkLobbyId.isNullOrBlank() && lobbies.any { it.id == deepLinkLobbyId }) {
            openedLobbyId = deepLinkLobbyId
            onConsumeDeepLink()
        }
    }

    // Collect repo messages & 5-second Undo events
    LaunchedEffect(Unit) {
        launch {
            repository.messages.collect { msg ->
                snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            }
        }
        launch {
            repository.undoEvents.collect { evt ->
                val result = snackbarHostState.showSnackbar(
                    message = evt.message,
                    actionLabel = "UNDO",
                    duration = SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) {
                    evt.restoreAction()
                }
            }
        }
    }

    fun showToast(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short) }
    }

    fun exportExcel(targetLobbies: List<ScrimLobby>, label: String) {
        if (targetLobbies.isEmpty()) {
            showToast("No lobbies to export yet")
            return
        }
        scope.launch {
            showToast("Building Excel (.xlsx) workbook...")
            val xlsx = ExcelExporter.exportXlsx(context, targetLobbies, settings, label)
            ResultCardGenerator.shareFile(
                context,
                xlsx,
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "Share Excel (.xlsx)"
            )
        }
    }

    if (!initialized) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            FfScrimLogLoader(size = 110.dp)
        }
        return
    }

    val showTutorialDialog = (settings.onboardingCompleted && !settings.tutorialSeen) || showTutorialReplay
    val anyOverlayOpen = showSplash || showExitDialog || showCreateLobbySheet || showQuickLogChooser || showMatchSheet || showSearchSheet || showAccountSheet || pdfRequest != null || showBatchScanLobbyId != null || showSmartDeleteSheet || showTutorialDialog
    val bgBlurPx by animateFloatAsState(
        targetValue = if (anyOverlayOpen) 16f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "bg_motion_blur"
    )

    if (!settings.onboardingCompleted) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().motionBlur(if (showSplash) 16f else 0f)) {
                OnboardingScreen(
                    settings = settings,
                    onConnectFolder = { uri -> scope.launch { repository.connectSafFolder(uri) } },
                    onRestoreFromStorage = { repository.restoreFromDeviceStorage() },
                    onUpdateRegion = { region ->
                        scope.launch {
                            repository.updateSettings {
                                it.copy(
                                    regionName = region.regionName,
                                    timeZoneId = region.timeZoneId
                                )
                            }
                        }
                    },
                    onComplete = { teamName, logoUri ->
                        scope.launch { repository.completeOnboarding(teamName, logoUri) }
                    }
                )
            }
            WelcomeSplashOverlay(
                visible = showSplash,
                teamName = settings.defaultTeamName,
                onDismiss = { showSplash = false }
            )
        }
        return
    }

    val openedLobby = openedLobbyId?.let { id -> lobbies.firstOrNull { it.id == id } }
    BackHandler(enabled = openedLobby == null && currentTab == ScrimTab.HOME && !anyOverlayOpen) {
        showExitDialog = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Box(modifier = Modifier.fillMaxSize().motionBlur(bgBlurPx)) {
    AnimatedContent(
        targetState = openedLobby?.id,
        transitionSpec = {
            if (targetState != null && initialState == null) {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 6 } + fadeOut(tween(180)))
            } else if (targetState == null && initialState != null) {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 6 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeOut(tween(200)))
            } else {
                fadeIn(tween(180)) togetherWith fadeOut(tween(160))
            }
        },
        label = "detail_shell_transition"
    ) { activeDetailId ->
        val detailLobby = activeDetailId?.let { id -> lobbies.firstOrNull { it.id == id } }
        if (detailLobby != null) {
            LobbyDetailScreen(
                lobby = detailLobby,
                settings = settings,
                isLiveActive = liveSession.activeLobbyId == detailLobby.id,
                onBack = { openedLobbyId = null },
                onEditLobby = {
                    lobbySheetTarget = detailLobby
                    showCreateLobbySheet = true
                },
                onChangeLobbyAccent = { key ->
                    scope.launch { repository.createOrUpdateLobby(detailLobby.copy(lobbyAccentKey = key)) }
                },
                onUpdatePlayerNames = { players ->
                    scope.launch { repository.createOrUpdateLobby(detailLobby.copy(playerNames = players)) }
                },
                onDeleteLobby = {
                    val idToDelete = detailLobby.id
                    openedLobbyId = null
                    scope.launch { repository.deleteLobby(idToDelete) }
                },
                onMoveLobbyDate = { newDate ->
                    scope.launch { repository.moveLobbyToDate(detailLobby.id, newDate) }
                },
                onToggleLive = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (liveSession.activeLobbyId == detailLobby.id) {
                        LiveSessionCoordinator.stopAll(context)
                        showToast("Stopped Live Scrim Tracker")
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        LiveSessionCoordinator.startLiveForLobby(context, detailLobby.id)
                        showToast("Live Tracker started for ${detailLobby.lobbyName}")
                    }
                },
                onOpenBatchScan = {
                    showBatchScanLobbyId = detailLobby.id
                },
                onAddMatchWithMap = { presetMap ->
                    matchSheetLobbyId = detailLobby.id
                    matchSheetInitialMap = presetMap
                    matchSheetEditTarget = null
                    showMatchSheet = true
                },
                onEditMatch = { m ->
                    matchSheetLobbyId = detailLobby.id
                    matchSheetInitialMap = null
                    matchSheetEditTarget = m
                    showMatchSheet = true
                },
                onDeleteMatch = { m ->
                    scope.launch { repository.deleteMatch(detailLobby.id, m.id) }
                },
                onReorderMatch = { m, moveUp ->
                    scope.launch { repository.reorderMatch(detailLobby.id, m.id, moveUp) }
                },
                onRotateScreenshot = { m ->
                    scope.launch { repository.transformMatchScreenshot(detailLobby.id, m.id, rotateDegrees = 90f) }
                },
                onCropScreenshot = { m ->
                    scope.launch { repository.transformMatchScreenshot(detailLobby.id, m.id, crop16x9 = true) }
                },
                onOpenPdfStudio = {
                    pdfRequest = PdfStudioRequest(PdfScope.LOBBY, listOf(detailLobby), detailLobby.lobbyName)
                },
                onExportExcel = {
                    exportExcel(listOf(detailLobby), detailLobby.lobbyName)
                },
                onSharePngCard = {
                    scope.launch {
                        val file = ResultCardGenerator.generateLobbyPngCard(context, detailLobby, settings)
                        ResultCardGenerator.shareFile(context, file, "image/png", "Share Result Card")
                    }
                },
                onShowMessage = ::showToast
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            ScrimTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        floatingActionButton = {
                            if (currentTab != ScrimTab.SETTINGS) {
                                ExtendedFloatingActionButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showQuickLogChooser = true
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                    text = { Text("Log Match") },
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier.testTag("fab_log_match")
                                )
                            }
                        },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                    ScrimTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_bar_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                val forward = targetState.ordinal >= initialState.ordinal
                                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) {
                                    if (forward) it / 8 else -it / 8
                                } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) {
                                        if (forward) -it / 10 else it / 10
                                    } + fadeOut(tween(150)))
                            },
                            label = "tab_slide_fade"
                        ) { tab ->
                            when (tab) {
                                ScrimTab.HOME -> HomeCalendarScreen(
                                    lobbies = lobbies,
                                    settings = settings,
                                    liveSession = liveSession,
                                    selectedDateIso = selectedDateIso,
                                    onSelectDate = { selectedDateIso = it },
                                    onOpenLobby = { openedLobbyId = it },
                                    onAddLobbyOnDate = { date ->
                                        createLobbyDateIso = date
                                        lobbySheetTarget = null
                                        showCreateLobbySheet = true
                                    },
                                    onQuickOpenSlot = { date, slot ->
                                        scope.launch {
                                            val lobby = repository.createFreshSlotLobby(date, slot)
                                            openedLobbyId = lobby.id
                                            showToast("Created ${lobby.displayRecordName}")
                                        }
                                    },
                                    onLoadAllSlotsForDate = { date ->
                                        scope.launch {
                                            val count = repository.ensureAllDailySlotsForDate(date)
                                            showToast(
                                                if (count > 0) "Created $count lobby records"
                                                else "Default lobby timings are already loaded — tap any timing chip to add another lobby"
                                            )
                                        }
                                    },
                                    onOpenSearch = { showSearchSheet = true },
                                    onStopLive = { LiveSessionCoordinator.stopAll(context) },
                                    currentUser = currentUser,
                                    cloudSyncStatus = cloudSyncStatus,
                                    onOpenAccount = { showAccountSheet = true },
                                    contentPadding = innerPadding
                                )
                                ScrimTab.VAULT -> VaultFoldersScreen(
                                    lobbies = lobbies,
                                    settings = settings,
                                    onOpenLobby = { openedLobbyId = it },
                                    onAddLobbyOnDate = { date ->
                                        createLobbyDateIso = date
                                        lobbySheetTarget = null
                                        showCreateLobbySheet = true
                                    },
                                    onExportPdfScope = { pdfScope, scopeLobbies, label ->
                                        pdfRequest = PdfStudioRequest(pdfScope, scopeLobbies, label)
                                    },
                                    onExportCsvScope = { scopeLobbies, label ->
                                        scope.launch {
                                            val csv = repository.exportCsvFile(scopeLobbies, label)
                                            ResultCardGenerator.shareFile(context, csv, "text/csv", "Export CSV")
                                        }
                                    },
                                    onExportExcelScope = { scopeLobbies, label ->
                                        exportExcel(scopeLobbies, label)
                                    },
                                    contentPadding = innerPadding
                                )
                                ScrimTab.ANALYTICS -> AnalyticsScreen(
                                    lobbies = lobbies,
                                    settings = settings,
                                    onOpenLobby = { openedLobbyId = it },
                                    onExportPdf = { pdfScope, scopeLobbies, label ->
                                        pdfRequest = PdfStudioRequest(pdfScope, scopeLobbies, label)
                                    },
                                    onExportExcel = { scopeLobbies, label ->
                                        exportExcel(scopeLobbies, label)
                                    },
                                    contentPadding = innerPadding
                                )
                                ScrimTab.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    storageHealth = storageHealth,
                                    onUpdateSettings = { transform -> scope.launch { repository.updateSettings(transform) } },
                                    onUpdateIslandLive = { island ->
                                        repository.updateIslandSettingsLive(island)
                                        LiveSessionCoordinator.refreshActiveControls(context)
                                    },
                                    onCommitIsland = { island ->
                                        scope.launch {
                                            repository.commitIslandSettings(island)
                                            LiveSessionCoordinator.refreshActiveControls(context)
                                        }
                                    },
                                    onUpdateLogo = { uri -> scope.launch { repository.updateTeamLogo(uri) } },
                                    onAddCustomMap = { map -> scope.launch { repository.addCustomMap(map) } },
                                    onRemoveCustomMap = { map -> scope.launch { repository.removeCustomMap(map) } },
                                    onRecalculateAll = { scope.launch { repository.recalculateAllHistoricalRecords() } },
                                    onConnectFolder = { uri -> scope.launch { repository.connectSafFolder(uri) } },
                                    onForceSave = { scope.launch { repository.forceSaveAll() } },
                                    onRestoreFromStorage = {
                                        scope.launch {
                                            val s = repository.restoreFromDeviceStorage()
                                            showToast(
                                                if (s.lobbiesRecovered > 0) "Restored ${s.lobbiesRecovered} lobbies (${s.matchesRecovered} matches)"
                                                else "No existing backup found in Documents/FF_Scrim_Log"
                                            )
                                        }
                                    },
                                    onExportBackupJson = {
                                        scope.launch {
                                            val f = repository.exportBackupJsonFile()
                                            ResultCardGenerator.shareFile(context, f, "application/json", "Export JSON Backup")
                                        }
                                    },
                                    onExportBackupZip = {
                                        scope.launch {
                                            val f = repository.exportBackupZipFile()
                                            ResultCardGenerator.shareFile(context, f, "application/zip", "Export ZIP Backup")
                                        }
                                    },
                                    onImportBackup = { uri, overwrite ->
                                        scope.launch {
                                            val payload = repository.storageManager.importBackupFromUri(uri)
                                            if (payload != null) {
                                                val count = repository.applyImportedPayload(payload, overwrite)
                                                showToast("Imported $count lobbies successfully")
                                            } else {
                                                showToast("Could not parse backup file")
                                            }
                                        }
                                    },
                                    onExportCsvAll = {
                                        scope.launch {
                                            val csv = repository.exportCsvFile(lobbies, "All_Scrims")
                                            ResultCardGenerator.shareFile(context, csv, "text/csv", "Export All Scrims CSV")
                                        }
                                    },
                                    onExportExcelAll = {
                                        exportExcel(lobbies, "All_Scrims")
                                    },
                                    onClearCache = {
                                        scope.launch {
                                            val freed = repository.clearCache()
                                            val kb = freed / 1024.0
                                            val txt = if (kb >= 1024.0) "%.2f MB".format(kb / 1024.0) else "%.1f KB".format(kb)
                                            showToast(if (freed > 0L) "Cache cleared ($txt freed)" else "Cache is already clean")
                                        }
                                    },
                                    onOpenPdfStudio = {
                                        pdfRequest = PdfStudioRequest(PdfScope.CUSTOM, lobbies, "Full Vault Report")
                                    },
                                    onOpenSmartDelete = {
                                        showSmartDeleteSheet = true
                                    },
                                    onReplayTutorial = {
                                        showTutorialReplay = true
                                    },
                                    onTestOverlay = {
                                        if (!LiveSessionCoordinator.canDrawOverlays(context)) {
                                            showToast("Grant Overlay permission first to display Dynamic Island pill")
                                        } else {
                                            val activeId = liveSession.activeLobbyId ?: lobbies.firstOrNull()?.id
                                            if (activeId != null) {
                                                LiveSessionCoordinator.startLiveForLobby(context, activeId)
                                            } else {
                                                LiveSessionCoordinator.startOverlayOnly(context)
                                            }
                                            showToast("Dynamic Island pill launched! Tap to expand or double-tap to hide 60s.")
                                        }
                                    },
                                    onShowMessage = ::showToast,
                                    currentUser = currentUser,
                                    cloudSyncStatus = cloudSyncStatus,
                                    onSyncCloudNow = {
                                        val activeUser = currentUser
                                        if (activeUser == null) {
                                            showToast("Cloud sync requires Google Sign-In configuration in this build")
                                        } else {
                                            scope.launch {
                                                val res = cloudSyncManager.performFullSync(
                                                    user = activeUser,
                                                    settings = settings,
                                                    localLobbies = lobbies,
                                                    onMergeCloudLobbies = { list -> repository.mergeCloudLobbies(list) }
                                                )
                                                res.onSuccess { showToast(it) }
                                                    .onFailure { showToast(it.localizedMessage ?: "Cloud sync failed") }
                                            }
                                        }
                                    },
                                    onPullFromCloud = {
                                        val activeUser = currentUser
                                        if (activeUser == null) {
                                            showToast("Cloud restore requires Google Sign-In configuration in this build")
                                        } else {
                                            scope.launch {
                                                val res = cloudSyncManager.pullAllCloudLobbies(activeUser.uid)
                                                res.onSuccess { list ->
                                                    val merged = repository.mergeCloudLobbies(list)
                                                    showToast("Restored $merged lobbies from cloud (${list.size} total)")
                                                }.onFailure {
                                                    showToast(it.localizedMessage ?: "Cloud restore failed")
                                                }
                                            }
                                        }
                                    },
                                    onRetryCloudAuth = {
                                        val ok = onRetryCloudAuth()
                                        if (!ok) {
                                            showToast(
                                                com.example.data.cloud.FirebaseSafety.lastDiagnosticMessage
                                                    ?: "Google Sign-In config missing in this APK"
                                            )
                                        }
                                    },
                                    onSignOut = onSignOut,
                                    contentPadding = innerPadding
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    WelcomeSplashOverlay(
        visible = showSplash,
        teamName = settings.defaultTeamName,
        onDismiss = { showSplash = false }
    )
    }

    if (showExitDialog) {
        ExitGoodbyeDialog(
            storagePath = storageHealth.displayPath,
            lobbyCount = lobbies.size,
            onStay = { showExitDialog = false },
            onExit = {
                showExitDialog = false
                (context as? Activity)?.finish()
            }
        )
    }

    // ---- Shared Modals & Sheets (also accessible over LobbyDetailScreen) ----
    if (showCreateLobbySheet) {
        LobbyEditorSheet(
            existingLobby = lobbySheetTarget,
            defaultDateIso = createLobbyDateIso,
            settings = settings,
            onSave = { savedLobby ->
                showCreateLobbySheet = false
                lobbySheetTarget = null
                scope.launch {
                    val saved = repository.createOrUpdateLobby(savedLobby)
                    selectedDateIso = saved.dateIso
                    if (openedLobbyId == null) openedLobbyId = saved.id
                    showToast("Saved \"${saved.lobbyName}\"")
                }
            },
            onDismiss = {
                showCreateLobbySheet = false
                lobbySheetTarget = null
            }
        )
    }

    if (showQuickLogChooser) {
        val dayLobbies = remember(lobbies, selectedDateIso) {
            lobbies.filter { it.dateIso == selectedDateIso }.sortedBy { it.timeLabel }
        }
        QuickLogChooserSheet(
            dateIso = selectedDateIso,
            dayLobbies = dayLobbies,
            settings = settings,
            onPickLobby = { chosenLobby ->
                openedLobbyId = chosenLobby.id
            },
            onPickLobbyTiming = { timing ->
                scope.launch {
                    val created = repository.createFreshSlotLobby(selectedDateIso, timing)
                    openedLobbyId = created.id
                    showToast("Created ${created.displayRecordName}")
                }
            },
            onCreateCustomLobby = {
                createLobbyDateIso = selectedDateIso
                lobbySheetTarget = null
                showCreateLobbySheet = true
            },
            onDismiss = { showQuickLogChooser = false }
        )
    }

    if (showMatchSheet) {
        QuickAddEditMatchSheet(
            lobbies = lobbies,
            initialLobbyId = matchSheetLobbyId,
            initialMapName = matchSheetInitialMap,
            existingMatch = matchSheetEditTarget,
            defaultDateIso = selectedDateIso,
            settings = settings,
            onCreateQuickLobby = { name, team ->
                repository.createOrUpdateLobby(
                    ScrimLobby(
                        dateIso = selectedDateIso,
                        lobbyName = name,
                        teamName = team.ifBlank { settings.defaultTeamName.ifBlank { "My Squad" } }
                    )
                )
            },
            onSaveMatch = { lobbyId, matchId, mapName, rank, kills, notes, uri, removeShot ->
                showMatchSheet = false
                matchSheetEditTarget = null
                matchSheetInitialMap = null
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    val saved = repository.addOrUpdateMatch(
                        lobbyId = lobbyId,
                        matchId = matchId,
                        mapName = mapName,
                        rank = rank,
                        kills = kills,
                        notes = notes,
                        screenshotUri = uri,
                        removeScreenshot = removeShot
                    )
                    if (saved != null) {
                        showToast("Saved M${saved.matchNumber} (${saved.mapName}) • ${saved.totalPoints} pts")
                        LiveSessionCoordinator.refreshActiveControls(context)
                    }
                }
            },
            onDismiss = {
                showMatchSheet = false
                matchSheetEditTarget = null
                matchSheetInitialMap = null
            }
        )
    }

    if (showSearchSheet) {
        GlobalSearchSheet(
            lobbies = lobbies,
            onOpenLobby = { openedLobbyId = it },
            onDismiss = { showSearchSheet = false }
        )
    }

    if (showAccountSheet) {
        val activeUser = currentUser
        if (activeUser == null) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showAccountSheet = false },
                title = { Text("Google Account Setup") },
                text = {
                    Text(
                        com.example.data.cloud.FirebaseSafety.lastDiagnosticMessage
                            ?: "Google Sign-In is not configured in this APK build. Your local data and Drive/ZIP backups still work normally."
                    )
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            val ok = onRetryCloudAuth()
                            if (ok) {
                                showAccountSheet = false
                            } else {
                                showToast("Still missing google-services.json in this APK build")
                            }
                        }
                    ) {
                        Text("Retry Connection")
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            showAccountSheet = false
                            currentTab = ScrimTab.SETTINGS
                        }
                    ) {
                        Text("Open Settings")
                    }
                }
            )
        } else {
            AccountSheet(
                user = activeUser,
                syncStatus = cloudSyncStatus,
                autoSyncEnabled = settings.autoCloudSyncEnabled,
                driveFolderDisplay = storageHealth.displayPath,
                localLobbyCount = lobbies.size,
                onToggleAutoSync = { enabled ->
                    scope.launch {
                        repository.updateSettings { it.copy(autoCloudSyncEnabled = enabled) }
                        if (enabled) {
                            cloudSyncManager.performFullSync(
                                user = activeUser,
                                settings = repository.settings.value,
                                localLobbies = repository.lobbies.value,
                                onMergeCloudLobbies = { list -> repository.mergeCloudLobbies(list) }
                            )
                        }
                    }
                },
                onSyncNow = {
                    scope.launch {
                        val res = cloudSyncManager.performFullSync(
                            user = activeUser,
                            settings = settings,
                            localLobbies = lobbies,
                            onMergeCloudLobbies = { list -> repository.mergeCloudLobbies(list) }
                        )
                        res.onSuccess { showToast(it) }
                            .onFailure { showToast(it.localizedMessage ?: "Cloud sync failed") }
                    }
                },
                onPullFromCloud = {
                    scope.launch {
                        val res = cloudSyncManager.pullAllCloudLobbies(activeUser.uid)
                        res.onSuccess { list ->
                            val merged = repository.mergeCloudLobbies(list)
                            showToast("Restored $merged lobbies from cloud (${list.size} total)")
                        }.onFailure {
                            showToast(it.localizedMessage ?: "Cloud restore failed")
                        }
                    }
                },
                onPickDriveFolder = {
                    accountDriveFolderPicker.launch(null)
                },
                onUploadZipBackup = {
                    scope.launch {
                        val f = repository.exportBackupZipFile()
                        ResultCardGenerator.shareFile(context, f, "application/zip", "Save ZIP Backup to Google Drive")
                    }
                },
                onSignOut = onSignOut,
                onShowMessage = ::showToast,
                onDismiss = { showAccountSheet = false }
            )
        }
    }

    pdfRequest?.let { req ->
        PdfExportStudioSheet(
            initialScope = req.scope,
            targetLobbies = req.lobbies,
            scopeLabel = req.label,
            settings = settings,
            onGeneratePdf = { cfg ->
                pdfRequest = null
                scope.launch {
                    showToast("Generating PDF report...")
                    val file = PdfReportGenerator.generatePdf(context, cfg, req.lobbies, settings, req.label)
                    ResultCardGenerator.shareFile(context, file, "application/pdf", "Share FF ScrimLog PDF")
                }
            },
            onDismiss = { pdfRequest = null }
        )
    }

    showBatchScanLobbyId?.let { targetLobbyId ->
        val targetLobby = lobbies.firstOrNull { it.id == targetLobbyId }
        if (targetLobby != null) {
            BatchScreenshotImportSheet(
                lobby = targetLobby,
                settings = settings,
                onSaveBatch = { drafts ->
                    showBatchScanLobbyId = null
                    scope.launch {
                        repository.batchSaveScannedMatches(targetLobby.id, drafts)
                        LiveSessionCoordinator.refreshActiveControls(context)
                    }
                },
                onDismiss = { showBatchScanLobbyId = null }
            )
        } else {
            showBatchScanLobbyId = null
        }
    }

    if (showSmartDeleteSheet) {
        SmartDeleteSheet(
            lobbies = lobbies,
            onConfirmDelete = { ids, label ->
                showSmartDeleteSheet = false
                if (openedLobbyId in ids) openedLobbyId = null
                scope.launch {
                    val count = repository.deleteLobbiesByIds(ids, label)
                    if (count > 0) LiveSessionCoordinator.refreshActiveControls(context)
                }
            },
            onDismiss = { showSmartDeleteSheet = false }
        )
    }

    if (showTutorialDialog && !showSplash) {
        TutorialOverlayDialog(
            onFinish = {
                showTutorialReplay = false
                if (!settings.tutorialSeen) {
                    scope.launch {
                        repository.updateSettings { it.copy(tutorialSeen = true) }
                    }
                }
            }
        )
    }
}
