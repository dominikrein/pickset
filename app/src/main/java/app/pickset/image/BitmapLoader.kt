package app.pickset.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.LruCache
import android.util.Size
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.max
import kotlin.math.roundToInt

/** Decodes photos (EXIF rotation applied) with a shared memory cache. */
object BitmapLoader {

    /** Long side of the base bitmap used for tiles, minimap and face detection. */
    const val FULL_SIDE = 1280

    private const val TAG = "BitmapLoader"

    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 4).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    // In-flight decodes, so a tile and the analysis never decode the same photo twice.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = HashMap<String, Deferred<Bitmap?>>()
    private val lock = Mutex()

    private suspend fun cached(key: String, decode: () -> Bitmap?): Bitmap? {
        cache.get(key)?.let { return it }
        val job = lock.withLock {
            cache.get(key)?.let { return it }
            inFlight.getOrPut(key) {
                scope.async {
                    val bitmap = try {
                        decode()
                    } catch (e: Throwable) {
                        // OutOfMemoryError included: free memory and give up on this image.
                        if (e is OutOfMemoryError) cache.evictAll()
                        Log.w(TAG, "Decode failed for $key", e)
                        null
                    }
                    if (bitmap != null) cache.put(key, bitmap)
                    lock.withLock { inFlight.remove(key) }
                    bitmap
                }
            }
        }
        return job.await()
    }

    suspend fun load(context: Context, uri: Uri, maxSide: Int = FULL_SIDE): Bitmap? =
        cached("full:$uri:$maxSide") {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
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
        }

    suspend fun thumbnail(context: Context, uri: Uri, side: Int = 256): Bitmap? =
        cached("thumb:$uri:$side") {
            val bitmap = context.contentResolver.loadThumbnail(uri, Size(side, side), null)
            if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
        }

    /**
     * Decodes only [rect] (normalized, in the displayed orientation) from the original file at
     * about [targetWidth] pixels, so zoomed views stay sharp.
     */
    suspend fun region(context: Context, uri: Uri, rect: RectF, targetWidth: Int): Bitmap? {
        val key = "region:$uri:${rect.left},${rect.top},${rect.right},${rect.bottom}:$targetWidth"
        return cached(key) { decodeRegion(context, uri, rect, targetWidth) }
    }

    private fun decodeRegion(context: Context, uri: Uri, rect: RectF, targetWidth: Int): Bitmap? {
        val resolver = context.contentResolver
        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
        // Map the displayed rect back into the stored (unrotated) image.
        val raw = when (degrees) {
            90 -> RectF(rect.top, 1f - rect.right, rect.bottom, 1f - rect.left)
            180 -> RectF(1f - rect.right, 1f - rect.bottom, 1f - rect.left, 1f - rect.top)
            270 -> RectF(1f - rect.bottom, rect.left, 1f - rect.top, rect.right)
            else -> RectF(rect)
        }
        return resolver.openInputStream(uri)?.use { stream ->
            val decoder = if (Build.VERSION.SDK_INT >= 31) {
                BitmapRegionDecoder.newInstance(stream)
            } else {
                @Suppress("DEPRECATION")
                BitmapRegionDecoder.newInstance(stream, false)
            } ?: return@use null
            try {
                val w = decoder.width
                val h = decoder.height
                val px = Rect(
                    (raw.left * w).toInt().coerceIn(0, w - 1),
                    (raw.top * h).toInt().coerceIn(0, h - 1),
                    (raw.right * w).roundToInt().coerceIn(1, w),
                    (raw.bottom * h).roundToInt().coerceIn(1, h),
                )
                if (px.width() <= 0 || px.height() <= 0) return@use null
                val displayedWidth = if (degrees == 90 || degrees == 270) px.height() else px.width()
                var sample = 1
                while (displayedWidth / (sample * 2) >= targetWidth) sample *= 2
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val region = decoder.decodeRegion(px, options) ?: return@use null
                if (degrees == 0) {
                    region
                } else {
                    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
                    Bitmap.createBitmap(region, 0, 0, region.width, region.height, matrix, true)
                }
            } finally {
                decoder.recycle()
            }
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
