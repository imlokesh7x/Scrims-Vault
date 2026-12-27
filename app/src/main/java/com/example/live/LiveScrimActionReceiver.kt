package com.example.live

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.RemoteInput
import com.example.ScrimVaultApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LiveScrimActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = context.applicationContext as ScrimVaultApp
        val repo = app.repository
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    LiveSessionCoordinator.ACTION_PLUS_KILL -> {
                        repo.updateDraftKills(1)
                        maybeHaptic(context, repo.settings.value.notificationSettings.hapticOnSave)
                    }
                    LiveSessionCoordinator.ACTION_CYCLE_RANK -> {
                        val cur = repo.liveSession.value.draftRank
                        val next = if (cur >= 12) 1 else cur + 1
                        repo.setDraftRank(next)
                        maybeHaptic(context, repo.settings.value.notificationSettings.hapticOnSave)
                    }
                    LiveSessionCoordinator.ACTION_SAVE_MATCH -> {
                        repo.saveDraftMatchFromLiveControl()
                        maybeHaptic(context, repo.settings.value.notificationSettings.hapticOnSave)
                    }
                    LiveSessionCoordinator.ACTION_SWITCH_LOBBY -> {
                        repo.startOrSwitchNextLobby()
                    }
                    LiveSessionCoordinator.ACTION_STOP_LIVE -> {
                        LiveSessionCoordinator.stopAll(context)
                    }
                    LiveSessionCoordinator.ACTION_INLINE_REPLY -> {
                        val text = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(LiveSessionCoordinator.KEY_INLINE_INPUT)
                            ?.toString()
                            ?.trim()
                            .orEmpty()
                        handleInlineInput(repo, text)
                        maybeHaptic(context, repo.settings.value.notificationSettings.hapticOnSave)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleInlineInput(repo: com.example.data.ScrimRepository, input: String) {
        if (input.isBlank()) return
        // Accepted formats:
        // "1,9" -> rank=1, kills=9 (auto-save match)
        // "6k" / "6K" -> set kills=6
        // "#2" -> set rank=2
        // "18" -> set kills=18 if <= 25 else custom total points
        val cleaned = input.replace(" ", "")
        when {
            cleaned.contains(",") || cleaned.contains("/") -> {
                val parts = cleaned.split(",", "/")
                val rank = parts.getOrNull(0)?.removePrefix("#")?.toIntOrNull()?.coerceIn(1, 12) ?: 1
                val kills = parts.getOrNull(1)?.removeSuffix("k")?.removeSuffix("K")?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                repo.setDraftRank(rank)
                repo.setDraftKills(kills)
                repo.saveDraftMatchFromLiveControl()
            }
            cleaned.endsWith("k", ignoreCase = true) -> {
                cleaned.dropLast(1).toIntOrNull()?.let { repo.setDraftKills(it) }
            }
            cleaned.startsWith("#") -> {
                cleaned.drop(1).toIntOrNull()?.let { repo.setDraftRank(it) }
            }
            cleaned.endsWith("p", ignoreCase = true) -> {
                cleaned.dropLast(1).toIntOrNull()?.let { repo.setDraftCustomTotal(it) }
            }
            else -> {
                val num = cleaned.toIntOrNull()
                if (num != null) {
                    if (num in 0..24) repo.setDraftKills(num) else repo.setDraftCustomTotal(num)
                }
            }
        }
    }

    private fun maybeHaptic(context: Context, enabled: Boolean) {
        if (!enabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(25L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }
}
