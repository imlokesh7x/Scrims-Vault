package com.example.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.PdfScope
import com.example.data.cloud.FirebaseSafety
import com.example.di.ScrimAppContainer
import com.example.export.ResultCardGenerator
import com.example.live.LiveSessionCoordinator
import com.example.ui.components.FfScrimLogLoader
import com.example.ui.components.WelcomeSplashOverlay
import com.example.ui.components.motionBlur
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.HomeCalendarScreen
import com.example.ui.screens.LobbyDetailScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultFoldersScreen
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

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

@Composable
fun ScrimVaultMainScreen(
    container: ScrimAppContainer,
    currentUser: FirebaseUser? = null,
    deepLinkLobbyId: String? = null,
    onConsumeDeepLink: () -> Unit = {},
    onRetryCloudAuth: () -> Boolean = { false },
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val viewModel: MainViewModel = viewModel(
        key = currentUser?.uid ?: "local_session",
        factory = remember(container, context.applicationContext) {
            MainViewModel.Factory(container, context)
        }
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val initialized by viewModel.initialized.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lobbies by viewModel.lobbies.collectAsStateWithLifecycle()
    val storageHealth by viewModel.storageHealth.collectAsStateWithLifecycle()
    val liveSession by viewModel.liveSession.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val driveFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.connectSafFolder(uri)
        }
    }

    LaunchedEffect(deepLinkLobbyId, lobbies) {
        if (!deepLinkLobbyId.isNullOrBlank() && lobbies.any { it.id == deepLinkLobbyId }) {
            viewModel.consumeDeepLinkIfValid(deepLinkLobbyId)
            onConsumeDeepLink()
        }
    }

    LaunchedEffect(viewModel) {
        launch {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is MainUiEffect.ShowMessage -> {
                        snackbarHostState.showSnackbar(effect.message, duration = SnackbarDuration.Short)
                    }
                    is MainUiEffect.ShareFile -> {
                        ResultCardGenerator.shareFile(context, effect.file, effect.mimeType, effect.chooserTitle)
                    }
                }
            }
        }
        launch {
            viewModel.undoEvents.collect { evt ->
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

    if (!initialized) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            FfScrimLogLoader(size = 110.dp)
        }
        return
    }

    val anyOverlayOpen = uiState.hasAnyOverlay(settings)
    val bgBlurPx by animateFloatAsState(
        targetValue = if (anyOverlayOpen) 16f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "bg_motion_blur"
    )

    if (!settings.onboardingCompleted) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().motionBlur(if (uiState.showSplash) 16f else 0f)) {
                OnboardingScreen(
                    settings = settings,
                    onConnectFolder = viewModel::connectSafFolder,
                    onRestoreFromStorage = { viewModel.restoreFromStorageSync() },
                    onUpdateRegion = { region ->
                        viewModel.updateSettings {
                            it.copy(regionName = region.regionName, timeZoneId = region.timeZoneId)
                        }
                    },
                    onComplete = viewModel::completeOnboarding
                )
            }
            WelcomeSplashOverlay(
                visible = uiState.showSplash,
                teamName = settings.defaultTeamName,
                onDismiss = viewModel::dismissSplash
            )
        }
        return
    }

    val openedLobby = uiState.openedLobbyId?.let { id -> lobbies.firstOrNull { it.id == id } }
    BackHandler(enabled = openedLobby == null && uiState.currentTab == ScrimTab.HOME && !anyOverlayOpen) {
        viewModel.setExitDialogVisible(true)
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
                        onBack = viewModel::closeLobby,
                        onEditLobby = { viewModel.openCreateLobby(detailLobby.dateIso, detailLobby) },
                        onChangeLobbyAccent = { key -> viewModel.updateLobbySilently(detailLobby.copy(lobbyAccentKey = key)) },
                        onUpdatePlayerNames = { players -> viewModel.updateLobbySilently(detailLobby.copy(playerNames = players)) },
                        onDeleteLobby = { viewModel.deleteLobby(detailLobby.id) },
                        onMoveLobbyDate = { newDate -> viewModel.moveLobbyDate(detailLobby.id, newDate) },
                        onToggleLive = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (liveSession.activeLobbyId == detailLobby.id) {
                                LiveSessionCoordinator.stopAll(context)
                                viewModel.showMessage("Stopped Live Scrim Tracker")
                            } else {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                LiveSessionCoordinator.startLiveForLobby(context, detailLobby.id)
                                viewModel.showMessage("Live Tracker started for ${detailLobby.lobbyName}")
                            }
                        },
                        onOpenBatchScan = { viewModel.setBatchScanLobby(detailLobby.id) },
                        onAddMatchWithMap = { presetMap -> viewModel.openMatchEditor(detailLobby.id, initialMap = presetMap) },
                        onEditMatch = { m -> viewModel.openMatchEditor(detailLobby.id, editMatch = m) },
                        onDeleteMatch = { m -> viewModel.deleteMatch(detailLobby.id, m.id) },
                        onReorderMatch = { m, moveUp -> viewModel.reorderMatch(detailLobby.id, m.id, moveUp) },
                        onRotateScreenshot = { m -> viewModel.rotateScreenshot(detailLobby.id, m.id) },
                        onCropScreenshot = { m -> viewModel.cropScreenshot(detailLobby.id, m.id) },
                        onOpenPdfStudio = {
                            viewModel.openPdfStudio(PdfStudioRequest(PdfScope.LOBBY, listOf(detailLobby), detailLobby.lobbyName))
                        },
                        onExportExcel = { viewModel.exportExcel(listOf(detailLobby), detailLobby.lobbyName) },
                        onSharePngCard = { viewModel.shareLobbyPngCard(detailLobby) },
                        onShowMessage = viewModel::showMessage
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
                                        val selected = uiState.currentTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(tab) },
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
                                    if (uiState.currentTab != ScrimTab.SETTINGS) {
                                        ExtendedFloatingActionButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.setQuickLogChooserVisible(true)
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
                                                val selected = uiState.currentTab == tab
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { viewModel.selectTab(tab) },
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
                                    targetState = uiState.currentTab,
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
                                            selectedDateIso = uiState.selectedDateIso,
                                            onSelectDate = viewModel::selectDate,
                                            onOpenLobby = viewModel::openLobby,
                                            onAddLobbyOnDate = { date -> viewModel.openCreateLobby(date) },
                                            onQuickOpenSlot = viewModel::createFreshSlotLobby,
                                            onLoadAllSlotsForDate = viewModel::ensureAllSlotsForDate,
                                            onOpenSearch = { viewModel.setSearchSheetVisible(true) },
                                            onStopLive = { LiveSessionCoordinator.stopAll(context) },
                                            currentUser = currentUser,
                                            cloudSyncStatus = cloudSyncStatus,
                                            onOpenAccount = { viewModel.setAccountSheetVisible(true) },
                                            contentPadding = innerPadding
                                        )
                                        ScrimTab.VAULT -> VaultFoldersScreen(
                                            lobbies = lobbies,
                                            settings = settings,
                                            onOpenLobby = viewModel::openLobby,
                                            onAddLobbyOnDate = { date -> viewModel.openCreateLobby(date) },
                                            onExportPdfScope = { pdfScope, scopeLobbies, label ->
                                                viewModel.openPdfStudio(PdfStudioRequest(pdfScope, scopeLobbies, label))
                                            },
                                            onExportCsvScope = viewModel::exportCsv,
                                            onExportExcelScope = viewModel::exportExcel,
                                            contentPadding = innerPadding
                                        )
                                        ScrimTab.ANALYTICS -> AnalyticsScreen(
                                            lobbies = lobbies,
                                            settings = settings,
                                            onOpenLobby = viewModel::openLobby,
                                            onExportPdf = { pdfScope, scopeLobbies, label ->
                                                viewModel.openPdfStudio(PdfStudioRequest(pdfScope, scopeLobbies, label))
                                            },
                                            onExportExcel = viewModel::exportExcel,
                                            contentPadding = innerPadding
                                        )
                                        ScrimTab.SETTINGS -> SettingsScreen(
                                            settings = settings,
                                            storageHealth = storageHealth,
                                            onUpdateSettings = viewModel::updateSettings,
                                            onUpdateIslandLive = { island ->
                                                viewModel.updateIslandLive(island)
                                                LiveSessionCoordinator.refreshActiveControls(context)
                                            },
                                            onCommitIsland = { island ->
                                                viewModel.commitIsland(island)
                                                LiveSessionCoordinator.refreshActiveControls(context)
                                            },
                                            onUpdateLogo = viewModel::updateTeamLogo,
                                            onAddCustomMap = viewModel::addCustomMap,
                                            onRemoveCustomMap = viewModel::removeCustomMap,
                                            onRecalculateAll = viewModel::recalculateAll,
                                            onConnectFolder = viewModel::connectSafFolder,
                                            onForceSave = viewModel::forceSaveAll,
                                            onRestoreFromStorage = viewModel::restoreFromStorageWithToast,
                                            onExportBackupJson = viewModel::exportBackupJson,
                                            onExportBackupZip = { viewModel.exportBackupZip() },
                                            onImportBackup = viewModel::importBackup,
                                            onExportCsvAll = { viewModel.exportCsv(lobbies, "All_Scrims") },
                                            onExportExcelAll = { viewModel.exportExcel(lobbies, "All_Scrims") },
                                            onClearCache = viewModel::clearCache,
                                            onOpenPdfStudio = {
                                                viewModel.openPdfStudio(PdfStudioRequest(PdfScope.CUSTOM, lobbies, "Full Vault Report"))
                                            },
                                            onOpenSmartDelete = { viewModel.setSmartDeleteVisible(true) },
                                            onReplayTutorial = viewModel::replayTutorial,
                                            onTestOverlay = {
                                                if (!LiveSessionCoordinator.canDrawOverlays(context)) {
                                                    viewModel.showMessage("Grant Overlay permission first to display Dynamic Island pill")
                                                } else {
                                                    val activeId = liveSession.activeLobbyId ?: lobbies.firstOrNull()?.id
                                                    if (activeId != null) {
                                                        LiveSessionCoordinator.startLiveForLobby(context, activeId)
                                                    } else {
                                                        LiveSessionCoordinator.startOverlayOnly(context)
                                                    }
                                                    viewModel.showMessage("Dynamic Island pill launched! Tap to expand or double-tap to hide 60s.")
                                                }
                                            },
                                            onShowMessage = viewModel::showMessage,
                                            currentUser = currentUser,
                                            cloudSyncStatus = cloudSyncStatus,
                                            onSyncCloudNow = viewModel::syncCloudNow,
                                            onPullFromCloud = viewModel::pullFromCloud,
                                            onRetryCloudAuth = {
                                                if (!onRetryCloudAuth()) {
                                                    viewModel.showMessage(
                                                        FirebaseSafety.lastDiagnosticMessage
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
            visible = uiState.showSplash,
            teamName = settings.defaultTeamName,
            onDismiss = viewModel::dismissSplash
        )
    }

    ScrimVaultModalHost(
        uiState = uiState,
        lobbies = lobbies,
        settings = settings,
        storageHealth = storageHealth,
        currentUser = currentUser,
        cloudSyncStatus = cloudSyncStatus,
        viewModel = viewModel,
        haptics = haptics,
        onLaunchDrivePicker = { driveFolderPicker.launch(null) },
        onRetryCloudAuth = onRetryCloudAuth,
        onSignOut = onSignOut
    )
}
