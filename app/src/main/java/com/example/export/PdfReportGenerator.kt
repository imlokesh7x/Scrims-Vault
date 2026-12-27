package com.example.export

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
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

/**
 * Executive-grade Free Fire esports PDF report generator with:
 * - Branded header + status pill
 * - 8-tile KPI dashboard + visual Performance Index progress bar
 * - Trend Line/Area chart + Stacked Placement vs Kill bar chart
 * - Map-wise performance bars + Rank distribution histogram
 * - Color-coded match-by-match table with Totals row
 * - Podium & Financial summary + rounded screenshot grid
 */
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
        val margin = if (config.density == PdfDensity.COMPACT) 22f else 28f
        val contentW = pageW - margin * 2f

        val bgColor = if (config.darkTheme) Color.parseColor("#11100E") else Color.parseColor("#FAF8F5")
        val cardColor = if (config.darkTheme) Color.parseColor("#1C1A17") else Color.WHITE
        val altRowColor = if (config.darkTheme) Color.parseColor("#24211D") else Color.parseColor("#F5F1EC")
        val textColor = if (config.darkTheme) Color.parseColor("#F5F1EC") else Color.parseColor("#1B1917")
        val mutedColor = if (config.darkTheme) Color.parseColor("#A8A098") else Color.parseColor("#6B645E")
        val accentColor = config.accentColorHex.toInt()
        val tealColor = Color.parseColor("#00897B")
        val goldColor = Color.parseColor("#F59E0B")
        val silverColor = Color.parseColor("#64748B")
        val bronzeColor = Color.parseColor("#B45309")
        val borderColor = if (config.darkTheme) Color.parseColor("#35302B") else Color.parseColor("#E6DFD6")

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 18.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = textColor; textSize = 8.8f }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedColor; textSize = 7.6f }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
        val altPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = altRowColor }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }

        val timestamp = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
        var pageNum = 0
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, ++pageNum).create())
        var canvas = page.canvas
        canvas.drawColor(bgColor)
        var y = margin

        fun finishPage() {
            canvas.drawLine(margin, pageH - 24f, pageW - margin, pageH - 24f, strokePaint)
            canvas.drawText(config.footerText, margin, pageH - 11f, mutedPaint)
            val rightText = "$timestamp  •  Page $pageNum"
            canvas.drawText(rightText, pageW - margin - mutedPaint.measureText(rightText), pageH - 11f, mutedPaint)
            doc.finishPage(page)
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageH - 34f) {
                finishPage()
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, ++pageNum).create())
                canvas = page.canvas
                canvas.drawColor(bgColor)
                y = margin
            }
        }

        // ---- 1. Branded Executive Header Banner ----
        val headerH = 74f
        canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + headerH), 12f, 12f, cardPaint)
        canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + headerH), 12f, 12f, strokePaint)
        canvas.drawRoundRect(RectF(margin, y, margin + 6f, y + headerH), 3f, 3f, accentPaint)

        var textX = margin + 16f
        if (config.includeLogo) {
            val customLogo = settings.teamLogoPath?.let { File(it) }?.takeIf { it.exists() }
            val bmp = if (customLogo != null) {
                BitmapFactory.decodeFile(customLogo.absolutePath)
            } else {
                BitmapFactory.decodeResource(context.resources, com.example.R.drawable.scrim_vault_icon_1798376046440)
            }
            bmp?.let {
                canvas.drawRoundRect(RectF(margin + 13f, y + 11f, margin + 65f, y + 63f), 10f, 10f, strokePaint)
                canvas.drawBitmap(it, null, RectF(margin + 15f, y + 13f, margin + 63f, y + 61f), null)
                it.recycle()
                textX = margin + 74f
            }
        }
        val displayTeam = config.teamNameOverride?.takeIf { it.isNotBlank() }
            ?: lobbies.firstOrNull()?.teamName?.takeIf { it.isNotBlank() }
            ?: settings.defaultTeamName.ifBlank { "Free Fire Squad" }
        canvas.drawText(config.reportTitle, textX, y + 27f, titlePaint)
        canvas.drawText("$displayTeam  •  $scopeSubtitle", textX, y + 43f, boldBodyPaint)
        canvas.drawText("Competitive Free Fire Esports Report  •  Generated $timestamp", textX, y + 57f, mutedPaint)

        // Right-side status badge
        val standingBadge = when (val s = lobbies.singleOrNull()?.overallStanding) {
            1 -> "CHAMPION #1"
            2 -> "RUNNER-UP #2"
            3 -> "PODIUM #3"
            null -> "SCRIM REPORT"
            else -> "STANDING #$s"
        }
        val badgeW = 92f
        val badgeRect = RectF(margin + contentW - badgeW - 12f, y + 22f, margin + contentW - 12f, y + 46f)
        canvas.drawRoundRect(badgeRect, 12f, 12f, accentPaint)
        val badgeTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(standingBadge, badgeRect.centerX(), badgeRect.centerY() + 3f, badgeTxtPaint)
        y += headerH + 12f

        val stats = ScoringAndAnalytics.computePeriodStats(scopeSubtitle, lobbies, settings.scoring)
        val allMatches = lobbies.sortedBy { it.dateIso }.flatMap { l -> l.matches.sortedBy { it.matchNumber } }

        // ---- 2. Executive KPI Dashboard (2x4 Grid + Performance Index Bar) ----
        if (config.includeSummary) {
            ensureSpace(124f)
            canvas.drawText("EXECUTIVE PERFORMANCE SUMMARY", margin, y + 9f, sectionPaint)
            y += 14f
            val kpiRow1 = listOf(
                Triple("TOTAL POINTS", "${stats.totalPoints}", accentColor),
                Triple("TOTAL KILLS", "${stats.totalKills}", tealColor),
                Triple("PLACEMENT PTS", "${stats.totalPlacementPoints}", textColor),
                Triple("BOOYAHS (#1)", "${stats.booyahCount}", goldColor)
            )
            val kpiRow2 = listOf(
                Triple("MATCHES", "${stats.matchCount}", textColor),
                Triple("AVG PTS / M", "%.1f".format(Locale.ENGLISH, stats.avgPointsPerMatch), accentColor),
                Triple("AVG RANK", if (stats.matchCount > 0) "#%.1f".format(Locale.ENGLISH, stats.avgRank) else "—", textColor),
                Triple("TOP-3 RATE", "%.0f%%".format(Locale.ENGLISH, stats.podiumRate), tealColor)
            )
            val gap = 7f
            val cardW = (contentW - gap * 3) / 4f
            listOf(kpiRow1, kpiRow2).forEach { row ->
                row.forEachIndexed { i, (label, valStr, color) ->
                    val x = margin + i * (cardW + gap)
                    val rect = RectF(x, y, x + cardW, y + 38f)
                    canvas.drawRoundRect(rect, 8f, 8f, cardPaint)
                    canvas.drawRoundRect(rect, 8f, 8f, strokePaint)
                    val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = color
                        textSize = 14f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas.drawText(valStr, x + 9f, y + 20f, vp)
                    canvas.drawText(label, x + 9f, y + 31f, mutedPaint)
                }
                y += 44f
            }

            // Logical Performance Index visual bar
            val barBox = RectF(margin, y, margin + contentW, y + 28f)
            canvas.drawRoundRect(barBox, 8f, 8f, cardPaint)
            canvas.drawRoundRect(barBox, 8f, 8f, strokePaint)
            val idxStr = "Logical Performance Index: %.1f / 100".format(Locale.ENGLISH, stats.logicalPerformanceScore)
            canvas.drawText(idxStr, margin + 10f, y + 12f, boldBodyPaint)
            val trackRect = RectF(margin + 10f, y + 16f, margin + contentW - 10f, y + 22f)
            canvas.drawRoundRect(trackRect, 3f, 3f, altPaint)
            val fillFrac = (stats.logicalPerformanceScore / 100.0).coerceIn(0.0, 1.0).toFloat()
            val fillRect = RectF(trackRect.left, trackRect.top, trackRect.left + trackRect.width() * fillFrac, trackRect.bottom)
            canvas.drawRoundRect(fillRect, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tealColor })
            y += 38f
        }

        // ---- 3. Side-by-Side Analytics Charts (Trend Line + Stacked Bars) ----
        if (config.includeGraphs && allMatches.isNotEmpty()) {
            ensureSpace(126f)
            canvas.drawText("VISUAL ANALYTICS", margin, y + 9f, sectionPaint)
            y += 14f
            val chartW = (contentW - 10f) / 2f
            val chartH = 98f
            val leftRect = RectF(margin, y, margin + chartW, y + chartH)
            val rightRect = RectF(margin + chartW + 10f, y, margin + contentW, y + chartH)

            // Left: Trend Line + Area
            canvas.drawRoundRect(leftRect, 8f, 8f, cardPaint)
            canvas.drawRoundRect(leftRect, 8f, 8f, strokePaint)
            canvas.drawText("Points & Kills Trend", leftRect.left + 9f, leftRect.top + 13f, boldBodyPaint)
            val recent = allMatches.takeLast(12)
            val maxTrend = (recent.maxOfOrNull { maxOf(it.totalPoints, it.kills) } ?: 10).coerceAtLeast(10).toFloat()
            val pLeft = leftRect.left + 12f
            val pRight = leftRect.right - 12f
            val pTop = leftRect.top + 24f
            val pBot = leftRect.bottom - 18f
            val stepX = if (recent.size <= 1) 0f else (pRight - pLeft) / (recent.size - 1)
            val linePath = Path()
            val areaPath = Path()
            val killPath = Path()
            recent.forEachIndexed { idx, m ->
                val px = pLeft + idx * stepX
                val py = pBot - (m.totalPoints / maxTrend) * (pBot - pTop)
                val ky = pBot - (m.kills / maxTrend) * (pBot - pTop)
                if (idx == 0) {
                    linePath.moveTo(px, py); areaPath.moveTo(px, pBot); areaPath.lineTo(px, py); killPath.moveTo(px, ky)
                } else {
                    linePath.lineTo(px, py); areaPath.lineTo(px, py); killPath.lineTo(px, ky)
                }
            }
            areaPath.lineTo(pLeft + (recent.size - 1) * stepX, pBot); areaPath.close()
            canvas.drawPath(areaPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor; alpha = 35 })
            canvas.drawPath(linePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor; style = Paint.Style.STROKE; strokeWidth = 1.8f })
            canvas.drawPath(killPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tealColor; style = Paint.Style.STROKE; strokeWidth = 1.3f })
            recent.forEachIndexed { idx, m ->
                val px = pLeft + idx * stepX
                val py = pBot - (m.totalPoints / maxTrend) * (pBot - pTop)
                canvas.drawCircle(px, py, 2.3f, accentPaint)
                canvas.drawText("M${m.matchNumber}", px - 5f, pBot + 10f, mutedPaint)
            }

            // Right: Stacked Placement vs Kill Bars
            canvas.drawRoundRect(rightRect, 8f, 8f, cardPaint)
            canvas.drawRoundRect(rightRect, 8f, 8f, strokePaint)
            canvas.drawText("Placement vs Kill Split", rightRect.left + 9f, rightRect.top + 13f, boldBodyPaint)
            val maxBarPts = (recent.maxOfOrNull { it.totalPoints } ?: 10).coerceAtLeast(10).toFloat()
            val slotW = (rightRect.width() - 20f) / recent.size.coerceAtLeast(1)
            val bw = (slotW * 0.58f).coerceAtMost(18f)
            val placePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tealColor }
            recent.forEachIndexed { idx, m ->
                val bx = rightRect.left + 10f + idx * slotW + (slotW - bw) / 2f
                val ph = (m.placementPoints / maxBarPts) * (pBot - pTop)
                val kh = (m.killPoints / maxBarPts) * (pBot - pTop)
                canvas.drawRect(bx, pBot - ph, bx + bw, pBot, placePaint)
                canvas.drawRect(bx, pBot - ph - kh, bx + bw, pBot - ph, accentPaint)
                canvas.drawText("M${m.matchNumber}", bx, pBot + 10f, mutedPaint)
            }
            y += chartH + 10f

            // Map Breakdown + Rank Distribution row
            val mapStats = ScoringAndAnalytics.computeMapStats(lobbies).take(5)
            val rankBuckets = ScoringAndAnalytics.computeRankDistribution(lobbies)
            ensureSpace(88f)
            val mRect = RectF(margin, y, margin + chartW, y + 78f)
            val rRect = RectF(margin + chartW + 10f, y, margin + contentW, y + 78f)
            canvas.drawRoundRect(mRect, 8f, 8f, cardPaint); canvas.drawRoundRect(mRect, 8f, 8f, strokePaint)
            canvas.drawText("Map-Wise Breakdown", mRect.left + 9f, mRect.top + 12f, boldBodyPaint)
            val maxMapPts = (mapStats.maxOfOrNull { it.totalPoints } ?: 1).coerceAtLeast(1).toFloat()
            var my = mRect.top + 22f
            mapStats.forEach { ms ->
                canvas.drawText(ms.mapName.take(10), mRect.left + 9f, my + 5f, mutedPaint)
                val bx0 = mRect.left + 64f
                val bx1 = mRect.right - 36f
                canvas.drawRoundRect(RectF(bx0, my, bx1, my + 6f), 3f, 3f, altPaint)
                val fw = (ms.totalPoints / maxMapPts) * (bx1 - bx0)
                canvas.drawRoundRect(RectF(bx0, my, bx0 + fw, my + 6f), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tealColor })
                canvas.drawText("${ms.totalPoints}", bx1 + 5f, my + 5.5f, boldBodyPaint.apply { textSize = 7.4f })
                boldBodyPaint.textSize = 8.8f
                my += 10.5f
            }

            canvas.drawRoundRect(rRect, 8f, 8f, cardPaint); canvas.drawRoundRect(rRect, 8f, 8f, strokePaint)
            canvas.drawText("Rank Distribution", rRect.left + 9f, rRect.top + 12f, boldBodyPaint)
            val maxRankC = (rankBuckets.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1).toFloat()
            var ry = rRect.top + 22f
            rankBuckets.forEach { b ->
                val bCol = when (b.label) {
                    "#1" -> goldColor; "#2" -> silverColor; "#3" -> bronzeColor; "#4" -> tealColor; else -> accentColor
                }
                canvas.drawText(b.label, rRect.left + 9f, ry + 5f, mutedPaint)
                val bx0 = rRect.left + 52f
                val bx1 = rRect.right - 26f
                canvas.drawRoundRect(RectF(bx0, ry, bx1, ry + 5.5f), 2.5f, 2.5f, altPaint)
                val fw = (b.count / maxRankC) * (bx1 - bx0)
                canvas.drawRoundRect(RectF(bx0, ry, bx0 + fw, ry + 5.5f), 2.5f, 2.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bCol })
                canvas.drawText("${b.count}", bx1 + 5f, ry + 5f, mutedPaint)
                ry += 9f
            }
            y += 88f
        }

        // ---- 4. Podium & Financial Summary ----
        if (config.includePodiumFinancials) {
            ensureSpace(46f)
            val finRect = RectF(margin, y, margin + contentW, y + 36f)
            canvas.drawRoundRect(finRect, 8f, 8f, cardPaint)
            canvas.drawRoundRect(finRect, 8f, 8f, strokePaint)
            canvas.drawText(
                "Podiums:  #1 Gold: ${stats.lobbyTop1Count}   •   #2 Silver: ${stats.lobbyTop2Count}   •   #3 Bronze: ${stats.lobbyTop3Count}   •   #4 Bonus: ${stats.lobbyTop4PrizeCount}",
                margin + 10f, y + 14f, boldBodyPaint
            )
            canvas.drawText(
                "Financials:  Entry Fees ${ScoringAndAnalytics.formatCurrency(stats.totalEntryFees)}   •   Prize Won ${ScoringAndAnalytics.formatCurrency(stats.totalPrizeWon)}   •   Net Profit ${ScoringAndAnalytics.formatCurrency(stats.netProfit)}",
                margin + 10f, y + 27f, bodyPaint
            )
            y += 46f
        }

        // ---- 5. Per-Lobby Match-by-Match Tables & Rounded Screenshot Grid ----
        val rowH = if (config.density == PdfDensity.COMPACT) 16f else 19f
        lobbies.forEach { lobby ->
            ensureSpace(50f)
            if (config.includeLobbyMetadata) {
                val metaBox = RectF(margin, y, margin + contentW, y + 28f)
                canvas.drawRoundRect(metaBox, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor; alpha = 26 })
                canvas.drawText(
                    "${lobby.lobbyName}  •  Team: ${lobby.teamName}  •  ${ScoringAndAnalytics.formatShortDate(lobby.dateIso)} (${lobby.timeLabel})",
                    margin + 10f, y + 12f, boldBodyPaint
                )
                val extras = buildList {
                    if (lobby.organizer.isNotBlank()) add("Org: ${lobby.organizer}")
                    if (lobby.slotNumber.isNotBlank()) add("Slot #${lobby.slotNumber}")
                    lobby.overallStanding?.let { add("Standing #$it") }
                    add("${lobby.totalPoints} pts • ${lobby.totalKills}K • ${lobby.booyahCount} Booyah")
                }.joinToString("  •  ")
                canvas.drawText(extras, margin + 10f, y + 22f, mutedPaint)
                y += 33f
            }

            if (config.includeMatchTables && lobby.matches.isNotEmpty()) {
                val cols = floatArrayOf(0f, 0.08f, 0.28f, 0.42f, 0.52f, 0.62f, 0.72f, 0.82f)
                val headers = listOf("M#", "Map", "Rank", "Kills", "Place", "Kill Pts", "Total", "Notes")
                canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + rowH), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1F2937") })
                val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 8f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                headers.forEachIndexed { i, h ->
                    canvas.drawText(h, margin + contentW * cols[i] + 5f, y + rowH - 5.5f, hdrPaint)
                }
                y += rowH

                lobby.matches.sortedBy { it.matchNumber }.forEachIndexed { idx, m ->
                    ensureSpace(rowH + 2f)
                    if (idx % 2 == 1) canvas.drawRect(margin, y, margin + contentW, y + rowH, altPaint)
                    val rankCol = when (m.rank) {
                        1 -> goldColor; 2 -> silverColor; 3 -> bronzeColor; 4 -> tealColor; else -> textColor
                    }
                    val rankTxt = if (m.rank == 1) "#1 Booyah!" else "#${m.rank}"
                    val rowVals = listOf("M${m.matchNumber}", m.mapName.take(15), rankTxt, "${m.kills}", "${m.placementPoints}", "${m.killPoints}", "${m.totalPoints}", m.notes.take(14))
                    rowVals.forEachIndexed { i, v ->
                        val p = Paint(bodyPaint).apply {
                            if (i == 2) { color = rankCol; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                            if (i == 6) { color = accentColor; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                        }
                        canvas.drawText(v, margin + contentW * cols[i] + 5f, y + rowH - 5.5f, p)
                    }
                    y += rowH
                    canvas.drawLine(margin, y, margin + contentW, y, strokePaint)
                }
                // Totals row
                canvas.drawRect(margin, y, margin + contentW, y + rowH, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor; alpha = 28 })
                canvas.drawText("TOTAL", margin + 5f, y + rowH - 5.5f, boldBodyPaint)
                canvas.drawText("${lobby.totalKills}", margin + contentW * cols[3] + 5f, y + rowH - 5.5f, boldBodyPaint)
                canvas.drawText("${lobby.totalPlacementPoints}", margin + contentW * cols[4] + 5f, y + rowH - 5.5f, boldBodyPaint)
                canvas.drawText("${lobby.totalKillPoints}", margin + contentW * cols[5] + 5f, y + rowH - 5.5f, boldBodyPaint)
                canvas.drawText("${lobby.totalPoints} pts", margin + contentW * cols[6] + 5f, y + rowH - 5.5f, Paint(boldBodyPaint).apply { color = accentColor })
                y += rowH + 8f
            }

            // Rounded Screenshot Grid
            if (config.screenshotLayout != ScreenshotLayoutMode.NONE) {
                val imgs = lobby.matches.filter { !it.screenshotLocalPath.isNullOrBlank() && File(it.screenshotLocalPath).exists() }
                if (imgs.isNotEmpty()) {
                    val cols = when (config.screenshotLayout) {
                        ScreenshotLayoutMode.THUMBNAIL -> 3
                        ScreenshotLayoutMode.GRID_2 -> 2
                        ScreenshotLayoutMode.FULL_WIDTH -> 1
                        ScreenshotLayoutMode.NONE -> 1
                    }
                    val gap = 8f
                    val w = (contentW - gap * (cols - 1)) / cols
                    val h = (w * 0.56f).coerceAtMost(260f)
                    imgs.chunked(cols).forEach { row ->
                        ensureSpace(h + 20f)
                        row.forEachIndexed { idx, m ->
                            val x = margin + idx * (w + gap)
                            drawScreenshotCard(canvas, m.screenshotLocalPath!!, x, y, w, h, "M${m.matchNumber} • ${m.mapName} • #${m.rank} • ${m.kills}K • ${m.totalPoints} pts", mutedPaint, strokePaint)
                        }
                        y += h + 18f
                    }
                }
            }
            y += 8f
        }

        finishPage()
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val outFile = File(exportDir, "FF_Scrim_Log_Report_$stamp.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    private fun drawScreenshotCard(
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
