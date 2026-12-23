package de.lippert.wandpanel

import org.json.JSONObject

/** Ansicht eines Bildes: Drehung, Darstellung ("" = wie eingestellt, "fill", "fit"), Ausschnitt in Prozent. */
data class Look(val rotate: Int = 0, val fit: String = "", val x: Int = 50, val y: Int = 50, val zoom: Int = 100) {
    fun fills(default: Boolean) = if (fit.isEmpty()) default else fit == "fill"

    /** Der Ausschnitt dreht sich mit. */
    fun turned() = copy(rotate = (rotate + 90) % 360, x = 100 - y, y = x)

    /** Sichtbarer Teil (links, oben, Breite, Hoehe) des gedrehten Bildes w x h fuer eine Flaeche im Verhaeltnis ratio. */
    fun crop(w: Int, h: Int, ratio: Float): IntArray {
        val high = minOf(w / ratio, h.toFloat()) * 100 / zoom
        val ch = Math.round(high).coerceIn(1, h)
        val cw = Math.round(high * ratio).coerceIn(1, w)
        return intArrayOf((w - cw) * x / 100, (h - ch) * y / 100, cw, ch)
    }

    fun json(): JSONObject = if (this == Look()) JSONObject()
        else JSONObject().put("rotate", rotate).put("fit", fit).put("x", x).put("y", y).put("zoom", zoom)

    companion object {
        fun of(o: JSONObject?) = if (o == null) Look() else Look(
            Math.floorMod(o.optInt("rotate") / 90 * 90, 360), o.optString("fit").takeIf { it == "fill" || it == "fit" } ?: "",
            o.optInt("x", 50).coerceIn(0, 100), o.optInt("y", 50).coerceIn(0, 100), o.optInt("zoom", 100).coerceIn(100, 300))
    }
}
