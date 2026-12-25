package de.lippert.wandpanel

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Gleicht Bilder und Einstellungen mit Home Assistant ab. Bilder bleiben auch ohne Netz auf dem Rahmen.
 * Laeuft einmal je Prozess und dauerhaft, egal welche Seite gerade offen ist.
 */
class Sync private constructor(private val context: Context) {
    private val prefs = Prefs(context)
    /** Fuer die Diashow: neue Bilder, -1 = nur Wetter. */
    var images: (added: Int) -> Unit = {}
    var settings: () -> Unit = {}
    /** Offene Einstellungsseite, soll geaenderte Werte zeigen. */
    var page: () -> Unit = {}
    private val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
    private val dir = prefs.syncDir
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val status = Status(context.applicationContext)
    @Volatile private var stamp: String? = null
    private var running = false
    private val tick = object : Runnable {
        override fun run() {
            worker.execute { if (prefs.token != null) sync() }
            ui.removeCallbacks(this)
            ui.postDelayed(this, 15_000)
        }
    }

    init { prefs.keepApi() }

    fun start() { if (!running) { running = true; ui.post(tick); Thread(::listen, L("Neuigkeiten", "News")).start() } }

    /** Haelt eine Anfrage offen, die Home Assistant bei einer Aenderung sofort beantwortet. */
    private fun listen() {
        while (true) {
            val pause = try {
                val known = stamp
                val token = prefs.token
                if (known == null || token == null) 5_000L
                else {
                    val c = open(api(), "frame/wait", token)
                    c.readTimeout = 40_000
                    send(c, JSONObject().put("stamp", known))
                    if (c.responseCode != 200) 60_000L // aeltere Integration oder nicht mehr gekoppelt
                    else if (!JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optBoolean("changed")) 500L
                    else {
                        worker.submit { sync() }.get()
                        if (stamp == known) 5_000L else 0L
                    }
                }
            } catch (e: Exception) { 15_000L } // Home Assistant startet neu, der Abgleich meldet es
            if (pause > 0) Thread.sleep(pause)
        }
    }

    fun pair(code: String, done: (String) -> Unit) = worker.execute {
        val message = try {
            val base = prefs.server
            // Das bisherige Token nur an dasselbe Home Assistant geben, dort bleibt es derselbe Rahmen
            val c = open(base, "frame/pair", prefs.token?.takeIf { base == api() })
            send(c, JSONObject().put("code", code.trim()))
            when (c.responseCode) {
                200 -> {
                    prefs.paired(JSONObject(c.inputStream.bufferedReader().use { it.readText() }).getString("token"), base)
                    sync()
                    L("Mit Home Assistant gekoppelt", "Paired with Home Assistant")
                }
                403 -> L("Kopplungscode falsch oder abgelaufen", "Pairing code wrong or expired")
                404 -> L("Integration in Home Assistant nicht gefunden", "Integration not found in Home Assistant")
                else -> L("Kopplung fehlgeschlagen (HTTP ${c.responseCode})", "Pairing failed (HTTP ${c.responseCode})")
            }
        } catch (e: Exception) {
            Log.w("Wandpanel", "Kopplung fehlgeschlagen", e)
            L("Home Assistant nicht erreichbar", "Home Assistant not reachable")
        }
        Log.i("Wandpanel", message)
        ui.post { done(message) }
    }

    /** Kurz gueltiger Link fuer Gaeste mit QR-Code. null, wenn Home Assistant keinen liefert. */
    fun guest(done: (JSONObject?) -> Unit) = worker.execute {
        val answer = try {
            val c = open(api(), "frame/guest", prefs.token ?: throw IOException("nicht gekoppelt"))
            send(c, JSONObject())
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            JSONObject(c.inputStream.bufferedReader().use { it.readText() }).also { it.getJSONArray("qr") }
        } catch (e: Exception) { Log.w("Wandpanel", "QR-Code", e); null }
        ui.post { done(answer) }
    }

    /** Am Rahmen quittiert. Ohne Verbindung geht es beim naechsten Abgleich hinaus. */
    fun acknowledge(id: String) {
        prefs.local("alarm_done", id)
        Alarm.update(context, null)
        worker.execute { sync() }
    }

    @Volatile private var updating: String? = null
    @Volatile private var updateError: JSONObject? = null

    /** Neue Fassung dieser App aus Home Assistant. Gelingt es, beendet Android die App und startet sie neu. */
    private fun update(u: JSONObject, base: String, token: String) {
        val error = try {
            Log.i("Wandpanel", "Update auf ${u.getString("version")}")
            val apk = File(context.cacheDir, "update.apk")
            val c = open(base, "frame/update", token)
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            c.inputStream.use { s -> apk.outputStream().use { s.copyTo(it) } }
            Update.install(context, apk, u.getString("sha256"))
        } catch (e: Exception) {
            Log.w("Wandpanel", "Update", e)
            L("Update nicht geladen: ${e.message}", "Update not downloaded: ${e.message}")
        }
        updateError = error?.let { JSONObject().put("id", u.getString("id")).put("text", it) }
        if (error != null) { Log.w("Wandpanel", error); worker.execute { sync() } }
    }

    private fun api() = prefs.api ?: origin(prefs.url)

    private fun send(c: HttpURLConnection, body: JSONObject) {
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(body.toString().toByteArray()) }
    }

    private fun open(base: String, path: String, token: String?): HttpURLConnection {
        val c = URL("$base/api/wandpanel/$path").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = false // Token nie an eine andere Adresse schicken
        if (token != null) c.setRequestProperty("X-Wandpanel-Token", token)
        return c
    }

    private fun sync() {
        try {
            val token = prefs.token ?: return
            val base = api()
            val c = open(base, "frame/sync", token)
            val edits = prefs.edits
            val views = prefs.openViews()
            val albums = prefs.openAlbums()
            val done = prefs.alarmDone
            send(c, JSONObject().put("alarm_done", done).put("update_error", updateError).put("rev", prefs.rev).put("dirty", prefs.dirty)
                .put("settings", prefs.settings()).put("version", version).put("views", views)
                .put("albums", albums).put("own_albums", JSONArray(prefs.ownAlbums()))
                .put("status", status.read()))
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val answer = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            if (prefs.token != token) return // inzwischen zurueckgesetzt oder neu gekoppelt
            val alarm = Alarm.parse(answer.optJSONObject("alarm")) // zuerst, der Rest darf dauern
            ui.post { Alarm.update(context, alarm?.takeIf { it.id != prefs.alarmDone }) }
            val panel = answer.optString("panel")
            if (panel != prefs.panelTitle) { prefs.local("panel", panel); ui.post { page() } }
            val pages = answer.optJSONArray("pages")?.toString() ?: "[]"
            if (pages != prefs.pages) { prefs.local("seiten", pages); ui.post { settings() } }
            if (answer.optBoolean("login") && prefs.once("login_kopplung")) {
                prefs.local("login_neu", true) // bisherige Sitzung beenden, die neue kommt ueber die Kopplung
                ui.post { settings(); page() }
            }
            val lean = answer.optJSONObject("lean")?.toString() ?: ""
            if (lean != prefs.lean) { prefs.local("schnell", lean); ui.post { settings() } }
            val rev = answer.getInt("rev")
            if (rev != prefs.rev || prefs.dirty) {
                if (prefs.accept(rev, answer.getJSONObject("settings"), edits)) {
                    Log.i("Wandpanel", "Einstellungen aus Home Assistant übernommen (Stand $rev)")
                    ui.post { settings(); page() }
                }
            }
            val list = answer.getJSONArray("images")
            val wanted = (0 until list.length()).map { list.getString(it) }.filter { ID.matches(it) }.toSet()
            answer.optJSONObject("weather")?.toString()?.let { if (it != prefs.weather) { prefs.weather = it; ui.post { images(-1) } } }
            val meta = answer.optJSONObject("meta") ?: JSONObject()
            val metaChanged = meta.toString() != prefs.meta.toString()
            if (metaChanged) prefs.meta = meta
            if (answer.optBoolean("views")) prefs.viewsSent(views) // aeltere Integration: lokal behalten
            if (answer.optBoolean("albums")) prefs.albumsSent(albums)
            dir.mkdirs()
            var changes = 0
            var added = 0
            dir.listFiles()?.forEach { if (it.nameWithoutExtension !in wanted && it.delete()) changes++ }
            val begin = System.nanoTime()
            for (id in wanted) {
                // Viele Bilder nicht am Stueck laden, sonst gilt der Rahmen in Home Assistant als getrennt
                if (System.nanoTime() - begin > 15_000_000_000L) { ui.post(tick); break }
                val target = File(dir, "$id.jpg")
                if (target.exists()) continue
                val part = File(dir, "$id.part")
                try {
                    val i = open(base, "frame/images/$id", token)
                    if (i.responseCode != 200) throw IOException("HTTP ${i.responseCode}")
                    i.inputStream.use { s -> part.outputStream().use { s.copyTo(it) } }
                    if (i.contentLength >= 0 && part.length() != i.contentLength.toLong()) throw IOException("unvollständig")
                    if (part.renameTo(target)) { changes++; added++ }
                } catch (e: IOException) {
                    part.delete()
                    Log.w("Wandpanel", "Bild $id nicht geladen: ${e.message}")
                }
            }
            if (changes > 0 || metaChanged) {
                Log.i("Wandpanel", "Abgleich: $changes Änderungen, ${wanted.size} Bilder")
                ui.post { images(added) }
            }
            answer.optJSONObject("update")?.let { u ->
                if (updating != u.getString("id")) { updating = u.getString("id"); Thread { update(u, base, token) }.start() }
            }
            stamp = answer.optString("stamp").ifEmpty { null }
            failures = 0
            lastSync = System.currentTimeMillis()
        } catch (e: Exception) {
            failures++
            Log.w("Wandpanel", "Abgleich nicht möglich: ${e.message}")
        }
    }

    companion object {
        private var one: Sync? = null

        /** Nur im Vordergrundthread. */
        fun get(context: Context) = one ?: Sync(context.applicationContext).also { one = it }

        fun origin(url: String) = URL(url).let { URL(it.protocol, it.host, it.port, "").toString() }

        private val ID = Regex("[0-9a-f]{32}")

        /** Fuer Statusanzeige und Hinweise. */
        @Volatile var lastSync = 0L
        @Volatile var failures = 0
    }
}
