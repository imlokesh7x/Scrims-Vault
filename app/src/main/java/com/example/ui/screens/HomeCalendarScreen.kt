package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.LiveSessionState
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.KpiMiniCard
import com.example.ui.components.PerformanceToneColor
import com.example.ui.components.PodiumStandingBadge
import com.example.ui.components.TeamLogoAvatar
import com.example.ui.theme.PodiumGold
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private const val MONTH_CENTER_PAGE = 600

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeCalendarScreen(
    lobbies: List<ScrimLobby>,
    settings: AppSettings,
    liveSession: LiveSessionState,
    selectedDateIso: String,
    onSelectDate: (String) -> Unit,
    onOpenLobby: (String) -> Unit,
    onAddLobbyOnDate: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onStopLive: () -> Unit,
    contentPadding: PaddingValues = PaddingValues()
) {
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val baseMonth = remember { YearMonth.from(today) }
    val selectedDate = remember(selectedDateIso) {
        runCatching { LocalDate.parse(selectedDateIso) }.getOrElse { today }
    }

    var isMonthView by remember { mutableStateOf(true) }
    var showMonthYearPicker by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(initialPage = MONTH_CENTER_PAGE, pageCount = { 1200 })
    val displayedMonth = remember(pagerState.currentPage) {
        baseMonth.plusMonths((pagerState.currentPage - MONTH_CENTER_PAGE).toLong())
    }

    // Group lobbies by date for instant calendar badge rendering
    val lobbiesByDate = remember(lobbies) { lobbies.groupBy { it.dateIso } }
    val selectedDayLobbies = remember(lobbiesByDate, selectedDateIso) {
        lobbiesByDate[selectedDateIso].orEmpty().sortedByDescending { it.createdAt }
    }
    val selectedDayStats = remember(selectedDayLobbies, settings.scoring, selectedDateIso) {
        ScoringAndAnalytics.computePeriodStats(
            ScoringAndAnalytics.formatFullDate(selectedDateIso),
            selectedDayLobbies,
            settings.scoring
        )
    }

    // Keep pager aligned if user jumps via picker or Today
    fun jumpToMonth(ym: YearMonth) {
        val diff = ((ym.year - baseMonth.year) * 12) + (ym.monthValue - baseMonth.monthValue)
        val target = (MONTH_CENTER_PAGE + diff).coerceIn(0, 1199)
        scope.launch { pagerState.animateScrollToPage(target) }
    }

    LaunchedEffect(Unit) {
        if (selectedDateIso.isBlank()) onSelectDate(today.format(DateTimeFormatter.ISO_LOCAL_DATE))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ---- Top App Header ----
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TeamLogoAvatar(
                    logoPath = settings.teamLogoPath,
                    teamName = settings.defaultTeamName.ifBlank { "FF" },
                    sizeDp = 42
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ScrimVault FF",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1
                    )
                    Text(
                        text = settings.defaultTeamName.ifBlank { "Free Fire Esports Vault" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier.testTag("home_search_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search scrims")
                }
                IconButton(
                    onClick = {
                        onSelectDate(today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                        jumpToMonth(YearMonth.from(today))
                    },
                    modifier = Modifier.testTag("home_today_button")
                ) {
                    Icon(Icons.Rounded.Today, contentDescription = "Jump to today")
                }
            }
        }

        // ---- Active Live Session Banner ----
        item {
            AnimatedVisibility(visible = liveSession.activeLobbyId != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RadioButtonChecked,
                            contentDescription = "Live",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "LIVE: ${liveSession.activeLobbyName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${liveSession.activeTeamName} • M${liveSession.matchCount + 1} • ${liveSession.totalPoints} pts (${liveSession.totalKills}K)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        FilledTonalButton(
                            onClick = { liveSession.activeLobbyId?.let(onOpenLobby) },
                            modifier = Modifier.testTag("live_banner_open_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open")
                        }
                        IconButton(
                            onClick = onStopLive,
                            modifier = Modifier.testTag("live_banner_stop_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop live session")
                        }
                    }
                }
            }
        }

        // ---- Calendar Header & View Toggle ----
        item {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showMonthYearPicker = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${displayedMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${displayedMonth.year}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { jumpToMonth(displayedMonth.minusMonths(1)) },
                                modifier = Modifier.testTag("calendar_prev_month")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                            }
                            IconButton(
                                onClick = { jumpToMonth(displayedMonth.plusMonths(1)) },
                                modifier = Modifier.testTag("calendar_next_month")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                            }
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = isMonthView,
                            onClick = { isMonthView = true },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("calendar_month_toggle")
                        ) { Text("Month Grid") }
                        SegmentedButton(
                            selected = !isMonthView,
                            onClick = { isMonthView = false },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("calendar_week_toggle")
                        ) { Text("Week Strip") }
                    }

                    // Weekday labels
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                            Text(
                                text = d,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isMonthView) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxWidth()
                        ) { page ->
                            val month = baseMonth.plusMonths((page - MONTH_CENTER_PAGE).toLong())
                            MonthGridCells(
                                yearMonth = month,
                                today = today,
                                selectedDate = selectedDate,
                                lobbiesByDate = lobbiesByDate,
                                settings = settings,
                                onDateTap = { date ->
                                    onSelectDate(date.format(DateTimeFormatter.ISO_LOCAL_DATE))
                                }
                            )
                        }
                    } else {
                        val monday = selectedDate.with(DayOfWeek.MONDAY)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 0..6) {
                                val date = monday.plusDays(i.toLong())
                                val iso = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                                val dayLobbies = lobbiesByDate[iso].orEmpty()
                                val dayScore = if (dayLobbies.isNotEmpty()) {
                                    ScoringAndAnalytics.computeLogicalScore(dayLobbies.flatMap { it.matches }, settings.scoring)
                                } else 0.0
                                CalendarDayCell(
                                    dayNumber = date.dayOfMonth,
                                    isCurrentMonth = true,
                                    isToday = date == today,
                                    isSelected = date == selectedDate,
                                    lobbyCount = dayLobbies.size,
                                    hasBooyah = dayLobbies.any { it.booyahCount > 0 },
                                    perfScore = dayScore,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onSelectDate(iso) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---- Instant Day Drill-Down Header ----
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ScoringAndAnalytics.formatFullDate(selectedDateIso),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (selectedDayLobbies.isEmpty()) "No Free Fire scrims logged"
                        else "${selectedDayStats.lobbyCount} lobbies • ${selectedDayStats.matchCount} matches • ${selectedDayStats.mapsPlayed.joinToString(", ").ifBlank { "No maps" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = { onAddLobbyOnDate(selectedDateIso) },
                    modifier = Modifier.testTag("home_add_lobby_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Lobby")
                }
            }
        }

        // ---- Day Summary KPIs ----
        if (selectedDayLobbies.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMiniCard("Total Pts", "${selectedDayStats.totalPoints}", Modifier.weight(1f))
                        KpiMiniCard("Kills", "${selectedDayStats.totalKills}", Modifier.weight(1f), accent = MaterialTheme.colorScheme.secondary)
                        KpiMiniCard("Booyahs", "${selectedDayStats.booyahCount}", Modifier.weight(1f), icon = Icons.Rounded.EmojiEvents, accent = PodiumGold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiMiniCard("Perf. Index", "${"%.1f".format(Locale.ENGLISH, selectedDayStats.logicalPerformanceScore)}/100", Modifier.weight(1f))
                        KpiMiniCard("Avg Rank", "#${"%.1f".format(Locale.ENGLISH, selectedDayStats.avgRank)}", Modifier.weight(1f))
                        KpiMiniCard("Prize Won", ScoringAndAnalytics.formatCurrency(selectedDayStats.totalPrizeWon), Modifier.weight(1f))
                    }
                }
            }
        }

        // ---- Day Lobbies List ----
        if (selectedDayLobbies.isEmpty()) {
            item {
                EmptyVaultState(
                    title = "No scrims on this date",
                    subtitle = "Create a custom Free Fire lobby for this day or tap + Add Match to log your first Booyah!",
                    actionLabel = "+ Add Lobby on This Date",
                    onAction = { onAddLobbyOnDate(selectedDateIso) }
                )
            }
        } else {
            items(selectedDayLobbies, key = { it.id }) { lobby ->
                LobbySummaryCard(
                    lobby = lobby,
                    isLive = liveSession.activeLobbyId == lobby.id,
                    onClick = { onOpenLobby(lobby.id) }
                )
            }
        }
    }

    if (showMonthYearPicker) {
        MonthYearPickerDialog(
            initialMonth = displayedMonth,
            onSelect = { ym ->
                showMonthYearPicker = false
                jumpToMonth(ym)
                onSelectDate(ym.atDay(1).format(DateTimeFormatter.ISO_LOCAL_DATE))
            },
            onDismiss = { showMonthYearPicker = false }
        )
    }
}

@Composable
private fun MonthGridCells(
    yearMonth: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    lobbiesByDate: Map<String, List<ScrimLobby>>,
    settings: AppSettings,
    onDateTap: (LocalDate) -> Unit
) {
    val firstDay = yearMonth.atDay(1)
    val leadEmpty = firstDay.dayOfWeek.value - 1
    val totalDays = yearMonth.lengthOfMonth()
    val rows = ((leadEmpty + totalDays) + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (c in 0..6) {
                    val cellIdx = r * 7 + c - leadEmpty + 1
                    if (cellIdx in 1..totalDays) {
                        val date = yearMonth.atDay(cellIdx)
                        val iso = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        val dayLobbies = lobbiesByDate[iso].orEmpty()
                        val perfScore = if (dayLobbies.isNotEmpty()) {
                            ScoringAndAnalytics.computeLogicalScore(dayLobbies.flatMap { it.matches }, settings.scoring)
                        } else 0.0
                        CalendarDayCell(
                            dayNumber = cellIdx,
                            isCurrentMonth = true,
                            isToday = date == today,
                            isSelected = date == selectedDate,
                            lobbyCount = dayLobbies.size,
                            hasBooyah = dayLobbies.any { it.booyahCount > 0 },
                            perfScore = perfScore,
                            modifier = Modifier.weight(1f),
                            onClick = { onDateTap(date) }
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f).height(50.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    isCurrentMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    lobbyCount: Int,
    hasBooyah: Boolean,
    perfScore: Double,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val perfColor = PerformanceToneColor(perfScore)
    val bg = when {
        isSelected -> MaterialTheme.colorScheme.primary
        lobbyCount > 0 -> perfColor.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val fg = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isCurrentMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    Column(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .then(
                if (isToday && !isSelected) Modifier.border(1.4.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "$dayNumber",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = fg,
            maxLines = 1
        )
        if (lobbyCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (hasBooyah) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "Booyah",
                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else PodiumGold,
                        modifier = Modifier.size(10.dp)
                    )
                }
                Text(
                    text = "${lobbyCount}L",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else perfColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun LobbySummaryCard(
    lobby: ScrimLobby,
    isLive: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("lobby_card_${lobby.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = if (isLive) 3.dp else 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isLive) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Text(
                        text = lobby.lobbyName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    PodiumStandingBadge(
                        standing = lobby.overallStanding,
                        top4PrizeEligible = lobby.top4PrizeEligible,
                        compact = true
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = lobby.teamName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = lobby.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${lobby.matches.size} matches • ${lobby.totalKills} kills • ${lobby.booyahCount} Booyah" +
                        if (lobby.organizer.isNotBlank()) " • ${lobby.organizer}" else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${lobby.totalPoints}",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text("pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open lobby",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MonthYearPickerDialog(
    initialMonth: YearMonth,
    onSelect: (YearMonth) -> Unit,
    onDismiss: () -> Unit
) {
    var year by remember { mutableStateOf(initialMonth.year) }
    var month by remember { mutableStateOf(initialMonth.monthValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Jump to Month & Year") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { year-- }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Text("$year", style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
                    IconButton(onClick = { year++ }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
                for (r in 0..3) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (c in 1..3) {
                            val m = r * 3 + c
                            val label = java.time.Month.of(m).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                            val selected = m == month
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clickable { month = m }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(YearMonth.of(year, month)) }) { Text("Jump") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
