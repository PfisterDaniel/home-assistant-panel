package de.lippert.wandpanel

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Alarmmeldung aus Home Assistant. Steht ueber allem, auch ueber Einstellungen und Standby. */
data class Alarm(val id: String, val title: String, val message: String, val level: String, val icon: String, val volume: Int, val age: Long, val left: Long?) {
    companion object {
        /** Nur im Vordergrundthread. */
        var now: Alarm? = null; private set
        var open: AlarmActivity? = null
        private var over: String? = null
        var ends = Long.MAX_VALUE; private set

        fun parse(o: JSONObject?): Alarm? = if (o == null || o.optString("id").isEmpty()) null else Alarm(
            o.getString("id"), o.optString("title"), o.optString("message"), o.optString("level", "alarm"), o.optString("icon", "alert"),
            o.optInt("volume", 80).coerceIn(0, 100), o.optLong("age"), if (o.isNull("left")) null else o.optLong("left"))

        /** Stand aus Home Assistant: zeigen, ersetzen oder schliessen. */
        fun update(context: Context, news: Alarm?) {
            val alarm = news?.takeIf { it.id != over }
            val old = now
            now = alarm
            ends = alarm?.left?.let { SystemClock.elapsedRealtime() + it * 1000 } ?: Long.MAX_VALUE
            when {
                alarm == null -> open?.finish()
                raise(context) -> Log.i("Wandpanel", "Alarm: ${alarm.level}")
                old?.id != alarm.id -> open?.show()
                else -> open?.limit()
            }
        }

        /** Anzeige oeffnen, falls ein Alarm ansteht und sie nicht schon offen ist, etwa nach der Home-Taste. */
        fun raise(context: Context): Boolean {
            if (now == null || open?.isFinishing == false) return false
            context.startActivity(Intent(context, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        }

        /** Dauer abgelaufen, auch ohne Verbindung zu Home Assistant. */
        fun expire(context: Context) { over = now?.id; update(context, null) }

        fun colors(level: String) = when (level) {
            "info" -> intArrayOf(0xFF1E88C9.toInt(), 0xFF0A4A78.toInt())
            "warning" -> intArrayOf(0xFFE07A10.toInt(), 0xFF9A4A00.toInt())
            else -> intArrayOf(0xFFE5342B.toInt(), 0xFFA90F14.toInt())
        }
    }
}

class AlarmActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var root: FrameLayout
    private var tone: ToneGenerator? = null
    private val moves = mutableListOf<ObjectAnimator>()
    private val expire = Runnable { Alarm.expire(this) }
    private val beep = object : Runnable {
        override fun run() {
            val a = Alarm.now ?: return
            when (a.level) {
                "info" -> tone?.startTone(ToneGenerator.TONE_PROP_ACK, 300)
                "warning" -> { tone?.startTone(ToneGenerator.TONE_PROP_BEEP2, 500); ui.postDelayed(this, 3000) }
                else -> { tone?.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 1200); ui.postDelayed(this, 1800) }
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Alarm.now == null) { finish(); return }
        Alarm.open = this
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        root = FrameLayout(this)
        setContentView(root)
        show()
    }

    override fun onResume() {
        super.onResume()
        ReturnButton.hide()
        Backlight.set(true)
        moves.forEach { it.resume() }
    }

    override fun onPause() { moves.forEach { it.pause() }; super.onPause() }

    override fun onDestroy() {
        if (Alarm.open === this) Alarm.open = null
        quiet()
        ui.removeCallbacksAndMessages(null)
        moves.forEach { it.cancel() }
        super.onDestroy()
    }

    override fun onBackPressed() {} // nur quittieren

    override fun onWindowFocusChanged(focus: Boolean) {
        super.onWindowFocusChanged(focus)
        if (focus) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    fun limit() {
        ui.removeCallbacks(expire)
        if (Alarm.ends != Long.MAX_VALUE) ui.postDelayed(expire, (Alarm.ends - SystemClock.elapsedRealtime()).coerceAtLeast(0))
    }

    private fun quiet() { ui.removeCallbacks(beep); tone?.release(); tone = null }

    fun show() {
        val a = Alarm.now ?: return
        limit()
        // Ein Alarm darf nicht an gedimmter Helligkeit scheitern, ein Hinweis soll nachts nicht blenden
        window.attributes = window.attributes.apply { screenBrightness = if (a.level == "info") WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else 1f }
        draw(a)
        quiet()
        if (a.volume > 0) try {
            val audio = getSystemService(AUDIO_SERVICE) as AudioManager
            audio.setStreamVolume(AudioManager.STREAM_ALARM, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
            tone = ToneGenerator(AudioManager.STREAM_ALARM, a.volume)
            beep.run()
        } catch (e: RuntimeException) { Log.w("Wandpanel", "Kein Ton möglich", e) }
    }

    private fun draw(a: Alarm) {
        val (light, dark) = Alarm.colors(a.level)
        moves.forEach { it.cancel() }
        moves.clear()
        root.removeAllViews()
        root.background = GradientDrawable().apply {
            gradientType = GradientDrawable.RADIAL_GRADIENT
            colors = intArrayOf(light, dark)
            gradientRadius = dp(620).toFloat()
            setGradientCenter(.5f, .36f)
        }
        val top = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        fun circle(size: Int) = View(this).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFFFFFFF.toInt()) }; layoutParams = FrameLayout.LayoutParams(dp(size), dp(size), top).apply { topMargin = dp(250 - size / 2) } }
        // Nur Groesse und Deckkraft bewegen, das schafft auch die schwache Grafik des Rahmens
        if (a.level != "info") for (i in 0..2) root.addView(circle(360).also { ring ->
            ring.alpha = 0f
            ring.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            moves += ObjectAnimator.ofPropertyValuesHolder(ring, PropertyValuesHolder.ofFloat(View.SCALE_X, .55f, 1.4f), PropertyValuesHolder.ofFloat(View.SCALE_Y, .55f, 1.4f), PropertyValuesHolder.ofFloat(View.ALPHA, .55f, 0f)).apply {
                duration = 2400
                startDelay = i * 800L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                start()
            }
        })
        root.addView(circle(190))
        root.addView(ImageView(this).apply {
            setImageResource(resources.getIdentifier("alarm_${a.icon}", "drawable", packageName).takeIf { it != 0 } ?: R.drawable.alarm_alert)
            setColorFilter(dark)
        }, FrameLayout.LayoutParams(dp(112), dp(112), top).apply { topMargin = dp(194) })
        fun text(s: String, max: Int, min: Int, lines: Int, height: Int, y: Int, bold: Boolean) = root.addView(TextView(this).apply {
            text = s
            setTextColor(0xFFFFFFFF.toInt())
            gravity = if (bold) Gravity.CENTER else Gravity.CENTER_HORIZONTAL or Gravity.TOP
            maxLines = lines
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setAutoSizeTextTypeUniformWithConfiguration(min, max, 1, TypedValue.COMPLEX_UNIT_DIP)
        }, FrameLayout.LayoutParams(dp(1120), dp(height), top).apply { topMargin = dp(y) })
        text(a.title, 72, 32, 2, 110, 430, true)
        text(a.message, 34, 20, 3, 104, 550, false)
        root.addView(TextView(this).apply {
            text = SimpleDateFormat(if (Prefs(context).flag("h24")) "HH:mm" else "h:mm a", Locale.getDefault()).format(Date(System.currentTimeMillis() - a.age * 1000))
            setTextColor(0xFFFFFFFF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 28f)
        }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { topMargin = dp(28); rightMargin = dp(36) })
        root.addView(TextView(this).apply {
            text = L("Quittieren", "Acknowledge")
            setTextColor(dark)
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 28f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(0xFFFFFFFF.toInt()); cornerRadius = dp(38).toFloat() }
            setOnClickListener { Sync.get(this@AlarmActivity).acknowledge(a.id); finish() }
        }, FrameLayout.LayoutParams(dp(340), dp(76), top).apply { topMargin = dp(680) })
    }
}
