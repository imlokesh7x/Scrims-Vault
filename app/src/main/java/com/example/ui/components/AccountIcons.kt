package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Distinct, bespoke icons for Cloud Account, Automatic Sync, and Google Drive Backup management.
 */
object AccountCloudIcons {

    /** Shield with user silhouette head/shoulders representing verified Google identity. */
    val GoogleCloudShield: ImageVector by lazy {
        ImageVector.Builder(
            name = "AccountGoogleCloudShield",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2.8f)
                lineTo(19.5f, 5.8f)
                lineTo(19.5f, 11.8f)
                curveTo(19.5f, 16.5f, 16.2f, 19.8f, 12f, 21.4f)
                curveTo(7.8f, 19.8f, 4.5f, 16.5f, 4.5f, 11.8f)
                lineTo(4.5f, 5.8f)
                close()
            }
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Head circle
                moveTo(12f, 7.8f)
                curveTo(13.3f, 7.8f, 14.3f, 8.8f, 14.3f, 10.1f)
                curveTo(14.3f, 11.4f, 13.3f, 12.4f, 12f, 12.4f)
                curveTo(10.7f, 12.4f, 9.7f, 11.4f, 9.7f, 10.1f)
                curveTo(9.7f, 8.8f, 10.7f, 7.8f, 12f, 7.8f)
                close()
                // Shoulders arc
                moveTo(8.3f, 16.3f)
                curveTo(9.2f, 14.6f, 10.5f, 14f, 12f, 14f)
                curveTo(13.5f, 14f, 14.8f, 14.6f, 15.7f, 16.3f)
            }
        }.build()
    }

    /** Dual curved orbital arrows around a central lightning/sync pulse node. */
    val AutoSyncOrbit: ImageVector by lazy {
        ImageVector.Builder(
            name = "AccountAutoSyncOrbit",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Upper orbit arc + arrowhead
                moveTo(4.6f, 10.2f)
                curveTo(5.6f, 6.2f, 9.5f, 3.6f, 13.7f, 4.2f)
                curveTo(16.1f, 4.5f, 18.2f, 5.9f, 19.3f, 7.9f)
                moveTo(19.6f, 4.5f)
                lineTo(19.4f, 8.2f)
                lineTo(15.7f, 8f)
                // Lower orbit arc + arrowhead
                moveTo(19.4f, 13.8f)
                curveTo(18.4f, 17.8f, 14.5f, 20.4f, 10.3f, 19.8f)
                curveTo(7.9f, 19.5f, 5.8f, 18.1f, 4.7f, 16.1f)
                moveTo(4.4f, 19.5f)
                lineTo(4.6f, 15.8f)
                lineTo(8.3f, 16f)
            }
            path(
                fill = SolidColor(Color.Black),
                stroke = null
            ) {
                moveTo(12f, 9.8f)
                curveTo(13.2f, 9.8f, 14.2f, 10.8f, 14.2f, 12f)
                curveTo(14.2f, 13.2f, 13.2f, 14.2f, 12f, 14.2f)
                curveTo(10.8f, 14.2f, 9.8f, 13.2f, 9.8f, 12f)
                curveTo(9.8f, 10.8f, 10.8f, 9.8f, 12f, 9.8f)
                close()
            }
        }.build()
    }

    /** Triangular prism inspired by Drive storage linked with a crisp pin dot. */
    val DriveFolderLink: ImageVector by lazy {
        ImageVector.Builder(
            name = "AccountDriveFolderLink",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Top-left slanted bar to peak
                moveTo(8.7f, 4f)
                lineTo(15.3f, 4f)
                lineTo(21f, 14.2f)
                lineTo(17.7f, 20f)
                lineTo(6.3f, 20f)
                lineTo(3f, 14.2f)
                close()
                // Inner triangle facet lines
                moveTo(8.7f, 4f)
                lineTo(12f, 10f)
                lineTo(17.7f, 20f)
                moveTo(3f, 14.2f)
                lineTo(14.5f, 14.2f)
                moveTo(15.3f, 4f)
                lineTo(9.5f, 14.2f)
            }
        }.build()
    }

    /** Cloud silhouette with bold upward arrow for uploading full ZIP backup to Drive. */
    val CloudUploadZip: ImageVector by lazy {
        ImageVector.Builder(
            name = "AccountCloudUploadZip",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7.2f, 18f)
                lineTo(5.8f, 18f)
                curveTo(3.7f, 18f, 2f, 16.3f, 2f, 14.2f)
                curveTo(2f, 12.3f, 3.3f, 10.7f, 5.1f, 10.4f)
                curveTo(5.6f, 6.9f, 8.6f, 4.3f, 12.2f, 4.3f)
                curveTo(15.7f, 4.3f, 18.6f, 6.8f, 19.2f, 10.2f)
                curveTo(20.9f, 10.6f, 22f, 12.1f, 22f, 13.9f)
                curveTo(22f, 16.1f, 20.2f, 18f, 18f, 18f)
                lineTo(16.8f, 18f)
            }
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.05f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 20.5f)
                lineTo(12f, 11f)
                moveTo(8.3f, 14.7f)
                lineTo(12f, 11f)
                lineTo(15.7f, 14.7f)
            }
        }.build()
    }

    /** Cloud silhouette with bold downward arrow for pulling/merging records from cloud. */
    val CloudRestoreDown: ImageVector by lazy {
        ImageVector.Builder(
            name = "AccountCloudRestoreDown",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7.2f, 17.6f)
                lineTo(5.8f, 17.6f)
                curveTo(3.7f, 17.6f, 2f, 15.9f, 2f, 13.8f)
                curveTo(2f, 11.9f, 3.3f, 10.3f, 5.1f, 10f)
                curveTo(5.6f, 6.5f, 8.6f, 3.9f, 12.2f, 3.9f)
                curveTo(15.7f, 3.9f, 18.6f, 6.4f, 19.2f, 9.8f)
                curveTo(20.9f, 10.2f, 22f, 11.7f, 22f, 13.5f)
                curveTo(22f, 15.7f, 20.2f, 17.6f, 18f, 17.6f)
                lineTo(16.8f, 17.6f)
            }
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.05f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 11f)
                lineTo(12f, 20.5f)
                moveTo(8.3f, 16.8f)
                lineTo(12f, 20.5f)
                lineTo(15.7f, 16.8f)
            }
        }.build()
    }

    /** Doorframe with crisp outgoing sign-out arrow for switching or signing out of Google account. */
    val AccountSwitchExit: ImageVector by lazy {
        ImageVector.Builder(
            name = "AccountSwitchExit",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10.5f, 3.8f)
                lineTo(5.8f, 3.8f)
                curveTo(4.5f, 3.8f, 3.5f, 4.8f, 3.5f, 6.1f)
                lineTo(3.5f, 17.9f)
                curveTo(3.5f, 19.2f, 4.5f, 20.2f, 5.8f, 20.2f)
                lineTo(10.5f, 20.2f)
            }
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.05f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9.5f, 12f)
                lineTo(20.5f, 12f)
                moveTo(16.6f, 8.1f)
                lineTo(20.5f, 12f)
                lineTo(16.6f, 15.9f)
            }
        }.build()
    }
}
