package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.BatchDraftMatch
import com.example.data.DailyLobbySlotPreset
import com.example.data.DynamicIslandSettings
import com.example.data.LiveSessionState
import com.example.data.PdfExportConfig
import com.example.data.PdfScope
import com.example.data.ScrimLobby
import com.example.data.ScrimMatch
import com.example.data.StorageHealth
import com.example.data.UndoEvent
import com.example.data.cloud.CloudSyncStatus
import com.example.di.ScrimAppContainer
import com.example.export.ExcelExporter
import com.example.export.PdfReportGenerator
import com.example.export.ResultCardGenerator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.util.Locale

data class PdfStudioRequest(
    val scope: PdfScope,
    val lobbies: List<ScrimLobby>,
    val label: String
)

data class MainUiState(
    val currentTab: ScrimTab = ScrimTab.HOME,
    val selectedDateIso: String = LocalDate.now().toString(),
    val openedLobbyId: String? = null,
    val showSplash: Boolean = true,
    val showExitDialog: Boolean = false,
    val showSearchSheet: Boolean = false,
    val lobbySheetTarget: ScrimLobby? = null,
    val showCreateLobbySheet: Boolean = false,
    val createLobbyDateIso: String = LocalDate.now().toString(),
    val showQuickLogChooser: Boolean = false,
    val showMatchSheet: Boolean = false,
    val matchSheetLobbyId: String? = null,
    val matchSheetInitialMap: String? = null,
    val matchSheetEditTarget: ScrimMatch? = null,
    val pdfRequest: PdfStudioRequest? = null,
    val showBatchScanLobbyId: String? = null,
    val showSmartDeleteSheet: Boolean = false,
    val showTutorialReplay: Boolean = false,
    val showAccountSheet: Boolean = false
) {
    fun hasAnyOverlay(settings: AppSettings): Boolean {
        val tutorialVisible = (settings.onboardingCompleted && !settings.tutorialSeen) || showTutorialReplay
        return showSplash || showExitDialog || showCreateLobbySheet || showQuickLogChooser ||
            showMatchSheet || showSearchSheet || showAccountSheet || pdfRequest != null ||
            showBatchScanLobbyId != null || showSmartDeleteSheet || tutorialVisible
    }
}

sealed interface MainUiEffect {
    data class ShowMessage(val message: String) : MainUiEffect
    data class ShareFile(val file: File, val mimeType: String, val chooserTitle: String) : MainUiEffect
}

class MainViewModel(
    private val container: ScrimAppContainer,
    private val appContext: Context
) : ViewModel() {

    private val repository = container.repository
    private val cloudCoordinator = container.cloudSyncCoordinator

    val initialized: StateFlow<Boolean> = repository.initialized
    val settings: StateFlow<AppSettings> = repository.settings
    val lobbies: StateFlow<List<ScrimLobby>> = repository.lobbies
    val storageHealth: StateFlow<StorageHealth> = repository.storageHealth
    val liveSession: StateFlow<LiveSessionState> = repository.liveSession
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = cloudCoordinator.status
    val undoEvents: SharedFlow<UndoEvent> = repository.undoEvents

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<MainUiEffect>(extraBufferCapacity = 16)
    val effects: SharedFlow<MainUiEffect> = _effects.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.messages.collect { msg ->
                _effects.tryEmit(MainUiEffect.ShowMessage(msg))
            }
        }
    }

    fun showMessage(message: String) {
        _effects.tryEmit(MainUiEffect.ShowMessage(message))
    }

    // ---- Navigation & Overlay State ----
    fun selectTab(tab: ScrimTab) = _uiState.update { it.copy(currentTab = tab) }
    fun selectDate(dateIso: String) = _uiState.update { it.copy(selectedDateIso = dateIso) }
    fun openLobby(lobbyId: String) = _uiState.update { it.copy(openedLobbyId = lobbyId) }
    fun closeLobby() = _uiState.update { it.copy(openedLobbyId = null) }
    fun dismissSplash() = _uiState.update { it.copy(showSplash = false) }
    fun setExitDialogVisible(visible: Boolean) = _uiState.update { it.copy(showExitDialog = visible) }
    fun setSearchSheetVisible(visible: Boolean) = _uiState.update { it.copy(showSearchSheet = visible) }
    fun setQuickLogChooserVisible(visible: Boolean) = _uiState.update { it.copy(showQuickLogChooser = visible) }
    fun setSmartDeleteVisible(visible: Boolean) = _uiState.update { it.copy(showSmartDeleteSheet = visible) }
    fun setAccountSheetVisible(visible: Boolean) = _uiState.update { it.copy(showAccountSheet = visible) }
    fun setBatchScanLobby(lobbyId: String?) = _uiState.update { it.copy(showBatchScanLobbyId = lobbyId) }
    fun openPdfStudio(request: PdfStudioRequest) = _uiState.update { it.copy(pdfRequest = request) }
    fun dismissPdfStudio() = _uiState.update { it.copy(pdfRequest = null) }
    fun replayTutorial() = _uiState.update { it.copy(showTutorialReplay = true) }

    fun finishTutorial() {
        _uiState.update { it.copy(showTutorialReplay = false) }
        if (!settings.value.tutorialSeen) {
            updateSettings { it.copy(tutorialSeen = true) }
        }
    }

    fun openCreateLobby(dateIso: String = _uiState.value.selectedDateIso, editTarget: ScrimLobby? = null) {
        _uiState.update {
            it.copy(
                createLobbyDateIso = dateIso,
                lobbySheetTarget = editTarget,
                showCreateLobbySheet = true
            )
        }
    }

    fun dismissCreateLobby() = _uiState.update { it.copy(showCreateLobbySheet = false, lobbySheetTarget = null) }

    fun openMatchEditor(lobbyId: String, initialMap: String? = null, editMatch: ScrimMatch? = null) {
        _uiState.update {
            it.copy(
                matchSheetLobbyId = lobbyId,
                matchSheetInitialMap = initialMap,
                matchSheetEditTarget = editMatch,
                showMatchSheet = true
            )
        }
    }

    fun dismissMatchEditor() = _uiState.update {
        it.copy(showMatchSheet = false, matchSheetInitialMap = null, matchSheetEditTarget = null)
    }

    fun consumeDeepLinkIfValid(lobbyId: String?) {
        if (!lobbyId.isNullOrBlank() && lobbies.value.any { it.id == lobbyId }) {
            _uiState.update { it.copy(openedLobbyId = lobbyId) }
        }
    }

    // ---- Settings & Onboarding ----
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.updateSettings(transform) }
    }

    fun updateIslandLive(island: DynamicIslandSettings) {
        repository.updateIslandSettingsLive(island)
    }

    fun commitIsland(island: DynamicIslandSettings) {
        viewModelScope.launch { repository.commitIslandSettings(island) }
    }

    fun completeOnboarding(teamName: String, logoUri: Uri?) {
        viewModelScope.launch { repository.completeOnboarding(teamName, logoUri) }
    }

    fun updateTeamLogo(uri: Uri?) {
        viewModelScope.launch { repository.updateTeamLogo(uri) }
    }

    fun addCustomMap(name: String) {
        viewModelScope.launch { repository.addCustomMap(name) }
    }

    fun removeCustomMap(name: String) {
        viewModelScope.launch { repository.removeCustomMap(name) }
    }

    fun connectSafFolder(uri: Uri) {
        viewModelScope.launch { repository.connectSafFolder(uri) }
    }

    fun recalculateAll() {
        viewModelScope.launch { repository.recalculateAllHistoricalRecords() }
    }

    fun forceSaveAll() {
        viewModelScope.launch { repository.forceSaveAll() }
    }

    suspend fun restoreFromStorageSync() = repository.restoreFromDeviceStorage()

    fun restoreFromStorageWithToast() {
        viewModelScope.launch {
            val summary = repository.restoreFromDeviceStorage()
            showMessage(
                if (summary.lobbiesRecovered > 0) {
                    "Restored ${summary.lobbiesRecovered} lobbies (${summary.matchesRecovered} matches)"
                } else {
                    "No existing backup found in Documents/FF_Scrim_Log"
                }
            )
        }
    }

    // ---- Lobbies & Matches ----
    fun saveLobby(lobby: ScrimLobby) {
        dismissCreateLobby()
        viewModelScope.launch {
            val saved = repository.createOrUpdateLobby(lobby)
            _uiState.update { state ->
                state.copy(
                    selectedDateIso = saved.dateIso,
                    openedLobbyId = state.openedLobbyId ?: saved.id
                )
            }
            showMessage("Saved \"${saved.lobbyName}\"")
        }
    }

    fun updateLobbySilently(lobby: ScrimLobby) {
        viewModelScope.launch { repository.createOrUpdateLobby(lobby) }
    }

    suspend fun createQuickLobby(name: String, team: String): ScrimLobby {
        return repository.createOrUpdateLobby(
            ScrimLobby(
                dateIso = _uiState.value.selectedDateIso,
                lobbyName = name,
                teamName = team.ifBlank { settings.value.defaultTeamName.ifBlank { "My Squad" } }
            )
        )
    }

    fun createFreshSlotLobby(dateIso: String, slot: DailyLobbySlotPreset) {
        viewModelScope.launch {
            val created = repository.createFreshSlotLobby(dateIso, slot)
            _uiState.update { it.copy(openedLobbyId = created.id) }
            showMessage("Created ${created.displayRecordName}")
        }
    }

    fun ensureAllSlotsForDate(dateIso: String) {
        viewModelScope.launch {
            val count = repository.ensureAllDailySlotsForDate(dateIso)
            showMessage(
                if (count > 0) "Created $count lobby records"
                else "Default lobby timings are already loaded — tap any timing chip to add another lobby"
            )
        }
    }

    fun moveLobbyDate(lobbyId: String, newDateIso: String) {
        viewModelScope.launch { repository.moveLobbyToDate(lobbyId, newDateIso) }
    }

    fun deleteLobby(lobbyId: String) {
        if (_uiState.value.openedLobbyId == lobbyId) closeLobby()
        viewModelScope.launch { repository.deleteLobby(lobbyId) }
    }

    fun smartDeleteLobbies(ids: Set<String>, label: String, onAfterDelete: () -> Unit) {
        setSmartDeleteVisible(false)
        if (_uiState.value.openedLobbyId in ids) closeLobby()
        viewModelScope.launch {
            val count = repository.deleteLobbiesByIds(ids, label)
            if (count > 0) onAfterDelete()
        }
    }

    fun saveMatch(
        lobbyId: String,
        matchId: String?,
        mapName: String,
        rank: Int,
        kills: Int,
        notes: String,
        screenshotUri: Uri?,
        removeScreenshot: Boolean,
        onSaved: () -> Unit
    ) {
        dismissMatchEditor()
        viewModelScope.launch {
            val saved = repository.addOrUpdateMatch(
                lobbyId = lobbyId,
                matchId = matchId,
                mapName = mapName,
                rank = rank,
                kills = kills,
                notes = notes,
                screenshotUri = screenshotUri,
                removeScreenshot = removeScreenshot
            )
            if (saved != null) {
                showMessage("Saved M${saved.matchNumber} (${saved.mapName}) • ${saved.totalPoints} pts")
                onSaved()
            }
        }
    }

    fun batchSaveScannedMatches(lobbyId: String, drafts: List<BatchDraftMatch>, onSaved: () -> Unit) {
        setBatchScanLobby(null)
        viewModelScope.launch {
            repository.batchSaveScannedMatches(lobbyId, drafts)
            onSaved()
        }
    }

    fun deleteMatch(lobbyId: String, matchId: String) {
        viewModelScope.launch { repository.deleteMatch(lobbyId, matchId) }
    }

    fun reorderMatch(lobbyId: String, matchId: String, moveUp: Boolean) {
        viewModelScope.launch { repository.reorderMatch(lobbyId, matchId, moveUp) }
    }

    fun rotateScreenshot(lobbyId: String, matchId: String) {
        viewModelScope.launch { repository.transformMatchScreenshot(lobbyId, matchId, rotateDegrees = 90f) }
    }

    fun cropScreenshot(lobbyId: String, matchId: String) {
        viewModelScope.launch { repository.transformMatchScreenshot(lobbyId, matchId, crop16x9 = true) }
    }

    // ---- Exports, Backups & Cache ----
    fun exportExcel(targetLobbies: List<ScrimLobby>, label: String) {
        if (targetLobbies.isEmpty()) {
            showMessage("No lobbies to export yet")
            return
        }
        viewModelScope.launch {
            showMessage("Building Excel (.xlsx) workbook...")
            val xlsx = ExcelExporter.exportXlsx(appContext, targetLobbies, settings.value, label)
            _effects.tryEmit(
                MainUiEffect.ShareFile(
                    file = xlsx,
                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    chooserTitle = "Share Excel (.xlsx)"
                )
            )
        }
    }

    fun exportCsv(targetLobbies: List<ScrimLobby>, label: String) {
        viewModelScope.launch {
            val csv = repository.exportCsvFile(targetLobbies, label)
            _effects.tryEmit(MainUiEffect.ShareFile(csv, "text/csv", "Export CSV"))
        }
    }

    fun generatePdf(cfg: PdfExportConfig, targetLobbies: List<ScrimLobby>, label: String) {
        dismissPdfStudio()
        viewModelScope.launch {
            showMessage("Generating PDF report...")
            val pdf = PdfReportGenerator.generatePdf(appContext, cfg, targetLobbies, settings.value, label)
            _effects.tryEmit(MainUiEffect.ShareFile(pdf, "application/pdf", "Share FF ScrimLog PDF"))
        }
    }

    fun shareLobbyPngCard(lobby: ScrimLobby) {
        viewModelScope.launch {
            val file = ResultCardGenerator.generateLobbyPngCard(appContext, lobby, settings.value)
            _effects.tryEmit(MainUiEffect.ShareFile(file, "image/png", "Share Result Card"))
        }
    }

    fun exportBackupJson() {
        viewModelScope.launch {
            val file = repository.exportBackupJsonFile()
            _effects.tryEmit(MainUiEffect.ShareFile(file, "application/json", "Export JSON Backup"))
        }
    }

    fun exportBackupZip(chooserTitle: String = "Export ZIP Backup") {
        viewModelScope.launch {
            val file = repository.exportBackupZipFile()
            _effects.tryEmit(MainUiEffect.ShareFile(file, "application/zip", chooserTitle))
        }
    }

    fun importBackup(uri: Uri, overwrite: Boolean) {
        viewModelScope.launch {
            val payload = repository.storageManager.importBackupFromUri(uri)
            if (payload != null) {
                val count = repository.applyImportedPayload(payload, overwrite)
                showMessage("Imported $count lobbies successfully")
            } else {
                showMessage("Could not parse backup file")
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = repository.clearCache()
            val kb = freed / 1024.0
            val txt = if (kb >= 1024.0) "%.2f MB".format(Locale.ENGLISH, kb / 1024.0) else "%.1f KB".format(Locale.ENGLISH, kb)
            showMessage(if (freed > 0L) "Cache cleared ($txt freed)" else "Cache is already clean")
        }
    }

    // ---- Cloud Sync ----
    fun toggleAutoCloudSync(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(autoCloudSyncEnabled = enabled) }
            if (enabled && cloudCoordinator.cloudSyncManager.isAvailable) {
                cloudCoordinator.syncNow()
            }
        }
    }

    fun syncCloudNow() {
        viewModelScope.launch {
            cloudCoordinator.syncNow()
                .onSuccess { showMessage(it) }
                .onFailure { showMessage(it.localizedMessage ?: "Cloud sync failed") }
        }
    }

    fun pullFromCloud() {
        viewModelScope.launch {
            cloudCoordinator.pullFromCloud()
                .onSuccess { (merged, total) -> showMessage("Restored $merged lobbies from cloud ($total total)") }
                .onFailure { showMessage(it.localizedMessage ?: "Cloud restore failed") }
        }
    }

    class Factory(
        private val container: ScrimAppContainer,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container, context.applicationContext ?: context) as T
        }
    }
}
