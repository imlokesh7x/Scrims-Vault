package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.AppSettings
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.data.ScrimMatch
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.FullScreenImageLightbox
import com.example.ui.components.KpiMiniCard
import com.example.ui.components.MapChipBadge
import com.example.ui.components.PodiumStandingBadge
import com.example.ui.theme.PodiumGold
import java.io.File
import java.util.Locale

@Composable
fun LobbyDetailScreen(
    lobby: ScrimLobby,
    settings: AppSettings,
    isLiveActive: Boolean,
    onBack: () -> Unit,
    onEditLobby: () -> Unit,
    onDeleteLobby: () -> Unit,
    onMoveLobbyDate: (String) -> Unit,
    onToggleLive: () -> Unit,
    onAddMatch: () -> Unit,
    onEditMatch: (ScrimMatch) -> Unit,
    onDeleteMatch: (ScrimMatch) -> Unit,
    onReorderMatch: (ScrimMatch, Boolean) -> Unit,
    onRotateScreenshot: (ScrimMatch) -> Unit,
    onCropScreenshot: (ScrimMatch) -> Unit,
    onOpenPdfStudio: () -> Unit,
    onSharePngCard: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    BackHandler { onBack() }

    var lightboxMatch by remember { mutableStateOf<ScrimMatch?>(null) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val logicalScore = remember(lobby.matches, settings.scoring) {
        ScoringAndAnalytics.computeLogicalScore(lobby.matches, settings.scoring)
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
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("lobby_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(lobby.lobbyName, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Text(
                        "${ScoringAndAnalytics.formatShortDate(lobby.dateIso)} • ${lobby.timeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onEditLobby,
                    modifier = Modifier.testTag("lobby_edit_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit lobby")
                }
                IconButton(
                    onClick = { showMoveDialog = true },
                    modifier = Modifier.testTag("lobby_move_button")
                ) {
                    Icon(Icons.Rounded.DriveFileMove, contentDescription = "Move date")
                }
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("lobby_delete_button")
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete lobby", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        // ---- Hero Header Card with Per-Lobby Team Name + Live Mode ----
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    lobby.teamName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val meta = buildList {
                                if (lobby.organizer.isNotBlank()) add(lobby.organizer)
                                if (lobby.slotNumber.isNotBlank()) add("Slot #${lobby.slotNumber}")
                            }.joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        PodiumStandingBadge(
                            standing = lobby.overallStanding,
                            top4PrizeEligible = lobby.top4PrizeEligible
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text("TOTAL POINTS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AnimatedIntCounter(
                                value = lobby.totalPoints,
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.displaySmall
                            )
                        }
                        Button(
                            onClick = onToggleLive,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("lobby_live_mode_button")
                        ) {
                            Icon(
                                imageVector = if (isLiveActive) Icons.Rounded.Stop else Icons.Rounded.RadioButtonChecked,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isLiveActive) "Stop Live" else "Live Mode")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMiniCard("Kills", "${lobby.totalKills}", Modifier.weight(1f))
                        KpiMiniCard("Place Pts", "${lobby.totalPlacementPoints}", Modifier.weight(1f))
                        KpiMiniCard("Booyahs", "${lobby.booyahCount}", Modifier.weight(1f), icon = Icons.Rounded.EmojiEvents, accent = PodiumGold)
                        KpiMiniCard("Index", "${"%.0f".format(Locale.ENGLISH, logicalScore)}", Modifier.weight(1f))
                    }

                    if (lobby.entryFee > 0 || lobby.prizeWon > 0) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Entry ${ScoringAndAnalytics.formatCurrency(lobby.entryFee)}", style = MaterialTheme.typography.labelSmall)
                                Text("Prize ${ScoringAndAnalytics.formatCurrency(lobby.prizeWon)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(
                                    "Net ${ScoringAndAnalytics.formatCurrency(lobby.netProfit)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---- Quick Share / Export Row ----
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenPdfStudio,
                    modifier = Modifier.weight(1f).testTag("lobby_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF")
                }
                FilledTonalButton(
                    onClick = {
                        val txt = ScoringAndAnalytics.generateWhatsAppText(lobby, settings.scoring)
                        clipboard.setText(AnnotatedString(txt))
                        onShowMessage("Copied WhatsApp summary to clipboard")
                    },
                    modifier = Modifier.weight(1f).testTag("lobby_whatsapp_copy_button")
                ) {
                    Text("Copy WA")
                }
                OutlinedButton(
                    onClick = onSharePngCard,
                    modifier = Modifier.weight(1f).testTag("lobby_share_card_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PNG Card")
                }
            }
        }

        // ---- Matches Header ----
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Matches (${lobby.matches.size})", style = MaterialTheme.typography.titleMedium)
                FilledTonalButton(
                    onClick = onAddMatch,
                    modifier = Modifier.testTag("lobby_add_match_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Match")
                }
            }
        }

        if (lobby.matches.isEmpty()) {
            item {
                EmptyVaultState(
                    title = "No matches logged in this lobby",
                    subtitle = "Tap Add Match or turn on Live Mode to track kills and rank from the Notification Panel or Dynamic Island.",
                    actionLabel = "+ Add Match",
                    onAction = onAddMatch
                )
            }
        } else {
            val sortedMatches = lobby.matches.sortedBy { it.matchNumber }
            itemsIndexed(sortedMatches, key = { _, m -> m.id }) { idx, match ->
                MatchDetailCard(
                    match = match,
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
                    } else {
                        onShowMessage("Use YYYY-MM-DD format")
                    }
                }) { Text("Move") }
            },
            dismissButton = { TextButton(onClick = { showMoveDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Lobby?") },
            text = { Text("\"${lobby.lobbyName}\" and its ${lobby.matches.size} matches will be removed. You can undo for 5 seconds from the Snackbar.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteLobby()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
    @Suppress("UNUSED_VARIABLE") val unusedCtx = context
}

@Composable
private fun MatchDetailCard(
    match: ScrimMatch,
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

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (match.rank == 1) PodiumGold.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            "M${match.matchNumber}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (match.rank == 1) PodiumGold else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    MapChipBadge(match.mapName)
                    if (match.rank == 1) {
                        Text(
                            "BOOYAH!",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PodiumGold
                        )
                    }
                }
                Text(
                    "${match.totalPoints} pts",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Rank #${match.rank}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                Text("${match.kills} Kills", style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
                Text(
                    "${match.placementPoints}P + ${match.killPoints}K",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (match.notes.isNotBlank()) {
                Text(
                    match.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (hasImage) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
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
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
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

            // Action bar with 48dp accessible IconButtons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move match up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move match down", modifier = Modifier.size(18.dp))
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
