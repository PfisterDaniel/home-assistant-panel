package de.lippert.wandpanel

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.text.method.SingleLineTransformationMethod
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Einstellungen: links die Bereiche, rechts deren Punkte. Aenderungen gelten sofort. Inhalte in SettingsPages.kt. */
open class SettingsActivity : Activity() {
    lateinit var prefs: Prefs
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var side: LinearLayout
    protected lateinit var title: TextView
    protected lateinit var action: ImageView
    protected lateinit var scroll: ScrollView
    lateinit var box: LinearLayout
    protected lateinit var pages: SettingsPages
    private var section = 0
    private var sub: (() -> Unit)? = null
    private var parent: (() -> Unit)? = null
    /** Direkt aus der Diashow geoeffnet, Zurueck fuehrt dorthin. */
    private var single = false
    private val leave = Runnable { finish() }

    /** Zaehlt Seitenwechsel, damit spaete Hintergrundergebnisse nicht auf der falschen Seite landen. */
    var page = 0
        private set

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        prefs = Prefs(this)
        pages = SettingsPages(this)
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(32)) }
        scroll = ScrollView(this).apply { addView(box); isFocusableInTouchMode = true; defaultFocusHighlightEnabled = false; descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS }
        title = text("", 20f, TEXT, true)
        action = icon(R.drawable.ic_plus, TEXT).apply { background = ripple(null); setPadding(dp(12), dp(12), dp(12), dp(12)) }
        layout()
        open(state?.getInt("section") ?: 0)
        if (state == null) intent.getStringExtra("seite")?.let { open(2); single = true; pages.start(it, intent.getStringExtra("datei")) }
    }

    protected open fun layout() {
        side = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(12)) }
        val bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            elevation = dp(2).toFloat()
            addView(icon(R.drawable.ic_back, TEXT).apply {
                contentDescription = L("Zurück", "Back")
                background = ripple(null)
                setPadding(dp(16), dp(16), dp(16), dp(16))
                setOnClickListener { onBackPressed() }
            }, LinearLayout.LayoutParams(dp(64), dp(64)))
            addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            addView(action, LinearLayout.LayoutParams(dp(56), dp(56)))
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            addView(bar, LinearLayout.LayoutParams(-1, dp(64)))
            addView(LinearLayout(context).apply {
                addView(ScrollView(context).apply { setBackgroundColor(0xFFEDEFF1.toInt()); addView(side) }, LinearLayout.LayoutParams(dp(340), -1))
                addView(scroll, LinearLayout.LayoutParams(0, -1, 1f))
            }, LinearLayout.LayoutParams(-1, 0, 1f))
        })
    }

    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putInt("section", section) }

    override fun onResume() { super.onResume(); ReturnButton.hide(); immersive(); onUserInteraction(); refresh(); Sync.get(this).page = ::received }
    override fun onPause() { Sync.get(this).page = {}; ui.removeCallbacks(leave); super.onPause() }

    /** Neue Werte aus Home Assistant bei offener Seite. */
    protected open fun received() = refresh()

    override fun onWindowFocusChanged(focus: Boolean) { super.onWindowFocusChanged(focus); if (focus) immersive() }

    /** Nach fuenf Minuten ohne Beruehrung zurueck zur Diashow. */
    override fun onUserInteraction() { ui.removeCallbacks(leave); ui.postDelayed(leave, 300_000) }

    override fun onBackPressed() { val p = parent; if (p != null) openSub(p) else if (single && sub != null) finish() else if (sub != null) open(section) else finish() }

    private fun immersive() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    fun open(index: Int) { single = false; section = index; sub = null; parent = null; draw(true) }

    /** Unterseite im gleichen Bereich, Zurueck fuehrt zu from oder zum Bereich. */
    fun openSub(content: () -> Unit) = openSub(null, content)
    fun openSub(from: (() -> Unit)?, content: () -> Unit) { parent = from; sub = content; draw(true) }

    /** Gleiche Seite mit neuen Werten zeichnen. */
    fun refresh() = draw(false)

    private fun draw(top: Boolean) { page++; render(top) }

    protected open fun render(top: Boolean) {
        side.removeAllViews()
        pages.all.forEachIndexed { i, p ->
            val on = i == section
            side.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), 0, dp(12), 0)
                background = ripple(if (on) 0xFFCBE9F8.toInt() else null, dp(28))
                addView(icon(p.icon, if (on) ACCENT else TEXT), LinearLayout.LayoutParams(dp(24), dp(24)))
                addView(text(p.title, 18f, if (on) ACCENT else TEXT, true).apply { setPadding(dp(16), 0, 0, 0) })
                setOnClickListener { open(i) }
            }, LinearLayout.LayoutParams(-1, dp(56)).apply { bottomMargin = dp(4) })
        }
        title.text = L("Einstellungen", "Settings")
        action.visibility = View.GONE
        val y = scroll.scrollY
        box.removeAllViews()
        (sub ?: pages.all[section].content)()
        scroll.post { scroll.scrollTo(0, if (top) 0 else y) }
    }

    fun title(t: String) { title.text = t }

    fun action(icon: Int, label: String, run: () -> Unit) {
        action.setImageResource(icon); action.contentDescription = label; action.visibility = View.VISIBLE
        action.setOnClickListener { run() }
    }

    // Bausteine

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    fun text(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun icon(id: Int, color: Int) = ImageView(this).apply { setImageResource(id); imageTintList = ColorStateList.valueOf(color) }

    fun ripple(color: Int?, radius: Int = 0): RippleDrawable {
        fun shape(c: Int) = GradientDrawable().apply { setColor(c); cornerRadius = radius.toFloat() }
        return RippleDrawable(ColorStateList.valueOf(0x22000000), color?.let(::shape), shape(Color.WHITE))
    }

    fun header(t: String) {
        if (box.childCount > 0) box.addView(View(this).apply { setBackgroundColor(0xFFE0E0E0.toInt()) }, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(8) })
        box.addView(text(t, 15f, ACCENT, true).apply { setPadding(dp(16), dp(16), dp(16), dp(4)) })
    }

    fun note(t: String) = box.addView(text(t, 16f, SUB).apply { setPadding(dp(80), dp(12), dp(24), dp(12)); setLineSpacing(0f, 1.2f) })

    private fun base(icon: Int?, enabled: Boolean, click: (() -> Unit)?) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(64)
        setPadding(dp(24), dp(10), dp(24), dp(10))
        if (icon != null) addView(icon(icon, TEXT), LinearLayout.LayoutParams(dp(24), dp(24))) else addView(View(context), LinearLayout.LayoutParams(dp(24), 1))
        alpha = if (enabled) 1f else .45f
        if (enabled && click != null) { background = ripple(null); setOnClickListener { click() } }
        box.addView(this, LinearLayout.LayoutParams(-1, -2))
    }

    private fun LinearLayout.labels(title: String, info: String?) = addView(LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(32), 0, dp(16), 0)
        addView(text(title, 18f, TEXT, true))
        if (!info.isNullOrEmpty()) addView(text(info, 15f, SUB))
    }, LinearLayout.LayoutParams(0, -2, 1f))

    fun row(icon: Int?, title: String, info: String? = null, enabled: Boolean = true, click: (() -> Unit)? = null): View =
        base(icon, enabled, click).apply { labels(title, info) }

    fun toggle(icon: Int?, title: String, info: String?, on: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit): View {
        val s = Switch(this).apply { isChecked = on; isClickable = false; isEnabled = enabled }
        return base(icon, enabled) { s.isChecked = !s.isChecked; change(s.isChecked) }.apply {
            labels(title, info)
            addView(s, LinearLayout.LayoutParams(-2, -2))
        }
    }

    fun slider(icon: Int?, title: String, value: Int, min: Int, live: (Int) -> Unit = {}, top: Int = 100, change: (Int) -> Unit) {
        val label = text("$value %", 15f, SUB)
        base(icon, true, null).addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(32), 0, 0, 0)
            addView(LinearLayout(context).apply { addView(text(title, 18f, TEXT, true), LinearLayout.LayoutParams(0, -2, 1f)); addView(label) })
            addView(SeekBar(context).apply {
                max = top - min
                progress = value - min
                setPadding(dp(8), dp(12), dp(8), dp(8))
                contentDescription = title
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(b: SeekBar, p: Int, user: Boolean) { label.text = "${p + min} %"; if (user) live(p + min) }
                    override fun onStartTrackingTouch(b: SeekBar) = Unit
                    override fun onStopTrackingTouch(b: SeekBar) = change(b.progress + min)
                })
            }, LinearLayout.LayoutParams(-1, -2))
        }, LinearLayout.LayoutParams(0, -2, 1f))
    }

    // Dialoge

    fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    fun choose(title: String, options: List<String>, selected: Int, done: (Int) -> Unit) {
        AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(options.toTypedArray(), selected) { d, i -> d.dismiss(); done(i); refresh() }
            .setNegativeButton(L("Abbrechen", "Cancel"), null).show()
    }

    fun confirm(title: String, message: String, yes: String, done: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton(yes) { _, _ -> done() }.setNegativeButton(L("Abbrechen", "Cancel"), null).show()
    }

    /** check liefert eine Fehlermeldung oder null. */
    fun input(title: String, value: String, type: Int = InputType.TYPE_CLASS_TEXT, info: String? = null, check: (String) -> String? = { null }, done: (String) -> Unit) {
        val secret = type and InputType.TYPE_TEXT_VARIATION_PASSWORD != 0 && type and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT
        val edit = EditText(this).apply { inputType = type; setText(value); setSelection(text.length); setSingleLine() }
        val d = AlertDialog.Builder(this).setTitle(title).setMessage(info)
            .setView(FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(edit); if (secret) addView(eye(edit), FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END or Gravity.CENTER_VERTICAL)) })
            .setPositiveButton("Ok", null).setNegativeButton(L("Abbrechen", "Cancel"), null).create()
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        if (secret) d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        d.setOnShowListener {
            edit.requestFocus()
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val v = if (secret) edit.text.toString() else edit.text.toString().trim()
                val error = check(v)
                if (error != null) edit.error = error else {
                    (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(edit.windowToken, 0)
                    d.dismiss(); done(v); refresh()
                }
            }
        }
        d.show()
    }

    /** Auge rechts im Passwortfeld: blendet die Eingabe ein und aus, anfangs ist sie verdeckt. */
    private fun eye(edit: EditText) = ImageButton(this).apply {
        setBackgroundResource(android.util.TypedValue().also { theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, it, true) }.resourceId)
        imageTintList = ColorStateList.valueOf(SUB)
        edit.setPaddingRelative(edit.paddingStart, edit.paddingTop, dp(48), edit.paddingBottom)
        var shown = false
        fun show() {
            val at = edit.selectionEnd
            edit.transformationMethod = if (shown) SingleLineTransformationMethod.getInstance() else PasswordTransformationMethod.getInstance()
            edit.setSelection(at.coerceAtLeast(0))
            setImageResource(if (shown) R.drawable.ic_eye_off else R.drawable.ic_eye)
            contentDescription = if (shown) L("Passwort verbergen", "Hide password") else L("Passwort anzeigen", "Show password")
        }
        show()
        setOnClickListener { shown = !shown; show() }
    }

    fun time(minutes: Int, done: (Int) -> Unit) =
        TimePickerDialog(this, { _, h, m -> done(h * 60 + m); refresh() }, minutes / 60, minutes % 60, prefs.flag("h24")).show()

    /** Arbeit im Hintergrund, Ergebnis im Vordergrund, sofern die Seite noch offen ist. */
    fun <T> work(job: () -> T, done: (T) -> Unit) {
        val at = page
        Thread {
            val r = try { Result.success(job()) } catch (e: Exception) { android.util.Log.w("Wandpanel", "Einstellungen", e); Result.failure(e) }
            ui.post { if (!isDestroyed) r.fold({ if (page == at) done(it) }, { toast(it.message ?: L("Fehlgeschlagen", "Failed")) }) }
        }.start()
    }

    companion object {
        const val TEXT = 0xFF2B2F33.toInt()
        const val SUB = 0xFF5F6368.toInt()
        const val ACCENT = 0xFF0277A8.toInt()
    }
}
