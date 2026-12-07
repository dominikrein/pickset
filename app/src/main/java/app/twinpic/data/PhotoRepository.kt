package app.twinpic.data

import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.database.Cursor
import android.provider.MediaStore
import java.time.Instant
import java.time.ZoneId

/** Reads photos and albums from MediaStore and moves photos to the system trash. */
class PhotoRepository(private val context: Context) {

    private val resolver get() = context.contentResolver

    /** All albums (MediaStore buckets) with photos, largest first. */
    fun loadAlbums(): List<Album> {
        val projection = PHOTO_COLUMNS + arrayOf(
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        data class Acc(val name: String, val path: String, val cover: Photo, var count: Int)
        val buckets = LinkedHashMap<Long, Acc>()
        resolver.query(IMAGES_URI, projection, null, null, "${MediaStore.MediaColumns.DATE_TAKEN} DESC")?.use { c ->
            val iBucket = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)
            val iName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val iPath = c.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            while (c.moveToNext()) {
                val bucket = c.getLong(iBucket)
                val acc = buckets[bucket]
                if (acc != null) {
                    acc.count++
                } else {
                    val path = c.getString(iPath).orEmpty()
                    val name = c.getString(iName) ?: path.trimEnd('/').substringAfterLast('/').ifEmpty { "Fotos" }
                    buckets[bucket] = Acc(name, path, readPhoto(c), 1)
                }
            }
        }
        return buckets.map { (id, a) -> Album(id, a.name, a.path, a.count, a.cover) }.sortedByDescending { it.count }
    }

    /** Photos grouped by day; [albums] limits them to these buckets, null means all. */
    fun loadDays(albums: Set<Long>?): List<Day> {
        if (albums != null && albums.isEmpty()) return emptyList()
        val selection = albums?.let { "${MediaStore.MediaColumns.BUCKET_ID} IN (${it.joinToString(",")})" }
        val photos = mutableListOf<Photo>()
        resolver.query(IMAGES_URI, PHOTO_COLUMNS, selection, null, "${MediaStore.MediaColumns.DATE_TAKEN} DESC")
            ?.use { c -> while (c.moveToNext()) photos += readPhoto(c) }
        val zone = ZoneId.systemDefault()
        return photos
            .groupBy { Instant.ofEpochMilli(it.takenAt).atZone(zone).toLocalDate() }
            .map { (date, list) -> Day(date, list.sortedBy { it.takenAt }) }
            .sortedByDescending { it.date }
    }

    private fun readPhoto(c: Cursor): Photo {
        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
        var taken = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN))
        if (taken <= 0L) taken = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)) * 1000L
        return Photo(
            id = id,
            uri = ContentUris.withAppendedId(IMAGES_URI, id),
            takenAt = taken,
            mime = c.getString(c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)) ?: "image/jpeg",
            name = c.getString(c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)) ?: "$id.jpg",
            size = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)),
            modified = c.getLong(c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)),
        )
    }

    /** Ids of all photos on the device, regardless of the album choice. */
    fun allIds(): Set<Long> {
        val ids = HashSet<Long>()
        resolver.query(IMAGES_URI, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { c ->
            while (c.moveToNext()) ids += c.getLong(0)
        }
        return ids
    }

    /** System dialog that asks the user to move the photos to the trash (restorable for 30 days). */
    fun trashRequest(photos: List<Photo>): IntentSender =
        MediaStore.createTrashRequest(resolver, photos.map { it.uri }, true).intentSender

    companion object {
        val IMAGES_URI = MediaStore.Images.Media.EXTERNAL_CONTENT_URI!!
        private val PHOTO_COLUMNS = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
        )
    }
}
