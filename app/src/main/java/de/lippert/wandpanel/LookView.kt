package de.lippert.wandpanel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View

/** Vorschau eines Bildes wie in der Diashow, der Ausschnitt laesst sich mit dem Finger verschieben. */
class LookView(context: Context, private val fills: (Look) -> Boolean, private val changed: (Look) -> Unit) : View(context) {
    /** Bereits gedrehtes Bild. */
    var image: Bitmap? = null
        set(v) { field = v; invalidate() }
    var look = Look()
        set(v) { field = v; px = v.x.toFloat(); py = v.y.toFloat(); invalidate() }
    private var px = 50f
    private var py = 50f
    private var lastX = 0f
    private var lastY = 0f
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.BLACK)
        val b = image ?: return
        if (fills(look)) {
            val (x, y, w, h) = look.crop(b.width, b.height, width.toFloat() / height)
            c.drawBitmap(b, Rect(x, y, x + w, y + h), Rect(0, 0, width, height), paint)
        } else {
            val s = minOf(width.toFloat() / b.width, height.toFloat() / b.height)
            val w = (b.width * s).toInt(); val h = (b.height * s).toInt()
            val x = (width - w) / 2; val y = (height - h) / 2
            c.drawBitmap(b, null, Rect(x, y, x + w, y + h), paint)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val b = image ?: return false
        if (!fills(look)) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> parent.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_MOVE -> {
                val (_, _, w, h) = look.crop(b.width, b.height, width.toFloat() / height)
                if (b.width > w) px = (px - (e.x - lastX) * w / width * 100 / (b.width - w)).coerceIn(0f, 100f)
                if (b.height > h) py = (py - (e.y - lastY) * h / height * 100 / (b.height - h)).coerceIn(0f, 100f)
                val x = px; val y = py
                look = look.copy(x = Math.round(x), y = Math.round(y))
                px = x; py = y // nicht gerundet weiterrechnen
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> changed(look)
        }
        lastX = e.x; lastY = e.y
        return true
    }
}
