package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.PdfScope
import com.example.data.PeriodStats
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.ui.components.DeltaPillBadge
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.KpiMiniCard
import java.util.Locale

@Composable
fun VaultFoldersScreen(
    lobbies: List<ScrimLobby>,
    settings: AppSettings,
    onOpenLobby: (String) -> Unit,
    onAddLobbyOnDate: (String) -> Unit,
    onExportPdfScope: (PdfScope, List<ScrimLobby>, String) -> Unit,
    onExportCsvScope: (List<ScrimLobby>, String) -> Unit,
    onExportExcelScope: (List<ScrimLobby>, String) -> Unit,
    contentPadding: PaddingValues = PaddingValues()
) {
    val tree = remember(lobbies, settings.scoring) {
        ScoringAndAnalytics.buildVaultTree(lobbies, settings.scoring)
    }

    var selectedMonthKey by remember { mutableStateOf<String?>(null) }
    var selectedWeekIndex by remember { mutableStateOf<Int?>(null) }
    var selectedDayIso by remember { mutableStateOf<String?>(null) }

    val selectedMonth = tree.firstOrNull { it.key == selectedMonthKey }
    val selectedWeek = selectedMonth?.weeks?.firstOrNull { it.weekIndex == selectedWeekIndex }
    val selectedDay = selectedWeek?.days?.firstOrNull { it.dateIso == selectedDayIso }

    BackHandler(enabled = selectedMonth != null) {
        when {
            selectedDay != null -> selectedDayIso = null
            selectedWeek != null -> selectedWeekIndex = null
            selectedMonth != null -> selectedMonthKey = null
        }
    }

    val currentLobbies = when {
        selectedDay != null -> selectedDay.lobbies
        selectedWeek != null -> selectedWeek.days.flatMap { it.lobbies }
        selectedMonth != null -> selectedMonth.weeks.flatMap { w -> w.days.flatMap { it.lobbies } }
        else -> lobbies
    }
    val currentLabel = when {
        selectedDay != null -> ScoringAndAnalytics.formatShortDate(selectedDay.dateIso)
        selectedWeek != null -> "${selectedMonth?.label} • ${selectedWeek.label}"
        selectedMonth != null -> selectedMonth.label
        else -> "ScrimVault_FF"
    }
    val currentScope = when {
        selectedDay != null -> PdfScope.DAY
        selectedWeek != null -> PdfScope.WEEK
        selectedMonth != null -> PdfScope.MONTH
        else -> PdfScope.CUSTOM
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Export Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Vault Explorer", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Documents/ScrimVault_FF",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (currentLobbies.isNotEmpty()) {
                    IconButton(
                        onClick = { onExportExcelScope(currentLobbies, currentLabel) },
                        modifier = Modifier.testTag("vault_export_excel_button")
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = "Export Excel (.xlsx)")
                    }
                    IconButton(
                        onClick = { onExportCsvScope(currentLobbies, currentLabel) },
                        modifier = Modifier.testTag("vault_export_csv_button")
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = "Export CSV")
                    }
                    IconButton(
                        onClick = { onExportPdfScope(currentScope, currentLobbies, currentLabel) },
                        modifier = Modifier.testTag("vault_export_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export PDF Report")
                    }
                }
            }
        }

        // Breadcrumb chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = {
                        selectedMonthKey = null
                        selectedWeekIndex = null
                        selectedDayIso = null
                    },
                    label = { Text("Vault") },
                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                if (selectedMonth != null) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    AssistChip(
                        onClick = {
                            selectedWeekIndex = null
                            selectedDayIso = null
                        },
                        label = { Text(selectedMonth.label) }
                    )
                }
                if (selectedWeek != null) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    AssistChip(
                        onClick = { selectedDayIso = null },
                        label = { Text(selectedWeek.label) }
                    )
                }
                if (selectedDay != null) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    AssistChip(
                        onClick = {},
                        label = { Text(ScoringAndAnalytics.formatShortDate(selectedDay.dateIso)) }
                    )
                }
            }
        }

        // Level roll-up KPI strip
        if (currentLobbies.isNotEmpty()) {
            val rollStats = ScoringAndAnalytics.computePeriodStats(currentLabel, currentLobbies, settings.scoring)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMiniCard("Points", "${rollStats.totalPoints}", Modifier.weight(1f))
                        KpiMiniCard("Kills", "${rollStats.totalKills}", Modifier.weight(1f))
                        KpiMiniCard("Index", "${"%.1f".format(Locale.ENGLISH, rollStats.logicalPerformanceScore)}", Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMiniCard("Booyahs", "${rollStats.booyahCount}", Modifier.weight(1f))
                        KpiMiniCard("Podiums", "${rollStats.lobbyTop1Count + rollStats.lobbyTop2Count + rollStats.lobbyTop3Count}", Modifier.weight(1f))
                        KpiMiniCard("Prize", ScoringAndAnalytics.formatCurrency(rollStats.totalPrizeWon), Modifier.weight(1f))
                    }
                }
            }
        }

        if (tree.isEmpty()) {
            item {
                EmptyVaultState(
                    icon = Icons.Rounded.Folder,
                    title = "Vault is empty",
                    subtitle = "Once you create a scrim lobby, ScrimVault FF automatically organizes it into Year / Month / Week / Day folders.",
                    actionLabel = "+ Create First Lobby",
                    onAction = { onAddLobbyOnDate(java.time.LocalDate.now().toString()) }
                )
            }
        } else when {
            // Month folders
            selectedMonth == null -> {
                items(tree, key = { it.key }) { month ->
                    FolderRollupCard(
                        title = month.label,
                        subtitle = "${month.weeks.size} weeks • ${month.stats.lobbyCount} lobbies • ${month.stats.matchCount} matches",
                        stats = month.stats,
                        onClick = { selectedMonthKey = month.key }
                    )
                }
            }
            // Week folders
            selectedWeek == null -> {
                items(selectedMonth.weeks, key = { it.weekIndex }) { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FolderRollupCard(
                            title = week.label,
                            subtitle = "${week.days.size} days • ${week.stats.lobbyCount} lobbies • ${week.stats.matchCount} matches",
                            stats = week.stats,
                            onClick = { selectedWeekIndex = week.weekIndex }
                        )
                        week.previousWeekDelta?.let { d ->
                            Row(
                                modifier = Modifier.padding(start = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DeltaPillBadge("Pts", d.totalPoints, decimals = 0)
                                DeltaPillBadge("Avg/M", d.avgPointsPerMatch)
                                DeltaPillBadge("Idx", d.logicalScore)
                            }
                        }
                    }
                }
            }
            // Day folders
            selectedDay == null -> {
                items(selectedWeek.days, key = { it.dateIso }) { day ->
                    FolderRollupCard(
                        title = ScoringAndAnalytics.formatFullDate(day.dateIso),
                        subtitle = "${day.lobbies.size} lobbies • ${day.stats.matchCount} matches • ${day.stats.totalKills} kills",
                        stats = day.stats,
                        onClick = { selectedDayIso = day.dateIso }
                    )
                }
            }
            // Lobbies inside Day Folder
            else -> {
                item {
                    FilledTonalButton(
                        onClick = { onAddLobbyOnDate(selectedDay.dateIso) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Another Lobby on ${ScoringAndAnalytics.formatShortDate(selectedDay.dateIso)}")
                    }
                }
                items(selectedDay.lobbies, key = { it.id }) { lobby ->
                    LobbySummaryCard(
                        lobby = lobby,
                        onClick = { onOpenLobby(lobby.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderRollupCard(
    title: String,
    subtitle: String,
    stats: PeriodStats,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Avg #${"%.1f".format(Locale.ENGLISH, stats.avgRank)} • ${stats.booyahCount} Booyah • ${ScoringAndAnalytics.formatCurrency(stats.totalPrizeWon)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "${stats.totalPoints}",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text("pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
