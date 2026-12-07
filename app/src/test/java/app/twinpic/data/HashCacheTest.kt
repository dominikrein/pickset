package app.twinpic.data

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class HashCacheTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun photo(id: Long, modified: Long) =
        Photo(id, Uri.parse("demo://photo/$id"), 0L, "image/jpeg", "$id.jpg", 0L, modified)

    @Test
    fun hashesSurviveARestart() {
        HashCache(context).apply {
            put(photo(1, 100), 42L)
            save()
        }
        assertEquals(42L, HashCache(context).get(photo(1, 100)))
    }

    @Test
    fun editedPhotoIsHashedAgain() {
        HashCache(context).apply {
            put(photo(2, 100), 7L)
            save()
        }
        assertNull(HashCache(context).get(photo(2, 200)))
    }

    @Test
    fun deletedPhotosAreDropped() {
        HashCache(context).apply {
            put(photo(3, 1), 1L)
            put(photo(4, 1), 2L)
            retainOnly(setOf(4L))
            save()
        }
        val cache = HashCache(context)
        assertNull(cache.get(photo(3, 1)))
        assertEquals(2L, cache.get(photo(4, 1)))
    }
}
