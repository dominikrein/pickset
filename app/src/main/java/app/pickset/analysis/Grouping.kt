package app.pickset.analysis

import app.pickset.data.Photo

/** Max time between two shots of the same set. */
private const val MAX_GAP_MS = 120_000L

/** Max dHash bit distance between neighbouring shots of the same set. */
private const val MAX_HASH_DISTANCE = 24

/** Groups photos (sorted ascending by time) into sets of similar shots; singles form their own set. */
fun groupIntoSets(photos: List<Photo>, hashes: Map<Long, Long?>): List<List<Photo>> {
    val groups = mutableListOf<MutableList<Photo>>()
    for (photo in photos) {
        val previous = groups.lastOrNull()?.last()
        val similar = previous != null &&
            photo.takenAt - previous.takenAt <= MAX_GAP_MS &&
            hashDistance(hashes[photo.id], hashes[previous.id]) <= MAX_HASH_DISTANCE
        if (similar) groups.last().add(photo) else groups.add(mutableListOf(photo))
    }
    return groups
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
