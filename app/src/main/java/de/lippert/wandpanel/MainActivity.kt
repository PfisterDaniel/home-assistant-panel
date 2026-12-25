package de.lippert.wandpanel

import android.Manifest
import android.app.Activity
import java.io.File
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import java.util.TimeZone

class MainActivity : Activity() {
    private enum class Mode { SLIDES, DASHBOARD, STANDBY }

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var slides: Slideshow
    private lateinit var dashboard: Dashboard
    private lateinit var black: View
    private lateinit var sync: Sync
    private var mode: Mode? = null
    private var swallow = false
    private var resumed = false
    private var pairing = false
    private var downX = 0f
    private var downY = 0f

    private val idle = Runnable { if (keyboardOpen()) touchIdle() else rest() }
    private val settings = Runnable {
        swallow = true
        startActivity(Intent(this, SettingsActivity::class.java))
    }
    /** Lange halten: Menue zum gerade gezeigten Foto. */
    private val menu = Runnable { if (mode == Mode.SLIDES) { held = true; showMenu() } }
    private var held = false
    private var dialog: AlertDialog? = null
    private val closeMenu = Runnable { dialog?.dismiss() }
    private var saving = false
    private var retryBackup = 0L

    private val clock = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            checkZone()
            if (mode != Mode.DASHBOARD) rest()
            watch()
        }
    }
    private val media = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val on = i.action == Intent.ACTION_MEDIA_MOUNTED
            tell("n_transfer", if (on) L("USB-Speicher angeschlossen", "USB storage connected") else L("USB-Speicher entfernt", "USB storage removed"))
            if (prefs.flag("external")) slides.reload()
        }
    }
    private lateinit var notice: Notice
    private var applied = ""
    private var appliedUrl = ""
    private var offline = false
    private var full = false
    private var badTime = false
    private var alarmed = false // Dashboard war offen, als ein Alarm kam

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        prefs = Prefs(this)
        prefs.apply(intent)
        if (!getSharedPreferences("panel", MODE_PRIVATE).contains("brightness"))
            prefs.local("brightness", (Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 180) * 100 / 255).coerceIn(1, 100))
        applied = state(); appliedUrl = page()
        notice = Notice(this, prefs)
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        slides = Slideshow(this, prefs)
        dashboard = Dashboard(this, prefs)
        sync = Sync.get(this)
        sync.images = { added ->
            if (added < 0) slides.widgets() else {
                slides.reload()
                if (added > 0) tell("n_photos", if (added == 1) L("Ein neues Foto", "One new photo") else L("$added neue Fotos", "$added new photos"))
            }
        }
        sync.settings = { changed() }
        if (intent.getBooleanExtra("login", false)) dashboard.loginChanged()
        pair(intent)
        black = View(this).apply { setBackgroundColor(Color.BLACK) }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            listOf(dashboard, slides, black).forEach {
                it.visibility = View.INVISIBLE
                addView(it, FrameLayout.LayoutParams(-1, -1))
            }
            addView(notice, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = 24 })
        })
        if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 1)
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) = slides.reload()

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        prefs.apply(i)
        if (i.getBooleanExtra("login", false)) dashboard.loginChanged()
        changed()
        pair(i)
    }

    private fun pair(i: Intent) {
        val code = i.getStringExtra("code")?.trim()
        i.removeExtra("code")
        pairing = !code.isNullOrEmpty()
        if (!code.isNullOrEmpty()) sync.pair(code) { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
    }

    private fun page() = prefs.url + prefs.flag("kiosk") + prefs.lean + prefs.pages

    private fun state() = page() + prefs.settings().toString() + prefs.folder + prefs.zone + prefs.hidden.hashCode() + prefs.views + prefs.albums + prefs.flag("external") + prefs.flag("h24")

    /** Neue Werte uebernehmen, egal ob aus den Einstellungen, per Intent oder aus Home Assistant. */
    private fun changed() {
        if (getSharedPreferences("panel", MODE_PRIVATE).getBoolean("login_neu", false)) {
            prefs.local("login_neu", false)
            dashboard.loginChanged()
        }
        val now = state()
        if (now == applied) return
        applied = now
        if (page() != appliedUrl) { appliedUrl = page(); dashboard.reload() } else dashboard.theme()
        if (mode != Mode.DASHBOARD) warmUp(3000)
        Backlight.level(prefs.num("brightness"))
        slides.reload()
        if (resumed) { if (mode == Mode.DASHBOARD) touchIdle() else rest() }
    }

    private fun tell(kind: String, text: String) = notice.show(kind, text, mode == Mode.STANDBY || !resumed)

    /** Einmal je Minute: Verbindung, Speicherplatz und Uhr pruefen, jeweils nur bei Aenderung melden. */
    private fun watch() {
        autoBackup()
        val off = prefs.token != null && Sync.failures >= 4
        if (off != offline) { offline = off; tell("n_network", if (off) L("Home Assistant ist nicht erreichbar", "Home Assistant cannot be reached") else L("Home Assistant ist wieder erreichbar", "Home Assistant is available again")) }
        val low = filesDir.usableSpace < 500L shl 20
        if (low != full) { full = low; if (low) tell("n_storage", L("Der Speicher ist fast voll", "Storage is almost full")) }
        val wrong = System.currentTimeMillis() < 1_790_000_000_000L // vor September 2026 geht die Uhr sicher falsch
        if (wrong != badTime) { badTime = wrong; if (wrong) tell("n_time", L("Datum und Uhrzeit stimmen nicht", "Date and time are wrong")) }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        ReturnButton.hide()
        registerReceiver(clock, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        registerReceiver(media, IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
            addDataScheme("file")
        })
        mode = null
        checkZone()
        if (prefs.needsSetup && !pairing) { startActivity(Intent(this, SetupActivity::class.java)); return }
        changed()
        // Direkt nach der Einrichtung das Ergebnis zeigen, auch wenn gerade Schlafenszeit ist
        if (SetupActivity.finished || alarmed) { SetupActivity.finished = false; alarmed = false; go(Mode.DASHBOARD) } else rest()
        sync.start()
        Alarm.raise(this)
    }

    override fun onPause() {
        resumed = false
        unregisterReceiver(clock)
        unregisterReceiver(media)
        ui.removeCallbacks(idle)
        ui.removeCallbacks(settings)
        ui.removeCallbacks(menu)
        dialog?.dismiss()
        slides.stop()
        ui.removeCallbacks(warm)
        dashboard.hide()
        if (mode == Mode.STANDBY) light(true)
        alarmed = mode == Mode.DASHBOARD && Alarm.now != null
        mode = null
        super.onPause()
    }

    override fun onWindowFocusChanged(focus: Boolean) {
        super.onWindowFocusChanged(focus)
        if (focus) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    private fun checkZone() {
        if (TimeZone.getDefault().id != prefs.zone) Backlight.timeZone(prefs.zone)
    }

    /** Ruhezustand: im Zeitfenster Standby, sonst Diashow. */
    private fun rest() = go(if (resting || prefs.sleeping()) Mode.STANDBY else Mode.SLIDES)

    private fun go(new: Mode) {
        if (!resumed || new == mode) return
        val old = mode
        mode = new
        Log.i("Wandpanel", "Modus $old -> $new")
        ui.removeCallbacks(idle)
        if (new != Mode.SLIDES) dialog?.dismiss()
        dashboard.visibility = if (new == Mode.DASHBOARD) View.VISIBLE else View.INVISIBLE
        slides.visibility = if (new == Mode.SLIDES) View.VISIBLE else View.INVISIBLE
        black.visibility = if (new == Mode.STANDBY) View.VISIBLE else View.INVISIBLE
        if (new == Mode.SLIDES) slides.start() else slides.stop()
        if (new == Mode.DASHBOARD) { dashboard.show(); touchIdle() } else if (old == Mode.DASHBOARD) dashboard.hide()
        light(new != Mode.STANDBY)
        if (new != Mode.DASHBOARD) warmUp(5000)
    }

    /** Dashboard hinter der Diashow vorladen, damit es beim Antippen fertig ist. */
    private val warm = Runnable {
        if (!resumed || mode == Mode.DASHBOARD || !dashboard.cold) return@Runnable
        dashboard.visibility = View.VISIBLE // liegt verdeckt unter Diashow oder Schwarzbild
        dashboard.warm { if (mode != Mode.DASHBOARD) dashboard.visibility = View.INVISIBLE; warmUp(20_000) }
    }

    private fun warmUp(delay: Long) {
        ui.removeCallbacks(warm)
        if (dashboard.cold) ui.postDelayed(warm, delay)
    }

    private fun light(on: Boolean) {
        window.attributes = window.attributes.apply {
            screenBrightness = if (on) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else 0f
        }
        Backlight.set(on)
    }

    /** Beim Tippen auf der Bildschirmtastatur kommen hier keine Beruehrungen an, daher nicht umschalten. */
    private fun keyboardOpen(): Boolean {
        val r = Rect()
        window.decorView.getWindowVisibleDisplayFrame(r)
        return window.decorView.height - r.bottom > 150
    }

    private fun touchIdle() {
        ui.removeCallbacks(idle)
        ui.postDelayed(idle, prefs.idleSeconds * 1000L)
    }

    /**
     * Tippen in Diashow oder Standby oeffnet das Dashboard, ohne dort etwas auszuloesen.
     * Zwei Sekunden links oben halten oeffnet die Einstellungen.
     */
    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                Slideshow.touched = System.currentTimeMillis()
                swallow = mode != Mode.DASHBOARD
                downX = e.x; downY = e.y
                if (e.x < 100 && e.y < 100 && mode != Mode.STANDBY) ui.postDelayed(settings, 2000)
                else if (mode == Mode.SLIDES) ui.postDelayed(menu, 800)
                held = false
                if (mode == Mode.STANDBY) { resting = false; go(Mode.DASHBOARD) }
            }
            MotionEvent.ACTION_MOVE ->
                if (Math.hypot((e.x - downX).toDouble(), (e.y - downY).toDouble()) > 30) { ui.removeCallbacks(settings); ui.removeCallbacks(menu) }
            MotionEvent.ACTION_UP -> {
                ui.removeCallbacks(settings)
                ui.removeCallbacks(menu)
                if (mode == Mode.SLIDES && !held) go(Mode.DASHBOARD)
            }
            MotionEvent.ACTION_CANCEL -> { ui.removeCallbacks(settings); ui.removeCallbacks(menu) }
        }
        if (mode == Mode.DASHBOARD) touchIdle()
        return if (swallow) true else super.dispatchTouchEvent(e)
    }

    private fun showMenu() {
        slides.stop()
        val files = slides.shown
        val items = mutableListOf<Pair<String, () -> Unit>>()
        fun photo(run: (File) -> Unit): () -> Unit = {
            if (files.size == 1) run(files[0])
            else list(L("Welches Foto?", "Which photo?"), files.indices.map { i -> (if (i == 0) L("Links", "Left") else if (i == files.size - 1) L("Rechts", "Right") else if (files.size == 3) L("Mitte", "Center") else L("${i + 1}. von links", "No. ${i + 1} from the left")) to { run(files[i]) } })
        }
        if (files.isNotEmpty()) {
            items += L("Foto verbergen", "Hide photo") to photo { prefs.local("hidden", prefs.hidden + it.path); changed(); Toast.makeText(this, L("Verborgen. Zurückholen unter „Galerie“, Filter „Ausgeblendet“.", "Hidden. Bring it back under “Gallery”, filter “Hidden”."), Toast.LENGTH_LONG).show() }
            if (files.any { !Library.isVideo(it) }) items += L("Foto anpassen", "Adjust photo") to photo { settings("anpassen", it) }
            items += L("In Alben aufnehmen", "Add to albums") to photo { f -> watchDialog(Albums.assign(this, prefs, f) { changed() }) }
            items += L("Nächstes Foto", "Next photo") to { }
        }
        items += L("Album abspielen", "Play album") to {
            val names = listOf("") + Albums.all(prefs).keys
            list(L("Album abspielen", "Play album"), names.map { n -> (if (n == prefs.text("album")) "✓  " else "") + n.ifEmpty { Albums.ALL } to { prefs.set("album", n); changed() } })
        }
        if (prefs.token != null) items += L("Fotos vom Handy senden", "Send photos from a phone") to { startActivity(Intent(this, GuestActivity::class.java)) }
        items += L("Galerie", "Gallery") to { settings("galerie") }
        items += L("Ruhen", "Rest") to { resting = true; rest() }
        items += L("Einstellungen", "Settings") to { settings(null) }
        list(L("Diashow", "Slideshow"), items)
    }

    private fun settings(page: String?, f: File? = null) =
        startActivity(Intent(this, SettingsActivity::class.java).putExtra("seite", page).putExtra("datei", f?.path))

    private fun list(title: String, items: List<Pair<String, () -> Unit>>) = watchDialog(
        AlertDialog.Builder(this).setTitle(title).setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.setNegativeButton(L("Abbrechen", "Cancel"), null).show())

    /** Diashow haelt an, solange ein Dialog offen ist. Ohne Bedienung schliesst er sich. */
    private fun watchDialog(d: AlertDialog) {
        slides.stop()
        dialog = d
        ui.removeCallbacks(closeMenu)
        ui.postDelayed(closeMenu, 60_000)
        d.setOnDismissListener {
            ui.post { if (dialog === d) { dialog = null; if (resumed && mode == Mode.SLIDES) slides.start() } }
        }
    }

    /** Einmal am Tag, sobald ein Speicher steckt. Nach einem Fehler erst in einer Stunde wieder. */
    private fun autoBackup() {
        val now = System.currentTimeMillis()
        if (!prefs.flag("autobackup") || saving || now < retryBackup || now - prefs.backupAt in 0..86_400_000L || Library.external().isEmpty()) return
        saving = true
        Thread {
            val error = try { if (Transfer(applicationContext, prefs).auto()) Log.i("Wandpanel", "Automatisch gesichert"); null } catch (e: Exception) { Log.w("Wandpanel", "Automatische Sicherung", e); e.message ?: "unbekannter Fehler" }
            ui.post {
                saving = false
                if (error != null) { retryBackup = now + 3_600_000; tell("n_backup", L("Sicherung fehlgeschlagen: $error", "Backup failed: $error")) }
            }
        }.start()
    }

    override fun onUserInteraction() { if (mode == Mode.DASHBOARD) touchIdle() }

    companion object {
        /** Von Hand schlafen gelegt, bis jemand den Rahmen beruehrt. */
        @Volatile var resting = false

        /** Ohne Klassennamen, sonst legt Android eine zweite Instanz neben dem Startbildschirm an. */
        fun home(c: Context): Intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .setPackage(c.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    override fun onBackPressed() { if (mode == Mode.DASHBOARD) dashboard.back() }
}
