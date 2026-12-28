package com.example.data

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

data class ParsedMatchResult(
    val rank: Int,
    val kills: Int,
    val placementPoints: Int,
    val mapName: String,
    val teammateKills: List<Int> = emptyList(),
    val detectedRank: Boolean,
    val detectedKills: Boolean,
    val detectedPlacementPoints: Boolean = false,
    val detectedMap: Boolean,
    val rawSnippet: String,
    val detectionNote: String = ""
) {
    val confidenceLabel: String
        get() = when {
            detectedRank && detectedKills -> "High"
            detectedRank || detectedKills -> "Review"
            else -> "Manual"
        }

    val killsBreakdownLabel: String
        get() = when {
            teammateKills.size >= 2 -> teammateKills.joinToString("+") + "=$kills"
            detectedKills -> "${kills}K"
            else -> ""
        }
}

private data class OcrItem(
    val text: String,
    val box: Rect
) {
    val centerX: Int get() = box.centerX()
    val centerY: Int get() = box.centerY()
    val height: Int get() = box.height().coerceAtLeast(1)
}

/**
 * 100% offline on-device OCR parser powered by ML Kit Text Recognition (bundled Latin model).
 * Uses bounding-box spatial row/column clustering tailored specifically for Free Fire:
 * 1. Squad post-match screens (summing ALL teammates' kills reliably).
 * 2. 12-team lobby leaderboards (extracting rank, position points, kills & verifying totals).
 */
object OfflineMatchOcrParser {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val DAMAGE_OR_NOISE_HEADERS = listOf(
        "DAMAGE", "DMG", "HEALING", "HEAL", "REVIVE", "HELP", "ASSIST",
        "HEADSHOT", "ACCURACY", "SURVIVAL", "TIME", "DISTANCE", "KNOCK",
        "RATING", "SCORE", "MVP", "LIKE", "RANKING", "POINTS", "EXP", "GOLD"
    )

    private val KILL_HEADERS = listOf(
        "ELIMINATIONS", "ELIMINATION", "ELIMS", "ELIM", "KILLS", "KILL",
        "FINISHES", "FINISH", "FRAGS", "KO"
    )

    suspend fun parseScreenshot(
        context: Context,
        uri: Uri,
        teamNameHint: String,
        fallbackMap: String,
        allMaps: List<String>,
        scoringConfig: ScoringConfig = ScoringConfig()
    ): ParsedMatchResult = withContext(Dispatchers.IO) {
        val textResult = runCatching {
            val image = loadInputImage(context, uri)
            recognizeSuspend(image)
        }.getOrNull()

        if (textResult == null || textResult.text.isBlank()) {
            return@withContext ParsedMatchResult(
                rank = 1,
                kills = 0,
                placementPoints = scoringConfig.placementPointsForRank(1),
                mapName = fallbackMap,
                detectedRank = false,
                detectedKills = false,
                detectedPlacementPoints = false,
                detectedMap = false,
                rawSnippet = "No readable text found — please enter manually.",
                detectionNote = "No text detected"
            )
        }

        val rawText = textResult.text
        val items = extractOcrItems(textResult)
        val rows = clusterIntoRows(items)
        val lineStrings = rows.map { row -> row.joinToString(" ") { it.text }.trim() }.filter { it.isNotBlank() }

        val detectedMap = extractMap(rawText, allMaps)

        // Strategy 1: Try 12-team leaderboard table matching user's team name row + header columns
        val leaderboardMatch = extractFromLeaderboard(rows, teamNameHint, scoringConfig)

        // Strategy 2: Try Free Fire squad post-match screen (sums all 4 teammates' kills)
        val squadKillsResult = extractCombinedSquadKills(rows, items, rawText, lineStrings)

        // Rank & Position Points extraction
        val rank = leaderboardMatch?.rank ?: extractRank(rawText, lineStrings)
        val safeRank = (rank ?: 1).coerceIn(1, 12)
        val computedPlacePts = scoringConfig.placementPointsForRank(safeRank)
        val placePts = leaderboardMatch?.placementPts ?: computedPlacePts
        val detectedPlacePts = leaderboardMatch?.placementPts != null || rank != null

        // Choose the most reliable total squad kills estimate
        val finalKills: Int?
        val teammateList: List<Int>
        val note: String

        when {
            leaderboardMatch?.kills != null -> {
                finalKills = leaderboardMatch.kills
                teammateList = emptyList()
                note = "Leaderboard row matched"
            }
            squadKillsResult != null -> {
                finalKills = squadKillsResult.totalKills
                teammateList = squadKillsResult.perTeammate
                note = squadKillsResult.sourceNote
            }
            else -> {
                finalKills = null
                teammateList = emptyList()
                note = "Verify squad kills manually"
            }
        }

        val snippet = lineStrings.take(6).joinToString(" | ").take(220)

        ParsedMatchResult(
            rank = safeRank,
            kills = (finalKills ?: 0).coerceIn(0, 48),
            placementPoints = placePts.coerceAtLeast(0),
            mapName = detectedMap ?: fallbackMap,
            teammateKills = teammateList,
            detectedRank = rank != null,
            detectedKills = finalKills != null,
            detectedPlacementPoints = detectedPlacePts,
            detectedMap = detectedMap != null,
            rawSnippet = snippet,
            detectionNote = note
        )
    }

    private data class LeaderboardExtraction(
        val rank: Int?,
        val placementPts: Int?,
        val kills: Int?
    )

    private data class SquadKillsExtraction(
        val totalKills: Int,
        val perTeammate: List<Int>,
        val sourceNote: String
    )

    private fun loadInputImage(context: Context, uri: Uri): InputImage {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / sample > 2400) sample *= 2
        return if (sample > 1) {
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
            if (bmp != null) InputImage.fromBitmap(bmp, 0) else InputImage.fromFilePath(context, uri)
        } else {
            InputImage.fromFilePath(context, uri)
        }
    }

    private suspend fun recognizeSuspend(image: InputImage): Text =
        suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resumeWithException(err)
                }
        }

    /**
     * Collect granular OCR tokens (preferring Line segments split by Elements when wide)
     * so adjacent columns (e.g., "4  5  3  2") keep independent X coordinates.
     */
    private fun extractOcrItems(text: Text): List<OcrItem> {
        val out = mutableListOf<OcrItem>()
        text.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                val elements = line.elements
                if (elements.size > 1) {
                    elements.forEach { el ->
                        val box = el.boundingBox
                        val clean = el.text.trim()
                        if (box != null && clean.isNotBlank()) {
                            out.add(OcrItem(clean, box))
                        }
                    }
                } else {
                    val box = line.boundingBox
                    val clean = line.text.trim()
                    if (box != null && clean.isNotBlank()) {
                        out.add(OcrItem(clean, box))
                    }
                }
            }
        }
        return out
    }

    private fun clusterIntoRows(items: List<OcrItem>): List<List<OcrItem>> {
        if (items.isEmpty()) return emptyList()
        val sortedHeights = items.map { it.height }.sorted()
        val medianH = sortedHeights[sortedHeights.size / 2].coerceAtLeast(10)
        val yTolerance = (medianH * 0.72f).toInt().coerceAtLeast(12)

        val rows = mutableListOf<MutableList<OcrItem>>()
        items.sortedBy { it.centerY }.forEach { item ->
            val targetRow = rows.firstOrNull { row ->
                val avgY = row.map { it.centerY }.average()
                abs(item.centerY - avgY) <= yTolerance
            }
            if (targetRow != null) {
                targetRow.add(item)
            } else {
                rows.add(mutableListOf(item))
            }
        }
        rows.forEach { row -> row.sortBy { it.box.left } }
        return rows.sortedBy { row -> row.first().centerY }
    }

    private fun extractMap(rawText: String, allMaps: List<String>): String? {
        val upper = rawText.uppercase()
        val orderedCandidates = listOf(
            "BERMUDA REMASTERED" to "Bermuda Remastered",
            "REMASTERED" to "Bermuda Remastered",
            "BERMUDA" to "Bermuda",
            "BERMLDA" to "Bermuda",
            "BERMUD4" to "Bermuda",
            "PURGATORY" to "Purgatory",
            "PURGAT0RY" to "Purgatory",
            "KALAHARI" to "Kalahari",
            "KALAHAR1" to "Kalahari",
            "NEXTERRA" to "NeXTerra",
            "NEX TERRA" to "NeXTerra",
            "SOLARA" to "Solara",
            "S0LARA" to "Solara",
            "ALPINE" to "Alpine",
            "ALP1NE" to "Alpine"
        )
        orderedCandidates.firstOrNull { (needle, _) -> upper.contains(needle) }?.let { return it.second }
        return allMaps.firstOrNull { map ->
            map.length >= 4 && !map.equals("Random", ignoreCase = true) && upper.contains(map.uppercase())
        }
    }

    private fun parseOcrInt(raw: String, maxAllowed: Int): Int? {
        val cleaned = raw.trim()
            .replace("#", "")
            .replace(",", "")
            .replace(".", "")
        if (cleaned.isEmpty() || cleaned.contains("%") || cleaned.contains(":")) return null
        // Allow careful digit normalization only for short tokens that are mostly numeric
        val normalized = if (cleaned.length <= 2 && cleaned.any { it.isDigit() }) {
            cleaned
                .replace('O', '0')
                .replace('o', '0')
                .replace('I', '1')
                .replace('l', '1')
                .replace('S', '5')
                .replace('B', '8')
        } else cleaned
        if (!normalized.all { it.isDigit() }) return null
        val v = normalized.toIntOrNull() ?: return null
        return if (v in 0..maxAllowed) v else null
    }

    private fun isKillHeaderToken(text: String): Boolean {
        val u = text.uppercase().replace(Regex("[^A-Z]"), "")
        if (u.isBlank()) return false
        if (DAMAGE_OR_NOISE_HEADERS.any { u.contains(it) }) return false
        return KILL_HEADERS.any { h -> u == h || (u.length <= h.length + 3 && u.contains(h)) }
    }

    /**
     * Strategy 1: Spatial 12-team leaderboard parser.
     * Detects column headers (Rank/Pos, Place Pts/PP, Kills/KP, Total/Pts) and maps values from the team's row.
     */
    private fun extractFromLeaderboard(
        rows: List<List<OcrItem>>,
        teamNameHint: String,
        scoringConfig: ScoringConfig
    ): LeaderboardExtraction? {
        val cleanHint = teamNameHint.trim().lowercase()
        if (cleanHint.length < 2) return null
        val hintTokens = cleanHint.split(Regex("\\s+")).filter { it.length >= 2 }
        if (hintTokens.isEmpty()) return null

        val teamRowIdx = rows.indexOfFirst { row ->
            val joined = row.joinToString(" ") { it.text }.lowercase()
            joined.contains(cleanHint) ||
                (hintTokens.size >= 2 && hintTokens.count { joined.contains(it) } >= minOf(2, hintTokens.size)) ||
                (hintTokens.size == 1 && hintTokens[0].length >= 4 && joined.contains(hintTokens[0]))
        }
        if (teamRowIdx == -1) return null

        // Look for a header row above the team row
        var rankColX: Int? = null
        var ppColX: Int? = null
        var killColX: Int? = null
        var totalColX: Int? = null

        for (i in 0 until teamRowIdx) {
            val row = rows[i]
            val joinedUp = row.joinToString(" ") { it.text }.uppercase()
            val looksLikeHeader = listOf("RANK", "POS", "TEAM", "KILL", "ELIM", "PP", "KP", "PTS", "TOTAL", "PLACE").count {
                joinedUp.contains(it)
            } >= 2
            if (!looksLikeHeader) continue
            row.forEach { item ->
                val u = item.text.uppercase()
                when {
                    u.contains("RANK") || u.contains("POS") || u == "#" -> rankColX = item.centerX
                    u == "PP" || u.contains("PLACE") -> ppColX = item.centerX
                    u == "KP" || isKillHeaderToken(u) -> killColX = item.centerX
                    u.contains("TOTAL") || u == "PTS" || u == "POINTS" -> totalColX = item.centerX
                }
            }
        }

        val targetRow = rows[teamRowIdx]
        val numericItems = targetRow.mapNotNull { item ->
            val v = parseOcrInt(item.text, maxAllowed = 99)
            if (v != null) item to v else null
        }
        if (numericItems.isEmpty()) return null

        fun closestTo(colX: Int?, maxRange: Int = 140): Int? {
            if (colX == null) return null
            return numericItems
                .filter { abs(it.first.centerX - colX) <= maxRange }
                .minByOrNull { abs(it.first.centerX - colX) }
                ?.second
        }

        val rankFromCol = closestTo(rankColX)?.takeIf { it in 1..12 }
        val ppFromCol = closestTo(ppColX)?.takeIf { it in 0..25 }
        val killsFromCol = closestTo(killColX)?.takeIf { it in 0..48 }
        val totalFromCol = closestTo(totalColX)?.takeIf { it in 0..60 }

        // Smart fallback within the row when header columns weren't fully read
        val rank = rankFromCol ?: numericItems.firstOrNull { it.second in 1..12 }?.second
        val kills = when {
            killsFromCol != null -> killsFromCol
            ppFromCol != null && totalFromCol != null && totalFromCol >= ppFromCol -> {
                (totalFromCol - ppFromCol).takeIf { it in 0..48 }
            }
            else -> {
                // Typical Free Fire table order after team name: [Rank], Team, [PP], [KP/Kills], [Total]
                val afterRank = numericItems.dropWhile { it.second == rank }.map { it.second }
                when {
                    afterRank.size >= 3 && afterRank[0] + afterRank[1] == afterRank[2] -> afterRank[1]
                    afterRank.size >= 2 && rank != null && scoringConfig.placementPointsForRank(rank) + afterRank[0] == afterRank[1] -> afterRank[0]
                    afterRank.size >= 2 && afterRank[0] in 0..12 && afterRank[1] in 0..48 -> afterRank[1]
                    afterRank.size == 1 && afterRank[0] in 0..48 -> afterRank[0]
                    else -> null
                }
            }
        }
        val pp = ppFromCol ?: rank?.let { scoringConfig.placementPointsForRank(it) }

        return if (rank != null || kills != null) {
            LeaderboardExtraction(rank = rank, placementPts = pp, kills = kills)
        } else null
    }

    /**
     * Strategy 2: Free Fire squad post-match screen parser.
     * Reliably sums ALL teammates' kills across vertical tables, horizontal player cards, or row headers.
     */
    private fun extractCombinedSquadKills(
        rows: List<List<OcrItem>>,
        allItems: List<OcrItem>,
        rawText: String,
        lineStrings: List<String>
    ): SquadKillsExtraction? {
        // 1. Explicit total / squad / team kills phrase takes top priority
        val explicitPatterns = listOf(
            Regex("""\b(?:TOTAL|SQUAD|TEAM)\s*(?:KILLS?|ELIMS?|ELIMINATIONS?|FINISH(?:ES)?)\s*[:\-]?\s*(\d{1,2})\b"""),
            Regex("""\b(\d{1,2})\s*(?:TOTAL|SQUAD|TEAM)\s*(?:KILLS?|ELIMS?|ELIMINATIONS?)\b""")
        )
        val upperText = rawText.uppercase()
        for (regex in explicitPatterns) {
            val m = regex.find(upperText)
            val v = m?.groupValues?.get(1)?.toIntOrNull()
            if (v != null && v in 0..48) {
                return SquadKillsExtraction(v, emptyList(), "Squad total detected")
            }
        }

        // 2. Vertical table column: 1 "KILLS"/"ELIMS" header with 2–4 teammate numbers directly underneath at same X
        for ((rowIdx, row) in rows.withIndex()) {
            val killHeader = row.firstOrNull { isKillHeaderToken(it.text) } ?: continue
            val colX = killHeader.centerX
            val colTol = maxOf(killHeader.box.width(), 90)
            val columnValues = mutableListOf<Int>()
            var lastRowY = killHeader.centerY

            for (nextIdx in (rowIdx + 1) until minOf(rows.size, rowIdx + 9)) {
                val nextRow = rows[nextIdx]
                val joinedUp = nextRow.joinToString(" ") { it.text }.uppercase()
                if (joinedUp.contains("TOTAL") || joinedUp.contains("SUMMARY") || joinedUp.contains("BACK") ||
                    joinedUp.contains("PLAY AGAIN") || joinedUp.contains("NEXT")
                ) {
                    // If a TOTAL row appears right below the teammates, verify/use it
                    val totalNum = nextRow
                        .filter { abs(it.centerX - colX) <= colTol }
                        .mapNotNull { parseOcrInt(it.text, maxAllowed = 48) }
                        .firstOrNull()
                    if (totalNum != null && totalNum >= columnValues.sum() && columnValues.isNotEmpty()) {
                        return SquadKillsExtraction(totalNum, columnValues.toList(), "Verified squad sum")
                    }
                    break
                }
                val gapY = nextRow.first().centerY - lastRowY
                if (columnValues.isNotEmpty() && gapY > killHeader.height * 6) break

                val cell = nextRow
                    .filter { abs(it.centerX - colX) <= colTol }
                    .minByOrNull { abs(it.centerX - colX) }
                val num = cell?.let { parseOcrInt(it.text, maxAllowed = 28) }
                if (num != null) {
                    columnValues.add(num)
                    lastRowY = nextRow.first().centerY
                    if (columnValues.size >= 4) break
                }
            }
            if (columnValues.size >= 2) {
                val sum = columnValues.sum()
                if (sum in 0..48) {
                    return SquadKillsExtraction(
                        totalKills = sum,
                        perTeammate = columnValues,
                        sourceNote = "Summed ${columnValues.size} teammates"
                    )
                }
            }
        }

        // 3. Horizontal player cards: multiple "KILLS"/"ELIM" labels side-by-side (2–4 players)
        val killLabels = allItems.filter { isKillHeaderToken(it.text) }
        if (killLabels.size in 2..6) {
            val picked = mutableListOf<Int>()
            killLabels.sortedBy { it.box.left }.forEach { label ->
                // Check same-row neighbor immediately right, or item directly below the label
                val rightNeighbor = allItems.firstOrNull { cand ->
                    cand !== label &&
                        abs(cand.centerY - label.centerY) <= label.height &&
                        cand.box.left >= label.box.right - 6 &&
                        cand.box.left - label.box.right <= maxOf(label.box.width() * 2, 120) &&
                        parseOcrInt(cand.text, 28) != null
                }
                val belowNeighbor = allItems.firstOrNull { cand ->
                    cand !== label &&
                        abs(cand.centerX - label.centerX) <= maxOf(label.box.width(), 80) &&
                        cand.box.top >= label.box.bottom - 4 &&
                        cand.box.top - label.box.bottom <= label.height * 3 &&
                        parseOcrInt(cand.text, 28) != null
                }
                val valNum = (rightNeighbor ?: belowNeighbor)?.let { parseOcrInt(it.text, 28) }
                if (valNum != null) picked.add(valNum)
            }
            if (picked.size >= 2) {
                val sum = picked.sum()
                if (sum in 0..48) {
                    return SquadKillsExtraction(
                        totalKills = sum,
                        perTeammate = picked,
                        sourceNote = "Summed ${picked.size} player cards"
                    )
                }
            }
        }

        // 4. Horizontal row header: "ELIMINATIONS   4   2   5   1" (one label on left, up to 4 teammate numbers right)
        for (row in rows) {
            val headerIdx = row.indexOfFirst { isKillHeaderToken(it.text) }
            if (headerIdx == -1) continue
            val rightNums = row.drop(headerIdx + 1)
                .mapNotNull { parseOcrInt(it.text, maxAllowed = 28) }
                .take(4)
            if (rightNums.size >= 2) {
                val sum = rightNums.sum()
                if (sum in 0..48) {
                    return SquadKillsExtraction(
                        totalKills = sum,
                        perTeammate = rightNums,
                        sourceNote = "Summed ${rightNums.size} teammates"
                    )
                }
            }
        }

        // 5. Fallback: single explicit kill value (solo / cropped screenshot)
        val singlePatterns = listOf(
            Regex("""\b(?:KILLS?|ELIMS?|ELIMINATIONS?|FINISH(?:ES)?|KO)\s*[:\-]?\s*(\d{1,2})\b"""),
            Regex("""\b(\d{1,2})\s*(?:KILLS?|ELIMS?|ELIMINATIONS?|FINISH(?:ES)?)\b""")
        )
        for (regex in singlePatterns) {
            val m = regex.find(upperText)
            val v = m?.groupValues?.get(1)?.toIntOrNull()
            if (v != null && v in 0..48) {
                return SquadKillsExtraction(v, listOf(v), "Single kill count")
            }
        }

        for (i in lineStrings.indices) {
            val lUp = lineStrings[i].uppercase().trim()
            if (KILL_HEADERS.contains(lUp)) {
                val nextNum = lineStrings.getOrNull(i + 1)
                    ?.let { Regex("\\b(\\d{1,2})\\b").find(it)?.groupValues?.get(1)?.toIntOrNull() }
                if (nextNum != null && nextNum in 0..48) {
                    return SquadKillsExtraction(nextNum, listOf(nextNum), "Single kill count")
                }
            }
        }
        return null
    }

    private fun extractRank(rawText: String, lines: List<String>): Int? {
        val upper = rawText.uppercase()
            .replace("B00YAH", "BOOYAH")
            .replace("B0OYAH", "BOOYAH")
            .replace("BO0YAH", "BOOYAH")
            .replace("B00YAN", "BOOYAH")

        if (upper.contains("BOOYAH") || upper.contains("VICTORY")) {
            return 1
        }

        val patterns = listOf(
            Regex("""#\s*(1[0-2]|[1-9])\b"""),
            Regex("""\b(1[0-2]|[1-9])\s*/\s*12\b"""),
            Regex("""\bRANK\s*[:#]?\s*(1[0-2]|[1-9])\b"""),
            Regex("""\bPOS(?:ITION)?\s*[:#]?\s*(1[0-2]|[1-9])\b"""),
            Regex("""\bPLACE(?:MENT)?\s*[:#]?\s*(1[0-2]|[1-9])\b"""),
            Regex("""\bTOP\s*#?\s*(1[0-2]|[1-9])\b"""),
            Regex("""\b(1ST|2ND|3RD|[4-9]TH|1[0-2]TH)\b""")
        )
        for (line in lines) {
            val lUp = line.uppercase()
                .replace("L/12", "1/12")
                .replace("I/12", "1/12")
                .replace("O/12", "1/12")
                .replace("|/12", "1/12")
            for (regex in patterns) {
                val m = regex.find(lUp) ?: continue
                val g = m.groupValues[1]
                    .replace("ST", "")
                    .replace("ND", "")
                    .replace("RD", "")
                    .replace("TH", "")
                val parsed = g.toIntOrNull()
                if (parsed != null && parsed in 1..12) return parsed
            }
        }
        return null
    }
}
