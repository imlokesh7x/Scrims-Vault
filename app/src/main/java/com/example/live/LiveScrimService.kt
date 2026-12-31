package com.example.live

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.example.MainActivity
import com.example.R
import com.example.ScrimVaultApp
import com.example.data.LiveSessionState
import com.example.data.NotificationSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class LiveScrimService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var cachedLogoBitmap: Bitmap? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        cachedLogoBitmap = runCatching {
            BitmapFactory.decodeResource(resources, R.drawable.ff_scrimlog_logo)
        }.getOrNull()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as ScrimVaultApp
        if (intent?.action == LiveSessionCoordinator.ACTION_STOP_LIVE) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(
            live = app.repository.liveSession.value,
            prefs = app.repository.settings.value.notificationSettings
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, initialNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        if (observerJob == null) {
            observerJob = serviceScope.launch {
                combine(
                    app.repository.liveSession,
                    app.repository.settings
                ) { live, settings -> live to settings.notificationSettings }
                    .distinctUntilChanged()
                    .collect { (live, prefs) ->
                        if (live.activeLobbyId != null) {
                            val nm = getSystemService(NotificationManager::class.java)
                            nm.notify(NOTIFICATION_ID, buildNotification(live, prefs))
                        }
                    }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        cachedLogoBitmap?.recycle()
        cachedLogoBitmap = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Live Scrim Tracker",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ongoing Free Fire scrim score tracker with inline match logging"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        live: LiveSessionState,
        prefs: NotificationSettings
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(LiveSessionCoordinator.EXTRA_LOBBY_ID, live.activeLobbyId)
        }
        val contentPending = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titleParts = mutableListOf<String>()
        titleParts.add(live.activeLobbyName.ifBlank { "Live Lobby" })
        if (prefs.showTeamName && live.activeTeamName.isNotBlank()) {
            titleParts.add(live.activeTeamName)
        }
        val titleText = titleParts.joinToString(" • ")

        val nextMatch = live.matchCount + 1
        val compactStats = buildList {
            if (prefs.showCurrentMatchNumber) add("M$nextMatch")
            if (prefs.showTotalPoints) add("${live.totalPoints} pts")
            if (prefs.showKillPoints || prefs.showPlacementPoints) {
                val kp = if (prefs.showKillPoints) "${live.totalKills}K" else ""
                val pp = if (prefs.showPlacementPoints) "${live.totalPlacementPoints}P" else ""
                val split = listOf(kp, pp).filter { it.isNotEmpty() }.joinToString(" • ")
                if (split.isNotEmpty()) add("($split)")
            }
            if (prefs.showBooyahCount && live.booyahCount > 0) add("${live.booyahCount} Booyah")
        }.joinToString(" ")
        val summaryLine = compactStats.ifBlank { "Ready for Match $nextMatch" }

        val draftInfo = "Next M$nextMatch: ${live.draftMap} • #${live.draftRank} • ${live.draftKills}K"
        val feedbackLine = live.lastFeedback?.let { " | $it" } ?: ""

        val remoteInput = RemoteInput.Builder(LiveSessionCoordinator.KEY_INLINE_INPUT)
            .setLabel("Rank,Kills (e.g. 1,9)")
            .build()

        val replyIntent = Intent(this, LiveScrimActionReceiver::class.java).apply {
            action = LiveSessionCoordinator.ACTION_INLINE_REPLY
        }
        val replyPending = PendingIntent.getBroadcast(
            this,
            101,
            replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val inlineAction = NotificationCompat.Action.Builder(
            R.mipmap.ic_launcher,
            "Enter Pts/Kills",
            replyPending
        ).addRemoteInput(remoteInput).build()

        val saveMatchPending = actionPending(LiveSessionCoordinator.ACTION_SAVE_MATCH, 103)
        val stopPending = actionPending(LiveSessionCoordinator.ACTION_STOP_LIVE, 104)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setLargeIcon(cachedLogoBitmap)
            .setContentTitle(titleText)
            .setContentText(summaryLine)
            .setSubText("FF ScrimLog • ${live.activeTimeLabel.ifBlank { "Live" }}")
            .setColor(prefs.accentColorHex.toInt())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPending)
            .addAction(inlineAction)
            .addAction(0, "Save M$nextMatch", saveMatchPending)
            .addAction(0, "End", stopPending)

        if (prefs.expandedLayout) {
            builder.setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$summaryLine\n$draftInfo$feedbackLine")
                    .setSummaryText(live.activeTimeLabel.ifBlank { "FF ScrimLog" })
            )
        }

        return builder.build()
    }

    private fun actionPending(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, LiveScrimActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_ID = "scrimvault_live_tracker"
        const val NOTIFICATION_ID = 4101
    }
}
