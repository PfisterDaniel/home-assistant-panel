package de.lippert.wandpanel

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.TextView

/** Kurzer Hinweis am oberen Rand, je Art abschaltbar. */
class Notice(context: Context, private val prefs: Prefs) : TextView(context) {
    private val ui = Handler(Looper.getMainLooper())
    private val hide = Runnable { visibility = View.GONE }

    init {
        val d = resources.displayMetrics.density
        setTextColor(0xFF2B2F33.toInt())
        textSize = 18f
        background = android.graphics.drawable.GradientDrawable().apply { setColor(0xF2FFFFFF.toInt()); cornerRadius = 24 * d }
        setPadding((24 * d).toInt(), (12 * d).toInt(), (24 * d).toInt(), (12 * d).toInt())
        visibility = View.GONE
    }

    fun show(kind: String, message: String, quiet: Boolean) {
        Log.i("Wandpanel", "Hinweis $kind: $message")
        if (quiet || !prefs.flag("notify") || !prefs.flag(kind)) return
        text = message
        visibility = View.VISIBLE
        sound(prefs.num("notify_volume"))
        ui.removeCallbacks(hide)
        ui.postDelayed(hide, 8000)
    }

    companion object {
        val KINDS get() = listOf(
            "n_storage" to L("Speicherplatz", "Storage space"), "n_backup" to L("Sicherung", "Backup"), "n_network" to L("Netzwerkverbindung", "Network connection"),
            "n_photos" to L("Neue Fotos", "New photos"), "n_transfer" to L("USB-Speicher", "USB storage"), "n_time" to L("Datum und Zeit", "Date and time"),
        )

        fun sound(percent: Int) {
            if (percent <= 0) return
            try {
                val t = ToneGenerator(AudioManager.STREAM_NOTIFICATION, percent)
                t.startTone(ToneGenerator.TONE_PROP_ACK, 200)
                Handler(Looper.getMainLooper()).postDelayed({ t.release() }, 600)
            } catch (e: RuntimeException) { Log.w("Wandpanel", "Kein Ton möglich", e) }
        }
    }
}
