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

data class Day(val date: LocalDate, val photos: List<Photo>)

enum class Decision { PICK, REJECT }
