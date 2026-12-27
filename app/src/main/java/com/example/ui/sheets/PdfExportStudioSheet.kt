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
import androidx.compose.material.icons.rounded.PictureAsPdf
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
                reportTitle = "ScrimVault FF • $scopeLabel",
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("PDF Export Studio", style = MaterialTheme.typography.headlineSmall)

            // Live Miniature Page Preview
            val previewBg = if (config.darkTheme) Color(0xFF141210) else Color.White
            val previewFg = if (config.darkTheme) Color(0xFFF5F0EB) else Color(0xFF1C1814)
            val accent = Color(config.accentColorHex)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(previewBg)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(width = 4.dp, height = 24.dp).background(accent, RoundedCornerShape(2.dp)))
                        Column {
                            Text(config.reportTitle, color = previewFg, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(
                                "${config.teamNameOverride.orEmpty().ifBlank { "Free Fire Squad" }} • $scopeLabel",
                                color = previewFg.copy(alpha = 0.65f),
                                fontSize = 9.sp
                            )
                        }
                    }
                    if (config.includeSummary) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PreviewMiniPill("${stats.totalPoints} PTS", accent)
                            PreviewMiniPill("${stats.totalKills}K", previewFg.copy(alpha = 0.14f), previewFg)
                            PreviewMiniPill("${stats.booyahCount} Booyah", previewFg.copy(alpha = 0.14f), previewFg)
                        }
                    }
                    if (config.includeGraphs) {
                        Row(modifier = Modifier.fillMaxWidth().height(18.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                            listOf(0.4f, 0.8f, 0.6f, 0.95f, 0.7f, 0.5f, 0.85f).forEach { h ->
                                Box(Modifier.weight(1f).height((18 * h).dp).background(accent.copy(alpha = 0.8f), RoundedCornerShape(2.dp)))
                            }
                        }
                    }
                    Text(
                        "${config.pageSize.label} • ${config.orientation.label} • ${config.screenshotLayout.label} screenshots • ${config.density.label}",
                        color = previewFg.copy(alpha = 0.55f),
                        fontSize = 8.5.sp
                    )
                }
            }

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

            // Accent Color + Light/Dark Print Theme
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Dark Theme PDF", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = config.darkTheme, onCheckedChange = { config = config.copy(darkTheme = it) })
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0xFFE65100L to "Amber", 0xFF00796BL to "Teal", 0xFF1565C0L to "Cobalt", 0xFFC62828L to "Crimson").forEach { (hex, name) ->
                    FilterChip(
                        selected = config.accentColorHex == hex,
                        onClick = { config = config.copy(accentColorHex = hex) },
                        label = { Text(name) },
                        leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(Color(hex))) }
                    )
                }
            }

            // Granular Section Toggles
            Text("Included Sections", style = MaterialTheme.typography.labelLarge)
            PdfSwitch("Team Logo Header", config.includeLogo) { config = config.copy(includeLogo = it) }
            PdfSwitch("Executive Summary KPIs", config.includeSummary) { config = config.copy(includeSummary = it) }
            PdfSwitch("Period-over-Period Deltas", config.includeDeltas) { config = config.copy(includeDeltas = it) }
            PdfSwitch("Analytics Graphs", config.includeGraphs) { config = config.copy(includeGraphs = it) }
            PdfSwitch("Lobby Metadata Header", config.includeLobbyMetadata) { config = config.copy(includeLobbyMetadata = it) }
            PdfSwitch("Match-by-Match Tables", config.includeMatchTables) { config = config.copy(includeMatchTables = it) }
            PdfSwitch("Podium & Prize Financials", config.includePodiumFinancials) { config = config.copy(includePodiumFinancials = it) }

            Text("Screenshot Layout", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ScreenshotLayoutMode.entries.forEach { mode ->
                    FilterChip(
                        selected = config.screenshotLayout == mode,
                        onClick = { config = config.copy(screenshotLayout = mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            // Page Controls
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

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { onGeneratePdf(config) },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("pdf_studio_generate_button"),
                shape = RoundedCornerShape(27.dp)
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate & Share PDF")
            }
        }
    }
}

@Composable
private fun PdfSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PreviewMiniPill(label: String, bg: Color, fg: Color = Color.White) {
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            color = fg,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
