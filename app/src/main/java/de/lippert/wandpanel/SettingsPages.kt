package de.lippert.wandpanel

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.StatFs
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import java.util.concurrent.Executors

/** Inhalte der Einstellungsbereiche. */
class SettingsPages(private val a: SettingsActivity) {
    class Page(val icon: Int, val title: String, val content: () -> Unit)

    val all = listOf(
        Page(R.drawable.ic_frame, L("Mein Bilderrahmen", "My frame"), ::frame),
        Page(R.drawable.ic_home, "Home Assistant", ::home),
        Page(R.drawable.ic_photos, L("Fotos verwalten", "Manage photos"), ::photos),
        Page(R.drawable.ic_display, L("Anzeige", "Display"), ::display),
        Page(R.drawable.ic_show, L("Diashow", "Slideshow"), ::show),
        Page(R.drawable.ic_wifi, L("WLAN", "Wi-Fi"), ::wifi),
        Page(R.drawable.ic_bell, L("Benachrichtigungen", "Notifications"), ::notices),
        Page(R.drawable.ic_backup, L("Sichern und Wiederherstellen", "Backup and restore"), ::backup),
        Page(R.drawable.ic_help, L("Hilfe", "Help"), ::help),
        Page(R.drawable.ic_info, L("Über", "About"), ::about),
    )

    private val prefs get() = a.prefs
    private fun set(key: String, v: Any) = prefs.set(key, v)
    private fun local(key: String, v: Any) = prefs.local(key, v)

    // Mein Bilderrahmen

    private fun frame() {
        a.row(R.drawable.ic_person, L("Name des Bilderrahmens", "Frame name"), prefs.name.ifEmpty { L("Noch nicht festgelegt", "Not set yet") }) {
            a.input(L("Name des Bilderrahmens", "Frame name"), prefs.name, info = L("So heißt der Rahmen auch in Home Assistant.", "The frame has the same name in Home Assistant."),
                check = { if (it.isEmpty() || it.length > 60) L("Bitte 1 bis 60 Zeichen eingeben", "Please enter 1 to 60 characters") else null }) { set("name", it) }
        }
        a.row(R.drawable.ic_place, L("Ort des Bilderrahmens", "Frame location"), prefs.place.ifEmpty { L("Zum Beispiel Flur", "For example hallway") }) {
            a.input(L("Ort des Bilderrahmens", "Frame location"), prefs.place, check = { if (it.length > 60) L("Höchstens 60 Zeichen", "60 characters at most") else null }) { set("place", it) }
        }
        language()

        a.header(L("Wetter", "Weather"))
        val w = try { JSONObject(prefs.weather) } catch (e: Exception) { JSONObject() }
        val places = w.optJSONArray("places") ?: JSONArray()
        val ids = (0 until places.length()).map { places.getJSONObject(it).getString("id") }
        val names = (0 until places.length()).map { places.getJSONObject(it).getString("name") }
        val entity = prefs.text("weather_entity").ifEmpty { ids.firstOrNull().orEmpty() }
        a.row(R.drawable.ic_pin, L("Wetterstandort", "Weather location"), if (ids.isEmpty()) L("Kommt aus Home Assistant, dort wurde kein Wetter gefunden", "Comes from Home Assistant, no weather was found there")
            else names.getOrNull(ids.indexOf(entity)) ?: entity, enabled = ids.isNotEmpty()) {
            a.choose(L("Wetterstandort", "Weather location"), names, ids.indexOf(entity)) { set("weather_entity", ids[it]) }
        }
        val fahrenheit = prefs.text("unit") == "F"
        a.row(R.drawable.ic_thermo, L("Temperatureinheit", "Temperature unit"), if (fahrenheit) "Fahrenheit" else "Celsius") {
            a.choose(L("Temperatureinheit", "Temperature unit"), listOf("Celsius", "Fahrenheit"), if (fahrenheit) 1 else 0) { set("unit", if (it == 1) "F" else "C") }
        }

        a.header(L("Datum und Zeit", "Date and time"))
        dateTime()
        a.header(L("Ein und Aus", "Power"))
        a.row(R.drawable.ic_moon, L("Ruhen", "Rest"), L("Display aus, bis du den Rahmen berührst", "Display off until you touch the frame")) { MainActivity.resting = true; a.finish() }
        a.row(R.drawable.ic_refresh, L("Neu starten", "Restart"), L("Dauert etwa eine Minute", "Takes about a minute")) {
            a.confirm(L("Rahmen neu starten?", "Restart frame?"), L("Diashow und Dashboard sind danach wieder da.", "Slideshow and dashboard will be back afterwards."), L("Neu starten", "Restart")) { power("reboot") }
        }
        a.row(R.drawable.ic_power, L("Ausschalten", "Power off"), L("Zum Beispiel vor dem Umhängen", "For example before moving the frame")) {
            a.confirm(L("Rahmen ausschalten?", "Power off frame?"), L("Einschalten kannst du ihn nur am Gerät selbst.", "You can only switch it on again at the device itself."), L("Ausschalten", "Power off")) { power("shutdown") }
        }
    }

    private fun power(how: String) = a.work({ Backlight.run("sync; setprop sys.powerctl $how", 20) }) { }

    fun dateTime() {
        val zone = TimeZone.getTimeZone(prefs.zone)
        val auto = Settings.Global.getInt(a.contentResolver, Settings.Global.AUTO_TIME, 1) == 1
        fun format(f: String) = SimpleDateFormat(f, Sprache.format).apply { timeZone = zone }.format(Date())
        a.toggle(R.drawable.ic_refresh, L("Automatisch einstellen", "Set automatically"), L("Uhrzeit aus dem Netzwerk", "Time from the network"), auto) {
            root("settings put global auto_time ${if (it) 1 else 0}")
        }
        a.row(R.drawable.ic_date, L("Datum", "Date"), format(L("d. MMMM yyyy", "MMMM d, yyyy")), enabled = !auto) {
            val c = Calendar.getInstance(zone)
            DatePickerDialog(a, { _, y, m, d -> c.set(y, m, d); clock(c.timeInMillis) }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
                .apply { datePicker.firstDayOfWeek = if (prefs.flag("monday")) Calendar.MONDAY else Calendar.SUNDAY }.show()
        }
        a.row(R.drawable.ic_clock, L("Zeit", "Time"), format(if (prefs.flag("h24")) "HH:mm" else "h:mm a"), enabled = !auto) {
            val c = Calendar.getInstance(zone)
            a.time(c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)) {
                c.set(Calendar.HOUR_OF_DAY, it / 60); c.set(Calendar.MINUTE, it % 60); c.set(Calendar.SECOND, 0); clock(c.timeInMillis)
            }
        }
        a.row(R.drawable.ic_zone, L("Zeitzone", "Time zone"), zoneName(prefs.zone)) {
            val zones = TimeZone.getAvailableIDs().filter { it.matches(Regex("(Africa|America|Asia|Atlantic|Australia|Europe|Indian|Pacific)/.*")) }
                .sortedWith(compareByDescending<String> { it.startsWith("Europe/") }.thenBy { it })
            a.choose(L("Zeitzone", "Time zone"), zones.map(::zoneName), zones.indexOf(prefs.zone)) {
                local("zone", zones[it]); Backlight.timeZone(zones[it])
            }
        }
        val monday = prefs.flag("monday")
        a.row(R.drawable.ic_week, L("Ersten Tag der Woche einstellen", "Set first day of the week"), L("Die Woche beginnt am ${if (monday) "Montag" else "Sonntag"}", "The week starts on ${if (monday) "Monday" else "Sunday"}")) {
            a.choose(L("Erster Tag der Woche", "First day of the week"), listOf(L("Montag", "Monday"), L("Sonntag", "Sunday")), if (monday) 0 else 1) { local("monday", it == 0) }
        }
        a.toggle(R.drawable.ic_h24, L("24-Stunden-Format verwenden", "Use 24-hour format"), null, prefs.flag("h24")) {
            local("h24", it); root("settings put system time_12_24 ${if (it) 24 else 12}")
        }
    }

    fun language() {
        val now = if (Sprache.german) 0 else 1
        a.row(R.drawable.ic_globe, "Sprache / Language", Sprache.CHOICES[now].first) {
            a.choose("Sprache / Language", Sprache.CHOICES.map { it.first }, now) { i -> if (i != now) a.work({ Sprache.set(a.applicationContext, Sprache.CHOICES[i].second) }) {} }
        }
    }

    private fun zoneName(id: String): String {
        val min = TimeZone.getTimeZone(id).getOffset(System.currentTimeMillis()) / 60000
        return "%s (GMT%s%d:%02d)".format(id.substringAfter('/').replace('_', ' '), if (min < 0) "-" else "+", Math.abs(min) / 60, Math.abs(min) % 60)
    }

    private fun clock(ms: Long) = root("service call alarm 2 i64 $ms")

    private fun root(command: String) = a.work({ Backlight.run(command) }) { a.refresh() }

    // Home Assistant

    private fun home() {
        val paired = prefs.token != null
        val state = when {
            !paired -> L("Nicht gekoppelt", "Not paired")
            Sync.failures > 0 -> L("Gekoppelt, aber gerade nicht erreichbar", "Paired, but not reachable right now")
            Sync.lastSync > 0 -> L("Verbunden, zuletzt abgeglichen um ", "Connected, last sync at ") + SimpleDateFormat("HH:mm", Sprache.format).format(Date(Sync.lastSync))
            else -> L("Gekoppelt", "Paired")
        }
        a.row(R.drawable.ic_link, L("Verbindung", "Connection"), state)
        a.row(R.drawable.ic_key, if (paired) L("Neu koppeln", "Pair again") else L("Rahmen koppeln", "Pair frame"), L("Code aus Home Assistant, Seitenleiste „Wandpanel“", "Code from Home Assistant, sidebar “Wandpanel”")) {
            a.input(L("Kopplungscode", "Pairing code"), "", InputType.TYPE_CLASS_NUMBER, L("In Home Assistant links „Wandpanel“ öffnen und „Rahmen koppeln“ drücken.", "Open “Wandpanel” in the Home Assistant sidebar and press “Pair frame”."),
                { if (it.length != 6) L("Der Code hat 6 Ziffern", "The code has 6 digits") else null }) { code ->
                Sync.get(a).pair(code) { m -> if (!a.isDestroyed) { a.toast(m); a.refresh() } }
            }
        }
        a.row(R.drawable.ic_home, L("Adresse von Home Assistant", "Home Assistant address"), prefs.server + if (paired && prefs.server != prefs.api) L("\nGilt erst nach „Neu koppeln“", "\nTakes effect after “Pair again”") else "") {
            a.input(L("Adresse von Home Assistant", "Home Assistant address"), prefs.server, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
                check = { if (Prefs.host(it) != null) null else L("Zum Beispiel http://192.168.1.10:8123", "For example http://192.168.1.10:8123") }) { prefs.connect(Prefs.host(it)!!); a.refresh() }
        }
        a.header("Panel")
        a.row(R.drawable.ic_grid, prefs.panel, L("Festlegen in Home Assistant unter „Wandpanel“", "Set in Home Assistant under “Wandpanel”"))
        a.toggle(R.drawable.ic_tablet, L("Nur das Dashboard zeigen", "Show only the dashboard"), L("Ohne Seitenleiste, Suche und Zugang zu anderen Bereichen von Home Assistant", "Without sidebar, search and access to other areas of Home Assistant"), prefs.flag("kiosk")) { local("kiosk", it) }
        pick(R.drawable.ic_moon, L("Darstellung des Dashboards", "Dashboard appearance"), "theme", listOf("dark" to L("Dunkel", "Dark"), "light" to L("Hell", "Light")))
        a.row(R.drawable.ic_person, L("Anmeldung", "Sign-in"), if (paired) L("Automatisch über die Kopplung, ohne Zugangsdaten", "Automatic through pairing, no credentials") else L("Automatisch, sobald der Rahmen gekoppelt ist", "Automatic as soon as the frame is paired"))
        seconds(R.drawable.ic_timer, L("Zurück zur Diashow", "Return to slideshow"), "idle", listOf(15, 30, 60, 120, 300, 600), L("ohne Berührung", "without touch"), 5, 3600)
    }

    private fun duration(s: Int) = when {
        s % 3600 == 0 -> if (s == 3600) L("1 Stunde", "1 hour") else L("${s / 3600} Stunden", "${s / 3600} hours")
        s % 60 == 0 -> if (s == 60) L("1 Minute", "1 minute") else L("${s / 60} Minuten", "${s / 60} minutes")
        else -> L("$s Sekunden", "$s seconds")
    }

    private fun seconds(icon: Int, title: String, key: String, steps: List<Int>, suffix: String, min: Int, max: Int) {
        val now = prefs.num(key)
        a.row(icon, title, "${duration(now)} $suffix".trim()) {
            a.choose(title, steps.map(::duration) + L("Eigener Wert", "Custom value"), steps.indexOf(now).let { if (it < 0) steps.size else it }) { i ->
                if (i < steps.size) set(key, steps[i]) else a.input(L("$title in Sekunden", "$title in seconds"), now.toString(), InputType.TYPE_CLASS_NUMBER,
                    check = { if (it.toIntOrNull() in min..max) null else L("Zahl von $min bis $max eingeben", "Enter a number from $min to $max") }) { set(key, it.toInt()) }
            }
        }
    }

    // Fotos verwalten

    private fun photos() {
        val status = a.row(R.drawable.ic_storage, L("Speicher", "Storage"), L("Wird berechnet …", "Calculating …")) as LinearLayout
        a.row(R.drawable.ic_grid, L("Meine Fotos", "My photos"), L("Fotos und Videos ansehen, ausblenden oder löschen", "View, hide or delete photos and videos")) { a.openSub(::gallery) }
        a.row(R.drawable.ic_collage, L("Alben", "Albums"), prefs.text("album").ifEmpty { null }?.let { L("In der Diashow läuft „$it“", "The slideshow plays “$it”") } ?: L("Fotos zusammenfassen und einzeln in der Diashow zeigen", "Group photos and show them separately in the slideshow")) { a.openSub(::albums) }
        a.row(R.drawable.ic_phone, L("Fotos vom Handy", "Photos from a phone"), L("QR-Code zeigen, über den Gäste Fotos senden", "Show a QR code guests can use to send photos"), prefs.token != null) {
            a.startActivity(Intent(a, GuestActivity::class.java))
        }
        a.row(R.drawable.ic_usb, L("Übertragung vom Computer", "Transfer from computer"), L("Fotos über eine USB-Verbindung übertragen", "Transfer photos via USB")) {
            a.confirm(L("Übertragung vom Computer", "Transfer from computer"), L("Verbinde den Rahmen per USB-Kabel mit dem Computer. Er erscheint dort als Gerät. ", "Connect the frame to the computer with a USB cable. It appears there as a device. ") +
                L("Kopiere Fotos und Videos nach\n\n${prefs.folder.replace("/sdcard/", "Interner Speicher/")}", "Copy photos and videos to\n\n${prefs.folder.replace("/sdcard/", "Internal storage/")}"), L("Dateiübertragung starten", "Start file transfer")) {
                root("mkdir -p ${Backlight.quote(prefs.folder)}; svc usb setFunction mtp true")
            }
        }
        val usb = Library.external().isNotEmpty()
        val none = L("Kein USB-Speicher angeschlossen", "No USB storage connected")
        a.row(R.drawable.ic_imp, L("Fotos importieren", "Import photos"), if (usb) L("Von USB-Speicher auf den Rahmen kopieren", "Copy from USB storage to the frame") else none, usb) {
            job("Import") { L("${Transfer(a, prefs).import()} Dateien importiert", "${Transfer(a, prefs).import()} files imported") }
        }
        a.row(R.drawable.ic_exp, L("Fotos exportieren", "Export photos"), if (usb) L("Auf USB-Speicher in den Ordner „Panel“ kopieren", "Copy to the folder “Panel” on USB storage") else none, usb) {
            job("Export") { L("${Transfer(a, prefs).export()} Dateien exportiert", "${Transfer(a, prefs).export()} files exported") }
        }
        a.toggle(R.drawable.ic_ext, L("Wiedergabe von externem Speicher", "Play from external storage"), L("Fotos direkt vom USB-Speicher zeigen, sobald einer angeschlossen ist", "Show photos directly from USB storage as soon as it is connected"), prefs.flag("external")) { local("external", it) }
        a.row(R.drawable.ic_photos, L("Bilderordner", "Image folder"), prefs.folder) {
            a.input(L("Bilderordner", "Image folder"), prefs.folder, check = { if (it.startsWith("/")) null else L("Vollständigen Pfad eingeben", "Enter the full path") }) { local("folder", it) }
        }
        a.work({
            val own = Library.scan(File(prefs.folder)); val ha = Library.scan(prefs.syncDir)
            val s = StatFs(a.filesDir.path)
            fun gb(b: Long) = "%.2f GB".format(Sprache.format, b / 1e9)
            val used = gb(s.totalBytes - s.availableBytes); val sum = gb((own + ha).sumOf { it.length() })
            L("$used von ${gb(s.totalBytes)} belegt\n${ha.size} aus Home Assistant, ${own.size} auf dem Rahmen, zusammen $sum",
                "$used of ${gb(s.totalBytes)} used\n${ha.size} from Home Assistant, ${own.size} on the frame, $sum in total")
        }) { ((status.getChildAt(1) as LinearLayout).getChildAt(1) as TextView).text = it }
    }

    private fun job(name: String, info: String = L("Läuft. Bitte den Speicher nicht entfernen.", "Running. Please do not remove the storage."), run: () -> String) {
        val d = AlertDialog.Builder(a).setTitle(name).setMessage(info).setCancelable(false).show()
        Thread {
            val m = try { run() } catch (e: Exception) { android.util.Log.w("Wandpanel", name, e); e.message ?: "$name fehlgeschlagen" }
            a.runOnUiThread { if (!a.isDestroyed) { d.dismiss(); a.toast(m); a.refresh() } }
        }.start()
    }

    /** Einstieg aus dem Menue der Diashow. */
    fun start(page: String, path: String?) {
        val f = path?.let(::File)
        when {
            page == "galerie" -> a.openSub(::gallery)
            f != null && f.exists() && !Library.isVideo(f) -> a.openSub { adjust(f) }
        }
    }

    private var filter = ""
    private var order = "added" to true

    private fun gallery() {
        a.title(L("Meine Fotos", "My photos"))
        val filters = mutableListOf("" to Albums.ALL, "ha" to L("Aus Home Assistant", "From Home Assistant"), "own" to L("Nur auf dem Rahmen", "Only on the frame"))
        if (prefs.flag("external")) filters += "usb" to L("Externer Speicher", "External storage")
        filters += listOf("video" to "Videos", "hidden" to L("Ausgeblendet", "Hidden"))
        val at = a.page
        a.work({ Library.files(prefs) to Albums.all(prefs) }) { (files, albums) ->
            filters += albums.keys.map { "album:$it" to L("Album „$it“", "Album “$it”") }
            if (filters.none { it.first == filter }) filter = ""
            val orders = listOf(("added" to true) to L("Zuletzt hinzugefügt", "Last added"), ("added" to false) to L("Zuerst hinzugefügt", "First added"), ("taken" to true) to L("Aufnahme, neueste zuerst", "Date taken, newest first"),
                ("taken" to false) to L("Aufnahme, älteste zuerst", "Date taken, oldest first"), ("name" to false) to "Name")
            a.row(R.drawable.ic_grid, L("Anzeigen", "Show"), filters.first { it.first == filter }.second) {
                a.choose(L("Anzeigen", "Show"), filters.map { it.second }, filters.indexOfFirst { it.first == filter }) { filter = filters[it].first }
            }
            a.row(R.drawable.ic_sort, L("Sortieren", "Sort"), orders.first { it.first == order }.second) {
                a.choose(L("Sortieren", "Sort"), orders.map { it.second }, orders.indexOfFirst { it.first == order }) { order = orders[it].first }
            }
            a.work({
                val hidden = prefs.hidden
                Library.sort(files.filter {
                    when (filter) {
                        "" -> true
                        "ha" -> it.path.startsWith(prefs.syncDir.path + "/")
                        "own" -> it.path.startsWith(prefs.folder)
                        "usb" -> !it.path.startsWith(prefs.folder) && !it.path.startsWith(prefs.syncDir.path + "/")
                        "video" -> Library.isVideo(it)
                        "hidden" -> it.path in hidden
                        else -> it in albums[filter.removePrefix("album:")].orEmpty()
                    }
                }, prefs, order.first, order.second)
            }) { list ->
                val hidden = prefs.hidden
                if (list.isEmpty()) a.note(if (files.isEmpty()) L("Noch keine Fotos auf dem Rahmen.", "No photos on the frame yet.") else L("Keine Fotos für diese Auswahl.", "No photos for this selection."))
                tiles(list, at, { it.path !in hidden }) { f, _ -> photo(f, f.path in hidden) }
            }
        }
    }

    /** Raster aus Vorschaubildern. Abgeblendet, was nicht on ist. */
    private fun tiles(files: List<File>, at: Int, on: (File) -> Boolean, click: (File, ImageView) -> Unit) {
        if (files.size > 300) a.note(L("Es werden die ersten 300 von ${files.size} Dateien gezeigt.", "Showing the first 300 of ${files.size} files."))
        val grid = GridLayout(a).apply { columnCount = 4; setPadding(a.dp(12), a.dp(12), a.dp(12), a.dp(12)) }
        a.box.addView(grid)
        val views = prefs.views
        val meta = prefs.meta
        val loader = Executors.newSingleThreadExecutor()
        for (f in files.take(300)) {
            val img = ImageView(a).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(0xFFE0E0E0.toInt())
                alpha = if (on(f)) 1f else .35f
                contentDescription = f.name
                setOnClickListener { click(f, this) }
            }
            grid.addView(img, GridLayout.LayoutParams().apply { width = a.dp(216); height = a.dp(150); setMargins(a.dp(5), a.dp(5), a.dp(5), a.dp(5)) })
            loader.execute {
                if (a.page != at) return@execute
                val b = try {
                    if (Library.isVideo(f)) MediaMetadataRetriever().run { try { setDataSource(f.path); getFrameAtTime(0) } finally { release() } }
                    else {
                        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(f.path, o)
                        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = maxOf(1, o.outWidth / 300) })
                            ?.let { turn(it, Library.rotation(f) + prefs.look(f, views, meta).rotate) }
                    }
                } catch (e: Throwable) { null }
                a.runOnUiThread { if (a.page == at) img.setImageBitmap(b) }
            }
        }
        loader.shutdown()
    }

    private fun photo(f: File, off: Boolean) {
        val ha = f.path.startsWith(prefs.syncDir.path)
        val options = mutableListOf<Pair<String, () -> Unit>>()
        options += (if (off) L("Wieder anzeigen", "Show again") else L("Ausblenden", "Hide")) to { local("hidden", if (off) prefs.hidden - f.path else prefs.hidden + f.path); a.refresh() }
        if (!Library.isVideo(f)) options += L("Drehen und Ausschnitt", "Rotate and crop") to { a.openSub(::gallery) { adjust(f) } }
        options += L("Alben", "Albums") to { Albums.assign(a, prefs, f) { a.refresh() } }
        if (f.path.startsWith(prefs.folder)) options += L("Löschen", "Delete") to {
            a.confirm(L("Endgültig löschen?", "Delete permanently?"), L("${f.name} wird vom Rahmen gelöscht.", "${f.name} will be deleted from the frame."), L("Löschen", "Delete")) {
                if (f.delete()) { prefs.setLook(f, Look()); prefs.setAlbums(f, emptyList()) } else a.toast(L("Löschen fehlgeschlagen", "Deleting failed"))
                a.refresh()
            }
        }
        AlertDialog.Builder(a).setTitle(if (ha) L("Bild aus Home Assistant", "Image from Home Assistant") else f.name)
            .setItems(options.map { it.first }.toTypedArray()) { _, i -> options[i].second() }.setNegativeButton(L("Abbrechen", "Cancel"), null).show()
    }

    private fun albums() {
        a.title(L("Alben", "Albums"))
        a.action(R.drawable.ic_plus, L("Neues Album", "New album")) {
            a.input(L("Neues Album", "New album"), "", info = L("Danach wählst du die Fotos aus.", "You choose the photos afterwards."), check = Albums::check) { a.openSub(::albums) { choose(it) } }
        }
        a.work({ Albums.all(prefs) }) { all ->
            val now = prefs.text("album")
            a.note(L("Tippe auf ein Album, um es in der Diashow zu zeigen oder zu bearbeiten. Mit + legst du ein neues an.", "Tap an album to show it in the slideshow or edit it. Use + to create a new one."))
            a.row(if (now.isEmpty()) R.drawable.ic_play else R.drawable.ic_photos, Albums.ALL, if (now.isEmpty()) L("Läuft in der Diashow", "Playing in the slideshow") else L("Antippen, um alle zu zeigen", "Tap to show all")) { set("album", ""); a.refresh() }
            for ((name, files) in all) {
                val n = if (files.size == 1) L("1 Foto", "1 photo") else L("${files.size} Fotos", "${files.size} photos")
                a.row(if (name == now) R.drawable.ic_play else R.drawable.ic_photos, name, if (name == now) L("$n, läuft in der Diashow", "$n, playing in the slideshow") else n) {
                    val options = listOf<Pair<String, () -> Unit>>(
                        L("In der Diashow zeigen", "Show in slideshow") to { set("album", name); a.refresh() },
                        L("Fotos ansehen", "View photos") to { filter = "album:$name"; a.openSub(::albums, ::gallery) },
                        L("Fotos auswählen", "Choose photos") to { a.openSub(::albums) { choose(name) } },
                        L("Umbenennen", "Rename") to { a.input(L("Album umbenennen", "Rename album"), name, check = { Albums.check(it) ?: if (it != name && it in all) L("Dieses Album gibt es schon", "This album already exists") else null }) { if (it != name) Albums.rename(prefs, name, it) } },
                        L("Auflösen", "Dissolve") to { a.confirm(L("Album „$name“ auflösen?", "Dissolve album “$name”?"), L("Die Fotos bleiben erhalten.", "The photos are kept."), L("Auflösen", "Dissolve")) { Albums.rename(prefs, name, null); a.refresh() } })
                    AlertDialog.Builder(a).setTitle(name).setItems(options.map { it.first }.toTypedArray()) { _, i -> options[i].second() }.setNegativeButton(L("Abbrechen", "Cancel"), null).show()
                }
            }
        }
    }

    /** Fotos eines Albums auswaehlen, jede Aenderung gilt sofort. */
    private fun choose(name: String) {
        a.title(L("Fotos für „$name“", "Photos for “$name”"))
        a.note(L("Antippen nimmt ein Foto auf oder heraus. Blasse Fotos sind nicht im Album.", "Tap to add or remove a photo. Faded photos are not in the album."))
        val at = a.page
        a.work({ Library.sort(Library.files(prefs), prefs, "added", true) }) { files ->
            val edits = prefs.albums; val meta = prefs.meta
            tiles(files, at, { name in prefs.albums(it, edits, meta) }) { f, img ->
                val own = prefs.albums(f)
                val add = name !in own
                prefs.setAlbums(f, if (add) own + name else own - name)
                img.alpha = if (add) 1f else .35f
            }
        }
    }

    private fun turn(b: Bitmap, degrees: Float): Bitmap =
        if (degrees % 360f == 0f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(degrees) }, true)

    private fun adjust(f: File) {
        a.title(L("Drehen und Ausschnitt", "Rotate and crop"))
        val look = prefs.look(f)
        fun save(l: Look) { prefs.setLook(f, l); a.refresh() }
        val default = prefs.flag("fill")
        val view = LookView(a, { it.fills(default) }) { prefs.setLook(f, it) }
        view.look = look
        view.contentDescription = L("Vorschau", "Preview")
        a.box.addView(view, LinearLayout.LayoutParams(a.dp(560), a.dp(350)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = a.dp(16) })
        a.work({
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(o.outWidth, o.outHeight) / 1280) })
                ?.let { turn(it, Library.rotation(f) + look.rotate) }
        }) { b ->
            if (b == null) a.toast(L("Bild nicht lesbar", "Image not readable")) else {
                view.image = b
                if (prefs.flag("faces") && look.fills(default)) view.look = Faces.look(a, f, look, b, 1.6f)
            }
        }
        val fill = look.fills(default)
        a.note(if (fill) L("Zum Verschieben des Ausschnitts am Bild ziehen.", "Drag the image to move the crop.") else L("Das Bild wird vollständig gezeigt.", "The whole image is shown."))
        a.row(R.drawable.ic_rotate, L("Nach rechts drehen", "Rotate right")) { save(prefs.look(f).turned()) }
        val names = listOf(L("Wie in der Diashow eingestellt", "As set in the slideshow"), L("Rahmen füllen", "Fill frame"), L("Ganz zeigen", "Show whole image"))
        val fits = listOf("", "fill", "fit")
        a.row(R.drawable.ic_frame, L("Darstellung", "Appearance"), names[fits.indexOf(look.fit)]) {
            a.choose(L("Darstellung", "Appearance"), names, fits.indexOf(look.fit)) { prefs.setLook(f, prefs.look(f).copy(fit = fits[it])) }
        }
        if (fill) a.slider(R.drawable.ic_zoom, "Zoom", look.zoom, 100, { view.look = view.look.copy(zoom = it) }, 300) { prefs.setLook(f, view.look.copy(zoom = it)) }
        if (look != Look()) a.row(R.drawable.ic_back, L("Zurücksetzen", "Reset")) { save(Look()) }
    }

    // Anzeige

    private fun display() {
        a.slider(R.drawable.ic_display, "Helligkeitsstufe", prefs.num("brightness"), 1, { v ->
            a.window.attributes = a.window.attributes.apply { screenBrightness = v / 100f }
        }) { set("brightness", it); Backlight.level(it) }
        val plans = listOf(Plan(true, prefs.from, prefs.to, prefs.days)) + prefs.more.filter { it.on }
        a.row(R.drawable.ic_moon, L("Schlafmodus", "Sleep mode"), if (!prefs.standbyOn) L("Aus", "Off") else plans.joinToString("\n") {
            L("${Standby.format(it.from)} bis ${Standby.format(it.to)} Uhr, ${Standby.days(it.days)}", "${Standby.format(it.from)} to ${Standby.format(it.to)}, ${Standby.days(it.days)}")
        }) { a.openSub(::sleep) }
        a.header(L("Bedienungshilfen", "Accessibility"))
        val sizes = listOf(L("Standard", "Default"), L("Groß", "Large"), L("Extra groß", "Extra large"))
        val fonts = listOf("1.0", "1.15", "1.3")
        val font = fonts.indexOfFirst { Math.abs(it.toFloat() - a.resources.configuration.fontScale) < .05f }
        a.row(R.drawable.ic_text, L("Textgröße", "Text size"), sizes.getOrElse(font) { L("Eigene", "Custom") }) {
            a.choose(L("Textgröße", "Text size"), sizes, font) { root("settings put system font_scale ${fonts[it]}") }
        }
        val densities = listOf(160, 180, 200)
        val density = densities.indexOf(a.resources.configuration.densityDpi)
        a.row(R.drawable.ic_zoom, L("Anzeigegröße", "Display size"), sizes.getOrElse(density) { L("Eigene", "Custom") }) {
            a.choose(L("Anzeigegröße", "Display size"), sizes, density) { root(if (it == 0) "wm density reset" else "wm density ${densities[it]}") }
        }
    }

    private fun sleep() {
        a.title(L("Schlafmodus", "Sleep mode"))
        a.action(R.drawable.ic_plus, L("Weiteren Zeitplan hinzufügen", "Add another schedule")) { more(prefs.more + Plan(true, 13 * 60, 15 * 60, 96)); a.refresh() }
        a.toggle(R.drawable.ic_moon, L("Schlafmodus nach Zeitplan", "Sleep mode on schedule"), L("Das Display geht aus und lässt sich durch Berühren aufwecken", "The display turns off and wakes up when touched"), prefs.standbyOn) { set("standby", it) }
        plan(Plan(true, prefs.from, prefs.to, prefs.days), null, null) {
            prefs.set(JSONObject().put("from", it.from).put("to", it.to).put("days", it.days))
        }
        prefs.more.forEachIndexed { i, p ->
            fun change(n: Plan?) = more(prefs.more.toMutableList().apply { if (n == null) removeAt(i) else set(i, n) })
            plan(p, { change(p.copy(on = it)) }, { change(null); a.refresh() }) { change(it) }
        }
    }

    private fun more(plans: List<Plan>) { if (plans.size <= 6) set("more", Prefs.json(plans)) else a.toast(L("Höchstens 7 Zeitpläne", "7 schedules at most")) }

    private fun plan(p: Plan, toggle: ((Boolean) -> Unit)?, delete: (() -> Unit)?, change: (Plan) -> Unit) {
        val card = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = a.ripple(0xFFF4F6F7.toInt(), a.dp(16)); setPadding(a.dp(20), a.dp(14), a.dp(20), a.dp(14)) }
        fun time(label: String, icon: Int, v: Int, done: (Int) -> Unit) = LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, a.dp(6), a.dp(40), a.dp(6))
            addView(a.icon(icon, SettingsActivity.TEXT), LinearLayout.LayoutParams(a.dp(24), a.dp(24)))
            addView(LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(a.dp(12), 0, 0, 0)
                addView(a.text(label, 14f, SettingsActivity.SUB))
                addView(a.text(L("${Standby.format(v)} Uhr", "${Standby.format(v)}"), 26f, SettingsActivity.TEXT, true))
            })
            setOnClickListener { a.time(v, done) }
        }
        card.addView(LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(time(L("Schlafen ab", "Sleep from"), R.drawable.ic_moon, p.from) { change(p.copy(from = it)) })
            addView(time(L("Aufwachen um", "Wake up at"), R.drawable.ic_sun, p.to) { change(p.copy(to = it)) })
            addView(View(a), LinearLayout.LayoutParams(0, 1, 1f))
            if (toggle != null) addView(Switch(a).apply { isChecked = p.on; setOnCheckedChangeListener { _, on -> toggle(on) } })
            if (delete != null) addView(a.icon(R.drawable.ic_trash, SettingsActivity.SUB).apply {
                contentDescription = L("Zeitplan löschen", "Delete schedule"); setPadding(a.dp(12), a.dp(12), a.dp(12), a.dp(12)); setOnClickListener { delete() }
            }, LinearLayout.LayoutParams(a.dp(48), a.dp(48)))
        })
        card.addView(LinearLayout(a).apply {
            setPadding(0, a.dp(8), 0, 0)
            val order = if (prefs.flag("monday")) (0..6).toList() else listOf(6) + (0..5)
            for (d in order) {
                val on = p.days shr d and 1 == 1
                addView(a.text(Standby.NAMES[d], 15f, if (on) Color.WHITE else SettingsActivity.TEXT, true).apply {
                    gravity = Gravity.CENTER
                    background = a.ripple(if (on) SettingsActivity.ACCENT else 0xFFDDE1E4.toInt(), a.dp(22))
                    setOnClickListener { change(p.copy(days = p.days xor (1 shl d))); a.refresh() }
                }, LinearLayout.LayoutParams(a.dp(44), a.dp(44)).apply { marginEnd = a.dp(8) })
            }
        })
        a.box.addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(a.dp(16), a.dp(12), a.dp(16), 0) })
    }

    // Diashow

    private fun pick(icon: Int, title: String, key: String, options: List<Pair<String, String>>, info: String = "") {
        val i = options.indexOfFirst { it.first == prefs.text(key) }
        a.row(icon, title, info + options.getOrNull(i)?.second.orEmpty()) { a.choose(title, options.map { it.second }, i) { set(key, options[it].first) } }
    }

    private fun show() {
        a.row(R.drawable.ic_photos, "Album", prefs.text("album").ifEmpty { Albums.ALL }) { a.openSub(::albums) }
        seconds(R.drawable.ic_timer, "Timer", "slide", listOf(5, 15, 30, 60, 300, 600, 1800, 3600, 86400), L("je Foto", "per photo"), 3, 86400)
        a.toggle(R.drawable.ic_fill, L("Rahmen füllen", "Fill frame"), L("Fotos füllen den ganzen Bildschirm, Ränder werden abgeschnitten", "Photos fill the whole screen, edges are cut off"), prefs.flag("fill")) { set("fill", it) }
        a.toggle(R.drawable.ic_person, L("Gesichter im Bild halten", "Keep faces in view"), L("Wählt beim Füllen den Ausschnitt passend, solange du ihn nicht selbst festlegst", "Chooses a suitable crop when filling, unless you set it yourself"), prefs.flag("faces")) { set("faces", it) }
        pick(R.drawable.ic_blur, L("Hintergrund des Fotorahmens", "Photo background"), "background", listOf("blur" to L("Unscharf", "Blurred"), "black" to L("Schwarz", "Black"), "gradient" to L("Farbiger Verlauf", "Color gradient")))
        val newest = prefs.flag("newest")
        pick(R.drawable.ic_sort, L("Reihenfolge der Fotos", "Photo order"), "order", listOf("random" to L("Zufallswiedergabe", "Shuffle"), "added" to L("Hinzugefügt am", "Date added"), "taken" to L("Aufnahmedatum", "Date taken")))
        a.row(R.drawable.ic_date, L("Sortierung", "Sorting"), if (newest) L("Neueste zuerst", "Newest first") else L("Älteste zuerst", "Oldest first"), prefs.text("order") != "random") {
            a.choose(L("Sortierung", "Sorting"), listOf(L("Neueste zuerst", "Newest first"), L("Älteste zuerst", "Oldest first")), if (newest) 0 else 1) { set("newest", it == 0) }
        }

        a.header(L("Diashow-Widgets", "Slideshow widgets"))
        a.toggle(R.drawable.ic_caption, L("Beschreibung anzeigen", "Show caption"), L("Texte legst du in Home Assistant am Bild fest", "Set the text on the image in Home Assistant"), prefs.flag("caption")) { set("caption", it) }
        a.toggle(R.drawable.ic_person, L("Absender anzeigen", "Show sender"), L("„Von …“ bei Fotos, die per Handy kamen", "“From …” on photos sent by phone"), prefs.flag("sender")) { set("sender", it) }
        a.toggle(R.drawable.ic_clock, L("Uhr anzeigen", "Show clock"), null, prefs.flag("clock")) { set("clock", it) }
        a.toggle(R.drawable.ic_sun, L("Wetter anzeigen", "Show weather"), L("Aus Home Assistant", "From Home Assistant"), prefs.flag("weather")) { set("weather", it) }

        a.header(L("Collage-Modus", "Collage mode"))
        val collage = prefs.flag("collage")
        a.toggle(R.drawable.ic_collage, L("Collage-Modus aktivieren", "Enable collage mode"), L("Zeigt mehrere Hochformatfotos nebeneinander", "Shows several portrait photos side by side"), collage) { set("collage", it); a.refresh() }
        a.row(R.drawable.ic_photos, L("Maximale Anzahl von Bildern in einer Collage", "Maximum number of images in a collage"), L("Bis zu ${prefs.num("collage_max")} Bilder", "Up to ${prefs.num("collage_max")} images"), collage) {
            a.choose(L("Bilder in einer Collage", "Images in a collage"), listOf("2", "3", "4"), prefs.num("collage_max") - 2) { set("collage_max", it + 2) }
        }

        a.header("Video")
        a.slider(R.drawable.ic_volume, L("Videolautstärke", "Video volume"), prefs.num("volume"), 0) { set("volume", it) }
        pick(R.drawable.ic_replay, L("Videowiedergabe", "Video playback"), "video", listOf("loop" to L("Wiederholen, bis die Anzeigedauer abläuft", "Repeat until the display time ends"), "once" to L("Einmal abspielen", "Play once"), "next" to L("Einmal abspielen und fortfahren", "Play once and continue")))
        a.toggle(R.drawable.ic_play, L("Automatische Wiedergabe", "Autoplay"), L("Sonst erscheint nur das erste Bild", "Otherwise only the first frame is shown"), prefs.flag("autoplay")) { set("autoplay", it) }
        a.toggle(R.drawable.ic_mute, L("Automatische Stummschaltung", "Automatic mute"), L("Videos 10 Minuten nach der letzten Berührung stumm abspielen", "Mute videos 10 minutes after the last touch"), prefs.flag("automute")) { set("automute", it) }
    }

    // WLAN

    fun wifi() {
        val w = Wifi(a)
        a.toggle(R.drawable.ic_wifi, L("WLAN", "Wi-Fi"), w.current?.let { L("Verbunden mit $it", "Connected to $it") } ?: L("Nicht verbunden", "Not connected"), w.enabled) { on ->
            fun go() = a.work({ w.enabled = on; Thread.sleep(3000) }) { a.refresh() }
            if (on) go() else AlertDialog.Builder(a).setTitle(L("WLAN ausschalten?", "Turn off Wi-Fi?")).setMessage(L("Dashboard und Home Assistant sind dann nicht erreichbar.", "Dashboard and Home Assistant will not be reachable."))
                .setPositiveButton(L("Ausschalten", "Power off")) { _, _ -> go() }.setNegativeButton(L("Abbrechen", "Cancel")) { _, _ -> a.refresh() }.setOnCancelListener { a.refresh() }.show()
        }
        if (!w.enabled) return
        if (w.current != null) a.row(R.drawable.ic_info, L("WLAN-Details", "Wi-Fi details"), L("IP-Adresse ${Wifi.address() ?: "keine"}\nMAC-Adresse ${Wifi.mac() ?: "unbekannt"}\nSignal ${w.signal} von 4, ${w.speed} Mbit/s", "IP address ${Wifi.address() ?: "none"}\nMAC address ${Wifi.mac() ?: "unknown"}\nSignal ${w.signal} of 4, ${w.speed} Mbit/s"))
        a.action(R.drawable.ic_refresh, L("Neu suchen", "Search again")) { a.refresh() }
        a.header(L("Verfügbare Netzwerke", "Available networks"))
        var shown = emptyList<View>()
        fun list(nets: List<Wifi.Net>, empty: String) {
            shown.forEach(a.box::removeView)
            shown = if (nets.isEmpty()) listOf(a.row(null, empty)) else nets.map { n -> a.row(if (n.secured) R.drawable.ic_wifi_lock else R.drawable.ic_wifi, n.ssid,
                listOfNotNull(L("Verbunden", "Connected").takeIf { n.active }, L("Gespeichert", "Saved").takeIf { n.known && !n.active }, L("Signal ${n.level} von 4", "Signal ${n.level} of 4")).joinToString(", ")) { network(w, n) } } +
                a.row(R.drawable.ic_android, L("Weitere WLAN-Einstellungen", "More Wi-Fi settings"), L("Versteckte Netzwerke und feste IP-Adresse in Android", "Hidden networks and static IP address in Android")) { android(Settings.ACTION_WIFI_SETTINGS) }
        }
        list(w.recent(), L("Suche läuft …", "Searching …")) // bekannte Netze sofort zeigen, dann auffrischen
        val before = w.current
        a.work({ w.scan() }) {
            if (w.current != before) a.refresh() // hat sich inzwischen von selbst verbunden
            else list(it, L("Keine Netzwerke gefunden", "No networks found"))
        }
    }

    private fun network(w: Wifi, n: Wifi.Net) {
        fun connect(password: String?) = job(L("Verbinde mit ${n.ssid}", "Connecting to ${n.ssid}"), L("Einen Moment bitte.", "One moment please.")) { w.connect(n.ssid, password) }
        when {
            n.active || n.known -> AlertDialog.Builder(a).setTitle(n.ssid)
                .setItems(if (n.active) arrayOf(L("Netzwerk entfernen", "Forget network")) else arrayOf(L("Verbinden", "Connect"), L("Netzwerk entfernen", "Forget network"))) { _, i ->
                    if (!n.active && i == 0) connect(null)
                    else a.confirm(L("Netzwerk entfernen?", "Forget network?"), L("Das gespeicherte Passwort für ${n.ssid} wird gelöscht.", "The saved password for ${n.ssid} will be deleted."), L("Entfernen", "Remove")) {
                        if (!w.forget(n.ssid)) a.toast(L("Dieses Netzwerk lässt sich nur in den Android-Einstellungen entfernen", "This network can only be removed in the Android settings"))
                        a.refresh()
                    }
                }.setNegativeButton(L("Abbrechen", "Cancel"), null).show()
            n.enterprise -> android(Settings.ACTION_WIFI_SETTINGS)
            n.secured -> a.input(n.ssid, "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, L("WLAN-Passwort", "Wi-Fi password"),
                { if (it.length < 8) L("Mindestens 8 Zeichen", "At least 8 characters") else null }) { connect(it) }
            else -> connect(null)
        }
    }

    // Benachrichtigungen

    private fun notices() {
        val on = prefs.flag("notify")
        a.toggle(R.drawable.ic_bell, L("Benachrichtigungen anzeigen", "Show notifications"), L("Kurze Hinweise am oberen Rand", "Short notes at the top edge"), on) { local("notify", it); a.refresh() }
        a.slider(R.drawable.ic_volume, L("Benachrichtigungslautstärke", "Notification volume"), prefs.num("notify_volume"), 0) { local("notify_volume", it); Notice.sound(it) }
        for ((key, title) in Notice.KINDS) a.toggle(null, title, null, prefs.flag(key), on) { local(key, it) }
    }

    // Sichern und Wiederherstellen

    private fun backup() {
        val usb = Library.external().isNotEmpty()
        val none = L("Kein USB-Speicher angeschlossen", "No USB storage connected")
        a.header(L("Sicherung", "Backup"))
        a.note(L("Bilder, die du in Home Assistant hochlädst, sind dort gesichert. Die Sicherung auf USB enthält die Einstellungen und die Bilder, die nur auf dem Rahmen liegen, aber keine Passwörter.", "Images you upload in Home Assistant are backed up there. The USB backup contains the settings and the images that are only on the frame, but no passwords."))
        a.row(R.drawable.ic_exp, L("Auf USB-Speicher sichern", "Back up to USB storage"), if (usb) L("Eine vorhandene Sicherung wird ersetzt", "An existing backup is replaced") else none, usb) {
            job(L("Sicherung", "Backup")) { L("Gesichert als ${Transfer(a, prefs).backup()}", "Saved as ${Transfer(a, prefs).backup()}") }
        }
        val last = prefs.backupAt
        a.toggle(R.drawable.ic_backup, L("Automatisch sichern", "Back up automatically"), L("Einmal am Tag auf USB-Stick oder Speicherkarte, wenn sich etwas geändert hat\n", "Once a day to USB stick or SD card if something has changed\n") +
            if (last == 0L) L("Noch keine automatische Sicherung", "No automatic backup yet") else L("Zuletzt geprüft am ", "Last checked on ") + SimpleDateFormat(L("d. MMMM, HH:mm", "MMMM d, HH:mm"), Sprache.format).format(Date(last)), prefs.flag("autobackup")) {
            local("autobackup", it); if (it) local("sicherung", "0")
        }
        a.header(L("Wiederherstellen", "Restore"))
        restore(usb)
        a.row(R.drawable.ic_reset, L("Bilderrahmen zurücksetzen", "Reset frame"), L("Löscht Einstellungen und Kopplung, danach startet die Einrichtung", "Erases settings and pairing, then setup starts")) {
            a.confirm(L("Bilderrahmen zurücksetzen?", "Reset frame?"), L("Einstellungen und Kopplung mit Home Assistant werden gelöscht. Bilder im Ordner ${prefs.folder} und das WLAN bleiben erhalten.", "Settings and pairing with Home Assistant will be erased. Images in ${prefs.folder} and the Wi-Fi connection are kept."), L("Zurücksetzen", "Reset")) {
                prefs.reset(); Credentials(a).clear(); local("login_neu", true); a.finish()
            }
        }
    }

    fun restore(usb: Boolean = Library.external().isNotEmpty()) {
        val none = L("Kein USB-Speicher angeschlossen", "No USB storage connected")
        a.row(R.drawable.ic_imp, L("Von Sicherung wiederherstellen", "Restore from backup"), if (usb) L("Einstellungen werden ersetzt, vorhandene Bilder bleiben", "Settings are replaced, existing images are kept") else none, usb) {
            a.confirm(L("Sicherung wiederherstellen?", "Restore backup?"), L("Die aktuellen Einstellungen werden durch die Sicherung ersetzt.", "The current settings will be replaced by the backup."), L("Wiederherstellen", "Restore")) {
                job(L("Wiederherstellen", "Restore")) { L("Wiederhergestellt, ${Transfer(a, prefs).restore()} Bilder kopiert", "Restored, ${Transfer(a, prefs).restore()} images copied") }
            }
        }
    }

    // Hilfe

    private fun help() {
        a.header(L("Bedienung", "Operation"))
        a.note(L("Tippen auf die Diashow öffnet das Dashboard. Ohne Berührung kehrt der Rahmen nach der eingestellten Zeit zur Diashow zurück.", "Tap the slideshow to open the dashboard. Without a touch the frame returns to the slideshow after the set time."))
        a.note(L("Im Schlafmodus weckt eine Berührung den Rahmen auf.", "In sleep mode a touch wakes the frame."))
        a.note(L("Hältst du in der Diashow etwa eine Sekunde auf das Foto, erscheint das Menü: verbergen, anpassen, Alben, Galerie und Ruhen.", "Hold the photo in the slideshow for about a second to open the menu: hide, adjust, albums, gallery and rest."))
        a.note(L("Die Einstellungen öffnest du in der Diashow oder im Dashboard, indem du 2 Sekunden oben links hältst.", "To open the settings, hold the top left corner for 2 seconds in the slideshow or dashboard."))
        a.row(R.drawable.ic_play, L("Einrichtungsassistent starten", "Start setup assistant"), L("Geht alle Schritte noch einmal durch, vorhandene Angaben bleiben erhalten", "Goes through all steps again, existing entries are kept")) {
            a.startActivity(Intent(a, SetupActivity::class.java)); a.finish()
        }
        a.header(L("Bilder hinzufügen", "Add images"))
        a.note(L("Am einfachsten in Home Assistant: links „Wandpanel“ öffnen und Bilder hochladen. Nach etwa 15 Sekunden erscheinen sie hier. Alternativ über USB-Stick oder Computer unter „Fotos verwalten“, das gilt auch für Videos.", "Easiest in Home Assistant: open “Wandpanel” in the sidebar and upload images. They appear here after about 15 seconds. Alternatively use a USB stick or computer under “Manage photos”, which also works for videos."))
        a.header(L("Mit Home Assistant koppeln", "Pair with Home Assistant"))
        a.note(L("1. In Home Assistant „Wandpanel“ öffnen und „Rahmen koppeln“ drücken.\n2. Hier unter „Home Assistant“ die Adresse von Home Assistant prüfen und dann den Code eingeben.\n3. In Home Assistant unter „Wandpanel“ dem Rahmen ein Panel zuweisen.", "1. Open “Wandpanel” in Home Assistant and press “Pair frame”.\n2. Check the Home Assistant address here under “Home Assistant”, then enter the code.\n3. Assign a panel to the frame in Home Assistant under “Wandpanel”."))
        a.header(L("Wenn etwas nicht klappt", "If something does not work"))
        a.note(L("Prüfe unter „WLAN“ die Verbindung und unter „Home Assistant“ den letzten Abgleich. Unter „Über“ kommst du in die Android-Einstellungen.", "Check the connection under “Wi-Fi” and the last sync under “Home Assistant”. The Android settings are under “About”."))
    }

    // Ueber

    private fun about() {
        val info = a.packageManager.getPackageInfo(a.packageName, 0)
        a.row(R.drawable.ic_tablet, L("Hardware und Modell", "Hardware and model"), "${Build.MANUFACTURER} ${Build.MODEL}, ${Build.HARDWARE}")
        a.row(R.drawable.ic_info, L("Panel-Version", "Panel version"), info.versionName)
        a.row(R.drawable.ic_android, L("Android-Version", "Android version"), L("${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), Sicherheitsstand ${Build.VERSION.SECURITY_PATCH}", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), security patch ${Build.VERSION.SECURITY_PATCH}"))
        val firmware = Build.DISPLAY.replace(Regex("^Panel (?=\\d)"), "Home Assistant Wandpanel ") // Kennung bis 4.0.0
        a.row(R.drawable.ic_code, "Firmware", "$firmware\n© ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} Daniel Lippert")
        val web = try { android.webkit.WebView.getCurrentWebViewPackage()?.versionName } catch (e: Exception) { null }
        a.row(R.drawable.ic_globe, L("WebView-Version", "WebView version"), web ?: "unbekannt")
        a.row(R.drawable.ic_net, L("Netzwerk", "Network"), L("IP-Adresse ${Wifi.address() ?: "keine"}\nMAC-Adresse ${Wifi.mac() ?: "unbekannt"}", "IP address ${Wifi.address() ?: "none"}\nMAC address ${Wifi.mac() ?: "unknown"}"))
        val adb = Settings.Global.getInt(a.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        a.toggle(R.drawable.ic_bug, L("ADB-Zugang", "ADB access"), L("Zugriff auf das Android-System über ein Kabel zum Computer", "Access to the Android system through a cable to the computer"), adb) {
            root("settings put global adb_enabled ${if (it) 1 else 0}")
        }
        a.row(R.drawable.ic_android, L("Android-Einstellungen", "Android settings"), L("Alle Einstellungen des Systems", "All system settings")) { android(Settings.ACTION_SETTINGS) }
        a.row(R.drawable.ic_license, L("Drittanbieterverweise", "Third-party notices"), L("Verwendete Symbole und Marken", "Icons and trademarks used")) {
            AlertDialog.Builder(a).setTitle(L("Drittanbieterverweise", "Third-party notices"))
                .setMessage(L("Symbole: Material Design Icons (pictogrammers.com), Apache License 2.0\n\nKotlin-Standardbibliothek, Apache License 2.0\n\nHome Assistant ist eine Marke der Open Home Foundation.", "Icons: Material Design Icons (pictogrammers.com), Apache License 2.0\n\nKotlin standard library, Apache License 2.0\n\nHome Assistant is a trademark of the Open Home Foundation."))
                .setPositiveButton("Ok", null).show()
        }
    }

    private fun android(action: String) = ReturnButton.leave(a) { a.startActivity(Intent(action)) }
}
