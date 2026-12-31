package com.example

import android.app.Application
import com.example.data.ScrimRepository
import com.example.data.cloud.CloudSyncCoordinator
import com.example.data.cloud.CloudSyncManager
import com.example.di.ScrimAppContainer

class ScrimVaultApp : Application() {
    lateinit var container: ScrimAppContainer
        private set

    val repository: ScrimRepository get() = container.repository
    val cloudSyncManager: CloudSyncManager get() = container.cloudSyncManager
    val cloudSyncCoordinator: CloudSyncCoordinator get() = container.cloudSyncCoordinator

    override fun onCreate() {
        super.onCreate()
        container = ScrimAppContainer(this)
    }
}
