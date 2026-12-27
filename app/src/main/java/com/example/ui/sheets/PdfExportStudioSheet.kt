package com.example.ui.sheets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.PdfDensity
import com.example.data.PdfExportConfig
import com.example.data.PdfOrientation
import com.example.data.PdfPageSize
import com.example.data.PdfScope
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.data.ScreenshotLayoutMode
import java.util.Locale

private val MinimalAccentColors = listOf(
    0xFF00897BL,
    0xFF0284C7L,
    0xFF5E35B1L,
    0xFFD97706L,
    0xFFE11D48L
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PdfExportStudioSheet(
    initialScope: PdfScope,
    targetLobbies: List<ScrimLobby>,
    scopeLabel: String,
    settings: AppSettings,
    onGeneratePdf: (PdfExportConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialTeam = remember(targetLobbies, settings.defaultTeamName) {
        targetLobbies.firstOrNull()?.teamName?.takeIf { it.isNotBlank() }
            ?: settings.defaultTeamName.ifBlank { "My Squad" }
    }
    var config by remember {
        mutableStateOf(
            PdfExportConfig(
                scope = initialScope,
                reportTitle = "",
                footerText = "",
                teamNameOverride = initialTeam,
                includeLogo = false,
                includeDeltas = false,
                includeLobbyMetadata = false,
                includePodiumFinancials = false,
                includeSummary = true,
                includeGraphs = true,
                includeMatchTables = true,
                screenshotLayout = ScreenshotLayoutMode.NONE,
                pageSize = PdfPageSize.A4,
                orientation = PdfOrientation.PORTRAIT,
                density = PdfDensity.COMPACT
            )
        )
    }

    val stats = remember(targetLobbies, settings.scoring) {
        ScoringAndAnalytics.computePeriodStats(scopeLabel, targetLobbies, settings.scoring)
    }
    val allMatches = remember(targetLobbies) {
        targetLobbies.sortedBy { it.dateIso }.flatMap { l -> l.matches.sortedBy { it.matchNumber } }
    }
    val displayTeam = config.teamNameOverride.orEmpty().trim().ifBlank { "My Squad" }

    val previewBg = if (config.darkTheme) Color(0xFF0F1316) else Color(0xFFFFFFFF)
    val previewCard = if (config.darkTheme) Color(0xFF171D22) else Color(0xFFF6F8F9)
    val previewFg = if (config.darkTheme) Color(0xFFF1F5F9) else Color(0xFF111827)
    val previewMuted = previewFg.copy(alpha = 0.56f)
    val accent = Color(config.accentColorHex)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "PDF Export Studio",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Minimal Live Preview — strictly 1 team name, zero branding, simple line/point graph, concise results
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = previewBg,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Single team name only — no logo, no subtitles, no headers/footers
                    Text(
                        text = displayTeam,
                        color = previewFg,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Key results strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ConciseStatTile("POINTS", "${stats.totalPoints}", accent, previewCard, previewMuted, Modifier.weight(1f))
                        ConciseStatTile("KILLS", "${stats.totalKills}", previewFg, previewCard, previewMuted, Modifier.weight(1f))
                        ConciseStatTile("BOOYAH", "${stats.booyahCount}", Color(0xFFD97706), previewCard, previewMuted, Modifier.weight(1f))
                        ConciseStatTile(
                            "AVG RANK",
                            if (stats.matchCount > 0) "#${"%.1f".format(Locale.ENGLISH, stats.avgRank)}" else "—",
                            previewFg,
                            previewCard,
                            previewMuted,
                            Modifier.weight(1f)
                        )
                    }

                    // Simple Point / Line Graph
                    if (config.includeGraphs && allMatches.isNotEmpty()) {
                        val chartPoints = allMatches.takeLast(12).map { it.totalPoints }
                        val maxVal = (chartPoints.maxOrNull() ?: 10).coerceAtLeast(10).toFloat()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(previewCard)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            ) {
                                val padX = 10.dp.toPx()
                                val padY = 8.dp.toPx()
                                val w = (size.width - padX * 2f).coerceAtLeast(1f)
                                val h = (size.height - padY * 2f).coerceAtLeast(1f)
                                val gridColor = previewMuted.copy(alpha = 0.22f)
                                drawLine(gridColor, Offset(padX, padY), Offset(size.width - padX, padY), strokeWidth = 1f)
                                drawLine(gridColor, Offset(padX, padY + h / 2f), Offset(size.width - padX, padY + h / 2f), strokeWidth = 1f)
                                drawLine(gridColor, Offset(padX, size.height - padY), Offset(size.width - padX, size.height - padY), strokeWidth = 1f)

                                val stepX = if (chartPoints.size <= 1) 0f else w / (chartPoints.size - 1)
                                val coords = chartPoints.mapIndexed { idx, v ->
                                    val x = if (chartPoints.size == 1) size.width / 2f else padX + idx * stepX
                                    val y = size.height - padY - (v / maxVal) * h
                                    Offset(x, y)
                                }
                                if (coords.size > 1) {
                                    val path = Path().apply {
                                        moveTo(coords.first().x, coords.first().y)
                                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                                    }
                                    drawPath(
                                        path = path,
                                        color = accent,
                                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                                coords.forEach { pt ->
                                    drawCircle(color = previewBg, radius = 4.2.dp.toPx(), center = pt)
                                    drawCircle(color = accent, radius = 2.9.dp.toPx(), center = pt)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                allMatches.takeLast(12).forEach { m ->
                                    Text(
                                        "M${m.matchNumber}",
                                        color = previewMuted,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Concise Match-by-Match Breakdown Preview
                    if (allMatches.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text("M#", color = previewMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.6f))
                                Text("MAP", color = previewMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.6f))
                                Text("RANK", color = previewMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                Text("KILLS", color = previewMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(0.8f))
                                Text("PTS", color = previewMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                            }
                            HorizontalDivider(color = previewMuted.copy(alpha = 0.2f), thickness = 0.6.dp)
                            allMatches.take(6).forEach { m ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("M${m.matchNumber}", color = previewFg, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.6f))
                                    Text(m.mapName, color = previewFg, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.6f))
                                    Text(
                                        if (m.rank == 1) "#1 ★" else "#${m.rank}",
                                        color = if (m.rank == 1) Color(0xFFD97706) else previewFg,
                                        fontSize = 9.sp,
                                        fontWeight = if (m.rank == 1) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("${m.kills}", color = previewFg, fontSize = 9.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(0.8f))
                                    Text("${m.totalPoints}", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                                }
                            }
                            if (allMatches.size > 6) {
                                Text(
                                    "+${allMatches.size - 6} more matches in PDF",
                                    color = previewMuted,
                                    fontSize = 8.sp
                                )
                            }
                        }
                    }
                }
            }

            // Minimal Controls — Single Team Name + Graph + Theme + Accent + Optional Screenshots
            OutlinedTextField(
                value = config.teamNameOverride ?: "",
                onValueChange = { config = config.copy(teamNameOverride = it) },
                label = { Text("Team Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pdf_team_name_input")
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Point / Line Graph", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = config.includeGraphs,
                            onCheckedChange = { config = config.copy(includeGraphs = it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Dark Background", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = config.darkTheme,
                            onCheckedChange = { config = config.copy(darkTheme = it) }
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Accent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MinimalAccentColors.forEach { hex ->
                            val selected = config.accentColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { config = config.copy(accentColorHex = hex) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Match Screenshots", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                ScreenshotLayoutMode.NONE to "None",
                                ScreenshotLayoutMode.GRID_2 to "2-Col Grid",
                                ScreenshotLayoutMode.THUMBNAIL to "Thumbs"
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = config.screenshotLayout == mode,
                                    onClick = { config = config.copy(screenshotLayout = mode) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Button(
                onClick = { onGeneratePdf(config.copy(teamNameOverride = displayTeam)) },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("pdf_studio_generate_button"),
                shape = RoundedCornerShape(27.dp)
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export PDF", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ConciseStatTile(
    label: String,
    value: String,
    valueColor: Color,
    bg: Color,
    muted: Color,
    modifier: Modifier = Modifier
) {
    Surface(shape = RoundedCornerShape(10.dp), color = bg, modifier = modifier) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value, color = valueColor, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(label, color = muted, fontSize = 6.8.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
