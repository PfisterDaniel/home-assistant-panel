package de.lippert.wandpanel

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button

/** Der Rahmen hat keine Navigationsleiste: schwebender Knopf, solange eine fremde App offen ist. */
@SuppressLint("StaticFieldLeak") // haelt nur den Application-Context
object ReturnButton {
    private var view: Button? = null

    /** Blendet den Knopf ein und startet danach die fremde App. */
    fun leave(context: Context, open: () -> Unit) {
        val app = context.applicationContext
        if (!Settings.canDrawOverlays(app))
            Backlight.root("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow", "Knopf freigegeben")
        Backlight.after { Handler(Looper.getMainLooper()).post { show(app); open() } }
    }

    private fun show(app: Context) {
        if (view != null) return
        val b = Button(app).apply {
            text = L("Zurück zum Panel", "Back to panel")
            alpha = 0.9f
            setPadding(32, 0, 32, 0)
            setOnClickListener { app.startActivity(MainActivity.home(app)) }
        }
        val p = WindowManager.LayoutParams(-2, 64, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.BOTTOM or Gravity.END
        p.x = 16; p.y = 16
        try {
            app.getSystemService(WindowManager::class.java).addView(b, p)
            view = b
        } catch (e: RuntimeException) {
            Log.w("Wandpanel", "Zurück-Knopf nicht möglich: ${e.message}")
        }
    }

    fun hide() {
        view?.let { it.context.getSystemService(WindowManager::class.java).removeView(it) }
        view = null
    }
}
