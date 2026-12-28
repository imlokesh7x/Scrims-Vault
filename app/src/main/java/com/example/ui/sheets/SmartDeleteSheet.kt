package com.example.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ScrimLobby
import java.time.LocalDate

private enum class SmartDeleteMode(val label: String) {
    EMPTY("Empty Lobbies (0M)"),
    OLDER_30("Older than 30d"),
    OLDER_90("Older than 90d"),
    OLDER_365("Older than 1 year"),
    BY_YEAR("By Year"),
    ALL("All Scrims")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartDeleteSheet(
    lobbies: List<ScrimLobby>,
    onConfirmDelete: (Set<String>, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val availableYears = remember(lobbies) {
        lobbies.map { it.dateIso.take(4) }.filter { it.length == 4 }.distinct().sortedDescending()
    }
    var mode by remember { mutableStateOf(SmartDeleteMode.EMPTY) }
    var selectedYear by remember(availableYears) { mutableStateOf(availableYears.firstOrNull().orEmpty()) }
    var confirmArmed by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val matchingLobbies = remember(lobbies, mode, selectedYear) {
        when (mode) {
            SmartDeleteMode.EMPTY -> lobbies.filter { it.matches.isEmpty() }
            SmartDeleteMode.OLDER_30 -> lobbies.filter {
                runCatching { LocalDate.parse(it.dateIso).isBefore(today.minusDays(30)) }.getOrDefault(false)
            }
            SmartDeleteMode.OLDER_90 -> lobbies.filter {
                runCatching { LocalDate.parse(it.dateIso).isBefore(today.minusDays(90)) }.getOrDefault(false)
            }
            SmartDeleteMode.OLDER_365 -> lobbies.filter {
                runCatching { LocalDate.parse(it.dateIso).isBefore(today.minusDays(365)) }.getOrDefault(false)
            }
            SmartDeleteMode.BY_YEAR -> lobbies.filter { selectedYear.isNotBlank() && it.dateIso.startsWith(selectedYear) }
            SmartDeleteMode.ALL -> lobbies
        }
    }
    val matchCount = matchingLobbies.sumOf { it.matches.size }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    Icons.Rounded.AutoDelete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        "Smart Delete",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "Clean up old or empty scrims safely (5s Undo included)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SmartDeleteMode.entries.filter { it != SmartDeleteMode.BY_YEAR || availableYears.isNotEmpty() }.forEach { opt ->
                    FilterChip(
                        selected = mode == opt,
                        onClick = {
                            mode = opt
                            confirmArmed = false
                        },
                        label = { Text(opt.label) }
                    )
                }
            }

            if (mode == SmartDeleteMode.BY_YEAR && availableYears.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableYears.forEach { yr ->
                        FilterChip(
                            selected = selectedYear == yr,
                            onClick = {
                                selectedYear = yr
                                confirmArmed = false
                            },
                            label = { Text(yr) }
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (matchingLobbies.isEmpty()) MaterialTheme.colorScheme.surfaceContainerLow
                else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (matchingLobbies.isEmpty()) "No matching scrims found"
                        else "Will remove ${matchingLobbies.size} lobbies ($matchCount matches)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (matchingLobbies.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.error
                    )
                    Text(
                        "Your team name, scoring rules, theme, and saved backups remain untouched.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.9f)
                ) { Text("Cancel") }
                Button(
                    onClick = {
                        if (!confirmArmed) {
                            confirmArmed = true
                        } else {
                            val label = when (mode) {
                                SmartDeleteMode.BY_YEAR -> "$selectedYear scrims"
                                else -> mode.label.lowercase()
                            }
                            onConfirmDelete(matchingLobbies.map { it.id }.toSet(), label)
                        }
                    },
                    enabled = matchingLobbies.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1.3f).testTag("smart_delete_confirm_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (confirmArmed) "Confirm Delete" else "Delete (${matchingLobbies.size})",
                        maxLines = 1,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
