package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.PdfScope
import com.example.data.RankBucketStat
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.ui.components.AnimatedDecimalCounter
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.DeltaPillBadge
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.FluidRevealCard
import com.example.ui.components.InteractiveTrendLineChart
import com.example.ui.components.KpiMiniCard
import com.example.ui.components.MapBreakdownCard
import com.example.ui.components.PerformanceRingGauge
import com.example.ui.components.RankDistributionChart
import com.example.ui.components.StackedPointsBarChart
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumEmeraldBonus
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private enum class AnalyticsWindow(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    lobbies: List<ScrimLobby>,
    settings: AppSettings,
    onOpenLobby: (String) -> Unit,
    onExportPdf: (PdfScope, List<ScrimLobby>, String) -> Unit,
    onExportExcel: (List<ScrimLobby>, String) -> Unit,
    contentPadding: PaddingValues = PaddingValues()
) {
    var windowMode by remember { mutableStateOf(AnalyticsWindow.DAILY) }
    var anchorDate by remember { mutableStateOf(LocalDate.now()) }
    var selectedMapFilter by remember { mutableStateOf<String?>(null) }
    var selectedTeamFilter by remember { mutableStateOf<String?>(null) }
    var selectedRankBucket by remember { mutableStateOf<RankBucketStat?>(null) }
    var showFormulaDialog by remember { mutableStateOf(false) }

    val availableTeams = remember(lobbies) { lobbies.map { it.teamName }.distinct().sorted() }
    val availableMaps = remember(lobbies) { lobbies.flatMap { it.matches }.map { it.mapName }.distinct().sorted() }

    val (curRange, prevRange, periodLabel) = remember(windowMode, anchorDate) {
        when (windowMode) {
            AnalyticsWindow.DAILY -> {
                Triple(anchorDate..anchorDate, anchorDate.minusDays(1)..anchorDate.minusDays(1), ScoringAndAnalytics.formatShortDate(anchorDate.toString()))
            }
            AnalyticsWindow.WEEKLY -> {
                val start = anchorDate.with(DayOfWeek.MONDAY)
                val end = start.plusDays(6)
                val pStart = start.minusWeeks(1)
                val pEnd = pStart.plusDays(6)
                Triple(start..end, pStart..pEnd, "${start.dayOfMonth} ${start.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} – ${end.dayOfMonth} ${end.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}")
            }
            AnalyticsWindow.MONTHLY -> {
                val ym = YearMonth.from(anchorDate)
                val pYm = ym.minusMonths(1)
                Triple(ym.atDay(1)..ym.atEndOfMonth(), pYm.atDay(1)..pYm.atEndOfMonth(), "${ym.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${ym.year}")
            }
        }
    }

    fun filterLobbies(range: ClosedRange<LocalDate>): List<ScrimLobby> {
        return lobbies.filter { lobby ->
            val d = runCatching { LocalDate.parse(lobby.dateIso) }.getOrNull() ?: return@filter false
            d in range && (selectedTeamFilter == null || lobby.teamName == selectedTeamFilter)
        }.map { lobby ->
            if (selectedMapFilter == null) lobby
            else lobby.copy(matches = lobby.matches.filter { it.mapName == selectedMapFilter })
        }.filter { it.matches.isNotEmpty() || selectedMapFilter == null }
    }

    val currentLobbies = remember(lobbies, curRange, selectedMapFilter, selectedTeamFilter) { filterLobbies(curRange) }
    val previousLobbies = remember(lobbies, prevRange, selectedMapFilter, selectedTeamFilter) { filterLobbies(prevRange) }
    val curStats = remember(currentLobbies, settings.scoring, periodLabel) {
        ScoringAndAnalytics.computePeriodStats(periodLabel, currentLobbies, settings.scoring)
    }
    val prevStats = remember(previousLobbies, settings.scoring) {
        ScoringAndAnalytics.computePeriodStats("Prev", previousLobbies, settings.scoring)
    }
    val delta = remember(curStats, prevStats) { ScoringAndAnalytics.computeDelta(curStats, prevStats) }
    val matchPairs = remember(currentLobbies) {
        currentLobbies.sortedBy { it.dateIso }
            .flatMap { lobby -> lobby.matches.sortedBy { it.matchNumber }.map { lobby to it } }
    }
    val mapStats = remember(currentLobbies) { ScoringAndAnalytics.computeMapStats(currentLobbies) }
    val rankBuckets = remember(currentLobbies) { ScoringAndAnalytics.computeRankDistribution(currentLobbies) }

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
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Analytics", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Free Fire Performance Intelligence",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (currentLobbies.isNotEmpty()) {
                    Row {
                        IconButton(
                            onClick = { onExportExcel(currentLobbies, periodLabel) },
                            modifier = Modifier.testTag("analytics_export_excel_button")
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = "Export Excel (.xlsx)")
                        }
                        IconButton(
                            onClick = {
                                val scope = when (windowMode) {
                                    AnalyticsWindow.DAILY -> PdfScope.DAY
                                    AnalyticsWindow.WEEKLY -> PdfScope.WEEK
                                    AnalyticsWindow.MONTHLY -> PdfScope.MONTH
                                }
                                onExportPdf(scope, currentLobbies, periodLabel)
                            },
                            modifier = Modifier.testTag("analytics_export_pdf_button")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export Analytics PDF")
                        }
                    }
                }
            }
        }

        // Timeframe Toggle + Date Stepper
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AnalyticsWindow.entries.forEachIndexed { idx, w ->
                            SegmentedButton(
                                selected = windowMode == w,
                                onClick = { windowMode = w },
                                shape = SegmentedButtonDefaults.itemShape(idx, AnalyticsWindow.entries.size),
                                modifier = Modifier.testTag("analytics_window_${w.name.lowercase()}")
                            ) { Text(w.label) }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            anchorDate = when (windowMode) {
                                AnalyticsWindow.DAILY -> anchorDate.minusDays(1)
                                AnalyticsWindow.WEEKLY -> anchorDate.minusWeeks(1)
                                AnalyticsWindow.MONTHLY -> anchorDate.minusMonths(1)
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous period")
                        }
                        Text(periodLabel, style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = {
                            anchorDate = when (windowMode) {
                                AnalyticsWindow.DAILY -> anchorDate.plusDays(1)
                                AnalyticsWindow.WEEKLY -> anchorDate.plusWeeks(1)
                                AnalyticsWindow.MONTHLY -> anchorDate.plusMonths(1)
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next period")
                        }
                    }
                }
            }
        }

        // Filter Chips (Team Name & Map)
        if (availableTeams.size > 1 || availableMaps.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (availableTeams.size > 1) {
                        availableTeams.forEach { team ->
                            FilterChip(
                                selected = selectedTeamFilter == team,
                                onClick = { selectedTeamFilter = if (selectedTeamFilter == team) null else team },
                                label = { Text(team) }
                            )
                        }
                    }
                    availableMaps.forEach { map ->
                        FilterChip(
                            selected = selectedMapFilter == map,
                            onClick = { selectedMapFilter = if (selectedMapFilter == map) null else map },
                            label = { Text(map) }
                        )
                    }
                }
            }
        }

        if (matchPairs.isEmpty()) {
            item {
                EmptyVaultState(
                    icon = Icons.Rounded.Analytics,
                    title = "No analytics for this period",
                    subtitle = "Log Free Fire matches to unlock scrubbable trend graphs, rank distributions, map breakdowns, and period deltas."
                )
            }
        } else {
            // Dual Scoring Hero Card with Animated Circular Index Gauge
            item {
                FluidRevealCard(index = 0) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("CUMULATIVE SCORE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    AnimatedIntCounter(
                                        value = curStats.totalPoints,
                                        suffix = " pts",
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.displaySmall
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "Logical Index Formula",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        IconButton(
                                            onClick = { showFormulaDialog = true },
                                            modifier = Modifier.testTag("analytics_formula_info_button")
                                        ) {
                                            Icon(Icons.Rounded.Info, contentDescription = "Score formula info", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                PerformanceRingGauge(
                                    score = curStats.logicalPerformanceScore,
                                    accentColor = MaterialTheme.colorScheme.secondary,
                                    size = 92.dp
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "VS PREVIOUS PERIOD",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DeltaPillBadge("Pts", delta.totalPoints, decimals = 0)
                                    DeltaPillBadge("Avg/M", delta.avgPointsPerMatch)
                                    DeltaPillBadge("Kills/M", delta.avgKillsPerMatch)
                                    DeltaPillBadge("Rank", delta.avgRank)
                                    DeltaPillBadge("Booyah", delta.booyahRate, suffix = "%")
                                    DeltaPillBadge("Top-3", delta.podiumRate, suffix = "%")
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                KpiMiniCard("Scrims Played", "${curStats.lobbyCount}", Modifier.weight(1f))
                                KpiMiniCard("Matches", "${curStats.matchCount}", Modifier.weight(1f))
                                KpiMiniCard("Kills", "${curStats.totalKills}", Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                KpiMiniCard("Avg Rank", "#${"%.1f".format(Locale.ENGLISH, curStats.avgRank)}", Modifier.weight(1f))
                                KpiMiniCard("Booyah %", "${"%.0f".format(Locale.ENGLISH, curStats.booyahRate)}%", Modifier.weight(1f), icon = Icons.Rounded.EmojiEvents, accent = PodiumGold)
                                KpiMiniCard("Booyahs", "${curStats.booyahCount}", Modifier.weight(1f), accent = PodiumGold)
                            }
                        }
                    }
                }
            }

            // 1. Trend Line / Area Chart
            item { InteractiveTrendLineChart(matchPoints = matchPairs) }

            // 2. Stacked Bar Chart (Placement vs Kill)
            item { StackedPointsBarChart(matchPoints = matchPairs) }

            // 3. Rank Distribution Bar Chart
            item {
                RankDistributionChart(
                    buckets = rankBuckets,
                    selectedLabel = selectedRankBucket?.label,
                    onSelectBucket = { bucket ->
                        selectedRankBucket = if (selectedRankBucket?.label == bucket.label) null else bucket
                    }
                )
            }

            // Matching games drawer when user taps a rank bar
            selectedRankBucket?.takeIf { it.matches.isNotEmpty() }?.let { bucket ->
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Matches finishing ${bucket.label} (${bucket.count})", style = MaterialTheme.typography.titleSmall)
                            bucket.matches.take(8).forEach { (lobby, m) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${lobby.displayRecordName} • M${m.matchNumber} ${m.mapName} (${m.kills}K)",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { onOpenLobby(lobby.id) }) {
                                        Text("${m.totalPoints} pts")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Map-Wise Performance Breakdown
            item {
                MapBreakdownCard(
                    mapStats = mapStats,
                    selectedMap = selectedMapFilter,
                    onSelectMap = { map ->
                        selectedMapFilter = if (selectedMapFilter == map) null else map
                    }
                )
            }

            // 5. Podium & Prize Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Podium & Prize Summary", style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KpiMiniCard("#1 Gold", "${curStats.lobbyTop1Count}", Modifier.weight(1f), accent = PodiumGold)
                            KpiMiniCard("#2 Silver", "${curStats.lobbyTop2Count}", Modifier.weight(1f), accent = PodiumSilver)
                            KpiMiniCard("#3 Bronze", "${curStats.lobbyTop3Count}", Modifier.weight(1f), accent = PodiumBronze)
                            KpiMiniCard("#4 Bonus", "${curStats.lobbyTop4PrizeCount}", Modifier.weight(1f), accent = PodiumEmeraldBonus)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KpiMiniCard("Entry Fees", ScoringAndAnalytics.formatCurrency(curStats.totalEntryFees), Modifier.weight(1f))
                            KpiMiniCard("Prize Won", ScoringAndAnalytics.formatCurrency(curStats.totalPrizeWon), Modifier.weight(1f))
                            KpiMiniCard("Net Profit", ScoringAndAnalytics.formatCurrency(curStats.netProfit), Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showFormulaDialog) {
        AlertDialog(
            onDismissRequest = { showFormulaDialog = false },
            title = { Text("Logical Performance Index (0–100)") },
            text = {
                Text(
                    "Balanced Free Fire consistency metric combining three weighted pillars:\n\n" +
                        "• 50% Avg Total Pts/Match vs. benchmark (${settings.scoring.logicalBenchmarkPtsPerMatch.toInt()} pts = 100%)\n" +
                        "• 30% Placement Consistency (avg placement pts / ${settings.scoring.placementPointsForRank(1)})\n" +
                        "• 20% Top-3 / Prize-Podium Finish Rate\n\n" +
                        "Adjust the benchmark anytime in Settings → Scoring Table."
                )
            },
            confirmButton = {
                TextButton(onClick = { showFormulaDialog = false }) { Text("Got it") }
            }
        )
    }
}
