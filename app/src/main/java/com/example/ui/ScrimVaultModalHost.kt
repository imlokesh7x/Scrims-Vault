package com.example.ui

import android.app.Activity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import com.example.data.AppSettings
import com.example.data.ScrimLobby
import com.example.data.StorageHealth
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.FirebaseSafety
import com.example.live.LiveSessionCoordinator
import com.example.ui.components.ExitGoodbyeDialog
import com.example.ui.components.TutorialOverlayDialog
import com.example.ui.sheets.AccountSheet
import com.example.ui.sheets.BatchScreenshotImportSheet
import com.example.ui.sheets.GlobalSearchSheet
import com.example.ui.sheets.LobbyEditorSheet
import com.example.ui.sheets.PdfExportStudioSheet
import com.example.ui.sheets.QuickAddEditMatchSheet
import com.example.ui.sheets.QuickLogChooserSheet
import com.example.ui.sheets.SmartDeleteSheet
import com.google.firebase.auth.FirebaseUser

/**
 * Centralized modal/sheet host so bottom sheets and dialogs stay decoupled from the main shell
 * and avoid triggering unnecessary recompositions across tab content.
 */
@Composable
fun ScrimVaultModalHost(
    uiState: MainUiState,
    lobbies: List<ScrimLobby>,
    settings: AppSettings,
    storageHealth: StorageHealth,
    currentUser: FirebaseUser?,
    cloudSyncStatus: CloudSyncStatus,
    viewModel: MainViewModel,
    haptics: HapticFeedback,
    onLaunchDrivePicker: () -> Unit,
    onRetryCloudAuth: () -> Boolean,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current

    if (uiState.showExitDialog) {
        ExitGoodbyeDialog(
            storagePath = storageHealth.displayPath,
            lobbyCount = lobbies.size,
            onStay = { viewModel.setExitDialogVisible(false) },
            onExit = {
                viewModel.setExitDialogVisible(false)
                (context as? Activity)?.finish()
            }
        )
    }

    if (uiState.showCreateLobbySheet) {
        LobbyEditorSheet(
            existingLobby = uiState.lobbySheetTarget,
            defaultDateIso = uiState.createLobbyDateIso,
            settings = settings,
            onSave = viewModel::saveLobby,
            onDismiss = viewModel::dismissCreateLobby
        )
    }

    if (uiState.showQuickLogChooser) {
        val dayLobbies = remember(lobbies, uiState.selectedDateIso) {
            lobbies.filter { it.dateIso == uiState.selectedDateIso }.sortedBy { it.timeLabel }
        }
        QuickLogChooserSheet(
            dateIso = uiState.selectedDateIso,
            dayLobbies = dayLobbies,
            settings = settings,
            onPickLobby = { viewModel.openLobby(it.id) },
            onPickLobbyTiming = { timing -> viewModel.createFreshSlotLobby(uiState.selectedDateIso, timing) },
            onCreateCustomLobby = { viewModel.openCreateLobby(uiState.selectedDateIso) },
            onDismiss = { viewModel.setQuickLogChooserVisible(false) }
        )
    }

    if (uiState.showMatchSheet) {
        QuickAddEditMatchSheet(
            lobbies = lobbies,
            initialLobbyId = uiState.matchSheetLobbyId,
            initialMapName = uiState.matchSheetInitialMap,
            existingMatch = uiState.matchSheetEditTarget,
            defaultDateIso = uiState.selectedDateIso,
            settings = settings,
            onCreateQuickLobby = viewModel::createQuickLobby,
            onSaveMatch = { lobbyId, matchId, mapName, rank, kills, notes, uri, removeShot ->
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.saveMatch(
                    lobbyId = lobbyId,
                    matchId = matchId,
                    mapName = mapName,
                    rank = rank,
                    kills = kills,
                    notes = notes,
                    screenshotUri = uri,
                    removeScreenshot = removeShot,
                    onSaved = { LiveSessionCoordinator.refreshActiveControls(context) }
                )
            },
            onDismiss = viewModel::dismissMatchEditor
        )
    }

    if (uiState.showSearchSheet) {
        GlobalSearchSheet(
            lobbies = lobbies,
            onOpenLobby = viewModel::openLobby,
            onDismiss = { viewModel.setSearchSheetVisible(false) }
        )
    }

    if (uiState.showAccountSheet) {
        val activeUser = currentUser
        if (activeUser == null) {
            AlertDialog(
                onDismissRequest = { viewModel.setAccountSheetVisible(false) },
                title = { Text("Google Account Setup") },
                text = {
                    Text(
                        FirebaseSafety.lastDiagnosticMessage
                            ?: "Google Sign-In is not configured in this APK build. Your local data and Drive/ZIP backups still work normally."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (onRetryCloudAuth()) {
                                viewModel.setAccountSheetVisible(false)
                            } else {
                                viewModel.showMessage("Still missing google-services.json in this APK build")
                            }
                        }
                    ) { Text("Retry Connection") }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.setAccountSheetVisible(false)
                            viewModel.selectTab(ScrimTab.SETTINGS)
                        }
                    ) { Text("Open Settings") }
                }
            )
        } else {
            AccountSheet(
                user = activeUser,
                syncStatus = cloudSyncStatus,
                autoSyncEnabled = settings.autoCloudSyncEnabled,
                driveFolderDisplay = storageHealth.displayPath,
                localLobbyCount = lobbies.size,
                onToggleAutoSync = viewModel::toggleAutoCloudSync,
                onSyncNow = viewModel::syncCloudNow,
                onPullFromCloud = viewModel::pullFromCloud,
                onPickDriveFolder = onLaunchDrivePicker,
                onUploadZipBackup = { viewModel.exportBackupZip("Save ZIP Backup to Google Drive") },
                onSignOut = onSignOut,
                onShowMessage = viewModel::showMessage,
                onDismiss = { viewModel.setAccountSheetVisible(false) }
            )
        }
    }

    uiState.pdfRequest?.let { req ->
        PdfExportStudioSheet(
            initialScope = req.scope,
            targetLobbies = req.lobbies,
            scopeLabel = req.label,
            settings = settings,
            onGeneratePdf = { cfg -> viewModel.generatePdf(cfg, req.lobbies, req.label) },
            onDismiss = viewModel::dismissPdfStudio
        )
    }

    uiState.showBatchScanLobbyId?.let { targetLobbyId ->
        val targetLobby = lobbies.firstOrNull { it.id == targetLobbyId }
        if (targetLobby != null) {
            BatchScreenshotImportSheet(
                lobby = targetLobby,
                settings = settings,
                onSaveBatch = { drafts ->
                    viewModel.batchSaveScannedMatches(targetLobby.id, drafts) {
                        LiveSessionCoordinator.refreshActiveControls(context)
                    }
                },
                onDismiss = { viewModel.setBatchScanLobby(null) }
            )
        } else {
            viewModel.setBatchScanLobby(null)
        }
    }

    if (uiState.showSmartDeleteSheet) {
        SmartDeleteSheet(
            lobbies = lobbies,
            onConfirmDelete = { ids, label ->
                viewModel.smartDeleteLobbies(ids, label) {
                    LiveSessionCoordinator.refreshActiveControls(context)
                }
            },
            onDismiss = { viewModel.setSmartDeleteVisible(false) }
        )
    }

    val showTutorialDialog = (settings.onboardingCompleted && !settings.tutorialSeen) || uiState.showTutorialReplay
    if (showTutorialDialog && !uiState.showSplash) {
        TutorialOverlayDialog(onFinish = viewModel::finishTutorial)
    }
}
