package com.example

import android.app.Application
import com.example.data.ScrimRepository
import com.example.data.ScrimVaultDatabase
import com.example.data.VaultStorageManager
import com.example.data.cloud.CloudSyncManager

class ScrimVaultApp : Application() {
    lateinit var repository: ScrimRepository
        private set

    lateinit var cloudSyncManager: CloudSyncManager
        private set

    override fun onCreate() {
        super.onCreate()
        val database = ScrimVaultDatabase.getInstance(this)
        val storageManager = VaultStorageManager(this)
        repository = ScrimRepository(this, database, storageManager)
        cloudSyncManager = CloudSyncManager(this)
    }
}
