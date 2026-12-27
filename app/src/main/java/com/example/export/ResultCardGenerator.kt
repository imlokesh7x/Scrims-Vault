package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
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
        val height = 1080.coerceAtLeast(520 + lobby.matches.size * 76)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Clean dark Material 3 esports poster background
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#181310"), Color.parseColor("#11100E"), Color.parseColor("#1A1410")),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF6D00") }
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#241F1B") }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val amberBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFB74D")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#BFB6AD")
            textSize = 24f
        }
        val rowText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
        }
        val ptsText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4DB6AC")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Top accent bar
        canvas.drawRect(0f, 0f, width.toFloat(), 14f, accent)

        var textX = 64f
        if (!settings.teamLogoPath.isNullOrBlank()) {
            val f = File(settings.teamLogoPath)
            if (f.exists()) {
                BitmapFactory.decodeFile(f.absolutePath)?.let { logo ->
                    canvas.drawBitmap(logo, null, RectF(64f, 64f, 168f, 168f), null)
                    logo.recycle()
                    textX = 196f
                }
            }
        }

        canvas.drawText(lobby.teamName.ifBlank { settings.defaultTeamName.ifBlank { "FREE FIRE SQUAD" } }, textX, 112f, whiteBold)
        canvas.drawText(
            "${lobby.lobbyName}  •  ${ScoringAndAnalytics.formatShortDate(lobby.dateIso)}  •  ${lobby.timeLabel}",
            textX, 156f, subText
        )

        // Hero KPI Strip
        val kpiY = 216f
        val kpis = listOf(
            "TOTAL PTS" to "${lobby.totalPoints}",
            "TOTAL KILLS" to "${lobby.totalKills}",
            "BOOYAHS" to "${lobby.booyahCount}",
            "STANDING" to (lobby.overallStanding?.let { "#$it" } ?: "—")
        )
        val gap = 20f
        val kpiW = (width - 128f - gap * 3) / 4f
        kpis.forEachIndexed { idx, (label, value) ->
            val x = 64f + idx * (kpiW + gap)
            canvas.drawRoundRect(RectF(x, kpiY, x + kpiW, kpiY + 132f), 26f, 26f, cardBg)
            canvas.drawText(value, x + 28f, kpiY + 74f, whiteBold.apply { textSize = 44f })
            canvas.drawText(label, x + 28f, kpiY + 108f, subText.apply { textSize = 19f })
        }
        whiteBold.textSize = 48f
        subText.textSize = 24f

        // Match breakdown rows
        var y = 404f
        canvas.drawText("MATCH BREAKDOWN", 64f, y, amberBold)
        y += 28f

        lobby.matches.sortedBy { it.matchNumber }.forEach { m ->
            canvas.drawRoundRect(RectF(64f, y, width - 64f, y + 64f), 18f, 18f, cardBg)
            val rankBadge = if (m.rank == 1) "#1 BOOYAH!" else "#${m.rank}"
            canvas.drawText("M${m.matchNumber}", 92f, y + 41f, amberBold.apply { textSize = 24f })
            canvas.drawText(m.mapName, 178f, y + 41f, rowText)
            canvas.drawText(rankBadge, 460f, y + 41f, if (m.rank == 1) amberBold else rowText)
            canvas.drawText("${m.kills}K", 700f, y + 41f, rowText)
            canvas.drawText("${m.placementPoints}+${m.killPoints} = ${m.totalPoints}", 800f, y + 41f, ptsText)
            y += 76f
        }

        // Footer
        val score = ScoringAndAnalytics.computeLogicalScore(lobby.matches, settings.scoring)
        val footerY = height - 48f
        canvas.drawText(
            "Performance Index: ${"%.1f".format(Locale.ENGLISH, score)}/100   •   ScrimVault FF",
            64f, footerY, subText.apply { textSize = 22f }
        )

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "ScrimVault_${ScoringAndAnalytics.sanitizeFolderName(lobby.lobbyName)}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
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
