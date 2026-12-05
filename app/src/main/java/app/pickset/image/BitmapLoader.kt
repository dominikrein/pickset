package app.pickset.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import android.util.LruCache
import android.util.Size
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** Decodes photos (EXIF rotation applied) with a shared memory cache. */
object BitmapLoader {

    /** Long side used for tiles, zoom and face detection. */
    const val FULL_SIDE = 2048

    private const val TAG = "BitmapLoader"

    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 4).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    suspend fun load(context: Context, uri: Uri, maxSide: Int = FULL_SIDE): Bitmap? =
        cache.get("full:$uri:$maxSide") ?: withContext(Dispatchers.IO) {
            val key = "full:$uri:$maxSide"
            try {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val scale = maxSide.toFloat() / max(w, h)
                    if (scale < 1f) {
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
                cache.put(key, bitmap)
                bitmap
            } catch (e: Exception) {
                Log.w(TAG, "Decode failed for $uri", e)
                null
            }
        }

    suspend fun thumbnail(context: Context, uri: Uri, side: Int = 256): Bitmap? =
        cache.get("thumb:$uri:$side") ?: withContext(Dispatchers.IO) {
            val key = "thumb:$uri:$side"
            try {
                var bitmap = context.contentResolver.loadThumbnail(uri, Size(side, side), null)
                if (bitmap.config == Bitmap.Config.HARDWARE) {
                    bitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                }
                cache.put(key, bitmap)
                bitmap
            } catch (e: Exception) {
                Log.w(TAG, "Thumbnail failed for $uri", e)
                null
            }
        }

    /** Puts decoded images into the cache, used by the screenshot tests. */
    @VisibleForTesting
    fun preload(uri: Uri, full: Bitmap, thumb: Bitmap) {
        cache.put("full:$uri:$FULL_SIDE", full)
        cache.put("thumb:$uri:256", thumb)
        cache.put("thumb:$uri:96", thumb)
    }
}
