package com.example.live

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.ScrimVaultApp

object LiveSessionCoordinator {

    const val ACTION_START_LIVE = "com.example.action.START_LIVE"
    const val ACTION_REFRESH = "com.example.action.REFRESH_LIVE"
    const val ACTION_STOP_LIVE = "com.example.action.STOP_LIVE"
    const val ACTION_PLUS_KILL = "com.example.action.PLUS_KILL"
    const val ACTION_CYCLE_RANK = "com.example.action.CYCLE_RANK"
    const val ACTION_SAVE_MATCH = "com.example.action.SAVE_MATCH"
    const val ACTION_SWITCH_LOBBY = "com.example.action.SWITCH_LOBBY"
    const val ACTION_INLINE_REPLY = "com.example.action.INLINE_REPLY"

    const val KEY_INLINE_INPUT = "key_inline_scrim_input"
    const val EXTRA_LOBBY_ID = "extra_lobby_id"

    fun canDrawOverlays(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    fun startLiveForLobby(context: Context, lobbyId: String) {
        val app = context.applicationContext as ScrimVaultApp
        val settings = app.repository.settings.value
        val canOverlay = canDrawOverlays(context) && settings.islandSettings.enabled

        app.repository.startLiveSession(
            lobbyId = lobbyId,
            enableNotification = true,
            enableIsland = canOverlay
        )

        val notifIntent = Intent(context, LiveScrimService::class.java).apply {
            action = ACTION_START_LIVE
            putExtra(EXTRA_LOBBY_ID, lobbyId)
        }
        runCatching { ContextCompat.startForegroundService(context, notifIntent) }

        if (canOverlay) {
            startOverlayOnly(context)
        }
    }

    fun startOverlayOnly(context: Context) {
        if (!canDrawOverlays(context)) return
        val app = context.applicationContext as ScrimVaultApp
        app.repository.setIslandActiveFlag(true)
        val intent = Intent(context, DynamicIslandOverlayService::class.java).apply {
            action = ACTION_START_LIVE
        }
        runCatching { ContextCompat.startForegroundService(context, intent) }
    }

    fun refreshActiveControls(context: Context) {
        val app = context.applicationContext as ScrimVaultApp
        val live = app.repository.liveSession.value
        if (live.activeLobbyId == null) return
        if (live.notificationActive) {
            val intent = Intent(context, LiveScrimService::class.java).apply { action = ACTION_REFRESH }
            runCatching { context.startService(intent) }
        }
        if (live.islandActive && canDrawOverlays(context)) {
            val intent = Intent(context, DynamicIslandOverlayService::class.java).apply { action = ACTION_REFRESH }
            runCatching { context.startService(intent) }
        }
    }

    fun stopAll(context: Context) {
        val app = context.applicationContext as ScrimVaultApp
        app.repository.stopLiveSession()
        runCatching { context.stopService(Intent(context, LiveScrimService::class.java)) }
        runCatching { context.stopService(Intent(context, DynamicIslandOverlayService::class.java)) }
    }
}
