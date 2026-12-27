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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class LiveScrimService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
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
        titleParts.add(live.activeLobbyName.ifBlank { "Live Scrim Lobby" })
        if (prefs.showTeamName && live.activeTeamName.isNotBlank()) {
            titleParts.add(live.activeTeamName)
        }
        val titleText = titleParts.joinToString(" • ")

        val metricParts = mutableListOf<String>()
        if (prefs.showCurrentMatchNumber) metricParts.add("M${live.matchCount + 1}")
        if (prefs.showTotalPoints) metricParts.add("${live.totalPoints} pts")
        if (prefs.showKillPoints) metricParts.add("${live.totalKills}K")
        if (prefs.showPlacementPoints) metricParts.add("${live.totalPlacementPoints}P")
        if (prefs.showBooyahCount) metricParts.add("${live.booyahCount} Booyah")
        if (prefs.showLastRank && live.lastRank != null) metricParts.add("Last #${live.lastRank}")
        val summaryLine = metricParts.joinToString(" • ").ifBlank { "Ready to log match" }

        val draftLine = "Draft M${live.matchCount + 1}: #${live.draftRank} • ${live.draftKills}K • ${live.draftMap}"
        val feedbackLine = live.lastFeedback?.let { "\n$it" } ?: ""

        val remoteInput = RemoteInput.Builder(LiveSessionCoordinator.KEY_INLINE_INPUT)
            .setLabel("Rank,Kills (e.g. 1,9 or 6K)")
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

        val plusKillPending = actionPending(LiveSessionCoordinator.ACTION_PLUS_KILL, 102)
        val saveMatchPending = actionPending(LiveSessionCoordinator.ACTION_SAVE_MATCH, 103)
        val stopPending = actionPending(LiveSessionCoordinator.ACTION_STOP_LIVE, 104)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle(titleText)
            .setContentText(summaryLine)
            .setSubText("Free Fire Live")
            .setColor(prefs.accentColorHex.toInt())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPending)
            .addAction(inlineAction)
            .addAction(0, "+1 Kill", plusKillPending)
            .addAction(0, "Save M${live.matchCount + 1}", saveMatchPending)

        if (prefs.expandedLayout) {
            builder.setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$summaryLine\n$draftLine$feedbackLine")
                    .setSummaryText(live.activeTimeLabel.ifBlank { "ScrimVault FF" })
            )
            builder.addAction(0, "End", stopPending)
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
