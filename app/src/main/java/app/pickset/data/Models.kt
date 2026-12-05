package app.pickset.data

import android.net.Uri
import java.time.LocalDate

data class Photo(
    val id: Long,
    val uri: Uri,
    val takenAt: Long,
    val mime: String,
    val name: String,
)

/** A MediaStore bucket (folder) with its photo count and newest photo as cover. */
data class Album(val id: Long, val name: String, val path: String, val count: Int, val cover: Photo)

data class Day(val date: LocalDate, val photos: List<Photo>)

enum class Decision { PICK, REJECT }
