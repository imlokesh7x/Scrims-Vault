package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.AppSettings
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object ResultCardGenerator {

    suspend fun generateLobbyPngCard(
        context: Context,
        lobby: ScrimLobby,
        settings: AppSettings
    ): File = withContext(Dispatchers.IO) {
        val width = 1080
        val matches = lobby.matches.sortedBy { it.matchNumber }
        val height = (1180.coerceAtLeast(860 + matches.size * 76))
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Slot-specific accent color for distinct esports card identity
        val slotHex = when {
            lobby.lobbyAccentKey == "OCEAN" || lobby.timeLabel.contains("3:") -> "#0288D1"
            lobby.lobbyAccentKey == "IRIS" || lobby.timeLabel.contains("9:") -> "#7E57C2"
            lobby.lobbyAccentKey == "EMERALD" -> "#00897B"
            lobby.lobbyAccentKey == "CRIMSON" -> "#E53935"
            lobby.lobbyAccentKey == "ROSE" -> "#D81B60"
            else -> "#FF6D00"
        }
        val accentInt = Color.parseColor(slotHex)
        val tealInt = Color.parseColor("#26A69A")
        val goldInt = Color.parseColor("#F59E0B")

        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#141210"), Color.parseColor("#0C0B0A"), Color.parseColor("#181512")),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Soft glowing corner gradient accent
        val headerGlow = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), 260f,
                intArrayOf(Color.argb(85, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), 280f, headerGlow)
        canvas.drawRect(0f, 0f, width.toFloat(), 12f, Paint().apply { color = accentInt })

        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1C1A17") }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#332E29")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val accentBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BFB6AD")
            textSize = 23f
        }
        val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 25f
        }

        // ---- Header ----
        var textX = 64f
        val logoBitmap = settings.teamLogoPath?.let { File(it) }?.takeIf { it.exists() }?.let {
            BitmapFactory.decodeFile(it.absolutePath)
        } ?: BitmapFactory.decodeResource(context.resources, com.example.R.drawable.ff_scrimlog_logo)
        logoBitmap?.let { logo ->
            val frame = RectF(58f, 54f, 174f, 170f)
            canvas.drawRoundRect(frame, 24f, 24f, cardBg)
            canvas.drawRoundRect(frame, 24f, 24f, cardStroke)
            canvas.drawBitmap(logo, null, RectF(66f, 62f, 166f, 162f), null)
            logo.recycle()
            textX = 200f
        }

        canvas.drawText(lobby.teamName.ifBlank { settings.defaultTeamName.ifBlank { "FREE FIRE SQUAD" } }, textX, 108f, whiteBold)
        canvas.drawText(
            "${lobby.lobbyName}  •  ${ScoringAndAnalytics.formatShortDate(lobby.dateIso)}  •  ${lobby.timeLabel}",
            textX, 148f, subText
        )
        val extraMeta = buildList {
            if (lobby.organizer.isNotBlank()) add(lobby.organizer)
            if (lobby.slotNumber.isNotBlank()) add("Slot #${lobby.slotNumber}")
        }.joinToString("  •  ")
        if (extraMeta.isNotBlank()) {
            canvas.drawText(extraMeta, textX, 180f, Paint(subText).apply { color = accentInt; textSize = 20f })
        }

        // Standing pill badge top right
        val standTxt = when (lobby.overallStanding) {
            1 -> "#1 BOOYAH"
            2 -> "#2 SECOND"
            3 -> "#3 THIRD"
            null -> "SCRIM CARD"
            else -> "RANK #${lobby.overallStanding}"
        }
        val badgeRect = RectF(width - 284f, 68f, width - 64f, 126f)
        canvas.drawRoundRect(badgeRect, 29f, 29f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (lobby.overallStanding == 1) goldInt else accentInt })
        val badgeTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (lobby.overallStanding == 1) Color.BLACK else Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(standTxt, badgeRect.centerX(), badgeRect.centerY() + 8f, badgeTxt)

        // ---- Hero Total Points + 4 KPI Tiles ----
        val kpiY = 228f
        val heroRect = RectF(64f, kpiY, 370f, kpiY + 186f)
        canvas.drawRoundRect(heroRect, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt; alpha = 42 })
        canvas.drawRoundRect(heroRect, 28f, 28f, Paint(cardStroke).apply { color = accentInt })
        canvas.drawText("TOTAL POINTS", 94f, kpiY + 46f, Paint(subText).apply { textSize = 20f; color = accentInt })
        canvas.drawText("${lobby.totalPoints}", 94f, kpiY + 132f, Paint(whiteBold).apply { textSize = 82f })
        canvas.drawText("${lobby.totalPlacementPoints}P + ${lobby.totalKillPoints}K", 94f, kpiY + 166f, subText)

        val score = ScoringAndAnalytics.computeLogicalScore(matches, settings.scoring)
        val miniKpis = listOf(
            "KILLS" to "${lobby.totalKills}",
            "BOOYAHS" to "${lobby.booyahCount}",
            "AVG RANK" to (if (matches.isNotEmpty()) "#%.1f".format(Locale.ENGLISH, lobby.avgRank) else "—"),
            "INDEX / 100" to "%.0f".format(Locale.ENGLISH, score)
        )
        val gx = 390f
        val tileW = (width - 64f - gx - 18f) / 2f
        val tileH = 84f
        miniKpis.forEachIndexed { idx, (label, v) ->
            val col = idx % 2
            val row = idx / 2
            val x = gx + col * (tileW + 18f)
            val y = kpiY + row * (tileH + 18f)
            val rect = RectF(x, y, x + tileW, y + tileH)
            canvas.drawRoundRect(rect, 22f, 22f, cardBg)
            canvas.drawRoundRect(rect, 22f, 22f, cardStroke)
            canvas.drawText(v, x + 24f, y + 48f, Paint(whiteBold).apply { textSize = 36f })
            canvas.drawText(label, x + 24f, y + 72f, Paint(subText).apply { textSize = 17f })
        }

        // ---- Placement vs Kill Split Bar + Mini Trend Sparkline ----
        val splitY = 442f
        val splitRect = RectF(64f, splitY, width - 64f, splitY + 126f)
        canvas.drawRoundRect(splitRect, 24f, 24f, cardBg)
        canvas.drawRoundRect(splitRect, 24f, 24f, cardStroke)
        val totalSafe = lobby.totalPoints.coerceAtLeast(1).toFloat()
        val pFrac = (lobby.totalPlacementPoints / totalSafe).coerceIn(0f, 1f)
        canvas.drawText("PLACEMENT VS KILL SPLIT", 94f, splitY + 34f, Paint(subText).apply { textSize = 17f })
        val barRect = RectF(94f, splitY + 48f, 520f, splitY + 72f)
        canvas.drawRoundRect(barRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt })
        canvas.drawRoundRect(
            RectF(barRect.left, barRect.top, barRect.left + barRect.width() * pFrac, barRect.bottom),
            12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tealInt }
        )
        canvas.drawText(
            "Place ${lobby.totalPlacementPoints} (${(pFrac * 100).toInt()}%)   •   Kills ${lobby.totalKillPoints} (${((1f - pFrac) * 100).toInt()}%)",
            94f, splitY + 102f, Paint(subText).apply { textSize = 19f }
        )

        // Mini sparkline on right side of split card
        if (matches.size >= 2) {
            val sx0 = 590f; val sx1 = width - 96f; val sy0 = splitY + 26f; val sy1 = splitY + 98f
            val maxPts = (matches.maxOfOrNull { it.totalPoints } ?: 10).coerceAtLeast(10).toFloat()
            val step = (sx1 - sx0) / (matches.size - 1)
            val path = Path()
            matches.forEachIndexed { idx, m ->
                val px = sx0 + idx * step
                val py = sy1 - (m.totalPoints / maxPts) * (sy1 - sy0)
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentInt; style = Paint.Style.STROKE; strokeWidth = 5f
            })
            matches.forEachIndexed { idx, m ->
                val px = sx0 + idx * step
                val py = sy1 - (m.totalPoints / maxPts) * (sy1 - sy0)
                canvas.drawCircle(px, py, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (m.rank == 1) goldInt else Color.WHITE })
            }
        }

        // ---- Match-by-Match Breakdown Table ----
        var y = 610f
        canvas.drawText("MATCH-BY-MATCH BREAKDOWN", 64f, y, accentBold)
        y += 28f

        matches.forEach { m ->
            val rRect = RectF(64f, y, width - 64f, y + 64f)
            canvas.drawRoundRect(rRect, 18f, 18f, cardBg)
            val barCol = when (m.rank) {
                1 -> goldInt; 2 -> Color.parseColor("#CBD5E1"); 3 -> Color.parseColor("#CD7F32"); else -> accentInt
            }
            canvas.drawRoundRect(RectF(64f, y + 10f, 74f, y + 54f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barCol })
            canvas.drawText("M${m.matchNumber}", 94f, y + 41f, accentBold.apply { textSize = 24f })
            canvas.drawText(m.mapName, 174f, y + 41f, rowText)
            val rankLabel = when (m.rank) {
                1 -> "#1 Booyah"
                2 -> "#2 Second"
                3 -> "#3 Third"
                else -> "#${m.rank}"
            }
            canvas.drawText(rankLabel, 456f, y + 41f, Paint(rowText).apply {
                color = barCol
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
            canvas.drawText("${m.kills}K", 688f, y + 41f, rowText)
            canvas.drawText("${m.placementPoints}+${m.killPoints} = ${m.totalPoints}", 790f, y + 41f, Paint(rowText).apply {
                color = tealInt
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
            y += 76f
        }

        // Clean footer (no currency / prize data)
        val footerY = height - 60f
        val squadStr = if (lobby.playerNames.isNotEmpty()) "${lobby.playerNames.joinToString(" • ")}   •   " else ""
        canvas.drawText("${squadStr}Tracked offline with FF ScrimLog", 64f, footerY, Paint(subText).apply { textSize = 21f })

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "FF_ScrimLog_${ScoringAndAnalytics.sanitizeFolderName(lobby.lobbyName)}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 96, it) }
        bitmap.recycle()
        file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun shareWhatsAppText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val waIntent = Intent(intent).apply { setPackage("com.whatsapp") }
        runCatching {
            context.startActivity(waIntent)
        }.onFailure {
            context.startActivity(Intent.createChooser(intent, "Share Scrim Summary"))
        }
    }
}
