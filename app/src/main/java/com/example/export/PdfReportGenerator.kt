package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.AppSettings
import com.example.data.PdfDensity
import com.example.data.PdfExportConfig
import com.example.data.PdfOrientation
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import com.example.data.ScreenshotLayoutMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    suspend fun generatePdf(
        context: Context,
        config: PdfExportConfig,
        lobbies: List<ScrimLobby>,
        settings: AppSettings,
        scopeSubtitle: String
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val rawW = config.pageSize.widthPt
        val rawH = config.pageSize.heightPt
        val pageW = if (config.orientation == PdfOrientation.PORTRAIT) rawW else rawH
        val pageH = if (config.orientation == PdfOrientation.PORTRAIT) rawH else rawW
        val margin = if (config.density == PdfDensity.COMPACT) 24f else 32f
        val contentW = pageW - margin * 2f

        val bgColor = if (config.darkTheme) Color.parseColor("#141210") else Color.WHITE
        val cardColor = if (config.darkTheme) Color.parseColor("#211D19") else Color.parseColor("#F7F4F0")
        val textColor = if (config.darkTheme) Color.parseColor("#F5F0EB") else Color.parseColor("#1C1814")
        val mutedColor = if (config.darkTheme) Color.parseColor("#B5AAA0") else Color.parseColor("#6E655E")
        val accentColor = config.accentColorHex.toInt()
        val tealColor = Color.parseColor("#00897B")
        val goldColor = Color.parseColor("#F59E0B")
        val borderColor = if (config.darkTheme) Color.parseColor("#38312B") else Color.parseColor("#E3DDD5")

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 9.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 8.2f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }

        val timestamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
        var pageNum = 0
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, ++pageNum).create())
        var canvas = page.canvas
        canvas.drawColor(bgColor)
        var y = margin

        fun finishPage() {
            canvas.drawLine(margin, pageH - 26f, pageW - margin, pageH - 26f, strokePaint)
            canvas.drawText(config.footerText, margin, pageH - 13f, mutedPaint)
            val rightText = "$timestamp  •  Page $pageNum"
            canvas.drawText(rightText, pageW - margin - mutedPaint.measureText(rightText), pageH - 13f, mutedPaint)
            doc.finishPage(page)
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageH - 38f) {
                finishPage()
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, ++pageNum).create())
                canvas = page.canvas
                canvas.drawColor(bgColor)
                y = margin
            }
        }

        // ---- Header Banner ----
        val headerH = 66f
        canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + headerH), 12f, 12f, cardPaint)
        canvas.drawRoundRect(RectF(margin, y, margin + 5f, y + headerH), 3f, 3f, accentPaint)

        var textStartX = margin + 16f
        if (config.includeLogo && !settings.teamLogoPath.isNullOrBlank()) {
            val logoFile = File(settings.teamLogoPath)
            if (logoFile.exists()) {
                val bmp = BitmapFactory.decodeFile(logoFile.absolutePath)
                if (bmp != null) {
                    val dest = RectF(margin + 14f, y + 11f, margin + 58f, y + 55f)
                    canvas.drawBitmap(bmp, null, dest, null)
                    bmp.recycle()
                    textStartX = margin + 68f
                }
            }
        }

        val displayTeam = config.teamNameOverride?.takeIf { it.isNotBlank() }
            ?: lobbies.firstOrNull()?.teamName?.takeIf { it.isNotBlank() }
            ?: settings.defaultTeamName.ifBlank { "Free Fire Squad" }
        canvas.drawText(config.reportTitle, textStartX, y + 26f, titlePaint)
        canvas.drawText("$displayTeam  •  $scopeSubtitle  •  Free Fire Esports", textStartX, y + 43f, bodyPaint)
        canvas.drawText("Report generated: $timestamp", textStartX, y + 56f, mutedPaint)
        y += headerH + 14f

        val stats = ScoringAndAnalytics.computePeriodStats(scopeSubtitle, lobbies, settings.scoring)

        // ---- Executive Summary ----
        if (config.includeSummary) {
            ensureSpace(78f)
            canvas.drawText("Executive Summary", margin, y + 10f, headingPaint)
            y += 16f
            val kpis = listOf(
                "Total Points" to "${stats.totalPoints}",
                "Total Kills" to "${stats.totalKills}",
                "Matches" to "${stats.matchCount}",
                "Booyahs (#1)" to "${stats.booyahCount}",
                "Perf. Index" to "${"%.1f".format(Locale.ENGLISH, stats.logicalPerformanceScore)}/100"
            )
            val gap = 8f
            val cardW = (contentW - gap * (kpis.size - 1)) / kpis.size
            val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            kpis.forEachIndexed { idx, (label, value) ->
                val x = margin + idx * (cardW + gap)
                canvas.drawRoundRect(RectF(x, y, x + cardW, y + 48f), 8f, 8f, cardPaint)
                canvas.drawText(value, x + 10f, y + 25f, kpiValPaint)
                canvas.drawText(label, x + 10f, y + 39f, mutedPaint)
            }
            y += 60f
        }

        // ---- Podium & Financials ----
        if (config.includePodiumFinancials) {
            ensureSpace(58f)
            canvas.drawText("Podium & Prize Summary", margin, y + 10f, headingPaint)
            y += 16f
            val podiumLine = "Lobby Finishes:  #1 Gold: ${stats.lobbyTop1Count}   •   #2 Silver: ${stats.lobbyTop2Count}   •   " +
                "#3 Bronze: ${stats.lobbyTop3Count}   •   #4 Bonus: ${stats.lobbyTop4PrizeCount}"
            val finLine = "Entry Fees: ${ScoringAndAnalytics.formatCurrency(stats.totalEntryFees)}   •   " +
                "Prize Won: ${ScoringAndAnalytics.formatCurrency(stats.totalPrizeWon)}   •   " +
                "Net Profit: ${ScoringAndAnalytics.formatCurrency(stats.netProfit)}"
            canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + 38f), 8f, 8f, cardPaint)
            canvas.drawText(podiumLine, margin + 10f, y + 15f, bodyPaint)
            canvas.drawText(finLine, margin + 10f, y + 29f, bodyPaint)
            y += 48f
        }

        // ---- Analytics Charts (Placement vs Kill Stacked Bars + Trend) ----
        val allMatches = lobbies.flatMap { it.matches }
        if (config.includeGraphs && allMatches.isNotEmpty()) {
            ensureSpace(136f)
            canvas.drawText("Performance Charts — Placement vs Kill Points", margin, y + 10f, headingPaint)
            y += 16f
            val chartH = 104f
            canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + chartH), 8f, 8f, cardPaint)
            val recent = allMatches.takeLast(14)
            val maxPts = (recent.maxOfOrNull { it.totalPoints } ?: 1).coerceAtLeast(10).toFloat()
            val slotW = (contentW - 24f) / recent.size.coerceAtLeast(1)
            val barW = (slotW * 0.58f).coerceAtMost(24f)
            val placePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tealColor }
            val killPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            val baseY = y + chartH - 20f
            val maxBarH = chartH - 38f
            recent.forEachIndexed { idx, m ->
                val cx = margin + 12f + slotW * idx + (slotW - barW) / 2f
                val pH = (m.placementPoints / maxPts) * maxBarH
                val kH = (m.killPoints / maxPts) * maxBarH
                canvas.drawRect(cx, baseY - pH, cx + barW, baseY, placePaint)
                canvas.drawRect(cx, baseY - pH - kH, cx + barW, baseY - pH, killPaint)
                canvas.drawText("M${m.matchNumber}", cx, baseY + 11f, mutedPaint)
            }
            // Mini legend
            canvas.drawRect(margin + contentW - 140f, y + 8f, margin + contentW - 132f, y + 16f, placePaint)
            canvas.drawText("Placement", margin + contentW - 128f, y + 15f, mutedPaint)
            canvas.drawRect(margin + contentW - 72f, y + 8f, margin + contentW - 64f, y + 16f, killPaint)
            canvas.drawText("Kills", margin + contentW - 60f, y + 15f, mutedPaint)
            y += chartH + 14f
        }

        // ---- Per-Lobby Metadata, Tables & Screenshots ----
        val rowH = if (config.density == PdfDensity.COMPACT) 16f else 20f
        lobbies.forEach { lobby ->
            ensureSpace(56f)
            if (config.includeLobbyMetadata) {
                canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + 32f), 6f, 6f, cardPaint)
                canvas.drawText(
                    "${lobby.lobbyName}  •  Team: ${lobby.teamName}  •  ${ScoringAndAnalytics.formatShortDate(lobby.dateIso)} (${lobby.timeLabel})",
                    margin + 10f,
                    y + 13f,
                    headingPaint
                )
                val metaParts = mutableListOf<String>()
                if (lobby.organizer.isNotBlank()) metaParts.add("Org: ${lobby.organizer}")
                if (lobby.slotNumber.isNotBlank()) metaParts.add("Slot #${lobby.slotNumber}")
                lobby.overallStanding?.let { metaParts.add("Standing: #$it") }
                metaParts.add("Total: ${lobby.totalPoints} pts (${lobby.totalKills}K)")
                canvas.drawText(metaParts.joinToString("  •  "), margin + 10f, y + 25f, mutedPaint)
                y += 38f
            }

            if (config.includeMatchTables && lobby.matches.isNotEmpty()) {
                ensureSpace(rowH + 10f)
                val cols = floatArrayOf(0f, 0.08f, 0.30f, 0.42f, 0.54f, 0.67f, 0.80f, 0.90f)
                val headers = listOf("M#", "Map", "Rank", "Kills", "Place", "Kill Pts", "Total", "Note")
                val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    textSize = 8.4f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                headers.forEachIndexed { i, h ->
                    canvas.drawText(h, margin + contentW * cols[i] + 4f, y + 12f, hdrPaint)
                }
                y += rowH
                canvas.drawLine(margin, y, margin + contentW, y, strokePaint)

                lobby.matches.sortedBy { it.matchNumber }.forEach { m ->
                    ensureSpace(rowH + 2f)
                    val rankStr = if (m.rank == 1) "#1 Booyah" else "#${m.rank}"
                    val rowVals = listOf(
                        "M${m.matchNumber}",
                        m.mapName.take(15),
                        rankStr,
                        "${m.kills}",
                        "${m.placementPoints}",
                        "${m.killPoints}",
                        "${m.totalPoints}",
                        m.notes.take(12)
                    )
                    rowVals.forEachIndexed { i, v ->
                        val p = if (i == 6) headingPaint.apply { textSize = 8.8f } else bodyPaint.apply { textSize = 8.6f }
                        canvas.drawText(v, margin + contentW * cols[i] + 4f, y + rowH - 5f, p)
                    }
                    headingPaint.textSize = 12.5f
                    bodyPaint.textSize = 9.5f
                    y += rowH
                    canvas.drawLine(margin, y, margin + contentW, y, strokePaint)
                }
                y += 8f
            }

            // Screenshots layout
            if (config.screenshotLayout != ScreenshotLayoutMode.NONE) {
                val imgs = lobby.matches.filter { !it.screenshotLocalPath.isNullOrBlank() && File(it.screenshotLocalPath).exists() }
                if (imgs.isNotEmpty()) {
                    when (config.screenshotLayout) {
                        ScreenshotLayoutMode.THUMBNAIL -> {
                            val cols = 3
                            val w = (contentW - 16f) / cols
                            val h = w * 0.56f
                            imgs.chunked(cols).forEach { row ->
                                ensureSpace(h + 20f)
                                row.forEachIndexed { idx, m ->
                                    val x = margin + idx * (w + 8f)
                                    drawMatchScreenshot(canvas, m.screenshotLocalPath!!, x, y, w, h, "M${m.matchNumber} ${m.mapName} • #${m.rank}", mutedPaint, strokePaint)
                                }
                                y += h + 18f
                            }
                        }
                        ScreenshotLayoutMode.GRID_2 -> {
                            val w = (contentW - 10f) / 2f
                            val h = w * 0.56f
                            imgs.chunked(2).forEach { row ->
                                ensureSpace(h + 20f)
                                row.forEachIndexed { idx, m ->
                                    val x = margin + idx * (w + 10f)
                                    drawMatchScreenshot(canvas, m.screenshotLocalPath!!, x, y, w, h, "M${m.matchNumber} • ${m.mapName} • #${m.rank} (${m.kills}K)", mutedPaint, strokePaint)
                                }
                                y += h + 18f
                            }
                        }
                        ScreenshotLayoutMode.FULL_WIDTH -> {
                            val w = contentW
                            val h = (w * 0.54f).coerceAtMost(290f)
                            imgs.forEach { m ->
                                ensureSpace(h + 22f)
                                drawMatchScreenshot(canvas, m.screenshotLocalPath!!, margin, y, w, h, "M${m.matchNumber} • ${m.mapName} • #${m.rank} • ${m.totalPoints} pts", mutedPaint, strokePaint)
                                y += h + 20f
                            }
                        }
                        ScreenshotLayoutMode.NONE -> Unit
                    }
                }
            }
            y += 10f
        }

        // Gold badge watermark check (unused warning guard)
        @Suppress("UNUSED_VARIABLE")
        val unusedGold = goldColor

        finishPage()
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val outFile = File(exportDir, "ScrimVault_FF_Report_$stamp.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    private fun drawMatchScreenshot(
        canvas: Canvas,
        path: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        caption: String,
        captionPaint: Paint,
        strokePaint: Paint
    ) {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        val bmp = BitmapFactory.decodeFile(path, opts) ?: return
        val dest = RectF(x, y, x + w, y + h)
        canvas.drawBitmap(bmp, null, dest, null)
        canvas.drawRect(dest, strokePaint)
        canvas.drawText(caption, x, y + h + 10f, captionPaint)
        bmp.recycle()
    }
}
