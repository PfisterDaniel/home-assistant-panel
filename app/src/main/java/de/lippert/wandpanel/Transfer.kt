package de.lippert.wandpanel

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Import, Export und Sicherung auf USB-Stick oder Speicherkarte. Alles blockiert, nur im Hintergrund aufrufen. */
class Transfer(private val context: Context, private val prefs: Prefs) {
    private fun volume(): File = Library.external().firstOrNull() ?: throw IOException(L("Kein USB-Speicher angeschlossen", "No USB storage connected"))

    /** Apps duerfen auf USB-Speicher nicht schreiben, daher ueber Root. */
    private fun write(from: File, to: File) {
        val target = File("/mnt/media_rw/" + to.path.removePrefix("/storage/"))
        val q = Backlight::quote
        val out = Backlight.run("mkdir -p ${q(target.parent!!)} && cp ${q(from.path)} ${q(target.path + ".part")} && mv ${q(target.path + ".part")} ${q(target.path)} && sync && echo FERTIG", 600)
        if (out?.endsWith("FERTIG") != true) throw IOException(L("Schreiben auf den USB-Speicher fehlgeschlagen", "Writing to USB storage failed"))
    }

    private fun free(dir: File, name: String): File {
        var f = File(dir, name)
        var n = 2
        while (f.exists()) f = File(dir, "${name.substringBeforeLast('.')} (${n++}).${name.substringAfterLast('.')}")
        return f
    }

    fun import(): Int {
        val dir = File(prefs.folder).apply { mkdirs() }
        val have = Library.scan(dir).map { it.name to it.length() }.toSet()
        var n = 0
        for (f in Library.scan(volume(), 8)) {
            if (f.name to f.length() in have) continue
            if (dir.usableSpace < f.length() + RESERVE) throw IOException(L("Nicht genug Speicherplatz, $n Dateien importiert", "Not enough storage, $n files imported"))
            val t = free(dir, f.name)
            val part = File(dir, ".${t.name}.part")
            try { f.copyTo(part, true); part.setLastModified(f.lastModified()); if (!part.renameTo(t)) throw IOException(L("${f.name} nicht gespeichert", "${f.name} not saved")) }
            finally { part.delete() }
            n++
        }
        return n
    }

    fun export(): Int {
        val dir = File(volume(), "Panel")
        val meta = prefs.meta
        var n = 0
        for (f in Library.scan(File(prefs.folder)) + Library.scan(prefs.syncDir)) {
            val to = File(dir, f.name)
            if (to.exists() && to.length() == f.length()) continue
            write(f, if (to.exists() && !meta.has(f.nameWithoutExtension)) free(dir, f.name) else to)
            n++
        }
        return n
    }

    fun backup(): String {
        val v = volume()
        val zip = File(context.cacheDir, FILE)
        try {
            ZipOutputStream(zip.outputStream().buffered()).use { z ->
                z.setLevel(1)
                z.putNextEntry(ZipEntry("einstellungen.json")); z.write(prefs.export().toString(2).toByteArray()); z.closeEntry()
                val names = mutableSetOf<String>()
                for (f in Library.scan(File(prefs.folder))) {
                    if (!names.add(f.name)) continue
                    z.putNextEntry(ZipEntry("bilder/${f.name}")); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
                }
            }
            write(zip, File(v, FILE))
        } finally { zip.delete() }
        return FILE
    }

    /** Taegliche Sicherung. false, wenn sich seit der letzten nichts geaendert hat. */
    fun auto(): Boolean {
        val files = Library.scan(File(prefs.folder)).sortedBy { it.path }.joinToString { "${it.path}:${it.length()}:${it.lastModified()}" }
        val state = java.security.MessageDigest.getInstance("SHA-256").digest((prefs.export().toString() + files).toByteArray()).joinToString("") { "%02x".format(it) }
        val needed = state != prefs.backupState || !File(volume(), FILE).exists()
        if (needed) backup()
        prefs.local("sicherung_stand", state)
        prefs.local("sicherung", System.currentTimeMillis().toString())
        return needed
    }

    /** Vorhandene Bilder bleiben erhalten. */
    fun restore(): Int {
        val v = volume()
        val f = File(v, FILE).takeIf { it.exists() } ?: File(v, "wandpanel-sicherung.zip") // Name bis 3.9
        if (!f.exists()) throw IOException(L("Keine Sicherung ($FILE) auf dem USB-Speicher gefunden", "No backup ($FILE) found on the USB storage"))
        var n = 0
        ZipFile(f).use { z ->
            val o = z.getEntry("einstellungen.json")?.let { e -> JSONObject(z.getInputStream(e).bufferedReader().use { it.readText() }) }
                ?: throw IOException(L("Sicherung ist beschädigt", "The backup is damaged"))
            prefs.import(o)
            val dir = File(prefs.folder).apply { mkdirs() }
            for (e in z.entries()) {
                if (e.isDirectory || !e.name.startsWith("bilder/")) continue
                val t = File(dir, File(e.name).name) // nur der Dateiname, nie ein Pfad aus dem Archiv
                if (t.exists()) continue
                z.getInputStream(e).use { i -> t.outputStream().use { i.copyTo(it) } }
                n++
            }
        }
        return n
    }

    private companion object {
        const val FILE = "panel-sicherung.zip"
        const val RESERVE = 200L shl 20
    }
}
