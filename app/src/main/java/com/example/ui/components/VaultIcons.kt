package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Six visually distinct, bespoke icons for the Settings -> Vault Storage & Backup section.
 * No two actions share the same folder, arrow, or generic template.
 */
object VaultBackupIcons {

    /** Incoming down-arrow entering a sealed archive/ZIP crate. */
    val ImportZip: ImageVector by lazy {
        ImageVector.Builder(
            name = "VaultImportZip",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Archive tray / crate bottom
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 13f)
                lineTo(3f, 19f)
                curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f)
                lineTo(19f, 21f)
                curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f)
                lineTo(21f, 13f)
                // Side zipper teeth marks on crate walls
                moveTo(6.5f, 16.5f)
                lineTo(8.5f, 16.5f)
                moveTo(15.5f, 16.5f)
                lineTo(17.5f, 16.5f)
                moveTo(6.5f, 18.8f)
                lineTo(8.5f, 18.8f)
                moveTo(15.5f, 18.8f)
                lineTo(17.5f, 18.8f)
            }
            // Bold incoming arrow shaft & arrowhead entering archive
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(12f, 14.5f)
                moveTo(8f, 10.5f)
                lineTo(12f, 14.8f)
                lineTo(16f, 10.5f)
            }
        }.build()
    }

    /** Outgoing up-arrow emerging from a database cylinder / data bracket. */
    val ExportData: ImageVector by lazy {
        ImageVector.Builder(
            name = "VaultExportData",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Data bracket / open cylinder base
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 14.5f)
                curveTo(4f, 16.2f, 7.6f, 17.5f, 12f, 17.5f)
                curveTo(16.4f, 17.5f, 20f, 16.2f, 20f, 14.5f)
                moveTo(4f, 14.5f)
                lineTo(4f, 18.5f)
                curveTo(4f, 20.2f, 7.6f, 21.5f, 12f, 21.5f)
                curveTo(16.4f, 21.5f, 20f, 20.2f, 20f, 18.5f)
                lineTo(20f, 14.5f)
                moveTo(4f, 14.5f)
                curveTo(4f, 13.4f, 5.4f, 12.4f, 7.6f, 11.9f)
                moveTo(20f, 14.5f)
                curveTo(20f, 13.4f, 18.6f, 12.4f, 16.4f, 11.9f)
            }
            // Outgoing upward arrow emerging cleanly from database
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 13.5f)
                lineTo(12f, 3f)
                moveTo(8f, 7f)
                lineTo(12f, 2.8f)
                lineTo(16f, 7f)
            }
        }.build()
    }

    /** Secure safe box / vault door with combination dial and bolt hinges. */
    val VaultSafe: ImageVector by lazy {
        ImageVector.Builder(
            name = "VaultSafeBox",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Outer reinforced safe housing
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5.5f, 3.5f)
                lineTo(18.5f, 3.5f)
                curveTo(19.9f, 3.5f, 21f, 4.6f, 21f, 6f)
                lineTo(21f, 17.5f)
                curveTo(21f, 18.9f, 19.9f, 20f, 18.5f, 20f)
                lineTo(5.5f, 20f)
                curveTo(4.1f, 20f, 3f, 18.9f, 3f, 17.5f)
                lineTo(3f, 6f)
                curveTo(3f, 4.6f, 4.1f, 3.5f, 5.5f, 3.5f)
                close()
                // Safe feet
                moveTo(6.5f, 20f)
                lineTo(6.5f, 21.6f)
                moveTo(17.5f, 20f)
                lineTo(17.5f, 21.6f)
                // Side locking hinges
                moveTo(6.2f, 8.2f)
                lineTo(6.2f, 10.2f)
                moveTo(6.2f, 13.8f)
                lineTo(6.2f, 15.8f)
            }
            // Central combination dial ring + spoke
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(13.2f, 8.2f)
                curveTo(15.3f, 8.2f, 17f, 9.9f, 17f, 12f)
                curveTo(17f, 14.1f, 15.3f, 15.8f, 13.2f, 15.8f)
                curveTo(11.1f, 15.8f, 9.4f, 14.1f, 9.4f, 12f)
                curveTo(9.4f, 9.9f, 11.1f, 8.2f, 13.2f, 8.2f)
                close()
                // Dial spokes
                moveTo(13.2f, 12f)
                lineTo(15.6f, 10.2f)
                moveTo(13.2f, 12f)
                lineTo(13.2f, 14.4f)
            }
        }.build()
    }

    /** Cloud with recurring circular auto-sync arrows inside. */
    val AutoSyncCloud: ImageVector by lazy {
        ImageVector.Builder(
            name = "VaultAutoSyncCloud",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Smooth cloud outline
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.5f, 19f)
                lineTo(17.5f, 19f)
                curveTo(19.98f, 19f, 22f, 16.98f, 22f, 14.5f)
                curveTo(22f, 12.15f, 20.2f, 10.22f, 17.9f, 10.02f)
                curveTo(17.25f, 6.88f, 14.48f, 4.5f, 11.15f, 4.5f)
                curveTo(7.45f, 4.5f, 4.42f, 7.42f, 4.26f, 11.08f)
                curveTo(2.96f, 11.78f, 2f, 13.14f, 2f, 14.72f)
                curveTo(2f, 17.08f, 4.02f, 19f, 6.5f, 19f)
                close()
            }
            // Inner recurring circular arrows
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9.2f, 12.4f)
                curveTo(9.6f, 10.9f, 10.9f, 9.9f, 12.5f, 10f)
                curveTo(13.6f, 10.1f, 14.5f, 10.7f, 15f, 11.6f)
                moveTo(15.2f, 9.6f)
                lineTo(15.1f, 11.8f)
                lineTo(13f, 11.8f)
                moveTo(14.8f, 14.2f)
                curveTo(14.4f, 15.7f, 13.1f, 16.7f, 11.5f, 16.6f)
                curveTo(10.4f, 16.5f, 9.5f, 15.9f, 9f, 15f)
                moveTo(8.8f, 17f)
                lineTo(8.9f, 14.8f)
                lineTo(11f, 14.8f)
            }
        }.build()
    }

    /** Diagonal sweeping broom with flared bristles & clean dust sparkles. */
    val BroomClean: ImageVector by lazy {
        ImageVector.Builder(
            name = "VaultBroomClean",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Broom handle
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19.5f, 3.5f)
                lineTo(11.6f, 11.4f)
            }
            // Collar & flared sweeping head
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9.8f, 9.6f)
                lineTo(13.4f, 13.2f)
                lineTo(10.8f, 15.8f)
                lineTo(7.2f, 12.2f)
                close()
                // Bristles fan
                moveTo(7.2f, 12.2f)
                lineTo(3.2f, 16.8f)
                lineTo(6.5f, 20.6f)
                lineTo(10.8f, 15.8f)
                // Bristle lines
                moveTo(8.8f, 14f)
                lineTo(4.9f, 18.6f)
                moveTo(10f, 15.1f)
                lineTo(7.8f, 18f)
            }
            // Clean sparkle accents
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(17.5f, 15.5f)
                lineTo(17.5f, 19.5f)
                moveTo(15.5f, 17.5f)
                lineTo(19.5f, 17.5f)
                moveTo(6.5f, 5f)
                lineTo(6.5f, 7.6f)
                moveTo(5.2f, 6.3f)
                lineTo(7.8f, 6.3f)
            }
        }.build()
    }

    /** Classic floppy save disk with a bold plus (+) badge at bottom-right. */
    val FloppyDiskPlus: ImageVector by lazy {
        ImageVector.Builder(
            name = "VaultFloppyDiskPlus",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Floppy body (cutout at bottom-right for plus badge)
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12.2f, 20f)
                lineTo(5f, 20f)
                curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f)
                lineTo(3f, 5.5f)
                curveTo(3f, 4.4f, 3.9f, 3.5f, 5f, 3.5f)
                lineTo(16f, 3.5f)
                lineTo(20f, 7.5f)
                lineTo(20f, 12.2f)
                // Top metal shutter
                moveTo(7.5f, 3.5f)
                lineTo(7.5f, 8.2f)
                lineTo(14.5f, 8.2f)
                lineTo(14.5f, 3.5f)
                // Label strip line
                moveTo(6.5f, 13.5f)
                lineTo(12.5f, 13.5f)
            }
            // Crisp plus (+) icon
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(17.5f, 14f)
                lineTo(17.5f, 21f)
                moveTo(14f, 17.5f)
                lineTo(21f, 17.5f)
            }
        }.build()
    }
}
