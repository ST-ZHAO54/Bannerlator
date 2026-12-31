package com.winlator.star.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Style D — strictly flat, minimal solid/geometric icons for PocketDeck's Classic UI.
 * All icons share a 24x24 viewport with crisp silhouettes and negative-space cutouts.
 */
object PocketDeckIcons {

    private fun solidIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    val Menu: ImageVector by lazy {
        solidIcon("PocketDeck.Menu") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(3f, 6f); lineTo(21f, 6f); lineTo(21f, 8.2f); lineTo(3f, 8.2f); close()
                moveTo(3f, 10.9f); lineTo(21f, 10.9f); lineTo(21f, 13.1f); lineTo(3f, 13.1f); close()
                moveTo(3f, 15.8f); lineTo(16f, 15.8f); lineTo(16f, 18f); lineTo(3f, 18f); close()
            }
        }
    }

    /** Minimal flat stacked cube (Containers / runtime layer). */
    val Container: ImageVector by lazy {
        solidIcon("PocketDeck.Container") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2.5f); lineTo(20.5f, 7.2f); lineTo(20.5f, 16.8f); lineTo(12f, 21.5f)
                lineTo(3.5f, 16.8f); lineTo(3.5f, 7.2f); close()
                moveTo(12f, 4.9f); lineTo(6.1f, 8.2f); lineTo(12f, 11.4f); lineTo(17.9f, 8.2f); close()
                moveTo(12.9f, 13.0f); lineTo(18.5f, 9.9f); lineTo(18.5f, 15.6f); lineTo(12.9f, 18.7f); close()
            }
        }
    }

    /** Minimal flat solid handheld/gamepad silhouette with negative-space controls. */
    val Games: ImageVector by lazy {
        solidIcon("PocketDeck.Games") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(6.5f, 6f); lineTo(17.5f, 6f)
                curveTo(20.2f, 6f, 22f, 8.2f, 22f, 11.2f)
                curveTo(22f, 14.5f, 20.5f, 18f, 18.2f, 18f)
                curveTo(16.7f, 18f, 15.6f, 16.2f, 14.2f, 16.2f)
                lineTo(9.8f, 16.2f)
                curveTo(8.4f, 16.2f, 7.3f, 18f, 5.8f, 18f)
                curveTo(3.5f, 18f, 2f, 14.5f, 2f, 11.2f)
                curveTo(2f, 8.2f, 3.8f, 6f, 6.5f, 6f); close()
                // D-pad cutout
                moveTo(7.2f, 9f); lineTo(8.8f, 9f); lineTo(8.8f, 10.6f); lineTo(10.4f, 10.6f)
                lineTo(10.4f, 12.2f); lineTo(8.8f, 12.2f); lineTo(8.8f, 13.8f); lineTo(7.2f, 13.8f)
                lineTo(7.2f, 12.2f); lineTo(5.6f, 12.2f); lineTo(5.6f, 10.6f); lineTo(7.2f, 10.6f); close()
                // Right action dots cutout
                moveTo(15.2f, 9.6f); lineTo(16.9f, 9.6f); lineTo(16.9f, 11.3f); lineTo(15.2f, 11.3f); close()
                moveTo(17.1f, 11.7f); lineTo(18.8f, 11.7f); lineTo(18.8f, 13.4f); lineTo(17.1f, 13.4f); close()
            }
        }
    }

    /** Clean flat D-pad cross (Input). */
    val Input: ImageVector by lazy {
        solidIcon("PocketDeck.Input") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(9.4f, 3.5f); lineTo(14.6f, 3.5f); lineTo(14.6f, 9.4f); lineTo(20.5f, 9.4f)
                lineTo(20.5f, 14.6f); lineTo(14.6f, 14.6f); lineTo(14.6f, 20.5f); lineTo(9.4f, 20.5f)
                lineTo(9.4f, 14.6f); lineTo(3.5f, 14.6f); lineTo(3.5f, 9.4f); lineTo(9.4f, 9.4f); close()
            }
        }
    }

    /** Crisp flat gear (Settings). */
    val Settings: ImageVector by lazy {
        solidIcon("PocketDeck.Settings") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(10.2f, 2.5f); lineTo(13.8f, 2.5f); lineTo(14.4f, 5.1f); lineTo(16.2f, 5.9f)
                lineTo(18.5f, 4.4f); lineTo(21.0f, 6.9f); lineTo(19.5f, 9.2f); lineTo(20.2f, 11.0f)
                lineTo(22.0f, 11.6f); lineTo(22.0f, 15.0f); lineTo(19.4f, 15.6f); lineTo(18.6f, 17.4f)
                lineTo(20.1f, 19.6f); lineTo(17.6f, 22.0f); lineTo(15.3f, 20.5f); lineTo(13.6f, 21.2f)
                lineTo(13.0f, 22.5f); lineTo(11.0f, 22.5f); lineTo(10.4f, 21.2f); lineTo(8.7f, 20.5f)
                lineTo(6.4f, 22.0f); lineTo(3.9f, 19.6f); lineTo(5.4f, 17.4f); lineTo(4.6f, 15.6f)
                lineTo(2.0f, 15.0f); lineTo(2.0f, 11.6f); lineTo(3.8f, 11.0f); lineTo(4.5f, 9.2f)
                lineTo(3.0f, 6.9f); lineTo(5.5f, 4.4f); lineTo(7.8f, 5.9f); lineTo(9.6f, 5.1f); close()
                moveTo(12f, 9.4f)
                curveTo(10.1f, 9.4f, 8.6f, 10.9f, 8.6f, 12.8f)
                curveTo(8.6f, 14.7f, 10.1f, 16.2f, 12f, 16.2f)
                curveTo(13.9f, 16.2f, 15.4f, 14.7f, 15.4f, 12.8f)
                curveTo(15.4f, 10.9f, 13.9f, 9.4f, 12f, 9.4f); close()
            }
        }
    }

    /** Flat downward arrow + tray (Downloads / Import). */
    val Downloads: ImageVector by lazy {
        solidIcon("PocketDeck.Downloads") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(10.6f, 3.5f); lineTo(13.4f, 3.5f); lineTo(13.4f, 12.0f); lineTo(16.9f, 12.0f)
                lineTo(12.0f, 17.0f); lineTo(7.1f, 12.0f); lineTo(10.6f, 12.0f); close()
                moveTo(4f, 18.2f); lineTo(20f, 18.2f); lineTo(20f, 20.6f); lineTo(4f, 20.6f); close()
            }
        }
    }

    /** Minimal circular refresh arrow (Backups / Sync). */
    val Refresh: ImageVector by lazy {
        solidIcon("PocketDeck.Refresh") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19.2f, 12f)
                arcTo(7.2f, 7.2f, 0f, true, true, 17.0f, 6.8f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(18.8f, 3.5f); lineTo(20.6f, 9.2f); lineTo(14.8f, 8.2f); close()
            }
        }
    }

    /** Clean flat solid play triangle. */
    val Play: ImageVector by lazy {
        solidIcon("PocketDeck.Play") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(8f, 5.4f); lineTo(19f, 12f); lineTo(8f, 18.6f); close()
            }
        }
    }

    /** Minimal solid folder glyph. */
    val Folder: ImageVector by lazy {
        solidIcon("PocketDeck.Folder") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(3f, 6f); lineTo(9.5f, 6f); lineTo(11.5f, 8.2f); lineTo(21f, 8.2f)
                lineTo(21f, 18.5f); lineTo(3f, 18.5f); close()
            }
        }
    }

    /** Minimal solid floppy/save glyph. */
    val Save: ImageVector by lazy {
        solidIcon("PocketDeck.Save") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(4f, 3.5f); lineTo(17.5f, 3.5f); lineTo(20.5f, 6.5f); lineTo(20.5f, 20.5f)
                lineTo(4f, 20.5f); close()
                moveTo(7.5f, 5.5f); lineTo(15f, 5.5f); lineTo(15f, 9.5f); lineTo(7.5f, 9.5f); close()
                moveTo(7f, 13f); lineTo(17.5f, 13f); lineTo(17.5f, 18.5f); lineTo(7f, 18.5f); close()
            }
        }
    }

    /** Minimal solid graphics/display frame. */
    val Display: ImageVector by lazy {
        solidIcon("PocketDeck.Display") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(3f, 4.5f); lineTo(21f, 4.5f); lineTo(21f, 16.5f); lineTo(3f, 16.5f); close()
                moveTo(5.4f, 6.9f); lineTo(18.6f, 6.9f); lineTo(18.6f, 14.1f); lineTo(5.4f, 14.1f); close()
                moveTo(8.5f, 18.3f); lineTo(15.5f, 18.3f); lineTo(15.5f, 20.2f); lineTo(8.5f, 20.2f); close()
            }
        }
    }

    /** Minimal solid palette / appearance glyph. */
    val Palette: ImageVector by lazy {
        solidIcon("PocketDeck.Palette") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2.5f)
                curveTo(6.7f, 2.5f, 2.5f, 6.6f, 2.5f, 11.7f)
                curveTo(2.5f, 16.8f, 6.7f, 21f, 12f, 21f)
                curveTo(13.6f, 21f, 14.7f, 19.9f, 14.7f, 18.5f)
                curveTo(14.7f, 17.8f, 14.4f, 17.2f, 14.0f, 16.7f)
                curveTo(13.7f, 16.3f, 13.6f, 15.8f, 14.0f, 15.4f)
                curveTo(14.3f, 15.0f, 14.8f, 14.8f, 15.3f, 14.8f)
                lineTo(17.1f, 14.8f)
                curveTo(19.6f, 14.8f, 21.5f, 12.9f, 21.5f, 10.6f)
                curveTo(21.5f, 6.0f, 17.3f, 2.5f, 12f, 2.5f); close()
                moveTo(7.2f, 10.2f); lineTo(9.2f, 10.2f); lineTo(9.2f, 12.2f); lineTo(7.2f, 12.2f); close()
                moveTo(9.8f, 6.4f); lineTo(11.8f, 6.4f); lineTo(11.8f, 8.4f); lineTo(9.8f, 8.4f); close()
                moveTo(14.4f, 6.9f); lineTo(16.4f, 6.9f); lineTo(16.4f, 8.9f); lineTo(14.4f, 8.9f); close()
            }
        }
    }

    /** Minimal solid cube/layers glyph (Contents / Drivers). */
    val Contents: ImageVector by lazy {
        solidIcon("PocketDeck.Contents") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3f); lineTo(21f, 7.8f); lineTo(12f, 12.6f); lineTo(3f, 7.8f); close()
                moveTo(3f, 12.0f); lineTo(12f, 16.8f); lineTo(21f, 12.0f); lineTo(21f, 14.5f)
                lineTo(12f, 19.3f); lineTo(3f, 14.5f); close()
            }
        }
    }
}
