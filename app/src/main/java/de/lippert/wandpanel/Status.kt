package de.lippert.wandpanel

import android.app.ActivityManager
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import org.json.JSONObject

/** Messwerte des Rahmens fuer Home Assistant. Hoechstens einmal je Minute, blockiert kurz. */
class Status(private val context: Context) {
    private var last = JSONObject()
    private var due = 0L
    private var before: LongArray? = null

    fun read(): JSONObject {
        val now = SystemClock.elapsedRealtime()
        if (now < due) return last
        due = now + if (before == null) 10_000 else 60_000 // die Auslastung braucht zwei Messungen
        val o = JSONObject()
        // Beides darf unter Android 8 nur root lesen
        val lines = Backlight.run("head -n 1 /proc/stat; cat /sys/class/thermal/thermal_zone0/temp").orEmpty().lines()
        cpu(lines.firstOrNull().orEmpty())?.let { ticks ->
            before?.let { load(it, ticks)?.let { v -> o.put("cpu", v) } }
            before = ticks
        }
        lines.getOrNull(1)?.trim()?.toIntOrNull()?.let { o.put("temperature", it / 1000.0) }
        val memory = ActivityManager.MemoryInfo()
        (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(memory)
        o.put("ram", ((memory.totalMem - memory.availMem) * 100 / memory.totalMem).toInt())
        o.put("storage", Math.round(StatFs(Environment.getDataDirectory().path).availableBytes / 1e8) / 10.0)
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifi.connectionInfo?.rssi?.let { if (it in -120..-1) o.put("wifi", it) } // -127 = nicht verbunden
        last = o
        return o
    }

    companion object {
        /** Zeile "cpu  user nice system idle iowait irq softirq steal …" -> [gesamt, unbeschaeftigt] */
        fun cpu(line: String): LongArray? {
            if (!line.startsWith("cpu ")) return null
            val n = line.trim().split(Regex("\\s+")).drop(1).take(8).map { it.toLongOrNull() ?: return null }
            return if (n.size < 5) null else longArrayOf(n.sum(), n[3] + n[4])
        }

        fun load(a: LongArray, b: LongArray): Int? {
            val total = b[0] - a[0]
            return if (total <= 0) null else (100 - (b[1] - a[1]) * 100 / total).toInt().coerceIn(0, 100)
        }
    }
}
