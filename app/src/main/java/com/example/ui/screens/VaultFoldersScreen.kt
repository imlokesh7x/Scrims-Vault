package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.PdfScope
import com.example.data.PeriodStats
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.data.ScrimMatch
import com.example.ui.components.DeltaPillBadge
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.FluidRevealCard
import com.example.ui.components.FullScreenImageLightbox
import com.example.ui.components.KpiMiniCard
import com.example.ui.components.MapChipBadge
import com.example.ui.components.fluidPressScale
import com.example.ui.theme.lobbyAccentPalette
import java.io.File
import java.util.Locale

private val BooyahGold = Color(0xFFFBBF24)
private val BooyahGoldDeep = Color(0xFFB45309)

private enum class VaultBrowseMode(val label: String) {
    FILE_MANAGER("File Manager"),
    SLIDING("Sliding View")
}

@OptIn(ExperimentalMaterial3Api::class)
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

    var browseMode by remember { mutableStateOf(VaultBrowseMode.FILE_MANAGER) }
    var selectedMonthKey by remember { mutableStateOf<String?>(null) }
    var selectedWeekIndex by remember { mutableStateOf<Int?>(null) }
    var selectedDayIso by remember { mutableStateOf<String?>(null) }
    var sliderMonthKey by remember { mutableStateOf<String?>(null) }
    var sliderDayIso by remember { mutableStateOf<String?>(null) }
    var showBooyahLog by remember { mutableStateOf(false) }

    LaunchedEffect(tree) {
        if (tree.isNotEmpty() && tree.none { it.key == sliderMonthKey }) {
            sliderMonthKey = tree.first().key
        }
    }

    val selectedMonth = tree.firstOrNull { it.key == selectedMonthKey }
    val selectedWeek = selectedMonth?.weeks?.firstOrNull { it.weekIndex == selectedWeekIndex }
    val selectedDay = selectedWeek?.days?.firstOrNull { it.dateIso == selectedDayIso }

    val sliderMonth = tree.firstOrNull { it.key == sliderMonthKey } ?: tree.firstOrNull()
    val sliderDays = remember(sliderMonth) {
        sliderMonth?.weeks?.flatMap { it.days }?.sortedByDescending { it.dateIso }.orEmpty()
    }
    LaunchedEffect(sliderMonth?.key, sliderDays) {
        if (sliderDays.isNotEmpty() && sliderDays.none { it.dateIso == sliderDayIso }) {
            sliderDayIso = sliderDays.first().dateIso
        }
    }
    val sliderDay = sliderDays.firstOrNull { it.dateIso == sliderDayIso } ?: sliderDays.firstOrNull()

    BackHandler(enabled = showBooyahLog || (browseMode == VaultBrowseMode.FILE_MANAGER && selectedMonth != null)) {
        when {
            showBooyahLog -> showBooyahLog = false
            selectedDay != null -> selectedDayIso = null
            selectedWeek != null -> selectedWeekIndex = null
            selectedMonth != null -> selectedMonthKey = null
        }
    }

    val currentLobbies = if (browseMode == VaultBrowseMode.SLIDING) {
        sliderDay?.lobbies ?: sliderMonth?.weeks?.flatMap { w -> w.days.flatMap { it.lobbies } } ?: lobbies
    } else {
        when {
            selectedDay != null -> selectedDay.lobbies
            selectedWeek != null -> selectedWeek.days.flatMap { it.lobbies }
            selectedMonth != null -> selectedMonth.weeks.flatMap { w -> w.days.flatMap { it.lobbies } }
            else -> lobbies
        }
    }
    val currentLabel = if (browseMode == VaultBrowseMode.SLIDING) {
        sliderDay?.let { ScoringAndAnalytics.formatShortDate(it.dateIso) } ?: sliderMonth?.label ?: "FF_Scrim_Log"
    } else {
        when {
            selectedDay != null -> ScoringAndAnalytics.formatShortDate(selectedDay.dateIso)
            selectedWeek != null -> "${selectedMonth?.label} • ${selectedWeek.label}"
            selectedMonth != null -> selectedMonth.label
            else -> "FF_Scrim_Log"
        }
    }
    val currentScope = if (browseMode == VaultBrowseMode.SLIDING) {
        if (sliderDay != null) PdfScope.DAY else if (sliderMonth != null) PdfScope.MONTH else PdfScope.CUSTOM
    } else {
        when {
            selectedDay != null -> PdfScope.DAY
            selectedWeek != null -> PdfScope.WEEK
            selectedMonth != null -> PdfScope.MONTH
            else -> PdfScope.CUSTOM
        }
    }

    val booyahMatches = remember(currentLobbies) {
        currentLobbies.flatMap { lobby ->
            lobby.matches.filter { it.rank == 1 }.map { match -> lobby to match }
        }.sortedWith(compareByDescending<Pair<ScrimLobby, ScrimMatch>> { it.first.dateIso }.thenByDescending { it.second.matchNumber })
    }

    AnimatedContent(
        targetState = showBooyahLog,
        transitionSpec = {
            if (targetState) {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 6 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 6 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeOut(tween(180)))
            }
        },
        label = "vault_booyah_transition"
    ) { booyahOpen ->
        if (booyahOpen) {
            BooyahLogSubScreen(
                scopeLabel = currentLabel,
                booyahMatches = booyahMatches,
                onBack = { showBooyahLog = false },
                onOpenLobby = { lobbyId ->
                    showBooyahLog = false
                    onOpenLobby(lobbyId)
                },
                contentPadding = contentPadding
            )
        } else {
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
                            Text("Vault Explorer", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                "Documents/FF_Scrim_Log",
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

                // Dual Layout Switcher: File Manager vs Sliding Month/Date/Lobby
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        VaultBrowseMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = browseMode == mode,
                                onClick = { browseMode = mode },
                                shape = SegmentedButtonDefaults.itemShape(idx, VaultBrowseMode.entries.size),
                                icon = {
                                    SegmentedButtonDefaults.Icon(active = browseMode == mode) {
                                        Icon(
                                            imageVector = if (mode == VaultBrowseMode.FILE_MANAGER) Icons.Rounded.Folder else Icons.Rounded.ViewCarousel,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("vault_mode_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                // Breadcrumb chips (only in File Manager layout)
                if (browseMode == VaultBrowseMode.FILE_MANAGER) {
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
                }

                // Level roll-up KPI strip (Points & Kills unchanged + Upgraded Interactive Gold Booyahs Card)
                if (currentLobbies.isNotEmpty()) {
                    val rollStats = ScoringAndAnalytics.computePeriodStats(currentLabel, currentLobbies, settings.scoring)
                    item {
                        val isDark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.4f }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Existing Points & Kills displays kept cleanly unchanged
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                KpiMiniCard("Points", "${rollStats.totalPoints}", Modifier.weight(1f))
                                KpiMiniCard("Kills", "${rollStats.totalKills}", Modifier.weight(1f))
                                KpiMiniCard("Index", "${"%.1f".format(Locale.ENGLISH, rollStats.logicalPerformanceScore)}", Modifier.weight(1f))
                            }

                            // Redesigned Clickable Gold Booyahs Trophy Banner Card (#FBBF24)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            if (isDark) listOf(Color(0xFF332609), Color(0xFF231A07))
                                            else listOf(Color(0xFFFEF3C7), Color(0xFFFFFBEB))
                                        )
                                    )
                                    .border(1.4.dp, BooyahGold.copy(alpha = if (isDark) 0.55f else 0.75f), RoundedCornerShape(22.dp))
                                    .fluidPressScale { showBooyahLog = true }
                                    .testTag("vault_booyahs_card")
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(BooyahGold.copy(alpha = if (isDark) 0.22f else 0.32f))
                                            .border(1.2.dp, BooyahGold, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = "Booyahs trophy",
                                            tint = if (isDark) BooyahGold else BooyahGoldDeep,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                "Booyahs!",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = if (isDark) Color(0xFFFDE68A) else Color(0xFF78350F)
                                            )
                                            Surface(
                                                color = BooyahGold,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    "${rollStats.booyahCount}",
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = Color(0xFF451A03)
                                                )
                                            }
                                        }
                                        Text(
                                            if (rollStats.booyahCount > 0) "Tap to inspect every #1 win, map & screenshot"
                                            else "Tap to view your #1 victory log as you win",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDark) Color(0xFFFCD34D).copy(alpha = 0.8f) else Color(0xFF92400E)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Open Booyahs log",
                                        tint = if (isDark) BooyahGold else BooyahGoldDeep
                                    )
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                KpiMiniCard("Podiums", "${rollStats.lobbyTop1Count + rollStats.lobbyTop2Count + rollStats.lobbyTop3Count}", Modifier.weight(1f))
                                KpiMiniCard("Avg Rank", "#${"%.1f".format(Locale.ENGLISH, rollStats.avgRank)}", Modifier.weight(1f))
                                KpiMiniCard("Prize", ScoringAndAnalytics.formatCurrency(rollStats.totalPrizeWon, settings.currencySymbol), Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (tree.isEmpty()) {
                    item {
                        EmptyVaultState(
                            icon = Icons.Rounded.Folder,
                            title = "Vault is empty",
                            subtitle = "Once you create a lobby record, FF ScrimLog organizes it automatically in both File Manager folders and Sliding View.",
                            actionLabel = "+ Create First Lobby",
                            onAction = { onAddLobbyOnDate(java.time.LocalDate.now().toString()) }
                        )
                    }
                } else if (browseMode == VaultBrowseMode.SLIDING) {
                    item {
                        Text(
                            "Slide Months",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.size(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(tree, key = { it.key }) { month ->
                                val selected = sliderMonth?.key == month.key
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(18.dp)
                                        )
                                        .clickable { sliderMonthKey = month.key }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            month.label,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            "${month.stats.lobbyCount} Lobbies • ${month.stats.totalPoints} pts",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (sliderDays.isNotEmpty()) {
                        item {
                            Text(
                                "Slide Dates",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.size(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(sliderDays, key = { it.dateIso }) { day ->
                                    val selected = sliderDay?.dateIso == day.dateIso
                                    val dateCode = ScoringAndAnalytics.formatLobbyDateCode(day.dateIso)
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier
                                            .border(
                                                width = if (selected) 1.5.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .clickable { sliderDayIso = day.dateIso }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                dateCode,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                "${day.lobbies.size}L • ${day.stats.totalPoints} pts",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    sliderDay?.let { day ->
                        item {
                            val lobbyPagerState = rememberPagerState(
                                initialPage = 0,
                                pageCount = { day.lobbies.size.coerceAtLeast(1) }
                            )
                            LaunchedEffect(day.dateIso) {
                                lobbyPagerState.scrollToPage(0)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Lobbies • ${ScoringAndAnalytics.formatLobbyDateCode(day.dateIso)} (${day.lobbies.size})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (day.lobbies.size > 1) {
                                        Text(
                                            "Swipe ⇄ ${lobbyPagerState.currentPage + 1}/${day.lobbies.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                HorizontalPager(
                                    state = lobbyPagerState,
                                    pageSpacing = 12.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) { page ->
                                    val lobby = day.lobbies[page]
                                    val pal = lobbyAccentPalette(lobby.lobbyAccentKey, lobby.timeLabel)
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = pal.container,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.4.dp, pal.border, RoundedCornerShape(24.dp))
                                            .fluidPressScale { onOpenLobby(lobby.id) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        lobby.displayRecordName,
                                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                                        color = pal.primary
                                                    )
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(15.dp), tint = pal.primary)
                                                        Text(lobby.teamName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                                    }
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        "${lobby.totalPoints}",
                                                        style = MaterialTheme.typography.headlineMedium.copy(
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = pal.primary
                                                    )
                                                    Text("pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                KpiMiniCard("Matches", "${lobby.matches.size}/${lobby.plannedMatches}", Modifier.weight(1f))
                                                KpiMiniCard("Kills", "${lobby.totalKills}", Modifier.weight(1f))
                                                KpiMiniCard("Booyahs", "${lobby.booyahCount}", Modifier.weight(1f), accent = BooyahGoldDeep)
                                            }
                                        }
                                    }
                                }

                                if (day.lobbies.size > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        repeat(day.lobbies.size) { dotIdx ->
                                            val active = lobbyPagerState.currentPage == dotIdx
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 3.dp)
                                                    .size(width = if (active) 20.dp else 7.dp, height = 7.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        if (active) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.outlineVariant
                                                    )
                                            )
                                        }
                                    }
                                }

                                FilledTonalButton(
                                    onClick = { onAddLobbyOnDate(day.dateIso) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Lobby on ${ScoringAndAnalytics.formatLobbyDateCode(day.dateIso)}")
                                }
                            }
                        }
                    }
                } else when {
                    selectedMonth == null -> {
                        items(tree, key = { it.key }) { month ->
                            FolderRollupCard(
                                title = month.label,
                                subtitle = "${month.weeks.size} weeks • ${month.stats.lobbyCount} lobbies • ${month.stats.matchCount} matches",
                                stats = month.stats,
                                currencySymbol = settings.currencySymbol,
                                onClick = { selectedMonthKey = month.key }
                            )
                        }
                    }
                    selectedWeek == null -> {
                        items(selectedMonth.weeks, key = { it.weekIndex }) { week ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FolderRollupCard(
                                    title = week.label,
                                    subtitle = "${week.days.size} days • ${week.stats.lobbyCount} lobbies • ${week.stats.matchCount} matches",
                                    stats = week.stats,
                                    currencySymbol = settings.currencySymbol,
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
                    selectedDay == null -> {
                        items(selectedWeek.days, key = { it.dateIso }) { day ->
                            FolderRollupCard(
                                title = ScoringAndAnalytics.formatFullDate(day.dateIso),
                                subtitle = "${day.lobbies.size} lobbies • ${day.stats.matchCount} matches • ${day.stats.totalKills} kills",
                                stats = day.stats,
                                currencySymbol = settings.currencySymbol,
                                onClick = { selectedDayIso = day.dateIso }
                            )
                        }
                    }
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
    }
}

@Composable
private fun BooyahLogSubScreen(
    scopeLabel: String,
    booyahMatches: List<Pair<ScrimLobby, ScrimMatch>>,
    onBack: () -> Unit,
    onOpenLobby: (String) -> Unit,
    contentPadding: PaddingValues
) {
    var previewShot by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    val isDark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.4f }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 10.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("booyah_log_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Vault")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = if (isDark) BooyahGold else BooyahGoldDeep,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            "Booyah Log (${booyahMatches.size})",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                    Text(
                        scopeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (booyahMatches.isEmpty()) {
            item {
                EmptyVaultState(
                    icon = Icons.Rounded.EmojiEvents,
                    title = "No Booyahs logged here yet",
                    subtitle = "Every #1 victory in $scopeLabel will automatically appear here with its map, kills, points, and screenshot."
                )
            }
        } else {
            items(booyahMatches, key = { "${it.first.id}_${it.second.id}" }) { (lobby, match) ->
                val pal = lobbyAccentPalette(lobby.lobbyAccentKey, lobby.timeLabel)
                val hasShot = match.screenshotLocalPath?.let { File(it).exists() } == true
                FluidRevealCard(index = 0) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.2.dp, BooyahGold.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                            .clickable { onOpenLobby(lobby.id) }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(color = BooyahGold, shape = RoundedCornerShape(50)) {
                                        Text(
                                            "#1",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = Color(0xFF451A03)
                                        )
                                    }
                                    Column {
                                        Text(
                                            ScoringAndAnalytics.formatFullDate(lobby.dateIso),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            "${lobby.displayRecordName} • M${match.matchNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(color = pal.badgeBg, shape = RoundedCornerShape(50)) {
                                    Text(
                                        lobby.timeLabel,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = pal.primary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MapChipBadge(match.mapName)
                                    Text(
                                        "${match.kills}K  •  ${match.placementPoints}+${match.killPoints} = ${match.totalPoints} pts",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (hasShot) {
                                    FilledTonalButton(
                                        onClick = {
                                            previewShot = Triple(
                                                match.screenshotLocalPath!!,
                                                "Booyah • ${match.mapName} (M${match.matchNumber})",
                                                "${ScoringAndAnalytics.formatShortDate(lobby.dateIso)} • ${lobby.timeLabel} • ${match.kills}K • ${match.totalPoints} pts"
                                            )
                                        },
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Shot", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewShot?.let { (path, title, sub) ->
        FullScreenImageLightbox(
            imagePath = path,
            title = title,
            subtitle = sub,
            onDismiss = { previewShot = null }
        )
    }
}

@Composable
private fun FolderRollupCard(
    title: String,
    subtitle: String,
    stats: PeriodStats,
    currencySymbol: String,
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
                    "Avg #${"%.1f".format(Locale.ENGLISH, stats.avgRank)} • ${stats.booyahCount} Booyah • ${ScoringAndAnalytics.formatCurrency(stats.totalPrizeWon, currencySymbol)}",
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
