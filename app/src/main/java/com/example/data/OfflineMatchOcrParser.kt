package com.example.data

import android.content.Context
import android.graphics.BitmapFactory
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

data class ParsedMatchResult(
    val rank: Int,
    val kills: Int,
    val mapName: String,
    val detectedRank: Boolean,
    val detectedKills: Boolean,
    val detectedMap: Boolean,
    val rawSnippet: String
) {
    val confidenceLabel: String
        get() = when {
            detectedRank && detectedKills -> "High"
            detectedRank || detectedKills -> "Review"
            else -> "Manual"
        }
}

/**
 * 100% offline on-device OCR parser powered by ML Kit Text Recognition (bundled Latin model).
 * Tailored exclusively for Free Fire match result screens & 12-team lobby scoreboards.
 */
object OfflineMatchOcrParser {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun parseScreenshot(
        context: Context,
        uri: Uri,
        teamNameHint: String,
        fallbackMap: String,
        allMaps: List<String>
    ): ParsedMatchResult = withContext(Dispatchers.IO) {
        val textResult = runCatching {
            val image = loadInputImage(context, uri)
            recognizeSuspend(image)
        }.getOrNull()

        if (textResult == null || textResult.text.isBlank()) {
            return@withContext ParsedMatchResult(
                rank = 1,
                kills = 0,
                mapName = fallbackMap,
                detectedRank = false,
                detectedKills = false,
                detectedMap = false,
                rawSnippet = "No readable text found — please verify rank & kills manually."
            )
        }

        val rawText = textResult.text
        val lines = textResult.textBlocks
            .flatMap { it.lines }
            .map { it.text.trim() }
            .filter { it.isNotBlank() }

        val detectedMap = extractMap(rawText, allMaps)
        val teamRowResult = extractFromTeamRow(lines, teamNameHint)

        val rankResult = teamRowResult?.first ?: extractRank(rawText, lines)
        val killsResult = teamRowResult?.second ?: extractKills(rawText, lines)

        val snippet = lines.take(6).joinToString(" | ").take(220)

        ParsedMatchResult(
            rank = (rankResult ?: 1).coerceIn(1, 12),
            kills = (killsResult ?: 0).coerceIn(0, 48),
            mapName = detectedMap ?: fallbackMap,
            detectedRank = rankResult != null,
            detectedKills = killsResult != null,
            detectedMap = detectedMap != null,
            rawSnippet = snippet
        )
    }

    private fun loadInputImage(context: Context, uri: Uri): InputImage {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / sample > 1800) sample *= 2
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

    private fun extractMap(rawText: String, allMaps: List<String>): String? {
        val upper = rawText.uppercase()
        val orderedCandidates = listOf(
            "BERMUDA REMASTERED" to "Bermuda Remastered",
            "REMASTERED" to "Bermuda Remastered",
            "BERMUDA" to "Bermuda",
            "BERMLDA" to "Bermuda",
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

    /**
     * When a screenshot is a 12-team lobby scoreboard, look for the user's team name row
     * and extract Rank (#1-#12) and Kills from that row (or neighboring line).
     */
    private fun extractFromTeamRow(lines: List<String>, teamNameHint: String): Pair<Int?, Int?>? {
        val cleanHint = teamNameHint.trim().lowercase()
        if (cleanHint.length < 3) return null
        val tokens = cleanHint.split(Regex("\\s+")).filter { it.length >= 3 }
        if (tokens.isEmpty()) return null

        val matchIdx = lines.indexOfFirst { line ->
            val low = line.lowercase()
            low.contains(cleanHint) || tokens.count { low.contains(it) } >= minOf(2, tokens.size)
        }
        if (matchIdx == -1) return null

        val contextWindow = buildString {
            if (matchIdx > 0) append(lines[matchIdx - 1]).append(" ")
            append(lines[matchIdx])
            if (matchIdx < lines.lastIndex) append(" ").append(lines[matchIdx + 1])
        }
        val nums = Regex("\\b(\\d{1,2})\\b").findAll(contextWindow)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .toList()
        if (nums.isEmpty()) return null

        val rank = nums.firstOrNull { it in 1..12 }
        val remaining = if (rank != null) nums.drop(1) else nums
        val kills = remaining.firstOrNull { it in 0..40 }
        return if (rank != null || kills != null) rank to kills else null
    }

    private fun extractRank(rawText: String, lines: List<String>): Int? {
        val upper = rawText.uppercase()
            .replace("B00YAH", "BOOYAH")
            .replace("B0OYAH", "BOOYAH")
            .replace("BO0YAH", "BOOYAH")

        if (upper.contains("BOOYAH") || upper.contains("VICTORY")) {
            return 1
        }

        val patterns = listOf(
            Regex("""#\s*(1[0-2]|[1-9])\b"""),
            Regex("""\b(1[0-2]|[1-9])\s*/\s*12\b"""),
            Regex("""\bRANK\s*[:#]?\s*(1[0-2]|[1-9])\b"""),
            Regex("""\bPLACE(?:MENT)?\s*[:#]?\s*(1[0-2]|[1-9])\b"""),
            Regex("""\bTOP\s*#?\s*(1[0-2]|[1-9])\b"""),
            Regex("""\b(1ST|2ND|3RD|[4-9]TH|1[0-2]TH)\b""")
        )
        for (line in lines) {
            val lUp = line.uppercase().replace("L/12", "1/12").replace("I/12", "1/12").replace("O/12", "1/12")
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

    private fun extractKills(rawText: String, lines: List<String>): Int? {
        val patterns = listOf(
            Regex("""\b(?:KILLS?|ELIMS?|ELIMINATIONS?|FINISH(?:ES)?|KO)\s*[:\-]?\s*(\d{1,2})\b"""),
            Regex("""\b(\d{1,2})\s*(?:KILLS?|ELIMS?|ELIMINATIONS?|FINISH(?:ES)?)\b""")
        )
        for (regex in patterns) {
            val m = regex.find(rawText.uppercase())
            val v = m?.groupValues?.get(1)?.toIntOrNull()
            if (v != null && v in 0..48) return v
        }

        // Fallback: look at line immediately after a standalone "KILLS" / "ELIM" header
        for (i in lines.indices) {
            val lUp = lines[i].uppercase()
            if (lUp == "KILLS" || lUp == "KILL" || lUp == "ELIM" || lUp == "ELIMINATIONS" || lUp == "ELIMS") {
                val nextNum = lines.getOrNull(i + 1)
                    ?.let { Regex("\\b(\\d{1,2})\\b").find(it)?.groupValues?.get(1)?.toIntOrNull() }
                if (nextNum != null && nextNum in 0..48) return nextNum
            }
        }
        return null
    }
}
