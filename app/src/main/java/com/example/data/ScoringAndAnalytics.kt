package com.example.data

import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

object ScoringAndAnalytics {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    private val displayDayFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())

    fun sanitizeFolderName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9_\\- ]"), "")
            .replace(Regex("\\s+"), "_")
            .trim('_')
        return cleaned.ifEmpty { "Lobby" }.take(40)
    }

    fun weekOfMonth(date: LocalDate): Int = ((date.dayOfMonth - 1) / 7) + 1

    fun monthFolderName(year: Int, month: Int): String {
        val monthName = Month.of(month).getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        return "%02d_%s".format(month, monthName)
    }

    fun relativeLobbyPath(lobby: ScrimLobby): String {
        val date = runCatching { LocalDate.parse(lobby.dateIso) }.getOrElse { LocalDate.now() }
        val monthFolder = monthFolderName(date.year, date.monthValue)
        val weekFolder = "Week_${weekOfMonth(date)}"
        val lobbyDir = sanitizeFolderName("${lobby.lobbyName}_${lobby.id.take(6)}")
        return "${date.year}/$monthFolder/$weekFolder/${lobby.dateIso}/$lobbyDir"
    }

    fun formatShortDate(dateIso: String): String {
        return runCatching { LocalDate.parse(dateIso).format(shortDateFormatter) }.getOrDefault(dateIso)
    }

    fun formatFullDate(dateIso: String): String {
        return runCatching { LocalDate.parse(dateIso).format(displayDayFormatter) }.getOrDefault(dateIso)
    }

    fun formatLobbyDateCode(dateIso: String): String {
        return runCatching {
            LocalDate.parse(dateIso)
                .format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
                .uppercase(Locale.ENGLISH)
        }.getOrDefault(dateIso)
    }

    fun formatLobbyRecordName(timeLabel: String, dateIso: String): String {
        val cleanTime = timeLabel.trim().ifBlank { "6:00 PM" }
        return "$cleanTime/${formatLobbyDateCode(dateIso)}"
    }

    fun formatCurrency(amount: Double, symbol: String = "₹"): String {
        return if (amount % 1.0 == 0.0) {
            "$symbol${amount.toLong()}"
        } else {
            "$symbol%.2f".format(Locale.ENGLISH, amount)
        }
    }

    fun computeLogicalScore(
        matches: List<ScrimMatch>,
        config: ScoringConfig
    ): Double {
        if (matches.isEmpty()) return 0.0
        val avgPts = matches.map { it.totalPoints }.average()
        val avgPlacement = matches.map { it.placementPoints }.average()
        val top3Rate = matches.count { it.rank in 1..3 }.toDouble() / matches.size.toDouble()
        val maxPlacement = config.placementPointsForRank(1).coerceAtLeast(1).toDouble()
        val benchmark = config.logicalBenchmarkPtsPerMatch.coerceAtLeast(1.0)

        val ptsComponent = (avgPts / benchmark).coerceIn(0.0, 1.0) * 50.0
        val consistencyComponent = (avgPlacement / maxPlacement).coerceIn(0.0, 1.0) * 30.0
        val podiumComponent = top3Rate.coerceIn(0.0, 1.0) * 20.0
        return ((ptsComponent + consistencyComponent + podiumComponent) * 10.0).roundToInt() / 10.0
    }

    fun computePeriodStats(
        label: String,
        lobbies: List<ScrimLobby>,
        config: ScoringConfig
    ): PeriodStats {
        if (lobbies.isEmpty()) return PeriodStats(label = label)
        val allMatches = lobbies.flatMap { it.matches }
        val matchCount = allMatches.size
        val totalPoints = allMatches.sumOf { it.totalPoints }
        val totalPlacement = allMatches.sumOf { it.placementPoints }
        val totalKillPts = allMatches.sumOf { it.killPoints }
        val totalKills = allMatches.sumOf { it.kills }
        val booyahs = allMatches.count { it.rank == 1 }
        val podiumMatches = allMatches.count { it.rank in 1..3 }
        val avgPts = if (matchCount > 0) totalPoints.toDouble() / matchCount else 0.0
        val avgKills = if (matchCount > 0) totalKills.toDouble() / matchCount else 0.0
        val avgPlacement = if (matchCount > 0) totalPlacement.toDouble() / matchCount else 0.0
        val avgRank = if (matchCount > 0) allMatches.map { it.rank }.average() else 0.0
        val booyahRate = if (matchCount > 0) booyahs.toDouble() * 100.0 / matchCount else 0.0
        val podiumRate = if (matchCount > 0) podiumMatches.toDouble() * 100.0 / matchCount else 0.0

        val totalFees = lobbies.sumOf { it.entryFee }
        val totalPrize = lobbies.sumOf { it.prizeWon }

        return PeriodStats(
            label = label,
            lobbyCount = lobbies.size,
            matchCount = matchCount,
            totalPoints = totalPoints,
            totalPlacementPoints = totalPlacement,
            totalKillPoints = totalKillPts,
            totalKills = totalKills,
            avgPointsPerMatch = avgPts,
            avgKillsPerMatch = avgKills,
            avgPlacementPointsPerMatch = avgPlacement,
            avgRank = avgRank,
            booyahCount = booyahs,
            booyahRate = booyahRate,
            podiumCount = podiumMatches,
            podiumRate = podiumRate,
            lobbyTop1Count = lobbies.count { it.overallStanding == 1 },
            lobbyTop2Count = lobbies.count { it.overallStanding == 2 },
            lobbyTop3Count = lobbies.count { it.overallStanding == 3 },
            lobbyTop4PrizeCount = lobbies.count { it.overallStanding == 4 && it.top4PrizeEligible },
            totalEntryFees = totalFees,
            totalPrizeWon = totalPrize,
            netProfit = totalPrize - totalFees,
            logicalPerformanceScore = computeLogicalScore(allMatches, config),
            mapsPlayed = allMatches.map { it.mapName }.distinct()
        )
    }

    fun computeDelta(current: PeriodStats, previous: PeriodStats): PeriodDelta {
        fun metric(cur: Double, prev: Double, lowerBetter: Boolean = false): MetricDelta {
            val d = cur - prev
            val pct = if (prev != 0.0) (d / prev) * 100.0 else null
            return MetricDelta(d, pct, lowerBetter)
        }
        return PeriodDelta(
            totalPoints = metric(current.totalPoints.toDouble(), previous.totalPoints.toDouble()),
            avgPointsPerMatch = metric(current.avgPointsPerMatch, previous.avgPointsPerMatch),
            avgKillsPerMatch = metric(current.avgKillsPerMatch, previous.avgKillsPerMatch),
            avgRank = metric(current.avgRank, previous.avgRank, lowerBetter = true),
            booyahRate = metric(current.booyahRate, previous.booyahRate),
            podiumRate = metric(current.podiumRate, previous.podiumRate),
            logicalScore = metric(current.logicalPerformanceScore, previous.logicalPerformanceScore)
        )
    }

    fun computeMapStats(lobbies: List<ScrimLobby>): List<MapPerformanceStat> {
        val grouped = lobbies.flatMap { it.matches }.groupBy { it.mapName }
        return grouped.map { (map, matches) ->
            MapPerformanceStat(
                mapName = map,
                matches = matches.size,
                totalPoints = matches.sumOf { it.totalPoints },
                totalKills = matches.sumOf { it.kills },
                avgPoints = matches.map { it.totalPoints }.average(),
                avgKills = matches.map { it.kills }.average(),
                avgRank = matches.map { it.rank }.average(),
                booyahs = matches.count { it.rank == 1 }
            )
        }.sortedByDescending { it.totalPoints }
    }

    fun computeRankDistribution(lobbies: List<ScrimLobby>): List<RankBucketStat> {
        val pairs = lobbies.flatMap { lobby -> lobby.matches.map { lobby to it } }
        val specs = listOf(
            "#1" to (1..1),
            "#2" to (2..2),
            "#3" to (3..3),
            "#4" to (4..4),
            "#5–#10" to (5..10),
            "#11–#12" to (11..12)
        )
        return specs.map { (label, range) ->
            val filtered = pairs.filter { it.second.rank in range }
            RankBucketStat(label, range, filtered.size, filtered)
        }
    }

    fun buildVaultTree(
        lobbies: List<ScrimLobby>,
        config: ScoringConfig
    ): List<MonthFolder> {
        if (lobbies.isEmpty()) return emptyList()
        val parsed = lobbies.map { lobby ->
            val date = runCatching { LocalDate.parse(lobby.dateIso) }.getOrElse { LocalDate.now() }
            Triple(date, lobby, weekOfMonth(date))
        }
        return parsed.groupBy { (date, _, _) -> date.year to date.monthValue }
            .entries
            .sortedWith(compareByDescending<Map.Entry<Pair<Int, Int>, *>> { it.key.first }.thenByDescending { it.key.second })
            .map { (yearMonth, monthEntries) ->
                val (year, month) = yearMonth
                val monthName = Month.of(month).getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                val monthLobbies = monthEntries.map { it.second }
                val weekGroups = monthEntries.groupBy { it.third }.toSortedMap(compareBy { it })
                val weekStatsCache = weekGroups.mapValues { (weekIdx, entries) ->
                    computePeriodStats("Week $weekIdx", entries.map { it.second }, config)
                }
                val weeks = weekGroups.map { (weekIdx, entries) ->
                    val prevStats = weekStatsCache[weekIdx - 1]
                    val curStats = weekStatsCache[weekIdx] ?: PeriodStats("Week $weekIdx")
                    val days = entries.groupBy { it.second.dateIso }
                        .entries
                        .sortedByDescending { it.key }
                        .map { (dateIso, dayEntries) ->
                            val dayLobbies = dayEntries.map { it.second }.sortedByDescending { it.createdAt }
                            DayFolder(
                                dateIso = dateIso,
                                lobbies = dayLobbies,
                                stats = computePeriodStats(formatShortDate(dateIso), dayLobbies, config)
                            )
                        }
                    WeekFolder(
                        weekIndex = weekIdx,
                        label = "Week $weekIdx",
                        days = days,
                        stats = curStats,
                        previousWeekDelta = prevStats?.let { computeDelta(curStats, it) }
                    )
                }.sortedByDescending { it.weekIndex }

                MonthFolder(
                    year = year,
                    month = month,
                    key = "%04d-%02d".format(year, month),
                    label = "$monthName $year",
                    folderName = monthFolderName(year, month),
                    weeks = weeks,
                    stats = computePeriodStats("$monthName $year", monthLobbies, config)
                )
            }
    }

    fun recalculateAll(lobbies: List<ScrimLobby>, config: ScoringConfig): List<ScrimLobby> {
        return lobbies.map { lobby ->
            lobby.copy(
                updatedAt = System.currentTimeMillis(),
                matches = lobby.matches.map { match ->
                    val placePts = config.placementPointsForRank(match.rank)
                    val killPts = config.killPointsForKills(match.kills)
                    match.copy(
                        placementPoints = placePts,
                        killPoints = killPts,
                        totalPoints = placePts + killPts
                    )
                }
            )
        }
    }

    fun generateWhatsAppText(
        lobby: ScrimLobby,
        config: ScoringConfig
    ): String = buildString {
        appendLine("*${lobby.displayRecordName}* — Free Fire Scrims")
        appendLine("Team: *${lobby.teamName}*")
        appendLine("Date: ${formatShortDate(lobby.dateIso)} • ${lobby.timeLabel}")
        if (lobby.organizer.isNotBlank()) appendLine("Organizer: ${lobby.organizer}")
        if (lobby.slotNumber.isNotBlank()) appendLine("Room Slot: #${lobby.slotNumber}")
        appendLine("──────────────────")
        if (lobby.matches.isEmpty()) {
            appendLine("No matches logged yet.")
        } else {
            lobby.matches.sortedBy { it.matchNumber }.forEach { m ->
                val booyahTag = if (m.rank == 1) " (BOOYAH!)" else ""
                appendLine(
                    "M${m.matchNumber} | ${m.mapName} | #${m.rank}$booyahTag | " +
                        "${m.kills}K | ${m.placementPoints}+${m.killPoints} = *${m.totalPoints} pts*"
                )
            }
        }
        appendLine("──────────────────")
        appendLine("Total Kills: *${lobby.totalKills}*")
        appendLine("Placement Pts: *${lobby.totalPlacementPoints}* | Kill Pts: *${lobby.totalKillPoints}*")
        appendLine("Total Points: *${lobby.totalPoints} pts*")
        appendLine("Booyahs: *${lobby.booyahCount}* | Avg Rank: *${"%.1f".format(Locale.ENGLISH, lobby.avgRank)}*")
        if (lobby.overallStanding != null) {
            appendLine("Final Standing: *#${lobby.overallStanding}*")
        }
        if (lobby.prizeWon > 0 || lobby.entryFee > 0) {
            appendLine("Entry: ${formatCurrency(lobby.entryFee)} | Prize: ${formatCurrency(lobby.prizeWon)} | Net: *${formatCurrency(lobby.netProfit)}*")
        }
        val score = computeLogicalScore(lobby.matches, config)
        appendLine("Performance Index: *${"%.1f".format(Locale.ENGLISH, score)}/100*")
        appendLine("_Tracked offline with FF ScrimLog_")
    }

    fun generateDayWhatsAppText(
        dateIso: String,
        lobbies: List<ScrimLobby>,
        defaultTeamName: String,
        config: ScoringConfig
    ): String = buildString {
        val stats = computePeriodStats(formatShortDate(dateIso), lobbies, config)
        appendLine("*Daily Scrims Summary — ${formatShortDate(dateIso)}*")
        val teams = lobbies.map { it.teamName }.distinct().joinToString(", ").ifBlank { defaultTeamName }
        if (teams.isNotBlank()) appendLine("Team: *$teams*")
        appendLine("Lobbies: ${stats.lobbyCount} | Matches: ${stats.matchCount}")
        appendLine("──────────────────")
        lobbies.forEachIndexed { idx, l ->
            val standing = l.overallStanding?.let { " • #$it" } ?: ""
            appendLine("${idx + 1}. ${l.displayRecordName} — ${l.totalKills}K | *${l.totalPoints} pts*$standing")
        }
        appendLine("──────────────────")
        appendLine("Total Kills: *${stats.totalKills}* | Total Points: *${stats.totalPoints}*")
        appendLine("Booyahs: *${stats.booyahCount}* | Index: *${"%.1f".format(Locale.ENGLISH, stats.logicalPerformanceScore)}/100*")
        if (stats.totalPrizeWon > 0 || stats.totalEntryFees > 0) {
            appendLine("Prize Won: ${formatCurrency(stats.totalPrizeWon)} | Net: *${formatCurrency(stats.netProfit)}*")
        }
        appendLine("_Tracked offline with FF ScrimLog_")
    }
}
