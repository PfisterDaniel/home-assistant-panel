package de.lippert.wandpanel

import android.graphics.BitmapFactory
import android.media.ExifInterface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/** Bilder und Videos auf dem Rahmen und auf angesteckten Speichern. */
object Library {
    private val PHOTOS = setOf("jpg", "jpeg", "png", "webp")
    private val VIDEOS = setOf("mp4", "m4v", "mov", "3gp", "mkv", "webm")

    fun isVideo(f: File) = f.extension.lowercase() in VIDEOS

    fun scan(dir: File, depth: Int = 4): List<File> = dir.walkTopDown().maxDepth(depth)
        .onEnter { !it.name.startsWith(".") && it.name != "Android" }
        .filter { it.isFile && !it.name.startsWith(".") && it.extension.lowercase().let { e -> e in PHOTOS || e in VIDEOS } }
        .toList()

    fun files(prefs: Prefs): List<File> = scan(File(prefs.folder)) + scan(prefs.syncDir) +
        if (prefs.flag("external")) external().flatMap { scan(it, 6) } else emptyList()

    /** Fuer die Diashow: nicht ausgeblendet und im gewaehlten Album. */
    fun shown(prefs: Prefs): List<File> {
        val album = prefs.text("album"); val hidden = prefs.hidden; val edits = prefs.albums; val meta = prefs.meta
        return files(prefs).filter { it.path !in hidden && (album.isEmpty() || album in prefs.albums(it, edits, meta)) }
    }

    /** by: "added", "taken" oder "name". */
    fun sort(files: List<File>, prefs: Prefs, by: String, newest: Boolean): List<File> {
        if (by == "name") return files.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        val meta = prefs.meta
        val sorted = files.map { f ->
            val m = meta.optJSONObject(f.nameWithoutExtension)
            f to if (by == "taken") m?.optLong("taken")?.takeIf { it > 0 } ?: taken(f) else m?.optLong("added") ?: (f.lastModified() / 1000)
        }.sortedBy { it.second }.map { it.first }
        return if (newest) sorted.reversed() else sorted
    }

    /** Angesteckte USB-Sticks und Speicherkarten. */
    fun external(): List<File> = File("/storage").listFiles().orEmpty()
        .filter { it.isDirectory && it.name != "emulated" && it.name != "self" }

    private fun exif(f: File) = try { ExifInterface(f.path) } catch (e: Exception) { null }

    fun rotation(f: File): Float = when (exif(f)?.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
        3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f
    }

    fun portrait(f: File, turn: Int = 0): Boolean {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        return if ((rotation(f) + turn) % 180f == 0f) o.outHeight > o.outWidth else o.outWidth > o.outHeight
    }

    fun taken(f: File): Long = try {
        exif(f)?.let { it.getAttribute("DateTimeOriginal") ?: it.getAttribute(ExifInterface.TAG_DATETIME) }
            ?.let { SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(it)!!.time / 1000 }
    } catch (e: Exception) { null } ?: (f.lastModified() / 1000)
}
