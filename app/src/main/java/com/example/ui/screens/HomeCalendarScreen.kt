package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.data.AppSettings
import com.example.data.DailyLobbySlotPreset
import com.example.data.LiveSessionState
import com.example.data.cloud.CloudSyncStatus
import com.google.firebase.auth.FirebaseUser
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.FfScrimLogLogo
import com.example.ui.components.FluidRevealCard
import com.example.ui.components.PerformanceToneColor
import com.example.ui.components.PodiumStandingBadge
import com.example.ui.components.TeamLogoAvatar
import com.example.ui.components.fluidPressScale
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.lobbyAccentPalette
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
    onQuickOpenSlot: (String, DailyLobbySlotPreset) -> Unit,
    onLoadAllSlotsForDate: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onStopLive: () -> Unit,
    currentUser: FirebaseUser? = null,
    cloudSyncStatus: CloudSyncStatus = CloudSyncStatus(),
    onOpenAccount: () -> Unit = {},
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

    val weekMonday = remember(selectedDate) { selectedDate.with(DayOfWeek.MONDAY) }
    val weekSunday = remember(weekMonday) { weekMonday.plusDays(6) }
    val headerLabel = remember(isMonthView, displayedMonth, weekMonday, weekSunday) {
        if (isMonthView) {
            "${displayedMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${displayedMonth.year}"
        } else {
            val sMon = weekMonday.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            val eMon = weekSunday.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            if (sMon == eMon) "${weekMonday.dayOfMonth}–${weekSunday.dayOfMonth} $eMon ${weekSunday.year}"
            else "${weekMonday.dayOfMonth} $sMon – ${weekSunday.dayOfMonth} $eMon ${weekSunday.year}"
        }
    }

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

    fun jumpToMonth(ym: YearMonth) {
        val diff = ((ym.year - baseMonth.year) * 12) + (ym.monthValue - baseMonth.monthValue)
        val target = (MONTH_CENTER_PAGE + diff).coerceIn(0, 1199)
        scope.launch { pagerState.animateScrollToPage(target) }
    }

    fun stepPrev() {
        if (isMonthView) {
            jumpToMonth(displayedMonth.minusMonths(1))
        } else {
            val newDate = selectedDate.minusWeeks(1)
            onSelectDate(newDate.format(DateTimeFormatter.ISO_LOCAL_DATE))
            jumpToMonth(YearMonth.from(newDate))
        }
    }

    fun stepNext() {
        if (isMonthView) {
            jumpToMonth(displayedMonth.plusMonths(1))
        } else {
            val newDate = selectedDate.plusWeeks(1)
            onSelectDate(newDate.format(DateTimeFormatter.ISO_LOCAL_DATE))
            jumpToMonth(YearMonth.from(newDate))
        }
    }

    LaunchedEffect(Unit) {
        if (selectedDateIso.isBlank()) onSelectDate(today.format(DateTimeFormatter.ISO_LOCAL_DATE))
    }

    val isTodaySelected = selectedDate == today
    val todayAccent = MaterialTheme.colorScheme.secondary
    val summaryDark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.4f }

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
        // ---- Pixel UI / M3 Top App Bar with FF Scrim Log Emblem ----
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FfScrimLogLogo(
                    size = 42.dp,
                    cornerRadius = 14.dp,
                    showGlowRing = true
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FF ScrimLog",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Text(
                        text = settings.defaultTeamName.ifBlank { "${settings.regionName} • Free Fire Scrims" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search_button")
                    ) { Icon(Icons.Rounded.Search, contentDescription = "Search scrims") }
                }
                val avatarInitial = remember(currentUser?.displayName, currentUser?.email) {
                    val base = currentUser?.displayName?.takeIf { it.isNotBlank() }
                        ?: currentUser?.email?.takeIf { it.isNotBlank() }
                        ?: "A"
                    base.trim().take(1).uppercase(Locale.ENGLISH)
                }
                val syncDotColor = when {
                    cloudSyncStatus.isSyncing -> Color(0xFF1A73E8)
                    cloudSyncStatus.lastError != null -> MaterialTheme.colorScheme.error
                    currentUser != null -> Color(0xFF16A34A)
                    else -> MaterialTheme.colorScheme.outline
                }
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.5.dp,
                                color = syncDotColor.copy(alpha = 0.7f),
                                shape = CircleShape
                            )
                            .clickable(onClick = onOpenAccount)
                            .testTag("home_account_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (currentUser?.photoUrl != null) {
                                Image(
                                    painter = rememberAsyncImagePainter(currentUser.photoUrl),
                                    contentDescription = "Open account and cloud sync",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = avatarInitial,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 3.dp, bottom = 3.dp)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(syncDotColor)
                    )
                }
            }
        }

        // ---- Active Live Session Banner ----
        item {
            AnimatedVisibility(visible = liveSession.activeLobbyId != null) {
                val livePal = lobbyAccentPalette("AUTO", liveSession.activeTimeLabel)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = livePal.container,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.2.dp, livePal.border, RoundedCornerShape(24.dp))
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
                            tint = livePal.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "LIVE • ${liveSession.activeLobbyName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = livePal.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${liveSession.activeTeamName} • M${liveSession.matchCount + 1} • ${liveSession.totalPoints} pts (${liveSession.totalKills}K)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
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
                        ) { Icon(Icons.Rounded.Stop, contentDescription = "Stop live session") }
                    }
                }
            }
        }

        // ---- Distinct Calendar Card ----
        item {
            FluidRevealCard(index = 0) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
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
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showMonthYearPicker = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = todayAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(text = headerLabel, style = MaterialTheme.typography.titleMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        onSelectDate(today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                                        jumpToMonth(YearMonth.from(today))
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("home_today_button")
                                ) {
                                    Text(
                                        "Today",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                IconButton(
                                    onClick = ::stepPrev,
                                    modifier = Modifier.testTag("calendar_prev_button")
                                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = if (isMonthView) "Previous month" else "Previous week") }
                                IconButton(
                                    onClick = ::stepNext,
                                    modifier = Modifier.testTag("calendar_next_button")
                                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = if (isMonthView) "Next month" else "Next week") }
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
                                onClick = {
                                    isMonthView = false
                                    jumpToMonth(YearMonth.from(selectedDate))
                                },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                modifier = Modifier.testTag("calendar_week_toggle")
                            ) { Text("Week Strip") }
                        }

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
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (i in 0..6) {
                                    val date = weekMonday.plusDays(i.toLong())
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
        }

        // ---- Instant Day Header ----
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = ScoringAndAnalytics.formatFullDate(selectedDateIso),
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (isTodaySelected) {
                            Surface(color = todayAccent.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
                                Text(
                                    "TODAY",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = todayAccent
                                )
                            }
                        }
                    }
                    Text(
                        text = if (selectedDayLobbies.isEmpty()) "No lobbies recorded on this date yet"
                        else "${selectedDayStats.lobbyCount} lobbies • ${selectedDayStats.matchCount} matches • ${selectedDayStats.mapsPlayed.joinToString(", ").ifBlank { "No matches yet" }}",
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
                    Text("Custom")
                }
            }
        }

        // ---- Visually Distinct Day Summary Bar (Separate Gradient Tonal Vibe!) ----
        if (selectedDayLobbies.isNotEmpty() && selectedDayStats.matchCount > 0) {
            item {
                FluidRevealCard(index = 1) {
                    val gradientStart = if (summaryDark) Color(0xFF0E292B) else Color(0xFFE0F2F1)
                    val gradientEnd = if (summaryDark) Color(0xFF19243D) else Color(0xFFE8EAF6)
                    val barText = if (summaryDark) Color(0xFFE2F5F3) else Color(0xFF0F2F2E)
                    val barSub = if (summaryDark) Color(0xFF9AC6C3) else Color(0xFF3E6160)
                    val barBorder = if (summaryDark) Color(0xFF28585C) else Color(0xFF80CBC4)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.horizontalGradient(listOf(gradientStart, gradientEnd)))
                            .border(1.dp, barBorder, RoundedCornerShape(24.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "DAILY SUMMARY BAR",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = barSub
                                )
                                Text(
                                    "Index ${"%.1f".format(Locale.ENGLISH, selectedDayStats.logicalPerformanceScore)}/100",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = todayAccent
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                SummaryMetricColumn("Total Pts", "${selectedDayStats.totalPoints}", barText, barSub)
                                SummaryMetricColumn("Kills", "${selectedDayStats.totalKills}", barText, barSub)
                                SummaryMetricColumn("Booyahs", "${selectedDayStats.booyahCount}", PodiumGold, barSub)
                                SummaryMetricColumn("Avg Rank", "#${"%.1f".format(Locale.ENGLISH, selectedDayStats.avgRank)}", barText, barSub)
                            }
                        }
                    }
                }
            }
        }

        // ---- Default Lobby Timings (3:00 PM • 6:00 PM • 9:00 PM) ----
        if (settings.autoShowDailySlots && settings.dailySlots.any { it.enabled }) {
            item {
                val enabledSlots = settings.dailySlots.filter { it.enabled }
                val dateCode = remember(selectedDateIso) { ScoringAndAnalytics.formatLobbyDateCode(selectedDateIso) }
                val missingSlots = enabledSlots.filter { slot ->
                    selectedDayLobbies.none {
                        it.timeLabel.equals(slot.timeLabel, ignoreCase = true) ||
                            it.lobbyName.equals(ScoringAndAnalytics.formatLobbyRecordName(slot.timeLabel, selectedDateIso), ignoreCase = true) ||
                            it.lobbyName.equals(slot.lobbyTitle, ignoreCase = true)
                    }
                }
                if (enabledSlots.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Add Lobby by Timing",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (missingSlots.isNotEmpty()) {
                                TextButton(onClick = { onLoadAllSlotsForDate(selectedDateIso) }) {
                                    Text("Add All (${missingSlots.size})")
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            enabledSlots.forEach { slot ->
                                val pal = lobbyAccentPalette(slot.accentKey, slot.timeLabel)
                                val existingCount = selectedDayLobbies.count {
                                    it.timeLabel.equals(slot.timeLabel, ignoreCase = true)
                                }
                                val labelText = if (existingCount == 0) {
                                    "${slot.timeLabel}/$dateCode"
                                } else {
                                    "${slot.timeLabel}/$dateCode #${existingCount + 1}"
                                }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = pal.container,
                                    modifier = Modifier
                                        .border(1.dp, pal.border, RoundedCornerShape(18.dp))
                                        .fluidPressScale { onQuickOpenSlot(selectedDateIso, slot) }
                                        .testTag("slot_chip_${slot.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(pal.primary))
                                        Column {
                                            Text(
                                                labelText,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = pal.primary
                                            )
                                            Text(
                                                if (existingCount == 0) "${slot.matchCount} Matches • New"
                                                else "${slot.matchCount} Matches • + New entry",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---- Day Lobbies List (Color-Coded per Timing!) ----
        if (selectedDayLobbies.isEmpty()) {
            item {
                EmptyVaultState(
                    title = "No lobbies recorded on this date",
                    subtitle = "Tap a lobby timing above (3:00 PM, 6:00 PM, 9:00 PM) to open a 6-match lobby record with its map rotation ready.",
                    actionLabel = "Load Today's Lobbies",
                    onAction = { onLoadAllSlotsForDate(selectedDateIso) }
                )
            }
        } else {
            itemsIndexed(selectedDayLobbies, key = { _, l -> l.id }) { idx, lobby ->
                FluidRevealCard(index = idx + 2) {
                    LobbySummaryCard(
                        lobby = lobby,
                        isLive = liveSession.activeLobbyId == lobby.id,
                        onClick = { onOpenLobby(lobby.id) }
                    )
                }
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
private fun SummaryMetricColumn(
    label: String,
    value: String,
    valueColor: Color,
    labelColor: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = labelColor)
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
    val todayAccent = MaterialTheme.colorScheme.secondary
    val bg = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> todayAccent.copy(alpha = 0.14f)
        lobbyCount > 0 -> perfColor.copy(alpha = 0.14f)
        else -> Color.Transparent
    }
    val fg = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> todayAccent
        isCurrentMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    Column(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .then(
                if (isToday && !isSelected) Modifier.border(1.5.dp, todayAccent, RoundedCornerShape(14.dp))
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
    val pal = lobbyAccentPalette(lobby.lobbyAccentKey, lobby.timeLabel)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .border(1.2.dp, if (isLive) pal.primary else pal.border, RoundedCornerShape(24.dp))
            .fluidPressScale(onClick)
            .testTag("lobby_card_${lobby.id}"),
        shape = RoundedCornerShape(24.dp),
        color = pal.container
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left Slot Color Pill
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(pal.primary)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = lobby.displayRecordName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = pal.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    PodiumStandingBadge(
                        standing = lobby.overallStanding,
                        compact = true
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(13.dp), tint = pal.primary)
                    Text(
                        text = lobby.teamName,
                        style = MaterialTheme.typography.labelMedium,
                        color = pal.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${lobby.matches.size}/${lobby.plannedMatches}M",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${lobby.totalKills} kills • ${lobby.booyahCount} Booyah" +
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
                    color = pal.primary
                )
                Text("pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open lobby",
                tint = pal.primary.copy(alpha = 0.7f)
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
