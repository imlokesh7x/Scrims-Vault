package com.example.ui.screens.settings

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.DailyLobbySlotPreset
import com.example.data.MapPresetConfig
import com.example.data.ScoringConfig
import com.example.ui.theme.LobbyFrameColorKeys
import com.example.ui.theme.lobbyAccentPalette

@Composable
internal fun OverlayUnlockGuideDialog(
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unlock Display Over Other Apps") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Android 13+ locks overlay permission for apps installed outside the Play Store (\"Restricted settings\"). Follow these quick steps to unlock it:",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "1. Tap \"Open App Info\" below.\n2. Tap the 3-dot menu (⋮) in the top-right corner.\n3. Tap \"Allow restricted settings\".\n4. Return here, tap \"Grant Overlay\", and toggle ON.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    "Note: Dynamic Island is completely optional — FF ScrimLog works 100% without it.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenAppInfo) { Text("Open App Info") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
internal fun ImportBackupModeDialog(
    uri: Uri,
    onImport: (Uri, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Backup Mode") },
        text = { Text("Choose how to import this FF ScrimLog backup:") },
        confirmButton = {
            TextButton(onClick = { onImport(uri, false) }) { Text("Smart Merge") }
        },
        dismissButton = {
            TextButton(onClick = { onImport(uri, true) }) {
                Text("Overwrite All", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}

@Composable
internal fun ScoringTableEditorDialog(
    settings: AppSettings,
    onSave: (ScoringConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var killVal by remember { mutableStateOf(settings.scoring.killPointValue.toString()) }
    var benchmark by remember { mutableStateOf(settings.scoring.logicalBenchmarkPtsPerMatch.toInt().toString()) }
    var mapState by remember { mutableStateOf(settings.scoring.placementPoints.toMutableMap()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("12-Team Free Fire Scoring") },
        text = {
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = killVal,
                            onValueChange = { killVal = it.filter(Char::isDigit) },
                            label = { Text("Pts / Kill") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = benchmark,
                            onValueChange = { benchmark = it.filter(Char::isDigit) },
                            label = { Text("Index Bench") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                items(12) { idx ->
                    val rank = idx + 1
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (rank == 1) "#1 (Booyah!)" else "#$rank",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = (mapState[rank] ?: 0).toString(),
                            onValueChange = { txt ->
                                val next = mapState.toMutableMap()
                                next[rank] = txt.filter(Char::isDigit).toIntOrNull() ?: 0
                                mapState = next
                            },
                            singleLine = true,
                            modifier = Modifier.width(88.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    settings.scoring.copy(
                        placementPoints = mapState.toMap(),
                        killPointValue = (killVal.toIntOrNull() ?: 1).coerceAtLeast(0),
                        logicalBenchmarkPtsPerMatch = (benchmark.toDoubleOrNull() ?: 20.0).coerceAtLeast(5.0)
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun MapPresetsEditorDialog(
    settings: AppSettings,
    onSave: (MapPresetConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var sixMaps by remember { mutableStateOf(settings.mapPresets.sixMatchMaps.toMutableList()) }
    var fourMaps by remember { mutableStateOf(settings.mapPresets.fourMatchMaps.toMutableList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editable Map Presets") },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { Text("6-Match Lobby (e.g., 6:00 PM / 9:00 PM)", style = MaterialTheme.typography.titleSmall) }
                items(6) { idx ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("M${idx + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(34.dp))
                        OutlinedTextField(
                            value = sixMaps.getOrElse(idx) { "Random" },
                            onValueChange = { txt ->
                                val next = sixMaps.toMutableList()
                                while (next.size <= idx) next.add("Random")
                                next[idx] = txt
                                sixMaps = next
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("4-Match Lobby (e.g., 3:00 PM)", style = MaterialTheme.typography.titleSmall)
                }
                items(4) { idx ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("M${idx + 1}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(34.dp))
                        OutlinedTextField(
                            value = fourMaps.getOrElse(idx) { "Random" },
                            onValueChange = { txt ->
                                val next = fourMaps.toMutableList()
                                while (next.size <= idx) next.add("Random")
                                next[idx] = txt
                                fourMaps = next
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    MapPresetConfig(
                        sixMatchMaps = sixMaps.map { it.trim().ifBlank { "Random" } },
                        fourMatchMaps = fourMaps.map { it.trim().ifBlank { "Random" } }
                    )
                )
            }) { Text("Save Presets") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun DefaultSlotsEditorDialog(
    slots: List<DailyLobbySlotPreset>,
    onSave: (List<DailyLobbySlotPreset>) -> Unit,
    onDismiss: () -> Unit
) {
    var draftSlots by remember { mutableStateOf(slots) }
    var newTimeInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize Lobby Timings") },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        "Each lobby holds 6 matches by default. Adjust the match count or add custom lobby timings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(draftSlots.size) { idx ->
                    val slot = draftSlots[idx]
                    val pal = lobbyAccentPalette(slot.accentKey, slot.timeLabel)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = pal.container,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${slot.timeLabel} Lobby", style = MaterialTheme.typography.titleSmall, color = pal.primary)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = slot.enabled,
                                        onCheckedChange = { on ->
                                            draftSlots = draftSlots.toMutableList().also {
                                                it[idx] = slot.copy(enabled = on)
                                            }
                                        }
                                    )
                                    if (draftSlots.size > 1) {
                                        IconButton(onClick = {
                                            draftSlots = draftSlots.filterIndexed { i, _ -> i != idx }
                                        }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove slot", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Matches:", style = MaterialTheme.typography.labelSmall)
                                listOf(4, 6, 8).forEach { count ->
                                    FilterChip(
                                        selected = slot.matchCount == count,
                                        onClick = {
                                            draftSlots = draftSlots.toMutableList().also {
                                                it[idx] = slot.copy(matchCount = count)
                                            }
                                        },
                                        label = { Text("${count}M") }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LobbyFrameColorKeys.forEach { key ->
                                    val swatch = lobbyAccentPalette(key, slot.timeLabel)
                                    val selected = slot.accentKey == key
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable(role = Role.RadioButton) {
                                                draftSlots = draftSlots.toMutableList().also {
                                                    it[idx] = slot.copy(accentKey = key)
                                                }
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(swatch.primary)
                                                .then(
                                                    if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                    else Modifier
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newTimeInput,
                            onValueChange = { newTimeInput = it },
                            label = { Text("Add Custom Time (e.g. 11:00 PM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = {
                            val clean = newTimeInput.trim()
                            if (clean.isNotEmpty()) {
                                val usedKeys = draftSlots.map { it.accentKey }.toSet()
                                val nextColor = LobbyFrameColorKeys.firstOrNull { it !in usedKeys } ?: "EMERALD"
                                draftSlots = draftSlots + DailyLobbySlotPreset(
                                    timeLabel = clean,
                                    lobbyTitle = "$clean Lobby",
                                    matchCount = 6,
                                    accentKey = nextColor
                                )
                                newTimeInput = ""
                            }
                        }) { Text("Add") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(draftSlots) }) { Text("Save Timings") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
