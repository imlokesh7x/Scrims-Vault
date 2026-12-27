package com.example.export

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.AppSettings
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
 * Minimal, clean match-result PDF generator:
 * - Single team name only (no subtitles, no extra titles, no logos, no footers, no app branding)
 * - Concise 4-stat summary strip (Points, Kills, Booyahs, Avg Rank)
 * - Clean line + point performance graph
 * - Concise match-by-match breakdown table (+ Totals row)
 * - Optional match screenshots only when explicitly enabled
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
        val margin = 34f
        val contentW = pageW - margin * 2f

        val bgColor = if (config.darkTheme) Color.parseColor("#0F1316") else Color.WHITE
        val cardColor = if (config.darkTheme) Color.parseColor("#171D22") else Color.parseColor("#F6F8F9")
        val altRowColor = if (config.darkTheme) Color.parseColor("#14191D") else Color.parseColor("#FAFBFC")
        val textColor = if (config.darkTheme) Color.parseColor("#F1F5F9") else Color.parseColor("#111827")
        val mutedColor = if (config.darkTheme) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
        val dividerColor = if (config.darkTheme) Color.parseColor("#2A333B") else Color.parseColor("#E5E7EB")
        val accentColor = config.accentColorHex.toInt()
        val goldColor = Color.parseColor("#D97706")

        val teamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 10f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 8.2f
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
        val altPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = altRowColor }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }

        var pageNum = 0
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, ++pageNum).create())
        var canvas = page.canvas
        canvas.drawColor(bgColor)
        var y = margin

        fun finishPage() {
            doc.finishPage(page)
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageH - margin) {
                finishPage()
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, ++pageNum).create())
                canvas = page.canvas
                canvas.drawColor(bgColor)
                y = margin
            }
        }

        val stats = ScoringAndAnalytics.computePeriodStats(scopeSubtitle, lobbies, settings.scoring)
        val allMatches = lobbies.sortedBy { it.dateIso }.flatMap { l -> l.matches.sortedBy { it.matchNumber } }

        // 1. Single Team Name ONLY (no logo, no subtitles, no branding, no extra labels)
        val displayTeam = config.teamNameOverride?.trim()?.takeIf { it.isNotBlank() }
            ?: lobbies.firstOrNull()?.teamName?.trim()?.takeIf { it.isNotBlank() }
            ?: settings.defaultTeamName.trim().ifBlank { "My Squad" }
        canvas.drawText(displayTeam, margin, y + 22f, teamPaint)
        y += 38f

        // 2. Concise 4-Tile Key Results Strip
        val gap = 10f
        val tileW = (contentW - gap * 3f) / 4f
        val tileH = 54f
        val summaryTiles = listOf(
            Triple("POINTS", "${stats.totalPoints}", accentColor),
            Triple("KILLS", "${stats.totalKills}", textColor),
            Triple("BOOYAHS", "${stats.booyahCount}", goldColor),
            Triple("AVG RANK", if (stats.matchCount > 0) "#${"%.1f".format(Locale.ENGLISH, stats.avgRank)}" else "—", textColor)
        )
        summaryTiles.forEachIndexed { i, (label, value, color) ->
            val x = margin + i * (tileW + gap)
            val rect = RectF(x, y, x + tileW, y + tileH)
            canvas.drawRoundRect(rect, 10f, 10f, cardPaint)
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = mutedColor
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(value, rect.centerX(), y + 29f, valPaint)
            canvas.drawText(label, rect.centerX(), y + 44f, lblPaint)
        }
        y += tileH + 20f

        // 3. Clean Point / Line Performance Graph
        if (config.includeGraphs && allMatches.isNotEmpty()) {
            val graphH = 148f
            ensureSpace(graphH + 14f)
            val box = RectF(margin, y, margin + contentW, y + graphH)
            canvas.drawRoundRect(box, 10f, 10f, cardPaint)

            val recent = allMatches.takeLast(14)
            val maxPts = (recent.maxOfOrNull { it.totalPoints } ?: 10).coerceAtLeast(10).toFloat()
            val pLeft = box.left + 32f
            val pRight = box.right - 22f
            val pTop = box.top + 28f
            val pBot = box.bottom - 26f
            val pW = (pRight - pLeft).coerceAtLeast(1f)
            val pH = (pBot - pTop).coerceAtLeast(1f)

            // Clean horizontal guide lines + minimal Y labels
            val yLabelPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT; textSize = 7.5f }
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val gy = pBot - frac * pH
                canvas.drawLine(pLeft, gy, pRight, gy, dividerPaint)
                canvas.drawText("${(maxPts * frac).toInt()}", pLeft - 6f, gy + 2.5f, yLabelPaint)
            }

            val stepX = if (recent.size <= 1) 0f else pW / (recent.size - 1)
            val pts = recent.mapIndexed { idx, m ->
                val px = if (recent.size == 1) (pLeft + pRight) / 2f else pLeft + idx * stepX
                val py = pBot - (m.totalPoints / maxPts) * pH
                Pair(px, py)
            }

            // Crisp line path
            if (pts.size > 1) {
                val path = Path().apply {
                    moveTo(pts.first().first, pts.first().second)
                    pts.drop(1).forEach { (px, py) -> lineTo(px, py) }
                }
                canvas.drawPath(
                    path,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accentColor
                        style = Paint.Style.STROKE
                        strokeWidth = 2.6f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                )
            }

            // Dots + value labels + M# x-axis labels
            val bgDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
            val valTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val xLabelPaint = Paint(mutedPaint).apply {
                textAlign = Paint.Align.CENTER
                textSize = 8f
            }
            pts.forEachIndexed { idx, (px, py) ->
                val m = recent[idx]
                canvas.drawCircle(px, py, 5f, bgDotPaint)
                canvas.drawCircle(px, py, 3.6f, accentPaint)
                canvas.drawText("${m.totalPoints}", px, py - 9f, valTxtPaint)
                canvas.drawText("M${m.matchNumber}", px, pBot + 15f, xLabelPaint)
            }
            y += graphH + 20f
        }

        // 4. Concise Match-by-Match Breakdown Table
        if (config.includeMatchTables && allMatches.isNotEmpty()) {
            val rowH = 26f
            val colMatch = margin + 8f
            val colMap = margin + contentW * 0.14f
            val colRank = margin + contentW * 0.50f
            val colKills = margin + contentW * 0.72f
            val colPts = margin + contentW - 8f

            val rightAlign = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
            val rightBold = Paint(boldBodyPaint).apply { textAlign = Paint.Align.RIGHT }
            val centerBold = Paint(boldBodyPaint).apply { textAlign = Paint.Align.CENTER }
            val hdrPaint = Paint(mutedPaint).apply {
                textSize = 8.4f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val hdrCenter = Paint(hdrPaint).apply { textAlign = Paint.Align.CENTER }
            val hdrRight = Paint(hdrPaint).apply { textAlign = Paint.Align.RIGHT }

            ensureSpace(rowH * 2f)
            canvas.drawText("MATCH", colMatch, y + 14f, hdrPaint)
            canvas.drawText("MAP", colMap, y + 14f, hdrPaint)
            canvas.drawText("RANK", colRank, y + 14f, hdrCenter)
            canvas.drawText("KILLS", colKills, y + 14f, hdrCenter)
            canvas.drawText("PTS", colPts, y + 14f, hdrRight)
            y += 22f
            canvas.drawLine(margin, y, margin + contentW, y, dividerPaint)

            allMatches.forEachIndexed { idx, m ->
                ensureSpace(rowH + 2f)
                if (idx % 2 == 1) {
                    canvas.drawRect(margin, y, margin + contentW, y + rowH, altPaint)
                }
                val textY = y + rowH / 2f + 3.5f
                canvas.drawText("M${m.matchNumber}", colMatch, textY, boldBodyPaint)
                canvas.drawText(m.mapName.take(20), colMap, textY, bodyPaint)
                val rankTxt = if (m.rank == 1) "#1 Booyah" else "#${m.rank}"
                val rankP = Paint(centerBold).apply {
                    color = if (m.rank == 1) goldColor else textColor
                    if (m.rank != 1) typeface = Typeface.DEFAULT
                }
                canvas.drawText(rankTxt, colRank, textY, rankP)
                canvas.drawText("${m.kills}", colKills, textY, Paint(rightAlign).apply { textAlign = Paint.Align.CENTER })
                canvas.drawText("${m.totalPoints}", colPts, textY, Paint(rightBold).apply { color = accentColor })
                y += rowH
                canvas.drawLine(margin, y, margin + contentW, y, dividerPaint)
            }

            // Minimal Total Row
            ensureSpace(rowH + 6f)
            canvas.drawRoundRect(RectF(margin, y + 4f, margin + contentW, y + rowH + 4f), 8f, 8f, cardPaint)
            val totY = y + 4f + rowH / 2f + 3.5f
            canvas.drawText("TOTAL", colMatch, totY, boldBodyPaint)
            canvas.drawText("${stats.matchCount} matches", colMap, totY, mutedPaint)
            canvas.drawText("${stats.booyahCount} Booyah", colRank, totY, Paint(centerBold).apply { color = goldColor })
            canvas.drawText("${stats.totalKills}", colKills, totY, centerBold)
            canvas.drawText("${stats.totalPoints}", colPts, totY, Paint(rightBold).apply { color = accentColor })
            y += rowH + 22f
        }

        // 5. Optional Screenshots (only when user explicitly selects Grid or Thumbs)
        if (config.screenshotLayout != ScreenshotLayoutMode.NONE) {
            val imgs = allMatches.filter { !it.screenshotLocalPath.isNullOrBlank() && File(it.screenshotLocalPath).exists() }
            if (imgs.isNotEmpty()) {
                val cols = if (config.screenshotLayout == ScreenshotLayoutMode.THUMBNAIL) 3 else 2
                val shotGap = 10f
                val w = (contentW - shotGap * (cols - 1)) / cols
                val h = (w * 0.56f).coerceAtMost(200f)
                imgs.chunked(cols).forEach { row ->
                    ensureSpace(h + 22f)
                    row.forEachIndexed { idx, m ->
                        val x = margin + idx * (w + shotGap)
                        drawScreenshotCard(
                            canvas = canvas,
                            path = m.screenshotLocalPath!!,
                            x = x,
                            y = y,
                            w = w,
                            h = h,
                            caption = "M${m.matchNumber} • #${m.rank} • ${m.kills}K • ${m.totalPoints} pts",
                            captionPaint = mutedPaint,
                            strokePaint = dividerPaint
                        )
                    }
                    y += h + 20f
                }
            }
        }

        finishPage()
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val safeTeam = ScoringAndAnalytics.sanitizeFolderName(displayTeam)
        val outFile = File(exportDir, "${safeTeam}_Results_$stamp.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    private fun drawScreenshotCard(
        canvas: android.graphics.Canvas,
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
        canvas.drawText(caption, x, y + h + 11f, captionPaint)
        bmp.recycle()
    }
}
