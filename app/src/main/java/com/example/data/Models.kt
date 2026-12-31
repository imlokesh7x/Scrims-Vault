package com.example.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

object FreeFireDefaults {
    val MAPS = listOf(
        "Bermuda",
        "Purgatory",
        "Kalahari",
        "NeXTerra",
        "Solara",
        "Alpine",
        "Bermuda Remastered",
        "Random"
    )

    val DEFAULT_6_MATCH_MAPS = listOf(
        "Bermuda",
        "Purgatory",
        "Kalahari",
        "NeXTerra",
        "Solara",
        "Random"
    )

    val DEFAULT_4_MATCH_MAPS = listOf(
        "Bermuda",
        "Purgatory",
        "Kalahari",
        "NeXTerra"
    )

    val DEFAULT_PLACEMENT_POINTS = mapOf(
        1 to 12,
        2 to 9,
        3 to 8,
        4 to 7,
        5 to 6,
        6 to 5,
        7 to 4,
        8 to 3,
        9 to 2,
        10 to 1,
        11 to 0,
        12 to 0
    )

    val DEFAULT_DAILY_SLOTS = listOf(
        DailyLobbySlotPreset(id = "slot_3pm", timeLabel = "3:00 PM", lobbyTitle = "3:00 PM Lobby", matchCount = 6, accentKey = "OCEAN"),
        DailyLobbySlotPreset(id = "slot_6pm", timeLabel = "6:00 PM", lobbyTitle = "6:00 PM Lobby", matchCount = 6, accentKey = "AMBER"),
        DailyLobbySlotPreset(id = "slot_9pm", timeLabel = "9:00 PM", lobbyTitle = "9:00 PM Lobby", matchCount = 6, accentKey = "IRIS")
    )

    val REGION_PRESETS = listOf(
        RegionPreset("India", "Asia/Kolkata"),
        RegionPreset("Global", "UTC"),
        RegionPreset("SEA", "Asia/Singapore"),
        RegionPreset("Indonesia", "Asia/Jakarta"),
        RegionPreset("Thailand", "Asia/Bangkok"),
        RegionPreset("Brazil", "America/Sao_Paulo"),
        RegionPreset("Europe", "Europe/Berlin"),
        RegionPreset("MENA", "Asia/Dubai")
    )
}

data class RegionPreset(
    val regionName: String,
    val timeZoneId: String
)

data class DailyLobbySlotPreset(
    val id: String = UUID.randomUUID().toString(),
    val timeLabel: String,
    val lobbyTitle: String,
    val matchCount: Int = 6,
    val accentKey: String = "AMBER",
    val enabled: Boolean = true
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    WARM_PAPER("Sand"),
    DARK("Dark"),
    AMOLED("AMOLED")
}

enum class AccentPreset(val label: String, val primaryHex: Long, val secondaryHex: Long) {
    DYNAMIC_MONET("Material You", 0xFFFF6D00, 0xFF00897B),
    FF_ORANGE("FF Amber", 0xFFE65100, 0xFF00897B),
    PIXEL_OCEAN("Pixel Ocean", 0xFF0277BD, 0xFF00BFA5),
    SAGE_MINT("Sage Mint", 0xFF2E7D32, 0xFF558B2F),
    ROYAL_IRIS("Royal Iris", 0xFF5E35B1, 0xFFEC407A),
    CRIMSON_PRO("Crimson Pro", 0xFFC62828, 0xFFF59E0B),
    SUNSET_ROSE("Sunset Rose", 0xFFD81B60, 0xFFFF8F00),
    SLATE_MONO("Pixel Slate", 0xFF37474F, 0xFF00838F)
}

enum class IslandPreset(
    val label: String,
    val offsetX: Float,
    val offsetY: Float,
    val pillWidthDp: Float,
    val pillHeightDp: Float,
    val cornerRadiusDp: Float
) {
    ONEPLUS_NORD_CE4("OnePlus Nord CE 4 5G", 0f, 8f, 178f, 34f, 20f),
    CENTERED_PUNCH_HOLE("Centered Punch-Hole", 0f, 10f, 172f, 32f, 18f),
    LEFT_PUNCH_HOLE("Left Punch-Hole", -90f, 10f, 168f, 32f, 18f),
    TEARDROP_NOTCH("Teardrop Notch", 0f, 6f, 164f, 30f, 18f),
    CUSTOM("Custom", 0f, 8f, 176f, 34f, 20f)
}

enum class ScreenshotLayoutMode(val label: String) {
    NONE("None"),
    THUMBNAIL("Thumbnails"),
    GRID_2("2-per-Row"),
    FULL_WIDTH("Full Width")
}

enum class PdfScope(val label: String) {
    LOBBY("This Lobby"),
    DAY("Full Day"),
    WEEK("Full Week"),
    MONTH("Full Month"),
    CUSTOM("Custom Range")
}

enum class PdfPageSize(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    LETTER("US Letter", 612, 792)
}

enum class PdfOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class PdfDensity(val label: String) {
    COMPACT("Compact"),
    SPACIOUS("Spacious")
}

data class ScoringConfig(
    val placementPoints: Map<Int, Int> = FreeFireDefaults.DEFAULT_PLACEMENT_POINTS,
    val killPointValue: Int = 1,
    val logicalBenchmarkPtsPerMatch: Double = 20.0
) {
    fun placementPointsForRank(rank: Int): Int = placementPoints[rank.coerceIn(1, 12)] ?: 0
    fun killPointsForKills(kills: Int): Int = (kills.coerceAtLeast(0)) * killPointValue
    fun totalPoints(rank: Int, kills: Int): Int = placementPointsForRank(rank) + killPointsForKills(kills)
}

data class NotificationSettings(
    val showTotalPoints: Boolean = true,
    val showKillPoints: Boolean = true,
    val showPlacementPoints: Boolean = true,
    val showCurrentMatchNumber: Boolean = true,
    val showLastRank: Boolean = true,
    val showBooyahCount: Boolean = true,
    val showTeamName: Boolean = true,
    val expandedLayout: Boolean = true,
    val accentColorHex: Long = 0xFFFF6D00,
    val hapticOnSave: Boolean = true,
    val soundOnSave: Boolean = false,
    val autoDismissMinutes: Int = 0
)

data class DynamicIslandSettings(
    val enabled: Boolean = true,
    val preset: IslandPreset = IslandPreset.ONEPLUS_NORD_CE4,
    val offsetX: Float = 0f,
    val offsetY: Float = 8f,
    val pillWidthDp: Float = 178f,
    val pillHeightDp: Float = 34f,
    val cornerRadiusDp: Float = 20f,
    val opacity: Float = 0.94f,
    val autoDimInGame: Boolean = true
)

data class MapPresetConfig(
    val sixMatchMaps: List<String> = FreeFireDefaults.DEFAULT_6_MATCH_MAPS,
    val fourMatchMaps: List<String> = FreeFireDefaults.DEFAULT_4_MATCH_MAPS
) {
    fun mapForMatch(matchNumber: Int, lobbyPlannedMatches: Int): String {
        val list = if (lobbyPlannedMatches == 4) fourMatchMaps else sixMatchMaps
        val idx = (matchNumber - 1).coerceAtLeast(0)
        return list.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: "Random"
    }
}

data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val tutorialSeen: Boolean = false,
    val defaultTeamName: String = "",
    val defaultPlayerNames: List<String> = emptyList(),
    val teamLogoPath: String? = null,
    val recentTeamNames: List<String> = emptyList(),
    val customMaps: List<String> = emptyList(),
    val mapPresets: MapPresetConfig = MapPresetConfig(),
    val dailySlots: List<DailyLobbySlotPreset> = FreeFireDefaults.DEFAULT_DAILY_SLOTS,
    val autoShowDailySlots: Boolean = true,
    val scoring: ScoringConfig = ScoringConfig(),
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentPreset: AccentPreset = AccentPreset.DYNAMIC_MONET,
    val regionName: String = "India",
    val timeZoneId: String = java.util.TimeZone.getDefault().id,
    val storageTreeUri: String? = null,
    val storageDisplayPath: String = "Internal Storage/Documents/FF_Scrim_Log",
    val lastAutoSaveMillis: Long = 0L,
    val autoCloudSyncEnabled: Boolean = true,
    val notificationSettings: NotificationSettings = NotificationSettings(),
    val islandSettings: DynamicIslandSettings = DynamicIslandSettings()
) {
    val allMaps: List<String>
        get() = (FreeFireDefaults.MAPS + customMaps).distinct()
}

data class ScrimMatch(
    val id: String = UUID.randomUUID().toString(),
    val lobbyId: String,
    val matchNumber: Int,
    val mapName: String = "Bermuda",
    val rank: Int = 12,
    val kills: Int = 0,
    val placementPoints: Int = 0,
    val killPoints: Int = 0,
    val totalPoints: Int = 0,
    val notes: String = "",
    val screenshotFileName: String? = null,
    val screenshotLocalPath: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class ScrimLobby(
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE),
    val lobbyName: String,
    val teamName: String,
    val playerNames: List<String> = emptyList(),
    val organizer: String = "",
    val slotNumber: String = "",
    val timeLabel: String = "6:00 PM",
    val plannedMatches: Int = 6,
    val lobbyAccentKey: String = "AUTO",
    val overallStanding: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val matches: List<ScrimMatch> = emptyList()
) {
    val totalKills: Int get() = matches.sumOf { it.kills }
    val totalPlacementPoints: Int get() = matches.sumOf { it.placementPoints }
    val totalKillPoints: Int get() = matches.sumOf { it.killPoints }
    val totalPoints: Int get() = matches.sumOf { it.totalPoints }
    val booyahCount: Int get() = matches.count { it.rank == 1 }
    val podiumMatchCount: Int get() = matches.count { it.rank in 1..3 }
    val avgRank: Double get() = if (matches.isEmpty()) 0.0 else matches.map { it.rank }.average()
    val lastMatch: ScrimMatch? get() = matches.maxByOrNull { it.matchNumber }
    val displayRecordName: String
        get() = lobbyName.trim().takeIf { it.isNotBlank() }
            ?: ScoringAndAnalytics.formatLobbyRecordName(timeLabel, dateIso)
}

data class PeriodStats(
    val label: String,
    val lobbyCount: Int = 0,
    val matchCount: Int = 0,
    val totalPoints: Int = 0,
    val totalPlacementPoints: Int = 0,
    val totalKillPoints: Int = 0,
    val totalKills: Int = 0,
    val avgPointsPerMatch: Double = 0.0,
    val avgKillsPerMatch: Double = 0.0,
    val avgPlacementPointsPerMatch: Double = 0.0,
    val avgRank: Double = 0.0,
    val booyahCount: Int = 0,
    val booyahRate: Double = 0.0,
    val podiumCount: Int = 0,
    val podiumRate: Double = 0.0,
    val lobbyTop1Count: Int = 0,
    val lobbyTop2Count: Int = 0,
    val lobbyTop3Count: Int = 0,
    val logicalPerformanceScore: Double = 0.0,
    val mapsPlayed: List<String> = emptyList()
)

data class MetricDelta(
    val delta: Double,
    val percentChange: Double? = null,
    val isLowerBetter: Boolean = false
) {
    val isPositiveOutcome: Boolean
        get() = if (isLowerBetter) delta < 0 else delta > 0
}

data class PeriodDelta(
    val totalPoints: MetricDelta,
    val avgPointsPerMatch: MetricDelta,
    val avgKillsPerMatch: MetricDelta,
    val avgRank: MetricDelta,
    val booyahRate: MetricDelta,
    val podiumRate: MetricDelta,
    val logicalScore: MetricDelta
)

data class MapPerformanceStat(
    val mapName: String,
    val matches: Int,
    val totalPoints: Int,
    val totalKills: Int,
    val avgPoints: Double,
    val avgKills: Double,
    val avgRank: Double,
    val booyahs: Int
)

data class RankBucketStat(
    val label: String,
    val ranks: IntRange,
    val count: Int,
    val matches: List<Pair<ScrimLobby, ScrimMatch>>
)

data class DayFolder(
    val dateIso: String,
    val lobbies: List<ScrimLobby>,
    val stats: PeriodStats
)

data class WeekFolder(
    val weekIndex: Int,
    val label: String,
    val days: List<DayFolder>,
    val stats: PeriodStats,
    val previousWeekDelta: PeriodDelta? = null
)

data class MonthFolder(
    val year: Int,
    val month: Int,
    val key: String,
    val label: String,
    val folderName: String,
    val weeks: List<WeekFolder>,
    val stats: PeriodStats
)

data class StorageHealth(
    val displayPath: String = "Internal Storage/Documents/FF_Scrim_Log",
    val totalBytesUsed: Long = 0L,
    val totalFilesCount: Int = 0,
    val lastAutoSaveMillis: Long = 0L,
    val safConnected: Boolean = false,
    val statusMessage: String = "Ready"
)

data class LiveSessionState(
    val activeLobbyId: String? = null,
    val activeLobbyName: String = "",
    val activeTeamName: String = "",
    val activeTimeLabel: String = "",
    val activeDateIso: String = "",
    val matchCount: Int = 0,
    val totalPoints: Int = 0,
    val totalKillPoints: Int = 0,
    val totalPlacementPoints: Int = 0,
    val totalKills: Int = 0,
    val booyahCount: Int = 0,
    val lastRank: Int? = null,
    val draftRank: Int = 1,
    val draftKills: Int = 0,
    val draftMap: String = "Bermuda",
    val draftCustomTotalOverride: Int? = null,
    val notificationActive: Boolean = false,
    val islandActive: Boolean = false,
    val islandHiddenUntilMillis: Long = 0L,
    val lastFeedback: String? = null
)

data class PdfExportConfig(
    val scope: PdfScope = PdfScope.LOBBY,
    val targetLobbyId: String? = null,
    val targetDateIso: String? = null,
    val startDateIso: String? = null,
    val endDateIso: String? = null,
    val reportTitle: String = "",
    val footerText: String = "",
    val teamNameOverride: String? = null,
    val includeLogo: Boolean = false,
    val darkTheme: Boolean = false,
    val accentColorHex: Long = 0xFF00897B,
    val includeSummary: Boolean = true,
    val includeDeltas: Boolean = false,
    val includeGraphs: Boolean = true,
    val includeMatchTables: Boolean = true,
    val screenshotLayout: ScreenshotLayoutMode = ScreenshotLayoutMode.NONE,
    val includeLobbyMetadata: Boolean = false,
    val includePodiumFinancials: Boolean = false,
    val pageSize: PdfPageSize = PdfPageSize.A4,
    val orientation: PdfOrientation = PdfOrientation.PORTRAIT,
    val density: PdfDensity = PdfDensity.COMPACT
)

data class BackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val settings: AppSettings = AppSettings(),
    val lobbies: List<ScrimLobby> = emptyList()
)

data class RestoreSummary(
    val lobbiesRecovered: Int,
    val matchesRecovered: Int,
    val screenshotsRecovered: Int,
    val sourceLabel: String
)

data class UndoEvent(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val restoreAction: suspend () -> Unit
)

data class BatchDraftMatch(
    val key: String = UUID.randomUUID().toString(),
    val matchNumber: Int,
    val imageUri: android.net.Uri,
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

sealed interface RepoSyncEvent {
    data class LobbyUpserted(val lobby: ScrimLobby) : RepoSyncEvent
    data class LobbyDeleted(val lobbyId: String) : RepoSyncEvent
    data class SettingsUpdated(val settings: AppSettings) : RepoSyncEvent
}

