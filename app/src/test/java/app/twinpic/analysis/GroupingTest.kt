package app.twinpic.analysis

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.twinpic.data.Photo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class GroupingTest {

    private fun photo(id: Long, seconds: Long) =
        Photo(id, Uri.parse("demo://photo/$id"), seconds * 1000L, "image/jpeg", "$id.jpg")

    /** Hash with the lowest [bits] bits set: the distance between two hashes is the difference of their bits. */
    private fun hash(bits: Int) = if (bits == 0) 0L else -1L ushr (64 - bits)

    @Test
    fun similarShotsInQuickSuccessionFormOneSet() {
        val photos = (0L until 4L).map { photo(it, it * 10) }
        val sets = groupIntoSets(photos, photos.associate { it.id to hash(0) })
        assertEquals(listOf(photos), sets)
    }

    @Test
    fun singlePhotosAreLeftOut() {
        val photos = listOf(photo(1, 0), photo(2, 1000), photo(3, 2000))
        assertTrue(groupIntoSets(photos, photos.associate { it.id to hash(0) }).isEmpty())
    }

    @Test
    fun longGapStartsANewSet() {
        val photos = listOf(photo(1, 0), photo(2, 30), photo(3, 400), photo(4, 420))
        val sets = groupIntoSets(photos, photos.associate { it.id to hash(0) })
        assertEquals(listOf(listOf(1L, 2L), listOf(3L, 4L)), sets.map { s -> s.map { it.id } })
    }

    @Test
    fun differentSceneStartsANewSet() {
        val photos = (1L..4L).map { photo(it, it * 5) }
        val hashes = mapOf(1L to hash(0), 2L to hash(4), 3L to hash(40), 4L to hash(42))
        val sets = groupIntoSets(photos, hashes)
        assertEquals(listOf(listOf(1L, 2L), listOf(3L, 4L)), sets.map { s -> s.map { it.id } })
    }

    @Test
    fun slowlyDriftingSceneIsSplit() {
        // Each step is small, but the fourth shot is too far from the first.
        val photos = (1L..4L).map { photo(it, it * 5) }
        val hashes = mapOf(1L to hash(0), 2L to hash(20), 3L to hash(36), 4L to hash(50))
        val sets = groupIntoSets(photos, hashes)
        assertEquals(listOf(listOf(1L, 2L, 3L)), sets.map { s -> s.map { it.id } })
    }

    @Test
    fun longSeriesIsCappedAt24() {
        val photos = (1L..30L).map { photo(it, it) }
        val sets = groupIntoSets(photos, photos.associate { it.id to hash(0) })
        assertEquals(listOf(24, 6), sets.map { it.size })
    }

    @Test
    fun missingHashCountsAsSimilar() {
        val photos = listOf(photo(1, 0), photo(2, 10))
        assertEquals(1, groupIntoSets(photos, emptyMap()).size)
    }
}
