package app.twinpic.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WarningsTest {

    private fun analysis(sharpness: Float, shake: Float = 1f, eyes: Float? = null, smile: Float? = null) =
        PhotoAnalysis(emptyList(), sharpness, shake, eyes, smile)

    @Test
    fun sharpPhotoHasNoWarnings() {
        assertTrue(warningsFor(analysis(200f, eyes = 0.9f), maxSharpness = 220f).isEmpty())
    }

    @Test
    fun absoluteBlur() {
        assertEquals(listOf(Warning.BLURRY), warningsFor(analysis(20f), maxSharpness = 20f))
    }

    @Test
    fun blurRelativeToTheSharpestOfTheSet() {
        assertEquals(listOf(Warning.BLURRY), warningsFor(analysis(60f), maxSharpness = 200f))
        assertTrue(warningsFor(analysis(120f), maxSharpness = 200f).isEmpty())
    }

    @Test
    fun directionalBlurIsShake() {
        assertEquals(listOf(Warning.SHAKY), warningsFor(analysis(20f, shake = 2.2f), maxSharpness = 200f))
    }

    @Test
    fun closedEyes() {
        assertEquals(listOf(Warning.EYES_CLOSED), warningsFor(analysis(200f, eyes = 0.1f), maxSharpness = 200f))
    }

    @Test
    fun noFaceMeansNoEyeWarning() {
        assertTrue(warningsFor(analysis(200f, eyes = null), maxSharpness = 200f).isEmpty())
    }

    @Test
    fun bestPhotoPrefersSharpOpenEyes() {
        val best = pickBest(
            listOf(
                1L to analysis(200f, eyes = 0.1f, smile = 0.9f),
                2L to analysis(190f, eyes = 0.95f, smile = 0.6f),
                3L to analysis(40f, eyes = 0.95f, smile = 0.9f),
            ),
        )
        assertEquals(2L, best)
    }

    @Test
    fun bestOfNothingIsNull() {
        assertEquals(null, pickBest(emptyList()))
    }
}
