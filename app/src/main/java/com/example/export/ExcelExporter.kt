package com.example.export

import android.content.Context
import com.example.data.AppSettings
import com.example.data.ScoringAndAnalytics
import com.example.data.ScrimLobby
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a real, standards-compliant Microsoft Excel (.xlsx / Office Open XML) workbook
 * containing 3 formatted worksheets: Summary, Lobbies, and Matches.
 * Pure Kotlin + ZipOutputStream (zero bloat, opens natively in Excel, Google Sheets, WPS).
 */
object ExcelExporter {

    suspend fun exportXlsx(
        context: Context,
        lobbies: List<ScrimLobby>,
        settings: AppSettings,
        label: String
    ): File = withContext(Dispatchers.IO) {
        val safeLabel = ScoringAndAnalytics.sanitizeFolderName(label)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ENGLISH).format(Date())
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, "ScrimVault_FF_${safeLabel}_$stamp.xlsx")

        val stats = ScoringAndAnalytics.computePeriodStats(label, lobbies, settings.scoring)
        val teamTitle = lobbies.map { it.teamName }.distinct().joinToString(", ")
            .ifBlank { settings.defaultTeamName.ifBlank { "Free Fire Squad" } }

        val summaryRows = listOf(
            listOf<Any>("ScrimVault FF — Esports Report", ""),
            listOf("Scope / Label", label),
            listOf("Team Name(s)", teamTitle),
            listOf("Exported At", SimpleDateFormat("dd MMM yyyy hh:mm a", Locale.ENGLISH).format(Date())),
            listOf("", ""),
            listOf("Metric", "Value"),
            listOf("Total Lobbies", stats.lobbyCount),
            listOf("Total Matches", stats.matchCount),
            listOf("Total Points", stats.totalPoints),
            listOf("Placement Points", stats.totalPlacementPoints),
            listOf("Kill Points", stats.totalKillPoints),
            listOf("Total Kills", stats.totalKills),
            listOf("Booyahs (#1)", stats.booyahCount),
            listOf("Booyah Rate (%)", "%.1f".format(Locale.ENGLISH, stats.booyahRate).toDouble()),
            listOf("Top-3 Rate (%)", "%.1f".format(Locale.ENGLISH, stats.podiumRate).toDouble()),
            listOf("Avg Points / Match", "%.2f".format(Locale.ENGLISH, stats.avgPointsPerMatch).toDouble()),
            listOf("Avg Kills / Match", "%.2f".format(Locale.ENGLISH, stats.avgKillsPerMatch).toDouble()),
            listOf("Avg Rank", "%.2f".format(Locale.ENGLISH, stats.avgRank).toDouble()),
            listOf("Logical Performance Index (0-100)", "%.1f".format(Locale.ENGLISH, stats.logicalPerformanceScore).toDouble()),
            listOf("Lobby #1 Gold", stats.lobbyTop1Count),
            listOf("Lobby #2 Silver", stats.lobbyTop2Count),
            listOf("Lobby #3 Bronze", stats.lobbyTop3Count),
            listOf("Lobby #4 Bonus Prize", stats.lobbyTop4PrizeCount),
            listOf("Total Entry Fees (INR)", stats.totalEntryFees),
            listOf("Total Prize Won (INR)", stats.totalPrizeWon),
            listOf("Net Profit (INR)", stats.netProfit)
        )

        val lobbyHeader = listOf<Any>(
            "Date", "Time", "Lobby Name", "Team Name", "Organizer", "Slot",
            "Planned Matches", "Logged Matches", "Standing", "Top 4 Prize",
            "Total Kills", "Placement Pts", "Kill Pts", "Total Pts",
            "Booyahs", "Avg Rank", "Entry Fee (INR)", "Prize Won (INR)", "Net Profit (INR)"
        )
        val lobbyRows = listOf(lobbyHeader) + lobbies.sortedByDescending { it.dateIso }.map { l ->
            listOf<Any>(
                l.dateIso,
                l.timeLabel,
                l.lobbyName,
                l.teamName,
                l.organizer,
                l.slotNumber,
                l.plannedMatches,
                l.matches.size,
                l.overallStanding ?: "",
                if (l.top4PrizeEligible) "Yes" else "No",
                l.totalKills,
                l.totalPlacementPoints,
                l.totalKillPoints,
                l.totalPoints,
                l.booyahCount,
                if (l.matches.isNotEmpty()) "%.2f".format(Locale.ENGLISH, l.avgRank).toDouble() else 0.0,
                l.entryFee,
                l.prizeWon,
                l.netProfit
            )
        }

        val matchHeader = listOf<Any>(
            "Date", "Time", "Lobby Name", "Team Name", "Match #", "Map",
            "Rank", "Booyah", "Kills", "Placement Pts", "Kill Pts", "Total Pts", "Notes"
        )
        val matchRows = mutableListOf<List<Any>>(matchHeader)
        lobbies.sortedByDescending { it.dateIso }.forEach { l ->
            l.matches.sortedBy { it.matchNumber }.forEach { m ->
                matchRows.add(
                    listOf(
                        l.dateIso,
                        l.timeLabel,
                        l.lobbyName,
                        l.teamName,
                        m.matchNumber,
                        m.mapName,
                        m.rank,
                        if (m.rank == 1) "YES" else "NO",
                        m.kills,
                        m.placementPoints,
                        m.killPoints,
                        m.totalPoints,
                        m.notes
                    )
                )
            }
        }

        ZipOutputStream(FileOutputStream(file)).use { zos ->
            fun putXml(path: String, xml: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            putXml("[Content_Types].xml", contentTypesXml())
            putXml("_rels/.rels", rootRelsXml())
            putXml("xl/workbook.xml", workbookXml())
            putXml("xl/_rels/workbook.xml.rels", workbookRelsXml())
            putXml("xl/styles.xml", stylesXml())
            putXml("xl/worksheets/sheet1.xml", buildSheetXml(summaryRows, listOf(34, 24), headerRow = 6, titleRow = 1))
            putXml("xl/worksheets/sheet2.xml", buildSheetXml(lobbyRows, listOf(12, 10, 22, 18, 16, 8, 12, 12, 10, 10, 10, 12, 10, 11, 9, 10, 14, 14, 14), headerRow = 1))
            putXml("xl/worksheets/sheet3.xml", buildSheetXml(matchRows, listOf(12, 10, 22, 18, 9, 16, 8, 9, 8, 13, 10, 11, 30), headerRow = 1))
        }

        file
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun colLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun buildSheetXml(
        rows: List<List<Any>>,
        colWidths: List<Int>,
        headerRow: Int = 1,
        titleRow: Int = -1
    ): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        append("<cols>")
        colWidths.forEachIndexed { idx, w ->
            val col = idx + 1
            append("""<col min="$col" max="$col" width="$w" customWidth="1"/>""")
        }
        append("</cols><sheetData>")
        rows.forEachIndexed { rIdx, row ->
            val excelRow = rIdx + 1
            val isTitle = excelRow == titleRow
            val isHeader = excelRow == headerRow
            val styleId = when {
                isTitle -> 2
                isHeader -> 1
                else -> 0
            }
            append("""<row r="$excelRow">""")
            row.forEachIndexed { cIdx, value ->
                val ref = "${colLetter(cIdx)}$excelRow"
                when (value) {
                    is Number -> append("""<c r="$ref" s="$styleId"><v>$value</v></c>""")
                    else -> {
                        val txt = escapeXml(value.toString())
                        append("""<c r="$ref" t="inlineStr" s="$styleId"><is><t>$txt</t></is></c>""")
                    }
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun contentTypesXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Summary" sheetId="1" r:id="rId1"/>
    <sheet name="Lobbies" sheetId="2" r:id="rId2"/>
    <sheet name="Matches" sheetId="3" r:id="rId3"/>
  </sheets>
</workbook>"""

    private fun workbookRelsXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml() = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="3">
    <font><sz val="10"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="14"/><color rgb="FFD84315"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1F2937"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
</styleSheet>"""
}
