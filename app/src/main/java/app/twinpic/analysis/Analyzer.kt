package app.twinpic.analysis

import app.twinpic.data.HashCache
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.compose.ui.geometry.Offset
import app.twinpic.data.Photo
import app.twinpic.image.BitmapLoader
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Face box in normalized image coordinates (0..1). */
data class FaceBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    val centerX get() = (left + right) / 2f
    val centerY get() = (top + bottom) / 2f
    val area get() = width * height
}

data class PhotoAnalysis(
    val faces: List<FaceBox>,
    val sharpness: Float,
    /** Ratio of the stronger to the weaker gradient direction; high values hint at camera shake. */
    val shakeRatio: Float = 1f,
    /** Lowest eye-open probability over all faces, null without faces. */
    val eyesOpen: Float?,
    /** Average smile probability, null without faces. */
    val smile: Float?,
)

/** Union of the relevant faces: ignores small background faces. */
fun List<FaceBox>.focusBox(): FaceBox? {
    if (isEmpty()) return null
    val maxArea = maxOf { it.area }
    val relevant = filter { it.area >= maxArea * 0.25f }
    return FaceBox(
        relevant.minOf { it.left },
        relevant.minOf { it.top },
        relevant.maxOf { it.right },
        relevant.maxOf { it.bottom },
    )
}

/** Face closest to a normalized point, used to follow one person through a set. */
fun List<FaceBox>.nearestTo(point: Offset): FaceBox? = minByOrNull {
    val dx = it.centerX - point.x
    val dy = it.centerY - point.y
    dx * dx + dy * dy
}

/** Face whose box (with some margin) contains the point. */
fun List<FaceBox>.hit(point: Offset): FaceBox? = filter {
    val mx = it.width * 0.3f
    val my = it.height * 0.3f
    point.x in (it.left - mx)..(it.right + mx) && point.y in (it.top - my)..(it.bottom + my)
}.nearestTo(point)

/** On-device photo analysis: faces (ML Kit), sharpness and a perceptual hash. */
class Analyzer(private val context: Context) {

    private val detector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(0.05f)
                .build(),
        )
    }
    private val results = ConcurrentHashMap<Long, PhotoAnalysis>()
    private val hashes = HashCache(context)

    /** Persists new hashes; call when a batch of photos was hashed. */
    suspend fun saveHashes() = withContext(Dispatchers.IO) { hashes.save() }

    suspend fun pruneHashes(existing: Set<Long>) = withContext(Dispatchers.IO) {
        hashes.retainOnly(existing)
        hashes.save()
    }

    fun cached(id: Long): PhotoAnalysis? = results[id]

    suspend fun analyze(photo: Photo): PhotoAnalysis? {
        results[photo.id]?.let { return it }
        val bitmap = BitmapLoader.load(context, photo.uri) ?: return null
        val faces: List<Face> = try {
            detector.process(InputImage.fromBitmap(bitmap, 0)).await()
        } catch (e: Exception) {
            Log.w(TAG, "Face detection failed for ${photo.id}", e)
            emptyList()
        }
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val boxes = faces.map {
            val b = it.boundingBox
            FaceBox(
                (b.left / w).coerceIn(0f, 1f),
                (b.top / h).coerceIn(0f, 1f),
                (b.right / w).coerceIn(0f, 1f),
                (b.bottom / h).coerceIn(0f, 1f),
            )
        }
        val eyes = faces.mapNotNull { f ->
            val l = f.leftEyeOpenProbability
            val r = f.rightEyeOpenProbability
            if (l != null && r != null) min(l, r) else null
        }
        val smiles = faces.mapNotNull { it.smilingProbability }
        val (sharpness, shakeRatio) = withContext(Dispatchers.Default) { sharpness(bitmap, boxes.focusBox()) }
        val result = PhotoAnalysis(
            faces = boxes,
            sharpness = sharpness,
            shakeRatio = shakeRatio,
            eyesOpen = eyes.minOrNull(),
            smile = if (smiles.isEmpty()) null else smiles.average().toFloat(),
        )
        results[photo.id] = result
        return result
    }

    /** 64-bit difference hash of a small thumbnail, used to find similar shots. */
    suspend fun dHash(photo: Photo): Long? {
        withContext(Dispatchers.IO) { hashes.get(photo) }?.let { return it }
        val thumb = BitmapLoader.thumbnail(context, photo.uri, 96) ?: return null
        return withContext(Dispatchers.Default) {
            val small = Bitmap.createScaledBitmap(thumb, 9, 8, true)
            var hash = 0L
            var bit = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    if (luma(small.getPixel(x, y)) > luma(small.getPixel(x + 1, y))) {
                        hash = hash or (1L shl bit)
                    }
                    bit++
                }
            }
            hashes.put(photo, hash)
            hash
        }
    }

    /**
     * Variance of the Laplacian (sharpness) and the ratio of horizontal to vertical gradient
     * energy (motion blur smears edges in one direction), on the face region if there is one.
     */
    private fun sharpness(src: Bitmap, region: FaceBox?): Pair<Float, Float> {
        var x = 0
        var y = 0
        var w = src.width
        var h = src.height
        if (region != null) {
            x = (region.left * src.width).toInt()
            y = (region.top * src.height).toInt()
            w = max(16, (region.width * src.width).toInt()).coerceAtMost(src.width - x)
            h = max(16, (region.height * src.height).toInt()).coerceAtMost(src.height - y)
            if (w < 3 || h < 3) {
                x = 0; y = 0; w = src.width; h = src.height
            }
        }
        val crop = Bitmap.createBitmap(src, x, y, w, h)
        val scale = min(1f, 400f / max(w, h))
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                crop,
                (w * scale).toInt().coerceAtLeast(3),
                (h * scale).toInt().coerceAtLeast(3),
                true,
            )
        } else {
            crop
        }
        val sw = small.width
        val sh = small.height
        val pixels = IntArray(sw * sh)
        small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        val gray = FloatArray(pixels.size) { luma(pixels[it]) }
        var sum = 0.0
        var sumSq = 0.0
        var gradX = 0.0
        var gradY = 0.0
        var n = 0
        for (yy in 1 until sh - 1) {
            for (xx in 1 until sw - 1) {
                val i = yy * sw + xx
                val lap = gray[i - 1] + gray[i + 1] + gray[i - sw] + gray[i + sw] - 4f * gray[i]
                sum += lap
                sumSq += lap * lap
                gradX += abs(gray[i + 1] - gray[i - 1])
                gradY += abs(gray[i + sw] - gray[i - sw])
                n++
            }
        }
        if (n == 0) return 0f to 1f
        val mean = sum / n
        val ratio = (max(gradX, gradY) / min(gradX, gradY).coerceAtLeast(1e-3)).toFloat()
        return (sumSq / n - mean * mean).toFloat() to ratio
    }

    private fun luma(c: Int): Float =
        0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)

    companion object {
        private const val TAG = "Analyzer"
    }
}
