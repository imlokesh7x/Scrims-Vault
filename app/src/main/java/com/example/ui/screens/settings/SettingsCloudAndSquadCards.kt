package com.example.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccentPreset
import com.example.data.AppSettings
import com.example.data.FreeFireDefaults
import com.example.data.StorageHealth
import com.example.data.ThemeMode
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.FirebaseSafety
import com.example.ui.components.AccountCloudIcons
import com.example.ui.components.TeamLogoAvatar
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun CloudAccountSyncCard(
    currentUser: FirebaseUser?,
    settings: AppSettings,
    storageHealth: StorageHealth,
    cloudSyncStatus: CloudSyncStatus,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onPickDriveFolder: () -> Unit,
    onExportBackupZip: () -> Unit,
    onSyncCloudNow: () -> Unit,
    onPullFromCloud: () -> Unit,
    onRetryCloudAuth: () -> Unit,
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    SettingsCard(title = "Cloud Account & Drive Sync", icon = AccountCloudIcons.GoogleCloudShield) {
        if (currentUser == null) {
            val diag = FirebaseSafety.lastDiagnosticMessage
                ?: "Google Sign-In is not configured in this APK build."
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Google Account Not Connected",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = diag,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            StorageActionHintRow(
                icon = AccountCloudIcons.AutoSyncOrbit,
                accentColor = Color(0xFF1A73E8),
                title = "Retry Google Connection",
                hint = "Re-check Firebase config & open Google Sign-In",
                buttonLabel = "Retry",
                testTag = "settings_retry_cloud_button",
                onClick = onRetryCloudAuth
            )
            StorageActionHintRow(
                icon = AccountCloudIcons.DriveFolderLink,
                accentColor = Color(0xFFD97706),
                title = "Google Drive / Folder",
                hint = "Pick Google Drive or local folder (${storageHealth.displayPath})",
                buttonLabel = "Drive",
                testTag = "settings_drive_folder_button",
                onClick = onPickDriveFolder
            )
            StorageActionHintRow(
                icon = AccountCloudIcons.CloudUploadZip,
                accentColor = Color(0xFF0284C7),
                title = "Backup .ZIP to Drive",
                hint = "Export full archive with screenshots to save in Google Drive",
                buttonLabel = "Upload",
                testTag = "settings_drive_upload_zip_button",
                onClick = onExportBackupZip
            )
        } else {
            val cloudLastSync = remember(cloudSyncStatus.lastSyncMillis) {
                if (cloudSyncStatus.lastSyncMillis <= 0L) "Not synced yet"
                else SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date(cloudSyncStatus.lastSyncMillis))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = currentUser.displayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                if (!currentUser.email.isNullOrBlank()) {
                    Text(
                        text = currentUser.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "ID: ${currentUser.uid.take(12)}… • Cloud: ${cloudSyncStatus.syncedLobbyCount} lobbies • $cloudLastSync",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            SettingSwitchRow("Automatic Cloud Sync", settings.autoCloudSyncEnabled) { v ->
                onUpdateSettings { it.copy(autoCloudSyncEnabled = v) }
            }

            if (!cloudSyncStatus.lastError.isNullOrBlank()) {
                Text(
                    text = cloudSyncStatus.lastError,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            StorageActionHintRow(
                icon = AccountCloudIcons.GoogleCloudShield,
                accentColor = Color(0xFF1A73E8),
                title = "Copy Account ID",
                hint = "Unique Firebase identity linked to your Google account",
                buttonLabel = "Copy",
                testTag = "settings_copy_uid_button",
                onClick = {
                    clipboard.setText(AnnotatedString(currentUser.uid))
                    onShowMessage("Copied Account ID")
                }
            )
            StorageActionHintRow(
                icon = AccountCloudIcons.AutoSyncOrbit,
                accentColor = Color(0xFF0F766E),
                title = if (cloudSyncStatus.isSyncing) "Syncing Cloud..." else "Sync Now",
                hint = "Two-way sync of lobbies & matches with your Google account",
                buttonLabel = "Sync",
                testTag = "settings_cloud_sync_now_button",
                onClick = onSyncCloudNow
            )
            StorageActionHintRow(
                icon = AccountCloudIcons.CloudRestoreDown,
                accentColor = Color(0xFF4F46E5),
                title = "Restore from Cloud",
                hint = "Pull & merge saved lobbies from your Firebase account",
                buttonLabel = "Pull",
                testTag = "settings_cloud_pull_button",
                onClick = onPullFromCloud
            )
            StorageActionHintRow(
                icon = AccountCloudIcons.DriveFolderLink,
                accentColor = Color(0xFFD97706),
                title = "Google Drive / Folder",
                hint = "Choose Google Drive or local folder (${storageHealth.displayPath})",
                buttonLabel = "Drive",
                testTag = "settings_drive_folder_button",
                onClick = onPickDriveFolder
            )
            StorageActionHintRow(
                icon = AccountCloudIcons.CloudUploadZip,
                accentColor = Color(0xFF0284C7),
                title = "Backup .ZIP to Drive",
                hint = "Export full archive with screenshots to save in Google Drive",
                buttonLabel = "Upload",
                testTag = "settings_drive_upload_zip_button",
                onClick = onExportBackupZip
            )
            StorageActionHintRow(
                icon = AccountCloudIcons.AccountSwitchExit,
                accentColor = MaterialTheme.colorScheme.error,
                title = "Sign Out",
                hint = "Switch or disconnect your signed-in Google account",
                buttonLabel = "Exit",
                testTag = "settings_sign_out_button",
                isDestructive = true,
                onClick = onSignOut
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SquadIdentityCard(
    settings: AppSettings,
    onPickLogo: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onAddCustomMap: (String) -> Unit,
    onRemoveCustomMap: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var teamInput by remember(settings.defaultTeamName) { mutableStateOf(settings.defaultTeamName) }
    var defaultPlayersInput by remember(settings.defaultPlayerNames) {
        mutableStateOf(settings.defaultPlayerNames.joinToString(", "))
    }
    var newMapInput by remember { mutableStateOf("") }

    SettingsCard(title = "Default Squad Identity", icon = Icons.Rounded.SportsEsports) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.clickable(onClick = onPickLogo)) {
                TeamLogoAvatar(settings.teamLogoPath, settings.defaultTeamName.ifBlank { "FF" }, sizeDp = 52)
            }
            OutlinedButton(onClick = onPickLogo) { Text("Update Logo") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = teamInput,
                onValueChange = { teamInput = it },
                label = { Text("Default Team Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(onClick = {
                val clean = teamInput.trim()
                onUpdateSettings { cur ->
                    val recents = if (clean.isNotBlank()) (listOf(clean) + cur.recentTeamNames).distinct().take(10) else cur.recentTeamNames
                    cur.copy(defaultTeamName = clean, recentTeamNames = recents)
                }
                onShowMessage("Saved default team name")
            }) { Text("Save") }
        }
        Text("Default Player Names (auto-fills new lobbies)", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = defaultPlayersInput,
                onValueChange = { defaultPlayersInput = it },
                placeholder = { Text("Player1, Player2, Player3, Player4") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("settings_default_players_input")
            )
            FilledTonalButton(
                onClick = {
                    val parsed = defaultPlayersInput
                        .split(",", ";", "\n")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .take(8)
                    onUpdateSettings { it.copy(defaultPlayerNames = parsed) }
                    onShowMessage(
                        if (parsed.isEmpty()) "Cleared default player names"
                        else "Saved ${parsed.size} default player names"
                    )
                },
                modifier = Modifier.testTag("settings_save_default_players_button")
            ) { Text("Save") }
        }
        if (settings.defaultPlayerNames.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                settings.defaultPlayerNames.forEach { p ->
                    InputChip(
                        selected = false,
                        onClick = {
                            val updated = settings.defaultPlayerNames.filterNot { it == p }
                            onUpdateSettings { it.copy(defaultPlayerNames = updated) }
                        },
                        label = { Text(p) },
                        trailingIcon = {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove $p", modifier = Modifier.size(14.dp))
                        }
                    )
                }
            }
        }
        Text("Free Fire Maps (Official + Custom)", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            settings.allMaps.forEach { map ->
                val isCustom = map !in FreeFireDefaults.MAPS
                InputChip(
                    selected = false,
                    onClick = { if (isCustom) onRemoveCustomMap(map) },
                    label = { Text(map) },
                    trailingIcon = if (isCustom) {
                        { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp)) }
                    } else null
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newMapInput,
                onValueChange = { newMapInput = it },
                label = { Text("Add Custom Map") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(onClick = {
                if (newMapInput.isNotBlank()) {
                    onAddCustomMap(newMapInput.trim())
                    newMapInput = ""
                }
            }) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceCard(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
    SettingsCard(title = "Appearance", icon = Icons.Rounded.Palette) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                    label = { Text(mode.label, maxLines = 1, softWrap = false) }
                )
            }
        }
        Text(
            "Accent color",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentPreset.entries.forEach { preset ->
                FilterChip(
                    selected = settings.accentPreset == preset,
                    onClick = { onUpdateSettings { it.copy(accentPreset = preset) } },
                    label = { Text(preset.label) },
                    leadingIcon = {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(Color(preset.primaryHex)))
                    }
                )
            }
        }
    }
}
