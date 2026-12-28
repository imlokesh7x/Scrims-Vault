package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.AppSettings
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.data.ScrimMatch
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.FluidRevealCard
import com.example.ui.components.FullScreenImageLightbox
import com.example.ui.components.MapChipBadge
import com.example.ui.components.PerformanceRingGauge
import com.example.ui.components.PodiumStandingBadge
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AssistChip
import com.example.ui.theme.LobbyFrameColorKeys
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver
import com.example.ui.theme.lobbyAccentPalette
import com.example.ui.theme.resolveLobbyAccentKey
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LobbyDetailScreen(
    lobby: ScrimLobby,
    settings: AppSettings,
    isLiveActive: Boolean,
    usedColorsByOtherLobbies: Set<String> = emptySet(),
    onBack: () -> Unit,
    onEditLobby: () -> Unit,
    onChangeLobbyAccent: (String) -> Unit,
    onUpdatePlayerNames: (List<String>) -> Unit,
    onDeleteLobby: () -> Unit,
    onMoveLobbyDate: (String) -> Unit,
    onToggleLive: () -> Unit,
    onOpenBatchScan: () -> Unit,
    onAddMatchWithMap: (String) -> Unit,
    onEditMatch: (ScrimMatch) -> Unit,
    onDeleteMatch: (ScrimMatch) -> Unit,
    onReorderMatch: (ScrimMatch, Boolean) -> Unit,
    onRotateScreenshot: (ScrimMatch) -> Unit,
    onCropScreenshot: (ScrimMatch) -> Unit,
    onOpenPdfStudio: () -> Unit,
    onExportExcel: () -> Unit,
    onSharePngCard: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    BackHandler { onBack() }

    var lightboxMatch by remember { mutableStateOf<ScrimMatch?>(null) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var playerNamesInput by remember(lobby.id, lobby.playerNames) {
        mutableStateOf(
            lobby.playerNames.joinToString(", ")
        )
    }

    val pal = lobbyAccentPalette(lobby.lobbyAccentKey, lobby.timeLabel)
    val logicalScore = remember(lobby.matches, settings.scoring) {
        ScoringAndAnalytics.computeLogicalScore(lobby.matches, settings.scoring)
    }
    val nextMatchNumber = lobby.matches.size + 1
    val nextPresetMap = settings.mapPresets.mapForMatch(nextMatchNumber, lobby.plannedMatches)
    val mapSchedule = remember(settings.mapPresets, lobby.plannedMatches) {
        if (lobby.plannedMatches == 4) settings.mapPresets.fourMatchMaps else settings.mapPresets.sixMatchMaps
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ---- Top Navigation Row ----
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("lobby_back_button")) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                    Text(
                        lobby.displayRecordName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${ScoringAndAnalytics.formatShortDate(lobby.dateIso)} • ${lobby.plannedMatches} Matches",
                        style = MaterialTheme.typography.labelSmall,
                        color = pal.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onEditLobby, modifier = Modifier.testTag("lobby_edit_button")) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit lobby", tint = MaterialTheme.colorScheme.onBackground)
                }
                IconButton(onClick = { showMoveDialog = true }, modifier = Modifier.testTag("lobby_move_button")) {
                    Icon(Icons.Rounded.DriveFileMove, contentDescription = "Move date", tint = MaterialTheme.colorScheme.onBackground)
                }
                IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("lobby_delete_button")) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete lobby", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        // ---- Framed Esports Matchday Hero Card ----
        item {
            FluidRevealCard(index = 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(30.dp))
                        .background(Brush.linearGradient(listOf(pal.container, MaterialTheme.colorScheme.surfaceContainerLow)))
                        .border(1.5.dp, pal.border, RoundedCornerShape(30.dp))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp), tint = pal.primary)
                                    Text(lobby.teamName, style = MaterialTheme.typography.titleMedium, color = pal.primary)
                                }
                                val meta = buildList {
                                    if (lobby.organizer.isNotBlank()) add(lobby.organizer)
                                    if (lobby.slotNumber.isNotBlank()) add("Room #${lobby.slotNumber}")
                                }.joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            PodiumStandingBadge(standing = lobby.overallStanding)
                        }

                        // Points Hero + Animated Performance Ring Gauge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("LOBBY TOTAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AnimatedIntCounter(
                                    value = lobby.totalPoints,
                                    suffix = " pts",
                                    color = pal.primary,
                                    style = MaterialTheme.typography.displaySmall
                                )
                                Text(
                                    "${lobby.totalKills} Kills • ${lobby.booyahCount} Booyah • ${lobby.matches.size}/${lobby.plannedMatches}M",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            PerformanceRingGauge(score = logicalScore, accentColor = pal.primary, size = 86.dp)
                        }

                        // Split Placement vs Kill Ratio Bar
                        val totalSafe = lobby.totalPoints.coerceAtLeast(1).toFloat()
                        val placeFrac = (lobby.totalPlacementPoints / totalSafe).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(pal.primary.copy(alpha = 0.25f))
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (placeFrac > 0f) {
                                        Box(
                                            Modifier
                                                .weight(placeFrac.coerceAtLeast(0.01f))
                                                .fillMaxHeight()
                                                .background(MaterialTheme.colorScheme.secondary)
                                        )
                                    }
                                    if (1f - placeFrac > 0f) {
                                        Box(
                                            Modifier
                                                .weight((1f - placeFrac).coerceAtLeast(0.01f))
                                                .fillMaxHeight()
                                                .background(pal.primary)
                                        )
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Placement ${lobby.totalPlacementPoints} pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text("Kill Pts ${lobby.totalKillPoints} pts", style = MaterialTheme.typography.labelSmall, color = pal.primary)
                            }
                        }

                        // Action Buttons Row: Log Next Match + Live Mode
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onAddMatchWithMap(nextPresetMap) },
                                colors = ButtonDefaults.buttonColors(containerColor = pal.primary),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f).testTag("lobby_add_match_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Log M$nextMatchNumber ($nextPresetMap)", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = onToggleLive,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("lobby_live_mode_button")
                            ) {
                                Icon(
                                    imageVector = if (isLiveActive) Icons.Rounded.Stop else Icons.Rounded.RadioButtonChecked,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isLiveActive) "Stop" else "Live")
                            }
                        }

                        // Offline 1-Click Batch Screenshot Auto-Fill
                        FilledTonalButton(
                            onClick = onOpenBatchScan,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().testTag("lobby_batch_scan_button")
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Batch Scan Screenshots (Offline)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            "Hint: Upload all ${lobby.plannedMatches} match screenshots at once to auto-fill Map, Rank & Kills without internet.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Player Names Editor (directly below Batch Scan Screenshots)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, pal.border.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = pal.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            "Player Names",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = pal.primary
                                        )
                                    }
                                    if (settings.defaultPlayerNames.isNotEmpty()) {
                                        AssistChip(
                                            onClick = {
                                                playerNamesInput = settings.defaultPlayerNames.joinToString(", ")
                                                onUpdatePlayerNames(settings.defaultPlayerNames)
                                                onShowMessage("Loaded default squad players")
                                            },
                                            label = { Text("Use Defaults", style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.testTag("lobby_use_default_players_chip")
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = playerNamesInput,
                                        onValueChange = { playerNamesInput = it },
                                        placeholder = { Text("Player1, Player2, Player3, Player4") },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("lobby_player_names_input")
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            val parsed = playerNamesInput
                                                .split(",", ";", "\n")
                                                .map { it.trim() }
                                                .filter { it.isNotBlank() }
                                                .distinct()
                                                .take(8)
                                            onUpdatePlayerNames(parsed)
                                            onShowMessage(
                                                if (parsed.isEmpty()) "Cleared player names for this lobby"
                                                else "Saved ${parsed.size} player names"
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier.testTag("lobby_save_players_button")
                                    ) {
                                        Text("Save", maxLines = 1, softWrap = false)
                                    }
                                }
                                if (lobby.playerNames.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        lobby.playerNames.forEach { player ->
                                            Surface(
                                                color = pal.badgeBg,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    player,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = pal.primary
                                                )
                                            }
                                        }
                                    }
                                } else if (settings.defaultPlayerNames.isEmpty()) {
                                    Text(
                                        "Tip: Set Default Player Names in Settings so they auto-fill on new lobbies.",
                                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Unique per-lobby frame color picker (no duplicate AUTO swatch!)
                        val activeColorKey = resolveLobbyAccentKey(lobby.lobbyAccentKey, lobby.timeLabel)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Frame:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LobbyFrameColorKeys.forEach { key ->
                                val swatch = lobbyAccentPalette(key, lobby.timeLabel)
                                val selected = activeColorKey == key
                                val usedElsewhere = !selected && usedColorsByOtherLobbies.contains(key)
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (usedElsewhere) swatch.primary.copy(alpha = 0.35f) else swatch.primary)
                                        .then(
                                            if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            else if (usedElsewhere) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                            else Modifier
                                        )
                                        .clickable {
                                            if (usedElsewhere) {
                                                onShowMessage("${swatch.label} is already assigned to another lobby today")
                                            } else {
                                                onChangeLobbyAccent(key)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        selected -> Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "${swatch.label} selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        usedElsewhere -> Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = "${swatch.label} in use",
                                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }

                    }
                }
            }
        }

        // ---- Map Schedule Rotation Strip (6M / 4M Preset Tracker) ----
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Map Schedule (${lobby.plannedMatches}-Match Preset)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    mapSchedule.forEachIndexed { idx, mapName ->
                        val mNum = idx + 1
                        val logged = lobby.matches.firstOrNull { it.matchNumber == mNum }
                        val isNext = mNum == nextMatchNumber
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                logged != null -> MaterialTheme.colorScheme.secondaryContainer
                                isNext -> pal.badgeBg
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .border(
                                    width = if (isNext) 1.4.dp else 0.8.dp,
                                    color = if (isNext) pal.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    if (logged != null) onEditMatch(logged) else onAddMatchWithMap(mapName)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (logged != null) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                                }
                                Text(
                                    "M$mNum $mapName" + (logged?.let { " • ${it.totalPoints}" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isNext) pal.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---- Export Studio Row (PDF • Excel .xlsx • PNG Card • WhatsApp) ----
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(onClick = onOpenPdfStudio, modifier = Modifier.testTag("lobby_pdf_button")) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF Studio")
                }
                FilledTonalButton(onClick = onExportExcel, modifier = Modifier.testTag("lobby_excel_button")) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Excel (.xlsx)")
                }
                OutlinedButton(onClick = onSharePngCard, modifier = Modifier.testTag("lobby_share_card_button")) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PNG Card")
                }
                OutlinedButton(
                    onClick = {
                        val txt = ScoringAndAnalytics.generateWhatsAppText(lobby, settings.scoring)
                        clipboard.setText(AnnotatedString(txt))
                        onShowMessage("Copied WhatsApp summary to clipboard")
                    },
                    modifier = Modifier.testTag("lobby_whatsapp_copy_button")
                ) {
                    Text("Copy WA")
                }
            }
        }

        // ---- Matches List ----
        item {
            Text(
                "Match Results (${lobby.matches.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (lobby.matches.isEmpty()) {
            item {
                EmptyVaultState(
                    title = "No matches logged yet",
                    subtitle = "Tap \"Batch Scan Screenshots\" to auto-fill offline, or use \"Log M$nextMatchNumber ($nextPresetMap)\" to enter manually.",
                    actionLabel = "Log M$nextMatchNumber • $nextPresetMap",
                    onAction = { onAddMatchWithMap(nextPresetMap) }
                )
            }
        } else {
            val sortedMatches = lobby.matches.sortedBy { it.matchNumber }
            itemsIndexed(sortedMatches, key = { _, m -> m.id }) { idx, match ->
                FluidRevealCard(index = idx) {
                    MatchDetailCard(
                        match = match,
                        accentColor = pal.primary,
                        canMoveUp = idx > 0,
                        canMoveDown = idx < sortedMatches.lastIndex,
                        onClickImage = { lightboxMatch = match },
                        onEdit = { onEditMatch(match) },
                        onDelete = { onDeleteMatch(match) },
                        onMoveUp = { onReorderMatch(match, true) },
                        onMoveDown = { onReorderMatch(match, false) },
                        onRotate = { onRotateScreenshot(match) },
                        onCrop = { onCropScreenshot(match) }
                    )
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }

    lightboxMatch?.let { m ->
        val path = m.screenshotLocalPath
        if (!path.isNullOrBlank() && File(path).exists()) {
            FullScreenImageLightbox(
                imagePath = path,
                title = "Match ${m.matchNumber} • ${m.mapName}",
                subtitle = "#${m.rank} • ${m.kills}K • ${m.totalPoints} pts",
                onDismiss = { lightboxMatch = null }
            )
        }
    }

    if (showMoveDialog) {
        var newDate by remember { mutableStateOf(lobby.dateIso) }
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            title = { Text("Move Lobby to Date") },
            text = {
                OutlinedTextField(
                    value = newDate,
                    onValueChange = { newDate = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = runCatching { java.time.LocalDate.parse(newDate.trim()) }.getOrNull()
                    if (parsed != null) {
                        onMoveLobbyDate(parsed.toString())
                        showMoveDialog = false
                    } else onShowMessage("Use YYYY-MM-DD format")
                }) { Text("Move") }
            },
            dismissButton = { TextButton(onClick = { showMoveDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Lobby?") },
            text = { Text("\"${lobby.lobbyName}\" and its ${lobby.matches.size} matches will be removed. Undo available for 5 seconds.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteLobby()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MatchDetailCard(
    match: ScrimMatch,
    accentColor: Color,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClickImage: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRotate: () -> Unit,
    onCrop: () -> Unit
) {
    val imgFile = match.screenshotLocalPath?.let { File(it) }
    val hasImage = imgFile != null && imgFile.exists()
    val rankAccent = when (match.rank) {
        1 -> PodiumGold
        2 -> PodiumSilver
        3 -> PodiumBronze
        else -> accentColor
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, rankAccent.copy(alpha = if (match.rank <= 3) 0.55f else 0.2f), RoundedCornerShape(24.dp))
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Framed left rank stripe
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(if (hasImage) 240.dp else 112.dp)
                    .background(rankAccent)
            )
            Column(
                modifier = Modifier.weight(1f).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(10.dp), color = rankAccent.copy(alpha = 0.18f)) {
                            Text(
                                "M${match.matchNumber}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                                color = rankAccent
                            )
                        }
                        MapChipBadge(match.mapName)
                        if (match.rank == 1) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = "Booyah", tint = PodiumGold, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        "${match.totalPoints} pts",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = accentColor
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val rankLabel = when (match.rank) {
                        1 -> "#1 BOOYAH"
                        2 -> "#2 SECOND"
                        3 -> "#3 THIRD"
                        else -> "Rank #${match.rank}"
                    }
                    StatMiniPill(rankLabel, rankAccent)
                    StatMiniPill("${match.kills} Kills", MaterialTheme.colorScheme.onSurface)
                    StatMiniPill("${match.placementPoints}P + ${match.killPoints}K", MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (match.notes.isNotBlank()) {
                    Text(match.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                if (hasImage) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onClickImage)
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(model = imgFile),
                            contentDescription = "Match ${match.matchNumber} screenshot",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(12.dp))
                                Text("Tap to zoom", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row {
                        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                        }
                        if (hasImage) {
                            IconButton(onClick = onRotate) {
                                Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate screenshot", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onCrop) {
                                Icon(Icons.Rounded.Crop, contentDescription = "Crop 16:9", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("match_edit_${match.matchNumber}")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit match", modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("match_delete_${match.matchNumber}")) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete match", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniPill(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            color = color
        )
    }
}
