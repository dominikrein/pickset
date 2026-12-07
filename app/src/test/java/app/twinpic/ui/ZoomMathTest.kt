package app.twinpic.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import app.twinpic.analysis.FaceBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomMathTest {

    private val center = Offset(0.5f, 0.5f)

    @Test
    fun fullModeHasNoWindow() {
        assertNull(computeWindow(4000, 3000, 1f, ZoomMode.FULL, 3f, center, null))
    }

    @Test
    fun sameZoomGivesSameScaleForDifferentSizes() {
        // Two photos of the same set, one scaled down: the window covers the same share of the short side.
        val a = computeWindow(4000, 3000, 1f, ZoomMode.AREA, 2f, center, null)!!
        val b = computeWindow(2000, 1500, 1f, ZoomMode.AREA, 2f, center, null)!!
        assertEquals(a.width / 3000f, b.width / 1500f, 1e-4f)
        assertEquals(1500f, a.width, 1e-3f)
    }

    @Test
    fun windowStaysInsideTheImage() {
        val w = computeWindow(4000, 3000, 1f, ZoomMode.AREA, 3f, Offset(0.99f, 0.01f), null)!!
        assertTrue(w.left >= 0f && w.top >= 0f)
        assertTrue(w.left + w.width <= 4000f + 1e-3f && w.top + w.height <= 3000f + 1e-3f)
    }

    @Test
    fun faceModeCentersOnTheFace() {
        val face = FaceBox(0.2f, 0.3f, 0.3f, 0.5f)
        val w = computeWindow(4000, 3000, 1f, ZoomMode.FACE, 3f, center, listOf(face))!!
        assertEquals(0.25f * 4000f, w.center.x, 1f)
        assertEquals(0.4f * 3000f, w.center.y, 1f)
    }

    @Test
    fun faceTargetPicksTheNearestFace() {
        val left = FaceBox(0.1f, 0.4f, 0.2f, 0.6f)
        val right = FaceBox(0.7f, 0.4f, 0.8f, 0.6f)
        val w = computeWindow(4000, 3000, 1f, ZoomMode.FACE, 3f, center, listOf(left, right), Offset(0.76f, 0.5f))!!
        assertEquals(0.75f * 4000f, w.center.x, 1f)
    }

    @Test
    fun zoomBelowOneIsTreatedAsOne() {
        val w = computeWindow(4000, 3000, 1f, ZoomMode.AREA, 0.5f, center, null)!!
        assertEquals(3000f, w.width, 1e-3f)
    }

    @Test
    fun fitRectLetterboxes() {
        val r = fitRect(Size(1000f, 1000f), 4000, 3000)
        assertEquals(1000f, r.width, 1e-3f)
        assertEquals(750f, r.height, 1e-3f)
        assertEquals(125f, r.top, 1e-3f)
    }

    @Test
    fun tileToImageMapsTheCenter() {
        val win = computeWindow(4000, 3000, 1f, ZoomMode.AREA, 2f, center, null)
        val p = tileToImage(win, Offset(50f, 50f), 4000, 3000, 100f, 100f)
        assertEquals(0.5f, p.x, 1e-3f)
        assertEquals(0.5f, p.y, 1e-3f)
    }
}
