package app.twinpic.data

import android.net.Uri
import java.time.LocalDate

data class Photo(
    val id: Long,
    val uri: Uri,
    val takenAt: Long,
    val mime: String,
    val name: String,
    /** File size in bytes, for the freed storage statistics. */
    val size: Long = 0L,
    /** Last modification (seconds), so cached hashes of edited photos are recomputed. */
    val modified: Long = 0L,
)

/** A MediaStore bucket (folder) with its photo count and newest photo as cover. */
data class Album(val id: Long, val name: String, val path: String, val count: Int, val cover: Photo)

data class Day(val date: LocalDate, val photos: List<Photo>)

enum class Decision { PICK, REJECT }
