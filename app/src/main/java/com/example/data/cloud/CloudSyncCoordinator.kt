package com.example.data.cloud

import com.example.data.RepoSyncEvent
import com.example.data.ScrimRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Application-scoped orchestrator connecting [ScrimRepository.syncEvents] with [CloudSyncManager].
 * Unlike UI DisposableEffect callbacks, this keeps syncing live even when matches are logged from
 * the Notification shade or Dynamic Island while the app Activity is backgrounded.
 */
class CloudSyncCoordinator(
    private val appScope: CoroutineScope,
    private val repository: ScrimRepository,
    val cloudSyncManager: CloudSyncManager
) {
    val status: StateFlow<CloudSyncStatus> = cloudSyncManager.status

    private var activeUser: FirebaseUser? = null
    private var syncEventsJob: Job? = null
    private var remoteStreamJob: Job? = null

    fun attachUser(user: FirebaseUser) {
        if (activeUser?.uid == user.uid && syncEventsJob?.isActive == true) {
            activeUser = user
            return
        }
        detachUser()
        activeUser = user
        if (!cloudSyncManager.isAvailable) return

        val uid = user.uid

        // 1. Outbound sync: listen to all local mutations regardless of Activity lifecycle
        syncEventsJob = appScope.launch {
            repository.syncEvents.collect { event ->
                val settings = repository.settings.value
                if (!settings.autoCloudSyncEnabled) return@collect
                when (event) {
                    is RepoSyncEvent.LobbyUpserted -> cloudSyncManager.upsertLobby(uid, event.lobby)
                    is RepoSyncEvent.LobbyDeleted -> cloudSyncManager.deleteLobby(uid, event.lobbyId)
                    is RepoSyncEvent.SettingsUpdated -> {
                        activeUser?.let { u -> cloudSyncManager.syncUserProfile(u, event.settings) }
                    }
                }
            }
        }

        // 2. Initial two-way sync followed by real-time snapshot stream
        remoteStreamJob = appScope.launch {
            repository.initialized.first { it }
            if (repository.settings.value.autoCloudSyncEnabled) {
                cloudSyncManager.performFullSync(
                    user = user,
                    settings = repository.settings.value,
                    localLobbies = repository.lobbies.value,
                    onMergeCloudLobbies = { list -> repository.mergeCloudLobbies(list) }
                )
            }
            cloudSyncManager.observeCloudLobbies(uid).collect { cloudList ->
                repository.mergeCloudLobbies(cloudList)
            }
        }
    }

    fun detachUser() {
        syncEventsJob?.cancel()
        syncEventsJob = null
        remoteStreamJob?.cancel()
        remoteStreamJob = null
        activeUser = null
        cloudSyncManager.clearStatusOnSignOut()
    }

    suspend fun syncNow(): Result<String> {
        val user = activeUser ?: return Result.failure(
            IllegalStateException("Cloud sync requires Google Sign-In configuration in this build")
        )
        return cloudSyncManager.performFullSync(
            user = user,
            settings = repository.settings.value,
            localLobbies = repository.lobbies.value,
            onMergeCloudLobbies = { list -> repository.mergeCloudLobbies(list) }
        )
    }

    suspend fun pullFromCloud(): Result<Pair<Int, Int>> {
        val user = activeUser ?: return Result.failure(
            IllegalStateException("Cloud restore requires Google Sign-In configuration in this build")
        )
        return cloudSyncManager.pullAllCloudLobbies(user.uid).map { list ->
            val merged = repository.mergeCloudLobbies(list)
            merged to list.size
        }
    }
}
