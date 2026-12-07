package app.twinpic.analysis

import app.twinpic.R
import androidx.annotation.StringRes
import app.twinpic.data.Photo

/** Max time between two shots of the same set. */
private const val MAX_GAP_MS = 120_000L

/** Max dHash bit distance between neighbouring shots of the same set. */
private const val MAX_HASH_DISTANCE = 24

/** Upper bound so long series (e.g. a photo every minute at an event) do not chain into one huge set. */
private const val MAX_SET_SIZE = 24

/** Groups photos (sorted ascending by time) into sets of similar shots; single photos are left out (nothing to compare). */
fun groupIntoSets(photos: List<Photo>, hashes: Map<Long, Long?>): List<List<Photo>> {
    val groups = mutableListOf<MutableList<Photo>>()
    for (photo in photos) {
        val group = groups.lastOrNull()
        val previous = group?.last()
        // Compare with the previous and the first shot, so a slowly drifting scene starts a new set.
        val similar = previous != null &&
            group.size < MAX_SET_SIZE &&
            photo.takenAt - previous.takenAt <= MAX_GAP_MS &&
            hashDistance(hashes[photo.id], hashes[previous.id]) <= MAX_HASH_DISTANCE &&
            hashDistance(hashes[photo.id], hashes[group.first().id]) <= MAX_HASH_DISTANCE * 3 / 2
        if (similar) groups.last().add(photo) else groups.add(mutableListOf(photo))
    }
    return groups.filter { it.size > 1 }
}

private fun hashDistance(a: Long?, b: Long?): Int =
    if (a == null || b == null) 0 else java.lang.Long.bitCount(a xor b)

/** Suggests the best photo: sharp, eyes open, smiling. */
fun pickBest(items: List<Pair<Long, PhotoAnalysis>>): Long? {
    if (items.isEmpty()) return null
    val maxSharpness = items.maxOf { it.second.sharpness }.takeIf { it > 0f } ?: 1f
    return items.maxByOrNull { (_, a) ->
        0.45f * (a.sharpness / maxSharpness) +
            0.35f * (a.eyesOpen ?: 0.5f) +
            0.20f * (a.smile ?: 0.5f)
    }?.first
}

/** Quality problems shown as warning icons on a photo tile; the label is the content description. */
enum class Warning(@StringRes val label: Int) {
    BLURRY(R.string.warning_blurry),
    SHAKY(R.string.warning_shaky),
    EYES_CLOSED(R.string.warning_eyes_closed),
}

// Laplacian variance (on a ~400 px crop) below this is blurry regardless of the set.
private const val BLUR_ABSOLUTE = 30f

// Much softer than the sharpest photo of the same set.
private const val BLUR_RELATIVE = 0.4f

private const val SHAKE_RATIO = 1.6f
private const val EYES_CLOSED = 0.3f

/** Warnings for one photo; [maxSharpness] is the sharpest photo of its set. */
fun warningsFor(a: PhotoAnalysis, maxSharpness: Float): List<Warning> = buildList {
    val blurry = a.sharpness < BLUR_ABSOLUTE ||
        (maxSharpness > 0f && a.sharpness / maxSharpness < BLUR_RELATIVE)
    if (blurry) add(if (a.shakeRatio >= SHAKE_RATIO) Warning.SHAKY else Warning.BLURRY)
    if (a.eyesOpen != null && a.eyesOpen < EYES_CLOSED) add(Warning.EYES_CLOSED)
}
