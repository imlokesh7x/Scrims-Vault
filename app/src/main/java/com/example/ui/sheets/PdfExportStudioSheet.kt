package com.example.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.FfScrimLogLogo
import java.util.Locale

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
    var config by remember {
        mutableStateOf(
            PdfExportConfig(
                scope = initialScope,
                reportTitle = "FF Scrim Log • $scopeLabel",
                footerText = "Generated offline by FF Scrim Log • Competitive Free Fire Esports",
                teamNameOverride = targetLobbies.firstOrNull()?.teamName ?: settings.defaultTeamName
            )
        )
    }
    val stats = remember(targetLobbies, settings.scoring) {
        ScoringAndAnalytics.computePeriodStats(scopeLabel, targetLobbies, settings.scoring)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Studio Header with Brand Logo
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FfScrimLogLogo(size = 40.dp, cornerRadius = 12.dp, showGlowRing = true)
                Column {
                    Text("PDF Export Studio", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold))
                    Text(
                        "${targetLobbies.size} lobbies • ${stats.matchCount} matches ready to export",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Executive Miniature Live Page Preview
            val previewBg = if (config.darkTheme) Color(0xFF13110F) else Color(0xFFFCFBF9)
            val previewCard = if (config.darkTheme) Color(0xFF1E1B18) else Color.White
            val previewFg = if (config.darkTheme) Color(0xFFF5F0EB) else Color(0xFF1B1917)
            val previewMuted = previewFg.copy(alpha = 0.58f)
            val accent = Color(config.accentColorHex)

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = previewBg,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Miniature Header
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = previewCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, previewFg.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(Modifier.size(width = 4.dp, height = 30.dp).clip(RoundedCornerShape(2.dp)).background(accent))
                            if (config.includeLogo) {
                                FfScrimLogLogo(size = 28.dp, cornerRadius = 8.dp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    config.reportTitle.ifBlank { "FF Scrim Log Report" },
                                    color = previewFg,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    "${config.teamNameOverride.orEmpty().ifBlank { "Free Fire Squad" }} • $scopeLabel",
                                    color = previewMuted,
                                    fontSize = 8.5.sp,
                                    maxLines = 1
                                )
                            }
                            Surface(color = accent.copy(alpha = 0.18f), shape = RoundedCornerShape(50)) {
                                Text(
                                    "IDX ${"%.0f".format(Locale.ENGLISH, stats.logicalPerformanceScore)}",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    color = accent,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    // Miniature KPI Cards Row
                    if (config.includeSummary) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PreviewKpiTile("TOTAL PTS", "${stats.totalPoints}", accent, previewCard, previewFg, Modifier.weight(1f))
                            PreviewKpiTile("KILLS", "${stats.totalKills}", Color(0xFF00897B), previewCard, previewFg, Modifier.weight(1f))
                            PreviewKpiTile("BOOYAH", "${stats.booyahCount}", Color(0xFFF59E0B), previewCard, previewFg, Modifier.weight(1f))
                            PreviewKpiTile("AVG RANK", "#${"%.1f".format(Locale.ENGLISH, stats.avgRank)}", previewFg, previewCard, previewFg, Modifier.weight(1f))
                        }
                    }

                    // Miniature Dual Chart Preview
                    if (config.includeGraphs) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = previewCard,
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    listOf(0.4f, 0.72f, 0.55f, 0.95f, 0.65f, 0.85f).forEach { h ->
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .height((26 * h).dp)
                                                .background(accent.copy(alpha = 0.88f), RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = previewCard,
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    listOf(0.55f, 0.4f, 0.8f, 0.6f, 0.9f, 0.7f).forEach { h ->
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Bottom) {
                                            Box(Modifier.fillMaxWidth().height((13 * h).dp).background(Color(0xFF00897B), RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)))
                                            Box(Modifier.fillMaxWidth().height((12 * h).dp).background(accent))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Miniature Match Table Rows
                    if (config.includeMatchTables) {
                        Surface(shape = RoundedCornerShape(10.dp), color = previewCard, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("MATCH", color = previewMuted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                    Text("MAP", color = previewMuted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                    Text("RANK", color = previewMuted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                    Text("KILLS", color = previewMuted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                    Text("PTS", color = previewMuted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("M1", color = previewFg, fontSize = 7.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Bermuda", color = previewFg, fontSize = 7.5.sp)
                                    Text("#1 ★", color = Color(0xFFF59E0B), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                    Text("8K", color = previewFg, fontSize = 7.5.sp)
                                    Text("20", color = accent, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${config.pageSize.label} • ${config.orientation.label} • ${config.density.label}",
                            color = previewMuted,
                            fontSize = 8.sp
                        )
                        Text(
                            "Shots: ${config.screenshotLayout.label}",
                            color = previewMuted,
                            fontSize = 8.sp
                        )
                    }
                }
            }

            // Section 1: Branding
            StudioGroupCard(title = "Branding & Header", icon = Icons.Rounded.Description) {
                OutlinedTextField(
                    value = config.reportTitle,
                    onValueChange = { config = config.copy(reportTitle = it) },
                    label = { Text("Report Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = config.teamNameOverride ?: "",
                    onValueChange = { config = config.copy(teamNameOverride = it) },
                    label = { Text("Team Name Header") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = config.footerText,
                    onValueChange = { config = config.copy(footerText = it) },
                    label = { Text("Footer Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Section 2: Theme & Accent
            StudioGroupCard(title = "Theme & Accent Color", icon = Icons.Rounded.Palette) {
                StudioSwitchRow(Icons.Rounded.AutoAwesome, "Dark Theme PDF", config.darkTheme) {
                    config = config.copy(darkTheme = it)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        0xFFE65100L to "Amber",
                        0xFF00796BL to "Teal",
                        0xFF0277BDL to "Ocean",
                        0xFF5E35B1L to "Iris",
                        0xFFC62828L to "Crimson"
                    ).forEach { (hex, name) ->
                        FilterChip(
                            selected = config.accentColorHex == hex,
                            onClick = { config = config.copy(accentColorHex = hex) },
                            label = { Text(name) },
                            leadingIcon = { Box(Modifier.size(11.dp).clip(CircleShape).background(Color(hex))) }
                        )
                    }
                }
            }

            // Section 3: Included Sections
            StudioGroupCard(title = "Report Sections", icon = Icons.Rounded.Dashboard) {
                StudioSwitchRow(Icons.Rounded.AutoAwesome, "FF Scrim Log / Team Logo", config.includeLogo) { config = config.copy(includeLogo = it) }
                StudioSwitchRow(Icons.Rounded.Dashboard, "Executive KPI Cards", config.includeSummary) { config = config.copy(includeSummary = it) }
                StudioSwitchRow(Icons.Rounded.BarChart, "Charts & Map Breakdown", config.includeGraphs) { config = config.copy(includeGraphs = it) }
                StudioSwitchRow(Icons.Rounded.TableRows, "Match-by-Match Tables", config.includeMatchTables) { config = config.copy(includeMatchTables = it) }
                StudioSwitchRow(Icons.Rounded.EmojiEvents, "Podium & Prize Financials", config.includePodiumFinancials) { config = config.copy(includePodiumFinancials = it) }
                StudioSwitchRow(Icons.Rounded.Description, "Lobby Metadata Strip", config.includeLobbyMetadata) { config = config.copy(includeLobbyMetadata = it) }
            }

            // Section 4: Screenshots & Page Setup
            StudioGroupCard(title = "Screenshots & Page Layout", icon = Icons.Rounded.Image) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ScreenshotLayoutMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.screenshotLayout == mode,
                            onClick = { config = config.copy(screenshotLayout = mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PdfPageSize.entries.forEachIndexed { i, p ->
                        SegmentedButton(
                            selected = config.pageSize == p,
                            onClick = { config = config.copy(pageSize = p) },
                            shape = SegmentedButtonDefaults.itemShape(i, PdfPageSize.entries.size)
                        ) { Text(p.label) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        PdfOrientation.entries.forEachIndexed { i, o ->
                            SegmentedButton(
                                selected = config.orientation == o,
                                onClick = { config = config.copy(orientation = o) },
                                shape = SegmentedButtonDefaults.itemShape(i, PdfOrientation.entries.size)
                            ) { Text(o.label, fontSize = 11.sp) }
                        }
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        PdfDensity.entries.forEachIndexed { i, d ->
                            SegmentedButton(
                                selected = config.density == d,
                                onClick = { config = config.copy(density = d) },
                                shape = SegmentedButtonDefaults.itemShape(i, PdfDensity.entries.size)
                            ) { Text(d.label, fontSize = 11.sp) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Button(
                onClick = { onGeneratePdf(config) },
                modifier = Modifier.fillMaxWidth().height(56.dp).testTag("pdf_studio_generate_button"),
                shape = RoundedCornerShape(28.dp)
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate & Share PDF", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StudioGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
            content()
        }
    }
}

@Composable
private fun StudioSwitchRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PreviewKpiTile(
    label: String,
    value: String,
    accent: Color,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = fg.copy(alpha = 0.55f), fontSize = 6.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(value, color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}
