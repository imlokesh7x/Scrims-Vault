package com.example.ui.sheets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.AppSettings
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.data.ScrimMatch
import com.example.ui.components.RecentTeamNameChips
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LobbyEditorSheet(
    existingLobby: ScrimLobby?,
    defaultDateIso: String,
    settings: AppSettings,
    onSave: (ScrimLobby) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var lobbyName by remember { mutableStateOf(existingLobby?.lobbyName ?: "") }
    var teamName by remember { mutableStateOf(existingLobby?.teamName ?: settings.defaultTeamName) }
    var dateIso by remember { mutableStateOf(existingLobby?.dateIso ?: defaultDateIso) }
    var timeLabel by remember { mutableStateOf(existingLobby?.timeLabel ?: "6:00 PM") }
    var plannedMatches by remember { mutableIntStateOf(existingLobby?.plannedMatches ?: 6) }
    var accentKey by remember {
        mutableStateOf(
            com.example.ui.theme.resolveLobbyAccentKey(existingLobby?.lobbyAccentKey ?: "AUTO", timeLabel)
        )
    }
    var organizer by remember { mutableStateOf(existingLobby?.organizer ?: "") }
    var slotNumber by remember { mutableStateOf(existingLobby?.slotNumber ?: "") }
    var standingText by remember { mutableStateOf(existingLobby?.overallStanding?.toString() ?: "") }
    var top4Prize by remember { mutableStateOf(existingLobby?.top4PrizeEligible ?: false) }
    var entryFeeText by remember { mutableStateOf(existingLobby?.entryFee?.takeIf { it > 0 }?.toString() ?: "") }
    var prizeWonText by remember { mutableStateOf(existingLobby?.prizeWon?.takeIf { it > 0 }?.toString() ?: "") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (existingLobby == null) "Create Scrim Lobby" else "Edit Lobby",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = lobbyName,
                onValueChange = { lobbyName = it },
                label = { Text("Lobby Name (optional)") },
                placeholder = { Text(ScoringAndAnalytics.formatLobbyRecordName(timeLabel, dateIso)) },
                supportingText = { Text("Leave blank to auto-name as ${ScoringAndAnalytics.formatLobbyRecordName(timeLabel, dateIso)}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("lobby_sheet_name_input")
            )
            OutlinedTextField(
                value = teamName,
                onValueChange = { teamName = it },
                label = { Text("Team Name for This Lobby") },
                placeholder = { Text(settings.defaultTeamName.ifBlank { "Override team name for this lobby" }) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("lobby_sheet_team_input")
            )
            RecentTeamNameChips(
                recentNames = settings.recentTeamNames,
                selectedName = teamName,
                onSelect = { teamName = it }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dateIso,
                    onValueChange = { dateIso = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("Time") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = organizer,
                    onValueChange = { organizer = it },
                    label = { Text("Organizer / WA Group") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
                OutlinedTextField(
                    value = slotNumber,
                    onValueChange = { slotNumber = it },
                    label = { Text("Room Slot #") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = standingText,
                    onValueChange = { standingText = it.filter(Char::isDigit) },
                    label = { Text("Standing (#1-12)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = entryFeeText,
                    onValueChange = { entryFeeText = it },
                    label = { Text("Entry (₹)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = prizeWonText,
                    onValueChange = { prizeWonText = it },
                    label = { Text("Prize (₹)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Format:", style = MaterialTheme.typography.labelLarge)
                FilterChip(selected = plannedMatches == 4, onClick = { plannedMatches = 4 }, label = { Text("4 Matches") })
                FilterChip(selected = plannedMatches == 6, onClick = { plannedMatches = 6 }, label = { Text("6 Matches") })
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Theme:", style = MaterialTheme.typography.labelLarge)
                com.example.ui.theme.LobbyFrameColorKeys.forEach { key ->
                    val swatch = com.example.ui.theme.lobbyAccentPalette(key, timeLabel)
                    FilterChip(
                        selected = accentKey == key,
                        onClick = { accentKey = key },
                        label = { Text(swatch.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Top 4 Prize Eligible (Emerald Bonus Badge)", style = MaterialTheme.typography.bodySmall)
                Switch(checked = top4Prize, onCheckedChange = { top4Prize = it })
            }
            Button(
                onClick = {
                    val safeDate = runCatching { java.time.LocalDate.parse(dateIso.trim()).toString() }
                        .getOrDefault(defaultDateIso)
                    onSave(
                        ScrimLobby(
                            id = existingLobby?.id ?: UUID.randomUUID().toString(),
                            dateIso = safeDate,
                            lobbyName = lobbyName.trim().ifBlank {
                                ScoringAndAnalytics.formatLobbyRecordName(timeLabel, safeDate)
                            },
                            teamName = teamName.trim().ifBlank { settings.defaultTeamName.ifBlank { "My Squad" } },
                            organizer = organizer.trim(),
                            slotNumber = slotNumber.trim(),
                            timeLabel = timeLabel.trim().ifBlank { "6:00 PM" },
                            plannedMatches = plannedMatches,
                            lobbyAccentKey = accentKey,
                            overallStanding = standingText.toIntOrNull()?.coerceIn(1, 12),
                            top4PrizeEligible = top4Prize,
                            entryFee = entryFeeText.toDoubleOrNull() ?: 0.0,
                            prizeWon = prizeWonText.toDoubleOrNull() ?: 0.0,
                            createdAt = existingLobby?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis(),
                            matches = existingLobby?.matches ?: emptyList()
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("lobby_sheet_save_button"),
                shape = RoundedCornerShape(26.dp)
            ) {
                Text(if (existingLobby == null) "Create Lobby" else "Save Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddEditMatchSheet(
    lobbies: List<ScrimLobby>,
    initialLobbyId: String?,
    initialMapName: String? = null,
    existingMatch: ScrimMatch?,
    defaultDateIso: String,
    settings: AppSettings,
    onCreateQuickLobby: suspend (String, String) -> ScrimLobby,
    onSaveMatch: (
        lobbyId: String,
        matchId: String?,
        mapName: String,
        rank: Int,
        kills: Int,
        notes: String,
        screenshotUri: Uri?,
        removeScreenshot: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedLobbyId by remember { mutableStateOf(initialLobbyId ?: lobbies.firstOrNull()?.id ?: "") }
    var newLobbyName by remember { mutableStateOf("") }
    var newLobbyTeam by remember { mutableStateOf(settings.defaultTeamName) }
    val presetDefaultMap = remember(selectedLobbyId, initialMapName, existingMatch) {
        if (existingMatch != null) existingMatch.mapName
        else if (!initialMapName.isNullOrBlank()) initialMapName
        else {
            val l = lobbies.firstOrNull { it.id == selectedLobbyId }
            if (l != null) settings.mapPresets.mapForMatch(l.matches.size + 1, l.plannedMatches)
            else "Bermuda"
        }
    }
    var mapName by remember(presetDefaultMap) { mutableStateOf(presetDefaultMap) }
    var rank by remember { mutableIntStateOf(existingMatch?.rank ?: 1) }
    var kills by remember { mutableIntStateOf(existingMatch?.kills ?: 0) }
    var notes by remember { mutableStateOf(existingMatch?.notes ?: "") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var removeExistingShot by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedUri = uri
            removeExistingShot = false
        }
    }

    val placePts = settings.scoring.placementPointsForRank(rank)
    val killPts = settings.scoring.killPointsForKills(kills)
    val totalPts = placePts + killPts

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (existingMatch == null) "Quick Log Match" else "Edit Match ${existingMatch.matchNumber}",
                    style = MaterialTheme.typography.headlineSmall
                )
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        "$placePts+$killPts = $totalPts pts",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Lobby picker (or inline 1-tap new lobby creator)
            if (existingMatch == null) {
                Text("Select Lobby", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    lobbies.take(10).forEach { lobby ->
                        FilterChip(
                            selected = selectedLobbyId == lobby.id,
                            onClick = { selectedLobbyId = lobby.id },
                            label = { Text(lobby.displayRecordName) }
                        )
                    }
                    FilterChip(
                        selected = selectedLobbyId.isEmpty(),
                        onClick = { selectedLobbyId = "" },
                        label = { Text("+ New Lobby") }
                    )
                }
                if (selectedLobbyId.isEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newLobbyName,
                            onValueChange = { newLobbyName = it },
                            label = { Text("New Lobby Name") },
                            placeholder = { Text("6:00 PM Paid Scrims") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newLobbyTeam,
                            onValueChange = { newLobbyTeam = it },
                            label = { Text("Team Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Free Fire Map Selector
            Text("Free Fire Map", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                settings.allMaps.forEach { m ->
                    FilterChip(
                        selected = mapName == m,
                        onClick = { mapName = m },
                        label = { Text(m) }
                    )
                }
            }

            // Placement Rank #1–#12 Fast Grid
            Text(
                if (rank == 1) "Placement Rank: #1 BOOYAH! (+$placePts pts)" else "Placement Rank: #$rank (+$placePts pts)",
                style = MaterialTheme.typography.labelMedium
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1..6, 7..12).forEach { rowRange ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowRange.forEach { r ->
                            val selected = r == rank
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clickable { rank = r }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        "#$r",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Kills Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Team Kills (+$killPts pts)", style = MaterialTheme.typography.titleSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = { if (kills > 0) kills-- }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease kills")
                    }
                    Text(
                        "$kills",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        )
                    )
                    IconButton(onClick = { kills++ }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase kills")
                    }
                }
            }

            // Screenshot Picker & Preview
            val hasExisting = !removeExistingShot && !existingMatch?.screenshotLocalPath.isNullOrBlank() &&
                File(existingMatch.screenshotLocalPath).exists()
            if (pickedUri != null || hasExisting) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(pickedUri ?: File(existingMatch!!.screenshotLocalPath!!)),
                        contentDescription = "Selected screenshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text("Replace") }
                        IconButton(onClick = {
                            pickedUri = null
                            removeExistingShot = true
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove screenshot", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("match_sheet_screenshot_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Attach Result Screenshot (auto-compressed WebP)")
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Match Notes (Optional)") },
                placeholder = { Text("Zone rotation, early fight, clutch notes...") },
                modifier = Modifier.fillMaxWidth()
            )

            // Save button (handles quick-creating lobby inline cleanly via coroutine triggered in caller)
            QuickSaveMatchButton(
                selectedLobbyId = selectedLobbyId,
                newLobbyName = newLobbyName,
                newLobbyTeam = newLobbyTeam,
                defaultDateIso = defaultDateIso,
                onCreateQuickLobby = onCreateQuickLobby,
                onSave = { finalLobbyId ->
                    onSaveMatch(finalLobbyId, existingMatch?.id, mapName, rank, kills, notes, pickedUri, removeExistingShot)
                }
            )
        }
    }
}

@Composable
private fun QuickSaveMatchButton(
    selectedLobbyId: String,
    newLobbyName: String,
    newLobbyTeam: String,
    @Suppress("UNUSED_PARAMETER") defaultDateIso: String,
    onCreateQuickLobby: suspend (String, String) -> ScrimLobby,
    onSave: (String) -> Unit
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Button(
        onClick = {
            if (selectedLobbyId.isNotBlank()) {
                onSave(selectedLobbyId)
            } else {
                scope.launch {
                    val created = onCreateQuickLobby(
                        newLobbyName.trim().ifBlank { "Quick Scrim Lobby" },
                        newLobbyTeam.trim()
                    )
                    onSave(created.id)
                }
            }
        },
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("match_sheet_save_button"),
        shape = RoundedCornerShape(26.dp)
    ) {
        Text("Save Match to Vault", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchSheet(
    lobbies: List<ScrimLobby>,
    onOpenLobby: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val results = remember(query, lobbies) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) lobbies.take(15)
        else lobbies.filter { lobby ->
            lobby.displayRecordName.lowercase().contains(q) ||
                lobby.lobbyName.lowercase().contains(q) ||
                lobby.timeLabel.lowercase().contains(q) ||
                ScoringAndAnalytics.formatLobbyDateCode(lobby.dateIso).lowercase().contains(q) ||
                lobby.teamName.lowercase().contains(q) ||
                lobby.organizer.lowercase().contains(q) ||
                lobby.dateIso.contains(q) ||
                lobby.matches.any { m ->
                    m.mapName.lowercase().contains(q) || m.notes.lowercase().contains(q)
                }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Search FF ScrimLog", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search 3:00 PM/27 DEC, team, organizer, map...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear") } }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("global_search_input")
            )
            Column(
                modifier = Modifier.height(340.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (results.isEmpty()) {
                    Text(
                        "No matching lobbies or matches found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    results.forEach { lobby ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onOpenLobby(lobby.id)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lobby.displayRecordName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    val customSuffix = if (lobby.lobbyName.isNotBlank() &&
                                        !lobby.lobbyName.equals(lobby.displayRecordName, ignoreCase = true)
                                    ) " • ${lobby.lobbyName}" else ""
                                    Text(
                                        "${lobby.teamName}$customSuffix • ${lobby.matches.size}/${lobby.plannedMatches}M",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "${lobby.totalPoints} pts",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLogChooserSheet(
    dateIso: String,
    dayLobbies: List<ScrimLobby>,
    settings: AppSettings,
    onPickLobby: (ScrimLobby) -> Unit,
    onPickLobbyTiming: (com.example.data.DailyLobbySlotPreset) -> Unit,
    onCreateCustomLobby: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateCode = remember(dateIso) { ScoringAndAnalytics.formatLobbyDateCode(dateIso) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Log a Match — Choose Lobby Timings", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
            Text(
                "${ScoringAndAnalytics.formatFullDate(dateIso)} • Opens full lobby record directly",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (dayLobbies.isNotEmpty()) {
                Text("Existing Lobbies", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                dayLobbies.forEach { lobby ->
                    val pal = com.example.ui.theme.lobbyAccentPalette(lobby.lobbyAccentKey, lobby.timeLabel)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = pal.container,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onPickLobby(lobby)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    lobby.displayRecordName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = pal.primary
                                )
                                Text(
                                    "${lobby.teamName} • ${lobby.plannedMatches} Matches • Tap to open lobby",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(color = pal.badgeBg, shape = RoundedCornerShape(50)) {
                                Text(
                                    "${lobby.matches.size}/${lobby.plannedMatches}M",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                                    color = pal.primary
                                )
                            }
                        }
                    }
                }
            }

            val missingTimings = settings.dailySlots.filter { slot ->
                slot.enabled && dayLobbies.none {
                    it.timeLabel.equals(slot.timeLabel, ignoreCase = true) ||
                        it.lobbyName.equals(ScoringAndAnalytics.formatLobbyRecordName(slot.timeLabel, dateIso), ignoreCase = true) ||
                        it.lobbyName.equals(slot.lobbyTitle, ignoreCase = true)
                }
            }
            if (missingTimings.isNotEmpty()) {
                Text("Lobby Timings", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                missingTimings.forEach { timing ->
                    val pal = com.example.ui.theme.lobbyAccentPalette(timing.accentKey, timing.timeLabel)
                    val recordLabel = ScoringAndAnalytics.formatLobbyRecordName(timing.timeLabel, dateIso)
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onPickLobbyTiming(timing)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                "${timing.timeLabel} Scrims  •  $recordLabel",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = pal.primary
                            )
                            Text(
                                "${timing.matchCount} Matches • Creates & opens lobby for $dateCode",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = {
                    onDismiss()
                    onCreateCustomLobby()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create Custom Lobby Timing")
            }
        }
    }
}
