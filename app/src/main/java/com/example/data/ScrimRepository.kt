package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

private val Context.scrimPrefsDataStore by preferencesDataStore(name = "scrimvault_prefs")

class ScrimRepository(
    private val context: Context,
    private val database: ScrimVaultDatabase,
    val storageManager: VaultStorageManager,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val settingsKey = stringPreferencesKey("app_settings_json")
    private val stateMutex = Mutex()
    private var diskSyncJob: Job? = null

    private val _lobbies = MutableStateFlow<List<ScrimLobby>>(emptyList())
    val lobbies: StateFlow<List<ScrimLobby>> = _lobbies.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _storageHealth = MutableStateFlow(StorageHealth())
    val storageHealth: StateFlow<StorageHealth> = _storageHealth.asStateFlow()

    private val _liveSession = MutableStateFlow(LiveSessionState())
    val liveSession: StateFlow<LiveSessionState> = _liveSession.asStateFlow()

    private val _undoEvents = MutableSharedFlow<UndoEvent>(extraBufferCapacity = 4)
    val undoEvents: SharedFlow<UndoEvent> = _undoEvents.asSharedFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /**
     * Application-wide mutation stream consumed by [com.example.data.cloud.CloudSyncCoordinator].
     * Ensures background saves (Notification inline reply, Dynamic Island) sync just like UI saves.
     */
    private val _syncEvents = MutableSharedFlow<RepoSyncEvent>(extraBufferCapacity = 64)
    val syncEvents: SharedFlow<RepoSyncEvent> = _syncEvents.asSharedFlow()

    private val _initialized = MutableStateFlow(false)
    val initialized: StateFlow<Boolean> = _initialized.asStateFlow()

    init {
        scope.launch {
            loadInitialState()
        }
    }

    private suspend fun loadInitialState() = withContext(Dispatchers.IO) {
        val prefs = context.scrimPrefsDataStore.data.first()
        val loadedSettings = prefs[settingsKey]?.let { storageManager.settingsFromJson(it) } ?: AppSettings()
        val cachedEntities = database.lobbyCacheDao().getAll()
        val loadedLobbies = cachedEntities
            .mapNotNull { storageManager.lobbyFromJson(it.jsonPayload) }
            .sortedWith(LOBBY_SORT)
        val health = storageManager.computeStorageHealth(loadedSettings)

        stateMutex.withLock {
            _settings.value = loadedSettings
            _lobbies.value = loadedLobbies
            _storageHealth.value = health
            _initialized.value = true
        }
    }

    /**
     * Coalesces expensive recursive folder size walks and master_index.json rewrites so rapid
     * edits/toggles stay silky smooth without thrashing flash storage.
     */
    private fun scheduleMasterIndexAndHealthSync(delayMs: Long = 650L) {
        diskSyncJob?.cancel()
        diskSyncJob = scope.launch(Dispatchers.IO) {
            delay(delayMs)
            val snapshotLobbies = _lobbies.value
            val snapshotSettings = _settings.value
            val savedAt = storageManager.syncMasterIndexAndSettings(snapshotLobbies, snapshotSettings)
            val updatedSettings = _settings.updateAndGetCompat { cur ->
                cur.copy(lastAutoSaveMillis = savedAt)
            }
            persistSettingsToDataStore(updatedSettings)
            _storageHealth.value = storageManager.computeStorageHealth(updatedSettings)
        }
    }

    private suspend fun persistSettingsToDataStore(settings: AppSettings) {
        context.scrimPrefsDataStore.edit { prefs ->
            prefs[settingsKey] = storageManager.settingsToJson(settings)
        }
    }

    private inline fun MutableStateFlow<AppSettings>.updateAndGetCompat(
        transform: (AppSettings) -> AppSettings
    ): AppSettings {
        var result: AppSettings
        while (true) {
            val prev = value
            result = transform(prev)
            if (compareAndSet(prev, result)) return result
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) = withContext(Dispatchers.IO) {
        val latest = stateMutex.withLock {
            val next = transform(_settings.value)
            _settings.value = next
            persistSettingsToDataStore(next)
            next
        }
        syncLiveSessionFromLobby()
        _syncEvents.tryEmit(RepoSyncEvent.SettingsUpdated(latest))
        scheduleMasterIndexAndHealthSync()
    }

    /** Updates Dynamic Island config in-memory immediately (60fps slider drag, zero disk storm). */
    fun updateIslandSettingsLive(island: DynamicIslandSettings) {
        _settings.update { cur -> cur.copy(islandSettings = island) }
    }

    /** Persists Dynamic Island config once after the user lifts their finger from a slider/drag. */
    suspend fun commitIslandSettings(island: DynamicIslandSettings) {
        updateSettings { it.copy(islandSettings = island) }
    }

    suspend fun completeOnboarding(defaultTeamName: String, logoUri: Uri?) {
        val cleanName = defaultTeamName.trim()
        val logoPath = logoUri?.let { storageManager.saveTeamLogo(it, _settings.value.storageTreeUri) }
        updateSettings { cur ->
            val recents = if (cleanName.isNotBlank()) {
                (listOf(cleanName) + cur.recentTeamNames).distinct().take(10)
            } else cur.recentTeamNames
            cur.copy(
                onboardingCompleted = true,
                defaultTeamName = cleanName,
                teamLogoPath = logoPath ?: cur.teamLogoPath,
                recentTeamNames = recents
            )
        }
    }

    suspend fun updateTeamLogo(uri: Uri?) {
        val path = uri?.let { storageManager.saveTeamLogo(it, _settings.value.storageTreeUri) }
        updateSettings { it.copy(teamLogoPath = path) }
    }

    suspend fun connectSafFolder(treeUri: Uri) {
        val label = treeUri.lastPathSegment?.substringAfter(":")?.ifBlank { "Custom Folder" } ?: "FF_Scrim_Log"
        updateSettings {
            it.copy(
                storageTreeUri = treeUri.toString(),
                storageDisplayPath = "Internal Storage/$label"
            )
        }
        forceSaveAll()
        _messages.tryEmit("Connected storage folder: $label")
    }

    suspend fun addRecentTeamName(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        updateSettings { cur ->
            cur.copy(recentTeamNames = (listOf(clean) + cur.recentTeamNames).distinct().take(10))
        }
    }

    suspend fun addCustomMap(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        updateSettings { cur ->
            if (cur.allMaps.any { it.equals(clean, ignoreCase = true) }) cur
            else cur.copy(customMaps = (cur.customMaps + clean).distinct())
        }
    }

    suspend fun removeCustomMap(name: String) {
        updateSettings { cur -> cur.copy(customMaps = cur.customMaps.filterNot { it == name }) }
    }

    suspend fun createOrUpdateLobby(lobby: ScrimLobby): ScrimLobby = withContext(Dispatchers.IO) {
        val normalized = stateMutex.withLock {
            val currentSettings = _settings.value
            val normalizedTeam = lobby.teamName.trim().ifBlank {
                currentSettings.defaultTeamName.ifBlank { "My Squad" }
            }
            val normalizedTime = lobby.timeLabel.trim().ifBlank { "6:00 PM" }
            val recordName = ScoringAndAnalytics.formatLobbyRecordName(normalizedTime, lobby.dateIso)
            val result = lobby.copy(
                lobbyName = lobby.lobbyName.trim().ifBlank { recordName },
                teamName = normalizedTeam,
                timeLabel = normalizedTime,
                updatedAt = System.currentTimeMillis()
            )
            val existing = _lobbies.value.any { it.id == result.id }
            val nextList = (if (existing) {
                _lobbies.value.map { if (it.id == result.id) result else it }
            } else {
                listOf(result) + _lobbies.value
            }).sortedWith(LOBBY_SORT)

            _lobbies.value = nextList
            database.lobbyCacheDao().upsert(
                LobbyCacheEntity(result.id, result.dateIso, result.updatedAt, storageManager.toJson(result))
            )
            val savedAt = storageManager.persistLobby(result, currentSettings)

            val updatedSettings = if (normalizedTeam.isNotBlank() && normalizedTeam !in currentSettings.recentTeamNames) {
                val recents = (listOf(normalizedTeam) + currentSettings.recentTeamNames).distinct().take(10)
                currentSettings.copy(recentTeamNames = recents, lastAutoSaveMillis = savedAt).also {
                    _settings.value = it
                    persistSettingsToDataStore(it)
                }
            } else {
                currentSettings.copy(lastAutoSaveMillis = savedAt).also { _settings.value = it }
            }
            result to updatedSettings
        }.first

        syncLiveSessionFromLobby()
        _syncEvents.tryEmit(RepoSyncEvent.LobbyUpserted(normalized))
        scheduleMasterIndexAndHealthSync()
        normalized
    }

    suspend fun moveLobbyToDate(lobbyId: String, newDateIso: String) = withContext(Dispatchers.IO) {
        val oldLobby = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return@withContext
        if (oldLobby.dateIso == newDateIso) return@withContext
        storageManager.deleteLobbyFolder(oldLobby)
        val movedLobby = oldLobby.copy(
            dateIso = newDateIso,
            lobbyName = if (oldLobby.lobbyName.contains("/")) {
                ScoringAndAnalytics.formatLobbyRecordName(oldLobby.timeLabel, newDateIso)
            } else oldLobby.lobbyName
        )
        createOrUpdateLobby(movedLobby)
        _messages.tryEmit("Moved \"${movedLobby.displayRecordName}\" to ${ScoringAndAnalytics.formatShortDate(newDateIso)}")
    }

    suspend fun deleteLobby(lobbyId: String) = withContext(Dispatchers.IO) {
        val target = stateMutex.withLock {
            val found = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return@withContext
            val nextList = _lobbies.value.filterNot { it.id == lobbyId }
            _lobbies.value = nextList
            database.lobbyCacheDao().deleteById(lobbyId)
            storageManager.deleteLobbyFolder(found)
            found
        }
        if (_liveSession.value.activeLobbyId == lobbyId) stopLiveSession()
        _syncEvents.tryEmit(RepoSyncEvent.LobbyDeleted(lobbyId))
        scheduleMasterIndexAndHealthSync()
        _undoEvents.tryEmit(
            UndoEvent(message = "Deleted \"${target.lobbyName}\"") {
                createOrUpdateLobby(target)
            }
        )
    }

    suspend fun deleteLobbiesByIds(ids: Set<String>, label: String): Int = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext 0
        val targets = stateMutex.withLock {
            val matched = _lobbies.value.filter { it.id in ids }
            if (matched.isEmpty()) return@withContext 0
            val nextList = _lobbies.value.filterNot { it.id in ids }
            _lobbies.value = nextList
            matched.forEach { target ->
                database.lobbyCacheDao().deleteById(target.id)
                storageManager.deleteLobbyFolder(target)
            }
            matched
        }
        if (_liveSession.value.activeLobbyId in ids) stopLiveSession()
        targets.forEach { _syncEvents.tryEmit(RepoSyncEvent.LobbyDeleted(it.id)) }
        scheduleMasterIndexAndHealthSync()
        _undoEvents.tryEmit(
            UndoEvent(message = "Removed ${targets.size} $label") {
                stateMutex.withLock {
                    val restored = (targets + _lobbies.value)
                        .distinctBy { it.id }
                        .sortedWith(LOBBY_SORT)
                    _lobbies.value = restored
                    database.lobbyCacheDao().upsertAll(
                        targets.map { LobbyCacheEntity(it.id, it.dateIso, it.updatedAt, storageManager.toJson(it)) }
                    )
                    targets.forEach {
                        storageManager.persistLobby(it, _settings.value)
                        _syncEvents.tryEmit(RepoSyncEvent.LobbyUpserted(it))
                    }
                }
                syncLiveSessionFromLobby()
                scheduleMasterIndexAndHealthSync()
            }
        )
        targets.size
    }

    suspend fun addOrUpdateMatch(
        lobbyId: String,
        matchId: String? = null,
        mapName: String,
        rank: Int,
        kills: Int,
        notes: String,
        screenshotUri: Uri? = null,
        removeScreenshot: Boolean = false,
        customTotalOverride: Int? = null
    ): ScrimMatch? = withContext(Dispatchers.IO) {
        val lobby = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return@withContext null
        val scoring = _settings.value.scoring
        val safeRank = rank.coerceIn(1, 12)
        val safeKills = kills.coerceAtLeast(0)
        val placePts = scoring.placementPointsForRank(safeRank)
        val killPts = scoring.killPointsForKills(safeKills)
        val totalPts = customTotalOverride ?: (placePts + killPts)

        val existing = matchId?.let { id -> lobby.matches.firstOrNull { it.id == id } }
        val matchNum = existing?.matchNumber ?: ((lobby.matches.maxOfOrNull { it.matchNumber } ?: 0) + 1)

        var fileName = if (removeScreenshot) null else existing?.screenshotFileName
        var localPath = if (removeScreenshot) null else existing?.screenshotLocalPath
        if (screenshotUri != null) {
            storageManager.compressAndSaveScreenshot(
                sourceUri = screenshotUri,
                lobby = lobby,
                matchNumber = matchNum,
                storageTreeUri = _settings.value.storageTreeUri
            )?.let { (fName, path) ->
                fileName = fName
                localPath = path
            }
        }

        val updatedMatch = ScrimMatch(
            id = existing?.id ?: UUID.randomUUID().toString(),
            lobbyId = lobby.id,
            matchNumber = matchNum,
            mapName = mapName.ifBlank { "Bermuda" },
            rank = safeRank,
            kills = safeKills,
            placementPoints = placePts,
            killPoints = killPts,
            totalPoints = totalPts,
            notes = notes.trim(),
            screenshotFileName = fileName,
            screenshotLocalPath = localPath,
            timestamp = existing?.timestamp ?: System.currentTimeMillis()
        )

        val latestLobby = _lobbies.value.firstOrNull { it.id == lobbyId } ?: lobby
        val nextMatches = if (existing != null) {
            latestLobby.matches.map { if (it.id == existing.id) updatedMatch else it }
        } else {
            latestLobby.matches + updatedMatch
        }.sortedBy { it.matchNumber }

        createOrUpdateLobby(latestLobby.copy(matches = nextMatches))
        updatedMatch
    }

    suspend fun batchSaveScannedMatches(
        lobbyId: String,
        entries: List<BatchDraftMatch>
    ): Int = withContext(Dispatchers.IO) {
        val lobby = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return@withContext 0
        if (entries.isEmpty()) return@withContext 0
        val scoring = _settings.value.scoring
        val nextBaseNumber = (lobby.matches.maxOfOrNull { it.matchNumber } ?: 0) + 1
        val createdMatches = entries.mapIndexed { idx, draft ->
            val matchNum = nextBaseNumber + idx
            val safeRank = draft.rank.coerceIn(1, 12)
            val safeKills = draft.kills.coerceAtLeast(0)
            val placePts = scoring.placementPointsForRank(safeRank)
            val killPts = scoring.killPointsForKills(safeKills)
            val savedShot = storageManager.compressAndSaveScreenshot(
                sourceUri = draft.imageUri,
                lobby = lobby,
                matchNumber = matchNum,
                storageTreeUri = _settings.value.storageTreeUri
            )
            ScrimMatch(
                id = UUID.randomUUID().toString(),
                lobbyId = lobby.id,
                matchNumber = matchNum,
                mapName = draft.mapName.ifBlank { "Bermuda" },
                rank = safeRank,
                kills = safeKills,
                placementPoints = placePts,
                killPoints = killPts,
                totalPoints = placePts + killPts,
                notes = "Batch scanned offline",
                screenshotFileName = savedShot?.first,
                screenshotLocalPath = savedShot?.second,
                timestamp = System.currentTimeMillis() + idx
            )
        }
        val latest = _lobbies.value.firstOrNull { it.id == lobbyId } ?: lobby
        val combined = (latest.matches + createdMatches).sortedBy { it.matchNumber }
        createOrUpdateLobby(latest.copy(matches = combined))
        _messages.tryEmit("Saved ${createdMatches.size} scanned matches to ${latest.lobbyName}")
        createdMatches.size
    }

    suspend fun deleteMatch(lobbyId: String, matchId: String) {
        val lobby = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return
        val target = lobby.matches.firstOrNull { it.id == matchId } ?: return
        val remaining = lobby.matches.filterNot { it.id == matchId }
            .sortedBy { it.matchNumber }
            .mapIndexed { idx, m -> m.copy(matchNumber = idx + 1) }
        createOrUpdateLobby(lobby.copy(matches = remaining))
        _undoEvents.tryEmit(
            UndoEvent(message = "Deleted Match ${target.matchNumber} (${target.mapName})") {
                val latest = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return@UndoEvent
                val restored = (latest.matches + target)
                    .sortedBy { it.timestamp }
                    .mapIndexed { idx, m -> m.copy(matchNumber = idx + 1) }
                createOrUpdateLobby(latest.copy(matches = restored))
            }
        )
    }

    suspend fun reorderMatch(lobbyId: String, matchId: String, moveUp: Boolean) {
        val lobby = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return
        val list = lobby.matches.sortedBy { it.matchNumber }.toMutableList()
        val index = list.indexOfFirst { it.id == matchId }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in list.indices) return
        val item = list.removeAt(index)
        list.add(targetIndex, item)
        val renumbered = list.mapIndexed { idx, m -> m.copy(matchNumber = idx + 1) }
        createOrUpdateLobby(lobby.copy(matches = renumbered))
    }

    suspend fun transformMatchScreenshot(
        lobbyId: String,
        matchId: String,
        rotateDegrees: Float = 0f,
        crop16x9: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val lobby = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return@withContext
        val match = lobby.matches.firstOrNull { it.id == matchId } ?: return@withContext
        val path = match.screenshotLocalPath ?: return@withContext
        val fName = match.screenshotFileName ?: return@withContext
        storageManager.rotateOrCropLocalScreenshot(
            localPath = path,
            lobby = lobby,
            fileName = fName,
            rotateDegrees = rotateDegrees,
            cropCenter16x9 = crop16x9,
            storageTreeUri = _settings.value.storageTreeUri
        )
        createOrUpdateLobby(lobby.copy(updatedAt = System.currentTimeMillis()))
        _messages.tryEmit("Updated screenshot for Match ${match.matchNumber}")
    }

    suspend fun recalculateAllHistoricalRecords() = withContext(Dispatchers.IO) {
        val recalculated = stateMutex.withLock {
            val currentSettings = _settings.value
            val updated = ScoringAndAnalytics.recalculateAll(_lobbies.value, currentSettings.scoring)
            _lobbies.value = updated
            database.lobbyCacheDao().upsertAll(
                updated.map { LobbyCacheEntity(it.id, it.dateIso, it.updatedAt, storageManager.toJson(it)) }
            )
            updated.forEach { storageManager.persistLobby(it, currentSettings) }
            val savedAt = storageManager.syncMasterIndexAndSettings(updated, currentSettings)
            val nextSettings = currentSettings.copy(lastAutoSaveMillis = savedAt)
            _settings.value = nextSettings
            persistSettingsToDataStore(nextSettings)
            _storageHealth.value = storageManager.computeStorageHealth(nextSettings)
            updated
        }
        syncLiveSessionFromLobby()
        recalculated.forEach { _syncEvents.tryEmit(RepoSyncEvent.LobbyUpserted(it)) }
        _messages.tryEmit("Recalculated ${recalculated.sumOf { it.matches.size }} matches using current scoring table")
    }

    suspend fun forceSaveAll() = withContext(Dispatchers.IO) {
        diskSyncJob?.cancel()
        val count = stateMutex.withLock {
            val currentLobbies = _lobbies.value
            val currentSettings = _settings.value
            currentLobbies.forEach { storageManager.persistLobby(it, currentSettings) }
            val savedAt = storageManager.syncMasterIndexAndSettings(currentLobbies, currentSettings)
            val nextSettings = currentSettings.copy(lastAutoSaveMillis = savedAt)
            _settings.value = nextSettings
            persistSettingsToDataStore(nextSettings)
            _storageHealth.value = storageManager.computeStorageHealth(nextSettings)
            currentLobbies.size
        }
        _messages.tryEmit("Saved $count lobbies to Internal Storage")
    }

    suspend fun restoreFromDeviceStorage(): RestoreSummary {
        val (payload, summary) = storageManager.restoreFromDeviceStorage(_settings.value.storageTreeUri)
        if (payload != null) {
            applyImportedPayload(payload, overwrite = false)
        }
        return summary
    }

    suspend fun applyImportedPayload(payload: BackupPayload, overwrite: Boolean): Int = withContext(Dispatchers.IO) {
        val (addedCount, nextLobbies) = stateMutex.withLock {
            val merged = if (overwrite) {
                payload.lobbies
            } else {
                val map = _lobbies.value.associateBy { it.id }.toMutableMap()
                payload.lobbies.forEach { incoming ->
                    if (!map.containsKey(incoming.id)) map[incoming.id] = incoming
                }
                map.values.toList()
            }.sortedWith(LOBBY_SORT)

            val added = if (overwrite) merged.size else (merged.size - _lobbies.value.size).coerceAtLeast(0)
            _lobbies.value = merged
            database.lobbyCacheDao().clearAll()
            database.lobbyCacheDao().upsertAll(
                merged.map { LobbyCacheEntity(it.id, it.dateIso, it.updatedAt, storageManager.toJson(it)) }
            )
            if (overwrite && payload.settings.defaultTeamName.isNotBlank()) {
                val nextSettings = payload.settings.copy(onboardingCompleted = true)
                _settings.value = nextSettings
                persistSettingsToDataStore(nextSettings)
            }
            merged.forEach { storageManager.persistLobby(it, _settings.value) }
            added to merged
        }
        syncLiveSessionFromLobby()
        nextLobbies.forEach { _syncEvents.tryEmit(RepoSyncEvent.LobbyUpserted(it)) }
        scheduleMasterIndexAndHealthSync(delayMs = 200L)
        addedCount
    }

    /**
     * Merges incoming Firestore lobbies into local Room/storage without emitting echo sync events,
     * preserving local screenshot paths when match IDs or match numbers match.
     */
    suspend fun mergeCloudLobbies(cloudLobbies: List<ScrimLobby>): Int = withContext(Dispatchers.IO) {
        if (cloudLobbies.isEmpty()) return@withContext 0
        val mergedCount = stateMutex.withLock {
            val currentMap = _lobbies.value.associateBy { it.id }.toMutableMap()
            val changed = mutableListOf<ScrimLobby>()

            for (remote in cloudLobbies) {
                val local = currentMap[remote.id]
                if (local == null) {
                    currentMap[remote.id] = remote
                    changed.add(remote)
                } else if (remote.updatedAt > local.updatedAt) {
                    val localShotsById = local.matches.associateBy { it.id }
                    val localShotsByNum = local.matches.associateBy { it.matchNumber }
                    val mergedMatches = remote.matches.map { rm ->
                        val lm = localShotsById[rm.id] ?: localShotsByNum[rm.matchNumber]
                        if (lm != null && rm.screenshotLocalPath == null) {
                            rm.copy(
                                screenshotLocalPath = lm.screenshotLocalPath,
                                screenshotFileName = rm.screenshotFileName ?: lm.screenshotFileName
                            )
                        } else {
                            rm
                        }
                    }
                    val merged = remote.copy(matches = mergedMatches)
                    currentMap[remote.id] = merged
                    changed.add(merged)
                }
            }

            if (changed.isEmpty()) return@withContext 0

            val nextList = currentMap.values.sortedWith(LOBBY_SORT)
            _lobbies.value = nextList
            database.lobbyCacheDao().upsertAll(
                changed.map { LobbyCacheEntity(it.id, it.dateIso, it.updatedAt, storageManager.toJson(it)) }
            )
            changed.forEach { storageManager.persistLobby(it, _settings.value) }
            changed.size
        }

        if (mergedCount > 0) {
            syncLiveSessionFromLobby()
            scheduleMasterIndexAndHealthSync()
        }
        mergedCount
    }

    /**
     * Always creates a FRESH, independent lobby record for the chosen date & timing.
     * Supports multiple simultaneous entries/lineups for the same time slot.
     */
    suspend fun createFreshSlotLobby(dateIso: String, slot: DailyLobbySlotPreset): ScrimLobby {
        val baseRecordName = ScoringAndAnalytics.formatLobbyRecordName(slot.timeLabel, dateIso)
        val sameDayLobbies = _lobbies.value.filter { it.dateIso == dateIso }
        val sameSlotCount = sameDayLobbies.count {
            it.timeLabel.equals(slot.timeLabel, ignoreCase = true) ||
                it.lobbyName.startsWith(baseRecordName, ignoreCase = true)
        }
        val nextName = if (sameSlotCount == 0) baseRecordName else "$baseRecordName #${sameSlotCount + 1}"
        val usedColors = sameDayLobbies.map {
            com.example.ui.theme.resolveLobbyAccentKey(it.lobbyAccentKey, it.timeLabel)
        }.toSet()
        val chosenAccent = if (slot.accentKey !in usedColors) slot.accentKey
        else com.example.ui.theme.LobbyFrameColorKeys.firstOrNull { it !in usedColors } ?: slot.accentKey

        return createOrUpdateLobby(
            ScrimLobby(
                dateIso = dateIso,
                lobbyName = nextName,
                teamName = _settings.value.defaultTeamName.ifBlank { "My Squad" },
                playerNames = _settings.value.defaultPlayerNames,
                timeLabel = slot.timeLabel,
                plannedMatches = slot.matchCount,
                lobbyAccentKey = chosenAccent
            )
        )
    }

    suspend fun ensureAllDailySlotsForDate(dateIso: String): Int {
        var created = 0
        _settings.value.dailySlots.filter { it.enabled }.forEach { slot ->
            val exists = _lobbies.value.any {
                it.dateIso == dateIso && it.timeLabel.equals(slot.timeLabel, ignoreCase = true)
            }
            if (!exists) {
                createFreshSlotLobby(dateIso, slot)
                created++
            }
        }
        return created
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        val freed = storageManager.clearExportCache()
        _storageHealth.value = storageManager.computeStorageHealth(_settings.value)
        freed
    }

    suspend fun exportBackupJsonFile(): File = storageManager.exportBackupJson(_lobbies.value, _settings.value)

    suspend fun exportBackupZipFile(): File = storageManager.exportBackupZip(_lobbies.value, _settings.value)

    suspend fun exportCsvFile(lobbies: List<ScrimLobby>, label: String): File =
        storageManager.exportCsv(lobbies, label, _settings.value)

    // ==================== LIVE SESSION (NOTIFICATION + DYNAMIC ISLAND) ====================

    fun startLiveSession(lobbyId: String, enableNotification: Boolean = true, enableIsland: Boolean = true) {
        val lobby = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return
        val last = lobby.lastMatch
        val nextMap = _settings.value.mapPresets.mapForMatch(lobby.matches.size + 1, lobby.plannedMatches)
        _liveSession.value = LiveSessionState(
            activeLobbyId = lobby.id,
            activeLobbyName = lobby.lobbyName,
            activeTeamName = lobby.teamName,
            activeTimeLabel = lobby.timeLabel,
            activeDateIso = lobby.dateIso,
            matchCount = lobby.matches.size,
            totalPoints = lobby.totalPoints,
            totalKillPoints = lobby.totalKillPoints,
            totalPlacementPoints = lobby.totalPlacementPoints,
            totalKills = lobby.totalKills,
            booyahCount = lobby.booyahCount,
            lastRank = last?.rank,
            draftRank = 1,
            draftKills = 0,
            draftMap = nextMap,
            notificationActive = enableNotification,
            islandActive = enableIsland,
            islandHiddenUntilMillis = 0L,
            lastFeedback = "Live started • Next: $nextMap"
        )
    }

    fun startOrSwitchNextLobby() {
        val list = _lobbies.value
        if (list.isEmpty()) return
        val curId = _liveSession.value.activeLobbyId
        val idx = list.indexOfFirst { it.id == curId }
        val next = list[(idx + 1) % list.size]
        startLiveSession(next.id, _liveSession.value.notificationActive, _liveSession.value.islandActive)
    }

    fun updateDraftKills(delta: Int) {
        _liveSession.update { it.copy(draftKills = (it.draftKills + delta).coerceIn(0, 48), draftCustomTotalOverride = null) }
    }

    fun setDraftKills(kills: Int) {
        _liveSession.update { it.copy(draftKills = kills.coerceIn(0, 48), draftCustomTotalOverride = null) }
    }

    fun updateDraftRank(delta: Int) {
        _liveSession.update { it.copy(draftRank = (it.draftRank + delta).coerceIn(1, 12), draftCustomTotalOverride = null) }
    }

    fun setDraftRank(rank: Int) {
        _liveSession.update { it.copy(draftRank = rank.coerceIn(1, 12), draftCustomTotalOverride = null) }
    }

    fun setDraftCustomTotal(total: Int?) {
        _liveSession.update { it.copy(draftCustomTotalOverride = total?.coerceAtLeast(0)) }
    }

    fun cycleDraftMap() {
        val maps = _settings.value.allMaps
        if (maps.isEmpty()) return
        _liveSession.update { cur ->
            val nextIdx = (maps.indexOf(cur.draftMap) + 1) % maps.size
            cur.copy(draftMap = maps[nextIdx])
        }
    }

    fun temporarilyHideIsland(seconds: Int = 60) {
        _liveSession.update { it.copy(islandHiddenUntilMillis = System.currentTimeMillis() + seconds * 1000L) }
    }

    fun setNotificationActiveFlag(active: Boolean) {
        _liveSession.update { it.copy(notificationActive = active) }
    }

    fun setIslandActiveFlag(active: Boolean) {
        _liveSession.update { it.copy(islandActive = active) }
    }

    suspend fun saveDraftMatchFromLiveControl(): ScrimMatch? {
        val live = _liveSession.value
        val lobbyId = live.activeLobbyId ?: return null
        val saved = addOrUpdateMatch(
            lobbyId = lobbyId,
            mapName = live.draftMap,
            rank = live.draftRank,
            kills = live.draftKills,
            notes = "Logged via Live Control",
            customTotalOverride = live.draftCustomTotalOverride
        )
        if (saved != null) {
            val lobby = _lobbies.value.firstOrNull { it.id == lobbyId }
            val nextMap = _settings.value.mapPresets.mapForMatch(
                (lobby?.matches?.size ?: live.matchCount) + 1,
                lobby?.plannedMatches ?: 6
            )
            _liveSession.update { cur ->
                cur.copy(
                    matchCount = lobby?.matches?.size ?: (cur.matchCount + 1),
                    totalPoints = lobby?.totalPoints ?: cur.totalPoints,
                    totalKillPoints = lobby?.totalKillPoints ?: cur.totalKillPoints,
                    totalPlacementPoints = lobby?.totalPlacementPoints ?: cur.totalPlacementPoints,
                    totalKills = lobby?.totalKills ?: cur.totalKills,
                    booyahCount = lobby?.booyahCount ?: cur.booyahCount,
                    lastRank = saved.rank,
                    draftKills = 0,
                    draftRank = 1,
                    draftMap = nextMap,
                    draftCustomTotalOverride = null,
                    lastFeedback = "Saved M${saved.matchNumber} (+${saved.totalPoints} pts)"
                )
            }
        }
        return saved
    }

    fun stopLiveSession() {
        _liveSession.value = LiveSessionState()
    }

    fun ensureTodayLobbyExists(): String {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        return _lobbies.value.firstOrNull { it.dateIso == today }?.id ?: ""
    }

    private fun syncLiveSessionFromLobby() {
        val cur = _liveSession.value
        val lobbyId = cur.activeLobbyId ?: return
        val lobby = _lobbies.value.firstOrNull { it.id == lobbyId } ?: return
        _liveSession.value = cur.copy(
            activeLobbyName = lobby.lobbyName,
            activeTeamName = lobby.teamName,
            activeTimeLabel = lobby.timeLabel,
            activeDateIso = lobby.dateIso,
            matchCount = lobby.matches.size,
            totalPoints = lobby.totalPoints,
            totalKillPoints = lobby.totalKillPoints,
            totalPlacementPoints = lobby.totalPlacementPoints,
            totalKills = lobby.totalKills,
            booyahCount = lobby.booyahCount,
            lastRank = lobby.lastMatch?.rank
        )
    }

    private companion object {
        val LOBBY_SORT = compareByDescending<ScrimLobby> { it.dateIso }.thenByDescending { it.createdAt }
    }
}
