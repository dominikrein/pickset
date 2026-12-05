package app.pickset.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** The app's own line icons: 24x24 grid, 2px round strokes, small filled dots. */
object PicksetIcons {

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    private fun ImageVector.Builder.stroke(block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    /** Head with eyes and smile. */
    val Face: ImageVector = icon("ZoomFace") {
        stroke {
            moveTo(12f, 3f)
            arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
            close()
        }
        stroke {
            moveTo(8f, 14.5f)
            curveTo(9.5f, 16.5f, 14.5f, 16.5f, 16f, 14.5f)
        }
        dot(9f, 10f, 1.5f)
        dot(15f, 10f, 1.5f)
    }

    /** Whole picture: frame with mountains and sun. */
    val Full: ImageVector = icon("ZoomFull") {
        stroke {
            moveTo(5f, 4f)
            lineTo(19f, 4f)
            quadTo(21f, 4f, 21f, 6f)
            lineTo(21f, 18f)
            quadTo(21f, 20f, 19f, 20f)
            lineTo(5f, 20f)
            quadTo(3f, 20f, 3f, 18f)
            lineTo(3f, 6f)
            quadTo(3f, 4f, 5f, 4f)
            close()
        }
        stroke {
            moveTo(3.5f, 17f)
            lineTo(9f, 11f)
            lineTo(13f, 15f)
            lineTo(15.5f, 12.5f)
            lineTo(20.5f, 17f)
        }
        dot(16f, 8.5f, 1.5f)
    }

    /** Area: corner brackets around a point. */
    val Area: ImageVector = icon("ZoomArea") {
        stroke {
            moveTo(3f, 8f); lineTo(3f, 3f); lineTo(8f, 3f)
            moveTo(16f, 3f); lineTo(21f, 3f); lineTo(21f, 8f)
            moveTo(21f, 16f); lineTo(21f, 21f); lineTo(16f, 21f)
            moveTo(8f, 21f); lineTo(3f, 21f); lineTo(3f, 16f)
        }
        dot(12f, 12f, 1.5f)
    }

    private fun ImageVector.Builder.dot(cx: Float, cy: Float, r: Float) {
        path(fill = SolidColor(Color.Black)) {
            moveTo(cx, cy - r)
            arcTo(r, r, 0f, true, true, cx - 0.01f, cy - r)
            close()
        }
    }

    /** Unsharp: dots fading out from the center. */
    val Blurry: ImageVector = icon("Blurry") {
        dot(12f, 12f, 2.2f)
        for ((x, y) in listOf(12f to 6f, 12f to 18f, 6f to 12f, 18f to 12f)) dot(x, y, 1.5f)
        for ((x, y) in listOf(7.5f to 7.5f, 16.5f to 7.5f, 7.5f to 16.5f, 16.5f to 16.5f)) dot(x, y, 1f)
        for ((x, y) in listOf(12f to 2.5f, 12f to 21.5f, 2.5f to 12f, 21.5f to 12f)) dot(x, y, 0.7f)
    }

    /** Camera shake: a person with zigzag motion lines on both sides. */
    val Shaky: ImageVector = icon("Shaky") {
        stroke {
            moveTo(12f, 4f)
            arcTo(3f, 3f, 0f, true, true, 11.99f, 4f)
            close()
        }
        stroke {
            moveTo(7f, 20f)
            curveTo(7f, 13f, 17f, 13f, 17f, 20f)
        }
        stroke {
            moveTo(2f, 6f); lineTo(4f, 9f); lineTo(2f, 12f); lineTo(4f, 15f); lineTo(2f, 18f)
            moveTo(22f, 6f); lineTo(20f, 9f); lineTo(22f, 12f); lineTo(20f, 15f); lineTo(22f, 18f)
        }
    }

    /** Closed eye with lashes. */
    val EyesClosed: ImageVector = icon("EyesClosed") {
        stroke {
            moveTo(3f, 10f)
            curveTo(7f, 15f, 17f, 15f, 21f, 10f)
            moveTo(6.5f, 12.8f); lineTo(5f, 15.5f)
            moveTo(12f, 13.8f); lineTo(12f, 17f)
            moveTo(17.5f, 12.8f); lineTo(19f, 15.5f)
        }
    }

    /** Selection check mark. */
    val Check: ImageVector = icon("Check") {
        stroke {
            moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
        }
    }

    /** Cross: marks a photo as rejected. */
    val Cross: ImageVector = icon("Cross") {
        stroke {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }

    /** Settings: three sliders. */
    val Settings: ImageVector = icon("Settings") {
        stroke {
            moveTo(3f, 6f); lineTo(12f, 6f); moveTo(18f, 6f); lineTo(21f, 6f)
            moveTo(3f, 12f); lineTo(6f, 12f); moveTo(12f, 12f); lineTo(21f, 12f)
            moveTo(3f, 18f); lineTo(12f, 18f); moveTo(18f, 18f); lineTo(21f, 18f)
        }
        for ((x, y) in listOf(15f to 6f, 9f to 12f, 15f to 18f)) {
            stroke {
                moveTo(x, y - 3f)
                arcTo(3f, 3f, 0f, true, true, x - 0.01f, y - 3f)
                close()
            }
        }
    }

    /** Back arrow. */
    val Back: ImageVector = icon("Back") {
        stroke {
            moveTo(20f, 12f); lineTo(4f, 12f)
            moveTo(10f, 6f); lineTo(4f, 12f); lineTo(10f, 18f)
        }
    }

    /** Padlock: stays on the device. */
    val Lock: ImageVector = icon("Lock") {
        stroke {
            moveTo(7f, 11f); lineTo(17f, 11f); quadTo(19f, 11f, 19f, 13f); lineTo(19f, 19f)
            quadTo(19f, 21f, 17f, 21f); lineTo(7f, 21f); quadTo(5f, 21f, 5f, 19f); lineTo(5f, 13f)
            quadTo(5f, 11f, 7f, 11f); close()
            moveTo(8f, 11f); lineTo(8f, 7f)
            arcTo(4f, 4f, 0f, false, true, 16f, 7f)
            lineTo(16f, 11f)
        }
        dot(12f, 16f, 1.5f)
    }

    /** Undo: arrow turning back. */
    val Undo: ImageVector = icon("Undo") {
        stroke {
            moveTo(8f, 4f); lineTo(4f, 8f); lineTo(8f, 12f)
            moveTo(4f, 8f); lineTo(14.5f, 8f)
            arcTo(5.5f, 5.5f, 0f, false, true, 14.5f, 19f)
            lineTo(10f, 19f)
        }
    }

    /** Album: a folder. */
    val Album: ImageVector = icon("Album") {
        stroke {
            moveTo(3f, 7f); quadTo(3f, 5f, 5f, 5f); lineTo(9f, 5f); lineTo(11f, 7f); lineTo(19f, 7f)
            quadTo(21f, 7f, 21f, 9f); lineTo(21f, 17f); quadTo(21f, 19f, 19f, 19f); lineTo(5f, 19f)
            quadTo(3f, 19f, 3f, 17f); close()
        }
    }

    /** Trash can. */
    val Trash: ImageVector = icon("Trash") {
        stroke {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(9f, 7f); lineTo(9f, 5f); quadTo(9f, 4f, 10f, 4f); lineTo(14f, 4f); quadTo(15f, 4f, 15f, 5f); lineTo(15f, 7f)
            moveTo(6f, 7f); lineTo(7f, 19f); quadTo(7.2f, 21f, 9f, 21f); lineTo(15f, 21f); quadTo(16.8f, 21f, 17f, 19f); lineTo(18f, 7f)
            moveTo(10f, 11f); lineTo(10f, 17f)
            moveTo(14f, 11f); lineTo(14f, 17f)
        }
    }

    /** Photo library: picture with a second one behind it. */
    val Photos: ImageVector = icon("Photos") {
        stroke {
            moveTo(5f, 7f); lineTo(15f, 7f); quadTo(17f, 7f, 17f, 9f); lineTo(17f, 19f)
            quadTo(17f, 21f, 15f, 21f); lineTo(5f, 21f); quadTo(3f, 21f, 3f, 19f); lineTo(3f, 9f)
            quadTo(3f, 7f, 5f, 7f); close()
            moveTo(7f, 7f); lineTo(7f, 5f); quadTo(7f, 3f, 9f, 3f); lineTo(19f, 3f)
            quadTo(21f, 3f, 21f, 5f); lineTo(21f, 15f); quadTo(21f, 17f, 19f, 17f); lineTo(17f, 17f)
            moveTo(3.5f, 18.5f); lineTo(8f, 14f); lineTo(11f, 17f); lineTo(12.5f, 15.5f); lineTo(16.5f, 19f)
        }
        dot(12.5f, 11f, 1.5f)
    }

    /** Collection: a stack of similar photos. */
    val Collection: ImageVector = icon("Collection") {
        stroke {
            moveTo(5f, 9f); lineTo(19f, 9f); quadTo(21f, 9f, 21f, 11f); lineTo(21f, 19f)
            quadTo(21f, 21f, 19f, 21f); lineTo(5f, 21f); quadTo(3f, 21f, 3f, 19f); lineTo(3f, 11f)
            quadTo(3f, 9f, 5f, 9f); close()
            moveTo(5f, 6f); lineTo(19f, 6f)
            moveTo(7f, 3f); lineTo(17f, 3f)
        }
    }

    /** Suggested photo: star outline. */
    val Tip: ImageVector = icon("Tip") {
        stroke {
            moveTo(12f, 3f); lineTo(14.6f, 8.6f); lineTo(20.6f, 9.2f); lineTo(16.1f, 13.3f)
            lineTo(17.4f, 19.3f); lineTo(12f, 16.2f); lineTo(6.6f, 19.3f); lineTo(7.9f, 13.3f)
            lineTo(3.4f, 9.2f); lineTo(9.4f, 8.6f); close()
        }
    }
}
