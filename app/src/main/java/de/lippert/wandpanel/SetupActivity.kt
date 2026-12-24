package de.lippert.wandpanel

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.TextView
import org.json.JSONObject

/** Einrichtungsassistent fuer einen neuen oder zurueckgesetzten Rahmen. Nutzt Bausteine und Inhalte der Einstellungen. */
class SetupActivity : SettingsActivity() {
    private class Step(val icon: Int, val title: String, val info: String, val content: () -> Unit, val next: () -> Unit)

    private val steps = listOf(
        Step(R.drawable.ic_frame, L("Willkommen", "Welcome"), L("In wenigen Schritten ist dein Bilderrahmen startklar. Alles lässt sich später in den Einstellungen ändern.", "Your frame is ready in a few steps. Everything can be changed later in the settings."), ::welcome, ::forward),
        Step(R.drawable.ic_wifi, L("WLAN", "Wi-Fi"), L("Der Rahmen braucht WLAN für Home Assistant, neue Bilder und die richtige Uhrzeit.", "The frame needs Wi-Fi for Home Assistant, new images and the correct time."), ::network, ::afterNetwork),
        Step(R.drawable.ic_clock, L("Datum und Zeit", "Date and time"), L("Prüfe Uhrzeit und Zeitzone. Danach richtet sich auch der Schlafmodus.", "Check time and time zone. Sleep mode depends on them too."), { pages.dateTime() }, ::forward),
        Step(R.drawable.ic_person, L("Dein Bilderrahmen", "Your frame"), L("Unter diesem Namen erscheint der Rahmen in Home Assistant.", "The frame appears in Home Assistant under this name."), ::frame, ::saveFrame),
        Step(R.drawable.ic_home, "Home Assistant", L("Wähle dein Home Assistant aus. Den Code bekommst du dort: links „Wandpanel“ öffnen und „Rahmen koppeln“ drücken.", "Choose your Home Assistant. You get the code there: open “Wandpanel” in the sidebar and press “Pair frame”."), ::home, ::pair),
        Step(R.drawable.ic_show, L("Fertig", "Done"), L("Dein Bilderrahmen ist eingerichtet.", "Your frame is set up."), ::summary, ::done),
    )
    private var step = 0
    private var busy = false
    private var discovery: Discovery? = null

    /** Eingaben ueberstehen das Neuzeichnen einer Seite. Der Code wird nie gespeichert. */
    private val typed = mutableMapOf<String, String>()
    private lateinit var picture: LinearLayout
    private lateinit var back: TextView
    private lateinit var next: TextView
    private lateinit var wait: ProgressBar

    override fun layout() {
        step = prefs.setupStep.coerceIn(steps.indices)
        if (step == 0) Thread { if (Wifi(this).turnOn()) Wifi(this).scan() }.start() // Netzwerke sind dann beim zweiten Schritt schon da
        picture = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setBackgroundColor(ACCENT); setPadding(dp(32), dp(32), dp(32), dp(32)) }
        title.textSize = 24f
        back = button(L("Zurück", "Back"), false) { onBackPressed() }
        next = button(L("Weiter", "Next"), true) { if (!busy) steps[step].next() }
        wait = ProgressBar(this)
        setContentView(LinearLayout(this).apply {
            setBackgroundColor(Color.WHITE)
            addView(picture, LinearLayout.LayoutParams(dp(400), -1))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(24), dp(8), dp(16), 0)
                    addView(title, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(action, LinearLayout.LayoutParams(dp(56), dp(56)))
                }, LinearLayout.LayoutParams(-1, dp(72)))
                addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
                addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(24), dp(12), dp(24), dp(16))
                    addView(back)
                    addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
                    addView(wait, LinearLayout.LayoutParams(dp(32), dp(32)).apply { rightMargin = dp(16) })
                    addView(next)
                })
            }, LinearLayout.LayoutParams(0, -1, 1f))
        })
    }

    private fun button(label: String, main: Boolean, click: () -> Unit) = text(label, 18f, if (main) Color.WHITE else ACCENT, true).apply {
        gravity = Gravity.CENTER
        minWidth = dp(140); minHeight = dp(52)
        setPadding(dp(28), 0, dp(28), 0)
        background = ripple(if (main) ACCENT else null, dp(26))
        setOnClickListener { click() }
    }

    override fun received() = Unit // Eingaben nicht verwerfen

    override fun render(top: Boolean) {
        val s = steps[step]
        stopSearch()
        picture.removeAllViews()
        picture.addView(icon(s.icon, Color.WHITE), LinearLayout.LayoutParams(dp(112), dp(112)))
        picture.addView(text(s.info, 18f, Color.WHITE).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(32) })
        picture.addView(LinearLayout(this).apply {
            contentDescription = L("Schritt ${step + 1} von ${steps.size}", "Step ${step + 1} of ${steps.size}")
            for (i in steps.indices) addView(View(context).apply { background = ripple(if (i == step) Color.WHITE else 0x66FFFFFF, dp(5)) },
                LinearLayout.LayoutParams(dp(if (i == step) 28 else 10), dp(10)).apply { marginStart = dp(4); marginEnd = dp(4) })
        }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(40) })
        title.text = s.title
        action.visibility = View.GONE
        next.text = L("Weiter", "Next")
        back.visibility = if (step == 0) View.INVISIBLE else View.VISIBLE
        working(false)
        val y = scroll.scrollY
        box.removeAllViews()
        s.content()
        scroll.post { scroll.scrollTo(0, if (top) 0 else y) }
    }

    private fun go(n: Int) {
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(box.windowToken, 0)
        step = n
        prefs.local("schritt", n)
        open(0)
    }

    private fun forward() = go(step + 1)

    override fun onBackPressed() { if (!busy && step > 0) go(step - 1) }
    override fun onUserInteraction() = Unit // Assistent bleibt offen, bis er fertig ist
    override fun onPause() { stopSearch(); super.onPause() }

    private fun working(on: Boolean) {
        busy = on
        wait.visibility = if (on) View.VISIBLE else View.INVISIBLE
        next.alpha = if (on) .5f else 1f
    }

    /** Wie work(), sperrt aber solange die Knoepfe. */
    private fun <T> run(job: () -> T, done: (T) -> Unit) {
        working(true)
        Thread {
            val r = try { Result.success(job()) } catch (e: Exception) { Log.w("Wandpanel", "Einrichtung", e); Result.failure(e) }
            runOnUiThread { if (!isDestroyed) { working(false); r.fold(done) { toast(L("Home Assistant ist unter dieser Adresse nicht erreichbar", "Home Assistant cannot be reached at this address")) } } }
        }.start()
    }

    private fun field(key: String, label: String, value: String, type: Int, last: Boolean = false, info: String? = null, max: Int = 255): EditText {
        box.addView(text(label, 15f, ACCENT, true).apply { setPadding(dp(28), dp(12), dp(28), 0) })
        val e = EditText(this).apply {
            inputType = type
            setSingleLine()
            textSize = 20f
            filters = arrayOf(android.text.InputFilter.LengthFilter(max))
            imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or if (last) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT
            contentDescription = label
            setText(typed[key] ?: value)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: Editable) { typed[key] = s.toString() }
            })
            // Haken der Bildschirmtastatur oder Eingabetaste einer angeschlossenen Tastatur
            if (last) setOnEditorActionListener { _, id, key ->
                val enter = id == EditorInfo.IME_ACTION_DONE || key?.keyCode == KeyEvent.KEYCODE_ENTER
                if (enter && (key == null || key.action == KeyEvent.ACTION_DOWN) && !busy) steps[step].next()
                enter
            }
        }
        typed[key] = e.text.toString()
        box.addView(e, LinearLayout.LayoutParams(-1, -2).apply { marginStart = dp(24); marginEnd = dp(24) })
        if (info != null) box.addView(text(info, 15f, SUB).apply { setPadding(dp(28), 0, dp(28), 0) })
        return e
    }

    private fun typed(key: String) = typed[key].orEmpty().trim()

    // Schritte

    private fun welcome() {
        next.text = L("Los geht’s", "Let’s go")
        pages.language()
        pages.restore()
    }

    /** WLAN schaltet sich im Assistenten einmal von selbst ein, danach gilt der Schalter. */
    private var wifiOn = false
    private fun network() {
        val wifi = Wifi(this)
        if (!wifi.enabled && !wifiOn) {
            wifiOn = true
            next.text = L("Überspringen", "Skip")
            row(R.drawable.ic_wifi, L("WLAN", "Wi-Fi"), L("Wird eingeschaltet …", "Turning on …"))
            work({ wifi.turnOn() }) { refresh() }
            return
        }
        wifiOn = true
        val connected = wifi.current != null
        if (!connected) next.text = L("Überspringen", "Skip")
        pages.wifi()
    }

    private fun afterNetwork() {
        if (Wifi(this).current != null) forward()
        else confirm(L("Ohne WLAN fortfahren?", "Continue without Wi-Fi?"), L("Dashboard, neue Bilder und die automatische Uhrzeit funktionieren dann nicht.", "Dashboard, new images and automatic time will not work."), L("Fortfahren", "Continue")) { forward() }
    }

    private lateinit var nameField: EditText
    private fun frame() {
        val words = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        nameField = field("name", "Name", prefs.name, words, max = 60)
        field("place", L("Ort (optional)", "Location (optional)"), prefs.place, words, true, L("Zum Beispiel Flur oder Erdgeschoss", "For example hallway or ground floor"), 60)
    }

    private fun saveFrame() {
        if (typed("name").isEmpty()) { nameField.error = L("Bitte einen Namen eingeben", "Please enter a name"); nameField.requestFocus(); return }
        prefs.set(JSONObject().put("name", typed("name")).put("place", typed("place")))
        forward()
    }

    private lateinit var urlField: EditText
    private lateinit var codeField: EditText
    private lateinit var foundList: LinearLayout
    private lateinit var addressBox: LinearLayout
    private lateinit var otherRow: View
    private val options = linkedMapOf<String, RadioButton>()

    private fun home() {
        val paired = prefs.token != null
        options.clear()
        header(L("Im Netzwerk gefunden", "Found on the network"))
        foundList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(foundList)
        note(L("Suche nach Home Assistant …", "Searching for Home Assistant …"))
        val hint = box.getChildAt(box.childCount - 1) as TextView
        otherRow = row(R.drawable.ic_plus, L("Andere Adresse eingeben", "Enter another address")) { showAddress(); urlField.requestFocus() }
        val from = box.childCount
        urlField = field("url", L("Adresse von Home Assistant", "Home Assistant address"), if (prefs.hasServer) prefs.server else "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI,
            info = L("Zum Beispiel http://192.168.1.10:8123", "For example http://192.168.1.10:8123"))
        urlField.addTextChangedListener(object : TextWatcher { // eine getippte Adresse hebt die Auswahl auf
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable) = mark()
        })
        val views = (from until box.childCount).map { box.getChildAt(it) }
        addressBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        for (v in views) { box.removeView(v); addressBox.addView(v) }
        box.addView(addressBox)
        codeField = field("code", L("Kopplungscode", "Pairing code"), "", InputType.TYPE_CLASS_NUMBER, true,
            if (paired) L("Der Rahmen ist schon gekoppelt. Einen Code brauchst du nur, um neu zu koppeln.", "The frame is already paired. You only need a code to pair again.") else L("6 Ziffern, 10 Minuten gültig", "6 digits, valid for 10 minutes"), 6)
        search(hint)
    }

    private fun showAddress() { addressBox.visibility = View.VISIBLE; otherRow.visibility = View.GONE }

    private fun choose(url: String) = urlField.setText(url)

    private fun mark() { for ((url, option) in options) option.isChecked = url == Prefs.host(typed("url")) }

    /** Gefundene Instanzen zur Auswahl anbieten. Die erste ist gewaehlt, solange noch keine Adresse feststeht. */
    private fun search(hint: TextView) {
        val list = foundList
        discovery = Discovery(this) { i ->
            val url = Prefs.host(i.url) ?: return@Discovery
            if (isDestroyed || list !== foundList || url in options) return@Discovery
            hint.visibility = View.GONE
            val v = row(R.drawable.ic_home, i.name, url + if (i.version.isEmpty()) "" else "  ·  Version ${i.version}") { choose(url) } as LinearLayout
            options[url] = RadioButton(this).apply { isClickable = false; isFocusable = false; buttonTintList = ColorStateList.valueOf(ACCENT) }
            v.addView(options[url])
            box.removeView(v)
            list.addView(v)
            if (typed("url").isEmpty()) choose(url) else mark()
        }.also { it.start() }
        list.postDelayed({
            if (isDestroyed || list !== foundList) return@postDelayed
            if (options.isEmpty()) hint.text = L("Kein Home Assistant gefunden. Die Suche läuft weiter, du kannst die Adresse auch selbst eingeben.", "No Home Assistant found. The search continues, you can also enter the address yourself.")
            if (options.values.none { it.isChecked }) showAddress()
        }, 8_000)
    }

    private fun stopSearch() { discovery?.stop(); discovery = null }

    private fun pair() {
        val code = typed("code")
        val base = Prefs.host(typed("url")) ?: run { showAddress(); urlField.error = L("Zum Beispiel http://192.168.1.10:8123", "For example http://192.168.1.10:8123"); urlField.requestFocus(); return }
        if (code.isNotEmpty() && code.length != 6) { codeField.error = L("Der Code hat 6 Ziffern", "The code has 6 digits"); codeField.requestFocus(); return }
        prefs.connect(base)
        if (code.isEmpty()) {
            if (prefs.token != null) forward()
            else confirm(L("Ohne Kopplung fortfahren?", "Continue without pairing?"), L("Bilder und Einstellungen aus Home Assistant kommen dann nicht an. Koppeln kannst du später in den Einstellungen.", "Images and settings from Home Assistant will not arrive. You can pair later in the settings."), L("Fortfahren", "Continue")) { forward() }
            return
        }
        working(true)
        val before = prefs.token
        Sync.get(this).pair(code) { m ->
            if (isDestroyed) return@pair
            working(false)
            when {
                prefs.token != before -> { toast(m); typed.clear(); forward() }
                m.startsWith(L("Kopplungscode", "Pairing code")) -> { codeField.error = m; codeField.requestFocus() }
                else -> toast(m)
            }
        }
    }

    private fun summary() {
        next.text = L("Fertig", "Done")
        row(R.drawable.ic_person, prefs.name.ifEmpty { L("Bilderrahmen", "Photo frame") }, prefs.place)
        row(R.drawable.ic_wifi, L("WLAN", "Wi-Fi"), Wifi(this).current?.let { L("Verbunden mit $it", "Connected to $it") } ?: L("Nicht verbunden", "Not connected"))
        row(R.drawable.ic_home, "Home Assistant", if (prefs.token != null) L("Gekoppelt", "Paired") else L("Nicht gekoppelt", "Not paired"))
        header(L("So geht es weiter", "What’s next"))
        note(L("Bilder lädst du in Home Assistant unter „Wandpanel“ hoch.\nDort weist du dem Rahmen auch sein Panel zu.\nTippen auf die Diashow öffnet das Panel.\n2 Sekunden oben links halten öffnet die Einstellungen.", "Upload images in Home Assistant under “Wandpanel”.\nYou also assign the panel to the frame there.\nTap the slideshow to open the panel.\nHold the top left corner for 2 seconds to open the settings."))
    }

    private fun done() {
        prefs.local("eingerichtet", true)
        prefs.local("schritt", 0)
        Log.i("Wandpanel", "Einrichtung abgeschlossen")
        finished = true
        finish()
    }

    companion object {
        var finished = false
    }
}
