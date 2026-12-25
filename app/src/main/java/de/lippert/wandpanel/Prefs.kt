package de.lippert.wandpanel

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.TimeZone

/** Weiterer Schlafplan neben dem ersten. */
data class Plan(val on: Boolean, val from: Int, val to: Int, val days: Int)

class Prefs(context: Context) {
    val syncDir = File(context.filesDir, "homeassistant")
    private val metaFile = File(context.filesDir, "bilder.json")
    private val viewFile = File(context.filesDir, "ansichten.json")
    private val albumFile = File(context.filesDir, "alben.json")
    private val p = context.getSharedPreferences("panel", Context.MODE_PRIVATE)

    // Mit Home Assistant abgeglichen (siehe SHARED)
    val name get() = text("name")
    val place get() = text("place")
    val url get() = text("url")
    val slideSeconds get() = num("slide")
    val idleSeconds get() = num("idle")
    val standbyOn get() = flag("standby")
    val from get() = num("from")
    val to get() = num("to")
    val days get() = num("days")
    val more: List<Plan> get() = plans(text("more"))

    // Nur auf diesem Rahmen
    val folder: String get() = p.getString("folder", null) ?: standardFolder()

    /** Hiess bis 3.9 „Wandpanel“ und wird einmalig umbenannt, die Bilder bleiben. */
    private fun standardFolder(): String {
        val dir = java.io.File("/sdcard/Pictures/Panel")
        val old = java.io.File("/sdcard/Pictures/Wandpanel")
        return if (!dir.exists() && old.exists() && !old.renameTo(dir)) old.path else dir.path
    }
    val zone: String get() = p.getString("zone", null) ?: "Europe/Berlin"
    /** Neu oder zurueckgesetzt: noch nicht durch den Assistenten gegangen und nicht gekoppelt. */
    val needsSetup: Boolean get() = token == null && !p.getBoolean("eingerichtet", false)
    /** Offener Schritt des Einrichtungsassistenten, uebersteht Stromausfall und Ausfluege in die Android-Einstellungen. */
    val setupStep: Int get() = p.getInt("schritt", 0)
    val hidden: Set<String> get() = p.getStringSet("hidden", null) ?: emptySet()

    fun flag(key: String) = p.getBoolean(key, DEFAULTS[key] as Boolean)
    fun num(key: String) = p.getInt(key, DEFAULTS[key] as Int)
    fun text(key: String): String = p.getString(key, null) ?: DEFAULTS[key] as String

    /** Zuletzt am Rahmen quittierter Alarm, bis Home Assistant davon weiss. */
    val alarmDone: String get() = p.getString("alarm_done", "")!!

    /** Zugang zur Home-Assistant-Integration, entsteht beim Koppeln. */
    val hasServer: Boolean get() = p.contains("server") || token != null
    val token: String? get() = p.getString("token", null)

    /** Home Assistant, mit dem gekoppelt wurde. Unabhaengig von der Dashboard-Adresse. */
    val api: String? get() = p.getString("api", null)

    /** Home Assistant, mit dem dieser Rahmen gekoppelt ist oder werden soll. */
    val server: String get() = p.getString("server", null) ?: api ?: Sync.origin(url)

    /** Das Panel weist Home Assistant zu. Ohne Pfad ist noch keins zugewiesen. */
    val hasPanel: Boolean get() = Kiosk.base(android.net.Uri.parse(url).encodedPath) != "/"
    val panelTitle: String get() = p.getString("panel", null) ?: ""
    /** Name des Panels laut Home Assistant, sonst der Pfad. */
    val panel: String get() = if (!hasPanel) L("Noch keins zugewiesen", "None assigned yet") else panelTitle.ifEmpty { Kiosk.base(android.net.Uri.parse(url).encodedPath).drop(1) }

    /** Neue Adresse von Home Assistant. Bei bestehender Kopplung gilt sie erst mit dem naechsten Koppeln. */
    fun connect(base: String) {
        local("server", base)
        if (token == null) follow(base)
    }

    private fun follow(base: String) { if (Sync.origin(url) != base) set("url", "$base/") }

    /** Angaben aus Home Assistant zu Bildern: id -> {caption, added, taken}. */
    var meta: JSONObject
        get() = try { JSONObject(metaFile.readText()) } catch (e: Exception) { JSONObject() }
        set(v) = metaFile.writeText(v.toString())

    /** Am Rahmen angepasste Bilder: Pfad -> Ansicht, bei Bildern aus Home Assistant id -> Ansicht bis zur Uebernahme dort. */
    val views: JSONObject get() = try { JSONObject(viewFile.readText()) } catch (e: Exception) { JSONObject() }

    /** Am Rahmen gewaehlte Alben: Pfad -> Namen, bei Bildern aus Home Assistant id -> Namen bis zur Uebernahme dort. */
    val albums: JSONObject get() = try { JSONObject(albumFile.readText()) } catch (e: Exception) { JSONObject() }

    private fun edit(file: File = viewFile, change: (JSONObject) -> Unit) = synchronized(LOCK) {
        val o = if (file == viewFile) views else albums
        change(o)
        val part = File(file.path + ".part")
        part.writeText(o.toString())
        if (!part.renameTo(file)) throw java.io.IOException("Ansicht nicht gespeichert")
    }

    private fun synced(f: File) = f.path.startsWith(syncDir.path + "/")

    fun look(f: File, views: JSONObject = this.views, meta: JSONObject = this.meta): Look =
        if (synced(f)) Look.of(views.optJSONObject(f.nameWithoutExtension) ?: meta.optJSONObject(f.nameWithoutExtension)?.optJSONObject("view"))
        else Look.of(views.optJSONObject(f.path))

    fun setLook(f: File, look: Look) = edit {
        if (synced(f)) it.put(f.nameWithoutExtension, look.json())
        else if (look == Look()) it.remove(f.path) else it.put(f.path, look.json())
    }

    fun albums(f: File, edits: JSONObject = this.albums, meta: JSONObject = this.meta): List<String> {
        val a = if (synced(f)) edits.optJSONArray(f.nameWithoutExtension) ?: meta.optJSONObject(f.nameWithoutExtension)?.optJSONArray("albums") else edits.optJSONArray(f.path)
        return if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }
    }

    fun setAlbums(f: File, names: List<String>) = edit(albumFile) {
        val a = JSONArray(names.distinct())
        if (synced(f)) it.put(f.nameWithoutExtension, a) else if (names.isEmpty()) it.remove(f.path) else it.put(f.path, a)
    }

    /** Zuordnungen, die Home Assistant noch nicht kennt. */
    fun openAlbums(): JSONObject = albums.also { o -> o.keys().asSequence().filter { it.startsWith("/") }.toList().forEach(o::remove) }

    fun albumsSent(sent: JSONObject) {
        if (sent.length() > 0) edit(albumFile) { o -> for (k in sent.keys()) if (o.opt(k)?.toString() == sent.get(k).toString()) o.remove(k) }
    }

    /** Alben mit Fotos, die nur auf dem Rahmen liegen. */
    fun ownAlbums(): List<String> {
        val o = albums
        return o.keys().asSequence().filter { it.startsWith("/") && File(it).exists() }
            .flatMap { k -> o.getJSONArray(k).let { a -> (0 until a.length()).map { a.getString(it) } }.asSequence() }.distinct().toList()
    }

    /** Ansichten, die Home Assistant noch nicht kennt. */
    fun openViews(): JSONObject = views.also { o -> o.keys().asSequence().filter { it.startsWith("/") }.toList().forEach(o::remove) }

    /** Home Assistant hat sie erhalten. Inzwischen erneut geaenderte bleiben offen. */
    fun viewsSent(sent: JSONObject) {
        if (sent.length() > 0) edit { o -> for (k in sent.keys()) if (o.opt(k)?.toString() == sent.get(k).toString()) o.remove(k) }
    }

    /** Letztes Wetter aus Home Assistant und die waehlbaren Orte. */
    var weather: String
        get() = p.getString("wetter", null) ?: "{}"
        set(v) = p.edit().putString("wetter", v).apply()

    fun sleeping(): Boolean {
        if (!standbyOn) return false
        val c = Calendar.getInstance(TimeZone.getTimeZone(zone))
        val day = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val now = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        return Standby.active(day, now, from, to, days) ||
            more.any { it.on && Standby.active(day, now, it.from, it.to, it.days) }
    }

    /** Einstellungen per Intent, z. B. "am start ... --es url http://... --es von 22:00 --ez standby true". */
    fun apply(i: Intent) {
        i.getStringExtra("ordner")?.takeIf { it.startsWith("/") }?.let { local("folder", it) }
        val o = JSONObject()
        i.getStringExtra("name")?.let { o.put("name", it) }
        i.getStringExtra("url")?.let { o.put("url", it) }
        i.getStringExtra("von")?.let(Standby::parse)?.let { o.put("from", it) }
        i.getStringExtra("bis")?.let(Standby::parse)?.let { o.put("to", it) }
        if (i.hasExtra("standby")) o.put("standby", i.getBooleanExtra("standby", standbyOn))
        if (i.hasExtra("bildwechsel")) o.put("slide", i.getIntExtra("bildwechsel", slideSeconds))
        if (i.hasExtra("rueckkehr")) o.put("idle", i.getIntExtra("rueckkehr", idleSeconds))
        set(o)
    }

    /** Am Rahmen geaendert. Sofort auf den Speicher, der Rahmen kann jederzeit stromlos werden. */
    fun set(values: JSONObject): Unit = synchronized(LOCK) {
        val before = settings().toString()
        val e = p.edit()
        put(e, values)
        e.commit()
        if (settings().toString() != before) p.edit().putInt("edits", edits + 1).commit()
    }

    fun set(key: String, value: Any) = set(JSONObject().put(key, value))

    /** true nur beim ersten Aufruf. */
    fun once(key: String): Boolean = !p.getBoolean(key, false).also { p.edit().putBoolean(key, true).commit() }

    /** Zeitpunkt (Millisekunden) und Inhalt der letzten automatischen Sicherung. */
    val backupAt: Long get() = p.getString("sicherung", null)?.toLongOrNull() ?: 0
    val backupState: String get() = p.getString("sicherung_stand", null) ?: ""

    /** Was das Panel laut Home Assistant nicht braucht: {"key":…,"skip":[Pfade]} */
    /** Panels dieses Rahmens als [{path, title}], zwischen ihnen wechselt man durch Wischen. */
    val pages: String get() = p.getString("seiten", null) ?: "[]"
    val lean: String get() = p.getString("schnell", null) ?: ""

    /** Gespeicherte Sitzung des Dashboards beim naechsten Laden verwerfen. */
    var forgetLogin: Boolean
        get() = p.getBoolean("login_weg", false)
        set(v) = local("login_weg", v)

    /** Nur auf diesem Rahmen gueltige Werte. */
    fun local(key: String, value: Any) {
        val e = p.edit()
        when (value) {
            is Boolean -> e.putBoolean(key, value)
            is Int -> e.putInt(key, value)
            is Set<*> -> e.putStringSet(key, value.map { it.toString() }.toSet())
            else -> e.putString(key, value.toString())
        }
        e.commit()
    }

    /** Einstellungen, die auch in Home Assistant gepflegt werden. Ohne Namen gilt der aus Home Assistant. */
    fun settings(): JSONObject {
        val o = JSONObject()
        for (k in SHARED) when (val d = DEFAULTS[k]) {
            is Boolean -> o.put(k, flag(k))
            is Int -> o.put(k, num(k))
            else -> if (k == "more") o.put(k, JSONArray(text(k))) else if (k != "name" || text(k) != d) o.put(k, text(k))
        }
        return o
    }

    /** Zaehlt Aenderungen am Rahmen. Abweichung von acked: Home Assistant kennt sie noch nicht. */
    val edits: Int get() = p.getInt("edits", 0)
    val dirty: Boolean get() = edits != p.getInt("acked", 0)
    val rev: Int get() = p.getInt("rev", -1)

    /** Antwort uebernehmen, ausser am Rahmen wurde seit der Anfrage etwas geaendert. true = neue Werte. */
    fun accept(newRev: Int, values: JSONObject, sentEdits: Int): Boolean = synchronized(LOCK) {
        if (edits != sentEdits) return@synchronized false
        val before = settings().toString()
        val e = p.edit()
        put(e, values)
        e.putInt("rev", newRev).putInt("acked", sentEdits).commit()
        settings().toString() != before
    }

    /** Frueher gekoppelte Rahmen: Adresse festhalten, damit eine neue Dashboard-Adresse die Verbindung nicht trennt. */
    fun keepApi() { if (token != null && api == null) try { local("api", Sync.origin(url)) } catch (e: Exception) { } }

    fun paired(token: String, api: String) {
        p.edit().putString("token", token).putString("api", api).putInt("rev", -1).commit()
        follow(api)
    }

    /** Alles fuer eine Sicherung, ohne Zugaenge. */
    fun export(): JSONObject = settings().also { o ->
        for ((k, v) in p.all) if (k !in PRIVATE && k !in SHARED) o.put("local_$k", if (v is Set<*>) JSONArray(v) else v)
        for ((name, all) in listOf("ansichten" to views, "alben" to albums))
            o.put(name, JSONObject().also { own -> for (k in all.keys()) if (k.startsWith("/")) own.put(k, all.get(k)) })
    }

    fun import(o: JSONObject) {
        for (k in o.keys()) if (k.startsWith("local_") && k.removePrefix("local_") !in PRIVATE) {
            val v = o.get(k)
            local(k.removePrefix("local_"), if (v is JSONArray) (0 until v.length()).map { v.getString(it) }.toSet() else v)
        }
        for ((name, file) in listOf("ansichten" to viewFile, "alben" to albumFile))
            o.optJSONObject(name)?.let { own -> edit(file) { for (k in own.keys()) if (k.startsWith("/")) it.put(k, own.get(k)) } }
        set(o)
    }

    fun reset() {
        p.edit().clear().commit()
        metaFile.delete()
        viewFile.delete()
        albumFile.delete()
        syncDir.deleteRecursively()
    }

    private fun put(e: SharedPreferences.Editor, o: JSONObject) {
        for (k in SHARED) {
            if (!o.has(k)) continue
            when (val d = DEFAULTS[k]) {
                is Boolean -> e.putBoolean(k, o.optBoolean(k, d))
                is Int -> { val r = RANGES.getValue(k); e.putInt(k, o.optInt(k, d).coerceIn(r.first, r.last)) }
                else -> {
                    val v = o.optString(k).trim()
                    val ok = when (k) {
                        "url" -> isWeb(v)
                        "name" -> v.isNotEmpty()
                        "more" -> try { JSONArray(v); true } catch (x: Exception) { false }
                        in CHOICES -> v in CHOICES.getValue(k)
                        else -> true
                    }
                    if (ok) e.putString(k, if (k == "more") v else v.take(255))
                }
            }
        }
    }

    companion object {
        /** Nur Protokoll, Rechner und Port einer eingetippten Adresse, null wenn ungueltig. */
        fun host(text: String): String? = if (isWeb(text)) try { Sync.origin(text.trim()) } catch (e: Exception) { null } else null

        fun isWeb(url: String) = Regex("https?://[^/\\s]+.*", RegexOption.IGNORE_CASE).matches(url.trim())

        fun plans(json: String): List<Plan> = try {
            val a = JSONArray(json)
            (0 until a.length()).map { a.getJSONObject(it) }.map {
                Plan(it.optBoolean("on", true), it.optInt("from").coerceIn(0, 1439), it.optInt("to").coerceIn(0, 1439),
                    it.optInt("days", Standby.ALL_DAYS) and Standby.ALL_DAYS)
            }
        } catch (e: Exception) { emptyList() }

        fun json(plans: List<Plan>): String = JSONArray(plans.map {
            JSONObject().put("on", it.on).put("from", it.from).put("to", it.to).put("days", it.days)
        }).toString()

        /** Reihenfolge und Namen wie in der Integration (store.py). */
        val DEFAULTS: Map<String, Any> = linkedMapOf(
            "name" to "", "place" to "", "url" to "http://homeassistant.local:8123/",
            "slide" to 20, "idle" to 60,
            "standby" to true, "from" to 22 * 60, "to" to 6 * 60, "days" to Standby.ALL_DAYS, "more" to "[]",
            "brightness" to 70, "fill" to false, "background" to "blur", "order" to "random", "newest" to true,
            "caption" to true, "sender" to true, "clock" to false, "weather" to false, "weather_entity" to "", "unit" to "C",
            "collage" to false, "collage_max" to 3,
            "volume" to 50, "video" to "once", "autoplay" to true, "automute" to false,
            "album" to "", "faces" to true, "theme" to "dark",
            // ab hier nur auf dem Rahmen
            "h24" to true, "monday" to true, "external" to false, "kiosk" to true, "autobackup" to false,
            "notify" to true, "notify_volume" to 50, "n_storage" to true, "n_backup" to true, "n_network" to true,
            "n_photos" to true, "n_transfer" to true, "n_time" to true,
        )
        val SHARED = DEFAULTS.keys.takeWhile { it != "h24" }
        val RANGES = mapOf(
            "slide" to 3..86400, "idle" to 5..3600, "from" to 0..1439, "to" to 0..1439, "days" to 0..127,
            "brightness" to 1..100, "collage_max" to 2..4, "volume" to 0..100,
        )
        val CHOICES = mapOf(
            "background" to listOf("blur", "black", "gradient"), "theme" to listOf("dark", "light"), "order" to listOf("random", "added", "taken"),
            "unit" to listOf("C", "F"), "video" to listOf("loop", "once", "next"),
        )
        private val LOCK = Any()
        private val PRIVATE = setOf("token", "api", "server", "panel", "seiten", "rev", "acked", "edits", "wetter", "schritt", "sicherung", "sicherung_stand", "login_neu", "login_kopplung", "login_weg", "schnell")
    }
}
