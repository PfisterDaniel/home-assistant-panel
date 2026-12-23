package de.lippert.wandpanel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.media.FaceDetector
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Legt beim Fuellen den Ausschnitt so, dass Gesichter im Bild bleiben. Erkennung nur auf dem Rahmen, Ergebnis wird gemerkt. */
object Faces {
    /** Bereich aller Gesichter in Promille des Bildes. */
    data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int)

    private var cache: JSONObject? = null

    /** b ist bereits gedreht. Selbst gewaehlte Ausschnitte bleiben unveraendert. */
    fun look(context: Context, f: File, look: Look, b: Bitmap, ratio: Float): Look {
        if (look.x != 50 || look.y != 50 || look.zoom != 100) return look
        val a = try { area(context, f, look.rotate, b) } catch (e: Throwable) { Log.w("Wandpanel", "Gesichtserkennung", e); null } ?: return look
        return focus(look, b.width, b.height, ratio, a)
    }

    /** Ausschnitt um den Bereich. Passt er nicht hinein, zaehlt der obere Teil. */
    fun focus(look: Look, w: Int, h: Int, ratio: Float, a: Area): Look {
        val (_, _, cw, ch) = look.crop(w, h, ratio)
        fun at(from: Int, to: Int, size: Int, part: Int, start: Boolean): Int {
            if (size <= part) return 50
            val low = from * size / 1000f; val high = to * size / 1000f
            val begin = if (start && high - low > part) low else (low + high - part) / 2
            return Math.round(begin * 100 / (size - part)).coerceIn(0, 100)
        }
        return look.copy(x = at(a.left, a.right, w, cw, false), y = at(a.top, a.bottom, h, ch, true))
    }

    @Synchronized private fun area(context: Context, f: File, rotate: Int, b: Bitmap): Area? {
        val file = File(context.filesDir, "gesichter.json")
        val all = cache ?: (try { JSONObject(file.readText()) } catch (e: Exception) { JSONObject() }).also { cache = it }
        val key = "${f.name}:${f.length()}:$rotate"
        val known = all.optJSONArray(key) ?: detect(b).also {
            if (all.length() > 5000) for (k in all.keys().asSequence().toList()) all.remove(k)
            all.put(key, it)
            file.writeText(all.toString())
        }
        return if (known.length() < 4) null else Area(known.getInt(0), known.getInt(1), known.getInt(2), known.getInt(3))
    }

    private fun detect(b: Bitmap): JSONArray {
        val s = minOf(1f, 640f / maxOf(b.width, b.height))
        val w = (b.width * s).toInt() / 2 * 2; val h = (b.height * s).toInt() / 2 * 2 // der Erkenner braucht gerade Breiten
        if (w < 32 || h < 32) return JSONArray()
        val small = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        Canvas(small).drawBitmap(b, null, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
        val found = arrayOfNulls<FaceDetector.Face>(8)
        val n = FaceDetector(w, h, found.size).findFaces(small, found)
        small.recycle()
        var l = w.toFloat(); var t = h.toFloat(); var r = 0f; var u = 0f
        val p = PointF()
        for (face in found.take(n).filterNotNull()) {
            if (face.confidence() < .5f) continue
            face.getMidPoint(p) // zwischen den Augen
            val d = face.eyesDistance()
            l = minOf(l, p.x - 1.3f * d); r = maxOf(r, p.x + 1.3f * d); t = minOf(t, p.y - 1.6f * d); u = maxOf(u, p.y + 2.2f * d)
        }
        if (r <= l || u <= t) return JSONArray()
        fun mille(v: Float, size: Int) = (v * 1000 / size).toInt().coerceIn(0, 1000)
        return JSONArray(listOf(mille(l, w), mille(t, h), mille(r, w), mille(u, h)))
    }
}
