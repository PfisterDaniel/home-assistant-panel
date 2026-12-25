package de.lippert.wandpanel

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

/** Zeigt den QR-Code, ueber den Gaeste Fotos an diesen Rahmen senden. Der Link kommt aus Home Assistant und gilt nur kurz. */
class GuestActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var code: ImageView
    private lateinit var info: TextView

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        code = ImageView(this).apply {
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(20).toFloat() }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = L("QR-Code zum Senden von Fotos", "QR code for sending photos")
            visibility = View.INVISIBLE
        }
        info = text(L("Verbinde mit Home Assistant …", "Connecting to Home Assistant …"), 22f, 0xFFB4C0CB.toInt())
        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            addView(text(L("Fotos auf diesen Rahmen senden", "Send photos to this frame"), 38f, Color.WHITE))
            addView(info, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })
            addView(Button(this@GuestActivity).apply {
                text = L("Schließen", "Close"); textSize = 20f; isAllCaps = false; minWidth = dp(200); minHeight = dp(64)
                setOnClickListener { finish() }
            }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(36) })
        }
        setContentView(LinearLayout(this).apply {
            setBackgroundColor(0xFF10151A.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(64), dp(48), dp(64), dp(48))
            addView(code, LinearLayout.LayoutParams(dp(520), dp(520)))
            addView(side, LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = dp(64) })
        })
        Sync.get(this).guest { answer -> if (!isDestroyed) show(answer) }
        ui.postDelayed({ finish() }, 5 * 60_000L)
    }

    private fun show(answer: JSONObject?) {
        if (answer == null) {
            info.text = if (Prefs(this).token == null) L("Kopple den Rahmen zuerst mit Home Assistant.", "Pair the frame with Home Assistant first.")
            else L("Home Assistant ist nicht erreichbar oder die Integration ist älter als 4.3.0.", "Home Assistant is not reachable or the integration is older than 4.3.0.")
            return
        }
        code.setImageDrawable(BitmapDrawable(resources, bitmap(answer.getJSONArray("qr"))).apply { isFilterBitmap = false })
        code.visibility = View.VISIBLE
        val minutes = answer.optInt("seconds") / 60
        info.text = L("1. Kamera am Handy öffnen und auf den Code richten\n2. Link antippen\n3. Fotos auswählen und senden\n\nDer Code gilt $minutes Minuten.",
            "1. Open the camera on your phone and point it at the code\n2. Tap the link\n3. Choose photos and send them\n\nThe code is valid for $minutes minutes.") +
            if (answer.optBoolean("external", true)) "" else L(" Das Handy muss im selben WLAN sein wie der Rahmen.", " The phone must be on the same Wi-Fi as the frame.")
    }

    /** Ein Pixel je Feld, vergroessert wird ohne Weichzeichnen. */
    private fun bitmap(rows: JSONArray): Bitmap {
        val n = rows.length()
        val pixels = IntArray(n * n) { if (rows.getString(it / n)[it % n] == '1') Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
    }

    private fun text(t: String, size: Float, color: Int) = TextView(this).apply { text = t; textSize = size; setTextColor(color); setLineSpacing(0f, 1.25f) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onDestroy() { ui.removeCallbacksAndMessages(null); super.onDestroy() }

    override fun onResume() { super.onResume(); ReturnButton.hide() }

    override fun onWindowFocusChanged(focus: Boolean) {
        super.onWindowFocusChanged(focus)
        if (focus) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
}
