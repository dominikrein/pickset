package app.twinpic.data

import android.content.Context
import android.util.Log
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Perceptual hashes of photos, kept on disk so the day list does not hash the whole gallery
 * again on every start. An entry is reused only while the photo's modification time matches,
 * so edited photos are hashed again.
 */
class HashCache(context: Context) {

    private class Entry(val modified: Long, val hash: Long)

    private val file = File(context.filesDir, "hashes.bin")
    private val entries = ConcurrentHashMap<Long, Entry>()
    private val lock = Any()
    @Volatile private var loaded = false
    @Volatile private var dirty = false

    /** Reads the file once; call from a background thread. */
    private fun ensureLoaded() {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            try {
                if (file.exists()) {
                    DataInputStream(file.inputStream().buffered()).use { input ->
                        if (input.readInt() == VERSION) {
                            repeat(input.readInt()) {
                                val id = input.readLong()
                                entries[id] = Entry(input.readLong(), input.readLong())
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                Log.w(TAG, "Hash cache unreadable, starting empty", e)
                entries.clear()
            }
            loaded = true
        }
    }

    fun get(photo: Photo): Long? {
        ensureLoaded()
        return entries[photo.id]?.takeIf { it.modified == photo.modified }?.hash
    }

    fun put(photo: Photo, hash: Long) {
        ensureLoaded()
        entries[photo.id] = Entry(photo.modified, hash)
        dirty = true
    }

    /** Drops hashes of photos that no longer exist. */
    fun retainOnly(ids: Set<Long>) {
        ensureLoaded()
        if (entries.keys.retainAll(ids)) dirty = true
    }

    /** Writes the cache if it changed; call from a background thread. */
    fun save() {
        if (!dirty) return
        synchronized(lock) {
            dirty = false
            val tmp = File(file.parentFile, file.name + ".tmp")
            try {
                DataOutputStream(tmp.outputStream().buffered()).use { out ->
                    val snapshot = entries.entries.toList()
                    out.writeInt(VERSION)
                    out.writeInt(snapshot.size)
                    for ((id, e) in snapshot) {
                        out.writeLong(id)
                        out.writeLong(e.modified)
                        out.writeLong(e.hash)
                    }
                }
                tmp.renameTo(file)
            } catch (e: IOException) {
                Log.w(TAG, "Could not save hash cache", e)
                dirty = true
            }
        }
    }

    private companion object {
        const val VERSION = 1
        const val TAG = "HashCache"
    }
}
