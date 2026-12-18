package com.nammagamingtamil.droidlab.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * Pure-Kotlin 24.dp geometric vector glyphs for DroidLab modules and shell chrome.
 *
 * Built directly with [ImageVector.Builder] so no extra icon dependency is required.
 */
object LabIcons {

    /** NotiFlow: notification bell with dual stream pulse arcs. */
    val NotiFlow: ImageVector by lazy {
        buildIcon("LabIcons.NotiFlow") {
            labStroke(strokeLineWidth = 1.9f) {
                moveTo(10.5f, 3.2f)
                verticalLineTo(5.2f)
                moveTo(5.5f, 14.5f)
                verticalLineTo(10.2f)
                curveTo(5.5f, 7.3f, 7.7f, 5.2f, 10.5f, 5.2f)
                curveTo(13.3f, 5.2f, 15.5f, 7.3f, 15.5f, 10.2f)
                verticalLineTo(14.5f)
                lineTo(17.0f, 16.5f)
                horizontalLineTo(4.0f)
                close()
                moveTo(9.0f, 18.8f)
                quadTo(10.5f, 20.4f, 12.0f, 18.8f)
                moveTo(17.6f, 7.5f)
                curveTo(19.1f, 8.8f, 19.1f, 11.2f, 17.6f, 12.5f)
                moveTo(19.8f, 5.6f)
                curveTo(21.8f, 7.8f, 21.8f, 12.2f, 19.8f, 14.4f)
            }
        }
    }

    /** FocusOS: precision stopwatch ring with active sweep hand. */
    val FocusOS: ImageVector by lazy {
        buildIcon("LabIcons.FocusOS") {
            labStroke {
                moveTo(9.5f, 3.0f)
                horizontalLineTo(14.5f)
                moveTo(12.0f, 3.0f)
                verticalLineTo(6.3f)
                moveTo(17.1f, 8.4f)
                lineTo(19.0f, 6.5f)
                circle(cx = 12.0f, cy = 13.5f, radius = 7.2f)
                moveTo(12.0f, 13.5f)
                lineTo(15.6f, 9.9f)
            }
            labFill {
                circle(cx = 12.0f, cy = 13.5f, radius = 1.3f)
            }
        }
    }

    /** ArchLink: desktop display bridged to a paired handset with linked nodes. */
    val ArchLink: ImageVector by lazy {
        buildIcon("LabIcons.ArchLink") {
            labStroke(strokeLineWidth = 1.9f) {
                moveTo(17.5f, 8.0f)
                verticalLineTo(5.5f)
                quadTo(17.5f, 4.2f, 16.2f, 4.2f)
                horizontalLineTo(4.3f)
                quadTo(3.0f, 4.2f, 3.0f, 5.5f)
                verticalLineTo(13.5f)
                quadTo(3.0f, 14.8f, 4.3f, 14.8f)
                horizontalLineTo(12.0f)
                moveTo(9.2f, 14.8f)
                verticalLineTo(17.8f)
                moveTo(6.2f, 17.8f)
                horizontalLineTo(12.2f)
                moveTo(16.0f, 9.5f)
                horizontalLineTo(19.5f)
                quadTo(21.0f, 9.5f, 21.0f, 11.0f)
                verticalLineTo(18.5f)
                quadTo(21.0f, 20.0f, 19.5f, 20.0f)
                horizontalLineTo(16.0f)
                quadTo(14.5f, 20.0f, 14.5f, 18.5f)
                verticalLineTo(11.0f)
                quadTo(14.5f, 9.5f, 16.0f, 9.5f)
                close()
                moveTo(17.1f, 17.6f)
                horizontalLineTo(18.4f)
                moveTo(8.4f, 9.5f)
                horizontalLineTo(11.8f)
                verticalLineTo(12.0f)
                horizontalLineTo(14.5f)
            }
            labFill {
                circle(cx = 7.2f, cy = 9.5f, radius = 1.2f)
                circle(cx = 17.75f, cy = 13.5f, radius = 1.1f)
            }
        }
    }

    /** AudioScope: wireless stem earbud paired with acoustic wavebars. */
    val AudioScope: ImageVector by lazy {
        buildIcon("LabIcons.AudioScope") {
            labStroke(strokeLineWidth = 1.9f) {
                moveTo(4.5f, 9.2f)
                curveTo(4.5f, 6.4f, 6.5f, 5.0f, 8.8f, 5.0f)
                curveTo(10.6f, 5.0f, 11.8f, 6.4f, 11.8f, 8.4f)
                curveTo(11.8f, 10.4f, 10.8f, 11.6f, 9.7f, 12.2f)
                verticalLineTo(18.4f)
                curveTo(9.7f, 19.2f, 9.1f, 19.8f, 8.3f, 19.8f)
                curveTo(7.5f, 19.8f, 6.9f, 19.2f, 6.9f, 18.4f)
                verticalLineTo(12.2f)
                curveTo(5.5f, 11.6f, 4.5f, 10.6f, 4.5f, 9.2f)
                close()
                moveTo(14.8f, 9.0f)
                verticalLineTo(15.0f)
                moveTo(17.8f, 6.2f)
                verticalLineTo(17.8f)
                moveTo(20.8f, 10.2f)
                verticalLineTo(13.8f)
            }
            labFill {
                circle(cx = 8.1f, cy = 8.4f, radius = 1.0f)
            }
        }
    }

    /** FileLab: local folder enclosing a faceted archive prism. */
    val FileLab: ImageVector by lazy {
        buildIcon("LabIcons.FileLab") {
            labStroke {
                moveTo(3.0f, 7.0f)
                quadTo(3.0f, 5.0f, 5.0f, 5.0f)
                horizontalLineTo(9.2f)
                lineTo(11.0f, 7.0f)
                horizontalLineTo(19.0f)
                quadTo(21.0f, 7.0f, 21.0f, 9.0f)
                verticalLineTo(17.0f)
                quadTo(21.0f, 19.0f, 19.0f, 19.0f)
                horizontalLineTo(5.0f)
                quadTo(3.0f, 19.0f, 3.0f, 17.0f)
                close()
            }
            labStroke(strokeLineWidth = 1.6f) {
                moveTo(12.0f, 9.6f)
                lineTo(15.4f, 13.0f)
                lineTo(12.0f, 16.4f)
                lineTo(8.6f, 13.0f)
                close()
                moveTo(9.3f, 13.0f)
                horizontalLineTo(14.7f)
            }
        }
    }

    /** SystemLab: hardware processor die with pins and diagnostic pulse waveform. */
    val SystemLab: ImageVector by lazy {
        buildIcon("LabIcons.SystemLab") {
            labStroke(strokeLineWidth = 1.9f) {
                moveTo(8.0f, 6.5f)
                horizontalLineTo(16.0f)
                quadTo(17.5f, 6.5f, 17.5f, 8.0f)
                verticalLineTo(16.0f)
                quadTo(17.5f, 17.5f, 16.0f, 17.5f)
                horizontalLineTo(8.0f)
                quadTo(6.5f, 17.5f, 6.5f, 16.0f)
                verticalLineTo(8.0f)
                quadTo(6.5f, 6.5f, 8.0f, 6.5f)
                close()
                moveTo(9.8f, 3.5f)
                verticalLineTo(6.5f)
                moveTo(14.2f, 3.5f)
                verticalLineTo(6.5f)
                moveTo(9.8f, 17.5f)
                verticalLineTo(20.5f)
                moveTo(14.2f, 17.5f)
                verticalLineTo(20.5f)
                moveTo(3.5f, 9.8f)
                horizontalLineTo(6.5f)
                moveTo(3.5f, 14.2f)
                horizontalLineTo(6.5f)
                moveTo(17.5f, 9.8f)
                horizontalLineTo(20.5f)
                moveTo(17.5f, 14.2f)
                horizontalLineTo(20.5f)
            }
            labStroke(strokeLineWidth = 1.7f) {
                moveTo(8.4f, 12.0f)
                horizontalLineTo(10.1f)
                lineTo(11.2f, 9.4f)
                lineTo(12.8f, 14.6f)
                lineTo(13.9f, 12.0f)
                horizontalLineTo(15.6f)
            }
        }
    }

    /** Palette: fanned theme style swatches. */
    val Palette: ImageVector by lazy {
        buildIcon("LabIcons.Palette") {
            labStroke(strokeLineWidth = 1.9f) {
                moveTo(5.5f, 4.0f)
                horizontalLineTo(9.5f)
                quadTo(11.0f, 4.0f, 11.0f, 5.5f)
                verticalLineTo(18.5f)
                quadTo(11.0f, 20.0f, 9.5f, 20.0f)
                horizontalLineTo(5.5f)
                quadTo(4.0f, 20.0f, 4.0f, 18.5f)
                verticalLineTo(5.5f)
                quadTo(4.0f, 4.0f, 5.5f, 4.0f)
                close()
                moveTo(4.0f, 9.0f)
                horizontalLineTo(11.0f)
                moveTo(11.0f, 8.1f)
                lineTo(13.9f, 5.2f)
                quadTo(15.0f, 4.1f, 16.0f, 5.2f)
                lineTo(18.8f, 8.0f)
                quadTo(19.9f, 9.1f, 18.8f, 10.1f)
                lineTo(15.9f, 13.0f)
                moveTo(11.0f, 13.0f)
                horizontalLineTo(18.5f)
                quadTo(20.0f, 13.0f, 20.0f, 14.5f)
                verticalLineTo(18.5f)
                quadTo(20.0f, 20.0f, 18.5f, 20.0f)
                horizontalLineTo(9.5f)
            }
            labFill {
                circle(cx = 7.5f, cy = 16.5f, radius = 1.1f)
            }
        }
    }

    /** Effects: visual effects multi-point sparkles and diamond facet. */
    val Effects: ImageVector by lazy {
        buildIcon("LabIcons.Effects") {
            labStroke(strokeLineWidth = 1.85f) {
                moveTo(9.5f, 5.5f)
                quadTo(10.5f, 11.0f, 16.0f, 12.0f)
                quadTo(10.5f, 13.0f, 9.5f, 18.5f)
                quadTo(8.5f, 13.0f, 3.0f, 12.0f)
                quadTo(8.5f, 11.0f, 9.5f, 5.5f)
                close()
                moveTo(17.5f, 3.2f)
                quadTo(18.0f, 5.7f, 20.5f, 6.2f)
                quadTo(18.0f, 6.7f, 17.5f, 9.2f)
                quadTo(17.0f, 6.7f, 14.5f, 6.2f)
                quadTo(17.0f, 5.7f, 17.5f, 3.2f)
                close()
            }
            labFill {
                moveTo(17.5f, 15.4f)
                lineTo(18.3f, 17.0f)
                lineTo(19.9f, 17.8f)
                lineTo(18.3f, 18.6f)
                lineTo(17.5f, 20.2f)
                lineTo(16.7f, 18.6f)
                lineTo(15.1f, 17.8f)
                lineTo(16.7f, 17.0f)
                close()
            }
        }
    }

    /** QuickAction: crisp lightning trigger bolt. */
    val QuickAction: ImageVector by lazy {
        buildIcon("LabIcons.QuickAction") {
            labStroke {
                moveTo(13.5f, 3.0f)
                lineTo(5.5f, 13.0f)
                horizontalLineTo(11.5f)
                lineTo(10.5f, 21.0f)
                lineTo(18.5f, 11.0f)
                horizontalLineTo(12.5f)
                close()
            }
        }
    }

    /** ChevronRight: forward disclosure indicator supporting RTL auto-mirroring. */
    val ChevronRight: ImageVector by lazy {
        buildIcon("LabIcons.ChevronRight", autoMirror = true) {
            labStroke {
                moveTo(9.5f, 6.0f)
                lineTo(15.5f, 12.0f)
                lineTo(9.5f, 18.0f)
            }
        }
    }

    /** Shield: privacy and local device safety emblem. */
    val Shield: ImageVector by lazy {
        buildIcon("LabIcons.Shield") {
            labStroke {
                moveTo(12.0f, 3.5f)
                lineTo(18.5f, 6.2f)
                verticalLineTo(11.5f)
                curveTo(18.5f, 15.8f, 15.6f, 19.1f, 12.0f, 20.5f)
                curveTo(8.4f, 19.1f, 5.5f, 15.8f, 5.5f, 11.5f)
                verticalLineTo(6.2f)
                close()
                moveTo(9.2f, 11.8f)
                lineTo(11.2f, 13.8f)
                lineTo(15.0f, 9.8f)
            }
        }
    }

    /** CheckCircle: active or selected confirmation ring. */
    val CheckCircle: ImageVector by lazy {
        buildIcon("LabIcons.CheckCircle") {
            labStroke {
                circle(cx = 12.0f, cy = 12.0f, radius = 8.5f)
                moveTo(8.5f, 12.2f)
                lineTo(10.8f, 14.5f)
                lineTo(15.8f, 9.5f)
            }
        }
    }

    /** Warning: permission or error attention triangle. */
    val Warning: ImageVector by lazy {
        buildIcon("LabIcons.Warning") {
            labStroke {
                moveTo(12.0f, 4.0f)
                lineTo(20.5f, 19.5f)
                horizontalLineTo(3.5f)
                close()
                moveTo(12.0f, 9.8f)
                verticalLineTo(13.6f)
            }
            labFill {
                circle(cx = 12.0f, cy = 16.4f, radius = 1.05f)
            }
        }
    }

    /** Pause: compact dual-bar quick action glyph. */
    val Pause: ImageVector by lazy {
        buildIcon("LabIcons.Pause") {
            labStroke(strokeLineWidth = 2.6f) {
                moveTo(9.0f, 6.0f)
                verticalLineTo(18.0f)
                moveTo(15.0f, 6.0f)
                verticalLineTo(18.0f)
            }
        }
    }

    /** Play: compact start/resume triangle glyph. */
    val Play: ImageVector by lazy {
        buildIcon("LabIcons.Play") {
            labStroke {
                moveTo(7.5f, 5.5f)
                lineTo(18.5f, 12.0f)
                lineTo(7.5f, 18.5f)
                close()
            }
        }
    }

    /** Link: compact connection chain glyph. */
    val Link: ImageVector by lazy {
        buildIcon("LabIcons.Link") {
            labStroke {
                moveTo(9.5f, 16.0f)
                horizontalLineTo(7.5f)
                curveTo(5.3f, 16.0f, 3.5f, 14.2f, 3.5f, 12.0f)
                curveTo(3.5f, 9.8f, 5.3f, 8.0f, 7.5f, 8.0f)
                horizontalLineTo(9.5f)
                moveTo(14.5f, 8.0f)
                horizontalLineTo(16.5f)
                curveTo(18.7f, 8.0f, 20.5f, 9.8f, 20.5f, 12.0f)
                curveTo(20.5f, 14.2f, 18.7f, 16.0f, 16.5f, 16.0f)
                horizontalLineTo(14.5f)
                moveTo(8.5f, 12.0f)
                horizontalLineTo(15.5f)
            }
        }
    }

    /** Inbox: rounded tray icon for notification list views. */
    val Inbox: ImageVector by lazy {
        buildIcon("LabIcons.Inbox") {
            labStroke {
                moveTo(4.0f, 5.0f)
                horizontalLineTo(20.0f)
                verticalLineTo(19.0f)
                horizontalLineTo(4.0f)
                close()
                moveTo(4.0f, 13.5f)
                horizontalLineTo(8.5f)
                lineTo(10.0f, 16.0f)
                horizontalLineTo(14.0f)
                lineTo(15.5f, 13.5f)
                horizontalLineTo(20.0f)
            }
        }
    }

    /** Rules: stacked filter slider bars. */
    val Rules: ImageVector by lazy {
        buildIcon("LabIcons.Rules") {
            labStroke {
                moveTo(4.0f, 7.0f)
                horizontalLineTo(20.0f)
                moveTo(7.0f, 12.0f)
                horizontalLineTo(17.0f)
                moveTo(10.0f, 17.0f)
                horizontalLineTo(14.0f)
            }
        }
    }

    /** Insights: ascending three-bar analytics glyph. */
    val Insights: ImageVector by lazy {
        buildIcon("LabIcons.Insights") {
            labStroke {
                moveTo(5.0f, 19.0f)
                verticalLineTo(13.0f)
                moveTo(12.0f, 19.0f)
                verticalLineTo(5.0f)
                moveTo(19.0f, 19.0f)
                verticalLineTo(9.0f)
            }
        }
    }

    /** Suggestions: four-point spark glyph for rule drafts. */
    val Suggestions: ImageVector by lazy {
        buildIcon("LabIcons.Suggestions") {
            labStroke {
                moveTo(12.0f, 3.5f)
                lineTo(14.2f, 9.8f)
                lineTo(20.5f, 12.0f)
                lineTo(14.2f, 14.2f)
                lineTo(12.0f, 20.5f)
                lineTo(9.8f, 14.2f)
                lineTo(3.5f, 12.0f)
                lineTo(9.8f, 9.8f)
                close()
            }
        }
    }

    /** Usage: circular gauge ring with radial needle for app usage metrics. */
    val Usage: ImageVector by lazy {
        buildIcon("LabIcons.Usage") {
            labStroke {
                circle(cx = 12.0f, cy = 12.0f, radius = 8.0f)
                moveTo(12.0f, 12.0f)
                lineTo(16.5f, 8.5f)
            }
        }
    }

    /** History: counterclockwise clock glyph for session logs. */
    val History: ImageVector by lazy {
        buildIcon("LabIcons.History") {
            labStroke {
                moveTo(5.0f, 12.0f)
                arcTo(7.0f, 7.0f, 0f, isMoreThanHalf = true, isPositiveArc = false, 7.5f, 6.8f)
                moveTo(4.0f, 6.0f)
                verticalLineTo(9.5f)
                horizontalLineTo(7.5f)
                moveTo(12.0f, 8.5f)
                verticalLineTo(12.5f)
                lineTo(14.5f, 14.5f)
            }
        }
    }

    /** Folder: clean file explorer folder silhouette. */
    val Folder: ImageVector by lazy {
        buildIcon("LabIcons.Folder") {
            labStroke {
                moveTo(3.5f, 6.5f)
                horizontalLineTo(10.0f)
                lineTo(12.0f, 8.5f)
                horizontalLineTo(20.5f)
                verticalLineTo(18.0f)
                horizontalLineTo(3.5f)
                close()
            }
        }
    }

    /** Archive: sealed package box for archive tools. */
    val Archive: ImageVector by lazy {
        buildIcon("LabIcons.Archive") {
            labStroke {
                moveTo(4.0f, 5.5f)
                horizontalLineTo(20.0f)
                verticalLineTo(9.5f)
                horizontalLineTo(4.0f)
                close()
                moveTo(5.5f, 9.5f)
                verticalLineTo(18.5f)
                horizontalLineTo(18.5f)
                verticalLineTo(9.5f)
                moveTo(9.5f, 13.5f)
                horizontalLineTo(14.5f)
            }
        }
    }

    /** Devices: dual paired handset/peripheral silhouette. */
    val Devices: ImageVector by lazy {
        buildIcon("LabIcons.Devices") {
            labStroke {
                moveTo(4.5f, 5.0f)
                horizontalLineTo(13.5f)
                verticalLineTo(19.0f)
                horizontalLineTo(4.5f)
                close()
                moveTo(15.5f, 8.0f)
                horizontalLineTo(19.5f)
                verticalLineTo(17.5f)
                horizontalLineTo(15.5f)
                close()
            }
        }
    }

    /** Monitor: clean pulse waveform for live diagnostics. */
    val Monitor: ImageVector by lazy {
        buildIcon("LabIcons.Monitor") {
            labStroke {
                moveTo(3.0f, 12.5f)
                horizontalLineTo(6.5f)
                lineTo(9.5f, 6.0f)
                lineTo(14.0f, 18.0f)
                lineTo(17.0f, 11.0f)
                lineTo(18.5f, 12.5f)
                horizontalLineTo(21.0f)
            }
        }
    }

    /** Network: globe arcs for network diagnostics. */
    val Network: ImageVector by lazy {
        buildIcon("LabIcons.Network") {
            labStroke {
                circle(cx = 12.0f, cy = 12.0f, radius = 8.0f)
                moveTo(4.5f, 12.0f)
                horizontalLineTo(19.5f)
                moveTo(12.0f, 4.0f)
                curveTo(14.8f, 7.2f, 14.8f, 16.8f, 12.0f, 20.0f)
                moveTo(12.0f, 4.0f)
                curveTo(9.2f, 7.2f, 9.2f, 16.8f, 12.0f, 20.0f)
            }
        }
    }

    /** Tune: slider controls glyph for module settings tabs. */
    val Tune: ImageVector by lazy {
        buildIcon("LabIcons.Tune") {
            labStroke {
                moveTo(4.0f, 8.0f)
                horizontalLineTo(20.0f)
                moveTo(4.0f, 16.0f)
                horizontalLineTo(20.0f)
                circle(cx = 9.0f, cy = 8.0f, radius = 2.0f)
                circle(cx = 15.0f, cy = 16.0f, radius = 2.0f)
            }
        }
    }

    /** Maps a stable DroidLab module identifier to its geometric glyph. */
    fun moduleIcon(moduleId: String): ImageVector =
        when (moduleId.trim().lowercase(Locale.ROOT)) {
            "notiflow" -> NotiFlow
            "focusos" -> FocusOS
            "archlink" -> ArchLink
            "audioscope" -> AudioScope
            "filelab" -> FileLab
            "systemlab" -> SystemLab
            else -> SystemLab
        }
}

private val iconInk = SolidColor(Color.Black)

private inline fun buildIcon(
    name: String,
    autoMirror: Boolean = false,
    block: ImageVector.Builder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror,
).apply(block).build()

private inline fun ImageVector.Builder.labStroke(
    strokeLineWidth: Float = 2f,
    block: PathBuilder.() -> Unit,
) {
    path(
        stroke = iconInk,
        strokeLineWidth = strokeLineWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block,
    )
}

private inline fun ImageVector.Builder.labFill(
    pathFillType: PathFillType = PathFillType.NonZero,
    block: PathBuilder.() -> Unit,
) {
    path(
        fill = iconInk,
        pathFillType = pathFillType,
        pathBuilder = block,
    )
}

private fun PathBuilder.circle(cx: Float, cy: Float, radius: Float) {
    moveTo(cx, cy - radius)
    arcTo(radius, radius, 0f, isMoreThanHalf = false, isPositiveArc = true, cx + radius, cy)
    arcTo(radius, radius, 0f, isMoreThanHalf = false, isPositiveArc = true, cx, cy + radius)
    arcTo(radius, radius, 0f, isMoreThanHalf = false, isPositiveArc = true, cx - radius, cy)
    arcTo(radius, radius, 0f, isMoreThanHalf = false, isPositiveArc = true, cx, cy - radius)
    close()
}
