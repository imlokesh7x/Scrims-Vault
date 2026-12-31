package com.example.di

import android.app.Application
import com.example.data.ScrimRepository
import com.example.data.ScrimVaultDatabase
import com.example.data.VaultStorageManager
import com.example.data.cloud.CloudSyncCoordinator
import com.example.data.cloud.CloudSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Clean manual dependency container scoped to the Application lifecycle.
 */
class ScrimAppContainer(application: Application) {
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database: ScrimVaultDatabase = ScrimVaultDatabase.getInstance(application)
    val storageManager: VaultStorageManager = VaultStorageManager(application)
    val repository: ScrimRepository = ScrimRepository(application, database, storageManager, appScope)
    val cloudSyncManager: CloudSyncManager = CloudSyncManager(application)
    val cloudSyncCoordinator: CloudSyncCoordinator = CloudSyncCoordinator(appScope, repository, cloudSyncManager)
}
