package app.pickset.data

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.time.Instant
import java.time.ZoneId

/** Reads photos from MediaStore and writes copies into the app album. */
class PhotoRepository(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun loadDays(): List<Day> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DISPLAY_NAME,
        )
        // Skip our own exported copies so they are not reviewed again.
        val selection = "(${MediaStore.MediaColumns.RELATIVE_PATH} IS NULL OR " +
            "${MediaStore.MediaColumns.RELATIVE_PATH} NOT LIKE ?)"
        val args = arrayOf("$ALBUM_PATH%")
        val photos = mutableListOf<Photo>()
        resolver.query(
            IMAGES_URI, projection, selection, args,
            "${MediaStore.MediaColumns.DATE_TAKEN} DESC",
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val iTaken = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val iMime = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val iName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                var taken = c.getLong(iTaken)
                if (taken <= 0L) taken = c.getLong(iAdded) * 1000L
                photos += Photo(
                    id = id,
                    uri = ContentUris.withAppendedId(IMAGES_URI, id),
                    takenAt = taken,
                    mime = c.getString(iMime) ?: "image/jpeg",
                    name = c.getString(iName) ?: "$id.jpg",
                )
            }
        }
        val zone = ZoneId.systemDefault()
        return photos
            .groupBy { Instant.ofEpochMilli(it.takenAt).atZone(zone).toLocalDate() }
            .map { (date, list) -> Day(date, list.sortedBy { it.takenAt }) }
            .sortedByDescending { it.date }
    }

    /** Copies photos into Pictures/Pickset and returns the ids that were copied. */
    suspend fun copyToAlbum(photos: List<Photo>): List<Long> = withContext(Dispatchers.IO) {
        val copied = mutableListOf<Long>()
        for (photo in photos) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, photo.name)
                put(MediaStore.MediaColumns.MIME_TYPE, photo.mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, ALBUM_PATH)
                put(MediaStore.MediaColumns.DATE_TAKEN, photo.takenAt)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val target = resolver.insert(IMAGES_URI, values) ?: continue
            try {
                openOriginal(photo).use { input ->
                    resolver.openOutputStream(target).use { output ->
                        requireNotNull(input).copyTo(requireNotNull(output))
                    }
                }
                resolver.update(
                    target,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null, null,
                )
                copied += photo.id
            } catch (e: Exception) {
                Log.w(TAG, "Copy failed for ${photo.id}", e)
                resolver.delete(target, null, null)
            }
        }
        copied
    }

    /** Original bytes incl. GPS data if ACCESS_MEDIA_LOCATION is granted, else the redacted stream. */
    private fun openOriginal(photo: Photo): InputStream? {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            try {
                return resolver.openInputStream(MediaStore.setRequireOriginal(photo.uri))
            } catch (e: Exception) {
                Log.w(TAG, "Original not available for ${photo.id}", e)
            }
        }
        return resolver.openInputStream(photo.uri)
    }

    /** System dialog that asks the user to confirm deletion. */
    fun deleteRequest(photos: List<Photo>): IntentSender =
        MediaStore.createDeleteRequest(resolver, photos.map { it.uri }).intentSender

    companion object {
        const val ALBUM_PATH = "Pictures/Pickset/"
        private const val TAG = "PhotoRepository"
        val IMAGES_URI = MediaStore.Images.Media.EXTERNAL_CONTENT_URI!!
    }
}
