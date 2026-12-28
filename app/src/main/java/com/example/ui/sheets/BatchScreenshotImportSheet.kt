package com.example.ui.sheets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.data.AppSettings
import com.example.data.OfflineMatchOcrParser
import com.example.data.ScrimLobby
import kotlinx.coroutines.launch
import java.util.UUID

data class BatchDraftMatch(
    val key: String = UUID.randomUUID().toString(),
    val matchNumber: Int,
    val imageUri: Uri,
    val mapName: String,
    val rank: Int,
    val kills: Int,
    val confidence: String,
    val rawSnippet: String,
    val detectedRank: Boolean,
    val detectedKills: Boolean,
    val killsBreakdown: String = "",
    val detectionNote: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchScreenshotImportSheet(
    lobby: ScrimLobby,
    settings: AppSettings,
    onSaveBatch: (List<BatchDraftMatch>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val drafts = remember { mutableStateListOf<BatchDraftMatch>() }
    var isScanning by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableStateOf(0f) }
    var scanLabel by remember { mutableStateOf("") }
    var replaceIndex by remember { mutableStateOf<Int?>(null) }

    val startMatchOffset = lobby.matches.size + 1

    suspend fun scanUris(uris: List<Uri>, replaceAt: Int? = null) {
        if (uris.isEmpty()) return
        isScanning = true
        uris.forEachIndexed { i, uri ->
            val matchNum = if (replaceAt != null) {
                drafts.getOrNull(replaceAt)?.matchNumber ?: (startMatchOffset + drafts.size)
            } else {
                startMatchOffset + drafts.size
            }
            scanLabel = "Scanning M$matchNum (${i + 1}/${uris.size}) offline..."
            scanProgress = (i.toFloat() / uris.size.toFloat()).coerceIn(0.05f, 0.95f)
            val fallbackMap = settings.mapPresets.mapForMatch(matchNum, lobby.plannedMatches)
            val parsed = OfflineMatchOcrParser.parseScreenshot(
                context = context,
                uri = uri,
                teamNameHint = lobby.teamName.ifBlank { settings.defaultTeamName },
                fallbackMap = fallbackMap,
                allMaps = settings.allMaps,
                scoringConfig = settings.scoring
            )
            val item = BatchDraftMatch(
                matchNumber = matchNum,
                imageUri = uri,
                mapName = parsed.mapName,
                rank = parsed.rank,
                kills = parsed.kills,
                confidence = parsed.confidenceLabel,
                rawSnippet = parsed.rawSnippet,
                detectedRank = parsed.detectedRank,
                detectedKills = parsed.detectedKills,
                killsBreakdown = parsed.killsBreakdownLabel,
                detectionNote = parsed.detectionNote
            )
            if (replaceAt != null && replaceAt in drafts.indices) {
                drafts[replaceAt] = item
            } else {
                drafts.add(item)
            }
        }
        // Keep sequential numbering clean
        val renumbered = drafts.mapIndexed { idx, d -> d.copy(matchNumber = startMatchOffset + idx) }
        drafts.clear()
        drafts.addAll(renumbered)
        scanProgress = 1f
        scanLabel = "Done — please review & save!"
        isScanning = false
        replaceIndex = null
    }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch { scanUris(uris) }
        }
    }

    val singlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch { scanUris(listOf(uri), replaceAt = replaceIndex) }
        } else {
            replaceIndex = null
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Batch Screenshot Auto-Fill",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        "100% offline OCR • Detects Map, Rank & Kills",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Helpful offline hint chip strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.OfflineBolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Select all ${lobby.plannedMatches} match screenshots in order — runs fully offline on your phone. Verify any amber 'Review' rows before saving.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            // Pick Actions: 1-Click Batch Upload OR Add Line-by-Line
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        multiPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isScanning,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier.weight(1.3f).testTag("batch_pick_all_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Upload All (${lobby.plannedMatches}M)", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = {
                        replaceIndex = null
                        singlePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isScanning,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    modifier = Modifier.weight(0.9f).testTag("batch_add_single_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("+1 Match", maxLines = 1, softWrap = false)
                }
            }

            if (isScanning) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { scanProgress },
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        scanLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (drafts.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(drafts, key = { _, item -> item.key }) { idx, draft ->
                        BatchDraftCard(
                            draft = draft,
                            settings = settings,
                            onReplaceImage = {
                                replaceIndex = idx
                                singlePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onUpdate = { updated -> drafts[idx] = updated },
                            onRemove = {
                                drafts.removeAt(idx)
                                val renumbered = drafts.mapIndexed { i, d -> d.copy(matchNumber = startMatchOffset + i) }
                                drafts.clear()
                                drafts.addAll(renumbered)
                            }
                        )
                    }
                }

                val totalPts = drafts.sumOf { settings.scoring.totalPoints(it.rank, it.kills) }
                val totalKills = drafts.sumOf { it.kills }
                val booyahs = drafts.count { it.rank == 1 }

                Button(
                    onClick = { onSaveBatch(drafts.toList()) },
                    enabled = !isScanning,
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("batch_save_all_button"),
                    shape = RoundedCornerShape(27.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Save ${drafts.size} Matches • $totalPts pts / ${totalKills}K" + if (booyahs > 0) " • ${booyahs}★" else "",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (!isScanning) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            "Ready to scan Match $startMatchOffset onwards",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            "Works with Free Fire post-match Booyah / elimination screens and scoreboard screenshots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchDraftCard(
    draft: BatchDraftMatch,
    settings: AppSettings,
    onReplaceImage: () -> Unit,
    onUpdate: (BatchDraftMatch) -> Unit,
    onRemove: () -> Unit
) {
    var mapMenuExpanded by remember { mutableStateOf(false) }
    val placePts = settings.scoring.placementPointsForRank(draft.rank)
    val killPts = settings.scoring.killPointsForKills(draft.kills)
    val totalPts = placePts + killPts
    val isHighConf = draft.confidence == "High"

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isHighConf) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                else Color(0xFFD97706).copy(alpha = 0.5f),
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = rememberAsyncImagePainter(model = draft.imageUri),
                    contentDescription = "Match ${draft.matchNumber} screenshot",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 68.dp, height = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onReplaceImage)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "M${draft.matchNumber}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Surface(
                            color = if (isHighConf) MaterialTheme.colorScheme.secondaryContainer else Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (isHighConf) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = if (isHighConf) MaterialTheme.colorScheme.secondary else Color(0xFFB45309),
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    draft.confidence,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isHighConf) MaterialTheme.colorScheme.onSecondaryContainer else Color(0xFF92400E)
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            "$totalPts pts",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.clickable { mapMenuExpanded = true }
                            ) {
                                Text(
                                    "${draft.mapName} ▾",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            DropdownMenu(
                                expanded = mapMenuExpanded,
                                onDismissRequest = { mapMenuExpanded = false }
                            ) {
                                settings.allMaps.forEach { mapOption ->
                                    DropdownMenuItem(
                                        text = { Text(mapOption) },
                                        onClick = {
                                            onUpdate(draft.copy(mapName = mapOption))
                                            mapMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        Text(
                            "Pos: +$placePts • Kills: +$killPts",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (draft.killsBreakdown.isNotBlank() || draft.detectionNote.isNotBlank()) {
                        val hintText = buildList {
                            if (draft.detectionNote.isNotBlank()) add(draft.detectionNote)
                            if (draft.killsBreakdown.isNotBlank()) add("Squad: ${draft.killsBreakdown}")
                        }.joinToString(" • ")
                        Text(
                            hintText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove match", modifier = Modifier.size(18.dp))
                }
            }

            // Rank & Kills Steppers + Booyah shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactStepper(
                    label = if (draft.rank == 1) "Rank #1" else "Rank #${draft.rank}",
                    highlight = draft.rank == 1,
                    onDec = { onUpdate(draft.copy(rank = (draft.rank - 1).coerceAtLeast(1))) },
                    onInc = { onUpdate(draft.copy(rank = (draft.rank + 1).coerceAtMost(12))) },
                    modifier = Modifier.weight(1f)
                )
                CompactStepper(
                    label = "${draft.kills} Kills",
                    highlight = false,
                    onDec = { onUpdate(draft.copy(kills = (draft.kills - 1).coerceAtLeast(0))) },
                    onInc = { onUpdate(draft.copy(kills = (draft.kills + 1).coerceAtMost(48))) },
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { onUpdate(draft.copy(rank = 1)) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = "Set Booyah", tint = Color(0xFFD97706), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CompactStepper(
    label: String,
    highlight: Boolean,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlight) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDec),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease", modifier = Modifier.size(15.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (highlight) Color(0xFF92400E) else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onInc),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase", modifier = Modifier.size(15.dp))
            }
        }
    }
}
