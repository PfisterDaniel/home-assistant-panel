package de.lippert.wandpanel

import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Schaltet nur die Hintergrundbeleuchtung ab. Das Geraet bleibt wach, damit der Touchscreen weiter
 * reagiert (im echten Android-Standby ist er abgeschaltet). Braucht das su des Rahmens.
 */
object Backlight {
    private const val NODE = "/sys/class/backlight/backlight/bl_power"
    private val worker = Executors.newSingleThreadExecutor()

    fun set(on: Boolean) = root("echo ${if (on) 0 else 4} > $NODE", "Beleuchtung an=$on")

    /** 1 bis 100 Prozent. Der Regler des Systems, damit auch andere Apps dieselbe Helligkeit haben. */
    fun level(percent: Int) = root(
        "settings put system screen_brightness_mode 0; settings put system screen_brightness ${(percent * 255 / 100).coerceIn(3, 255)}",
        "Helligkeit $percent %")

    /** Vorinstallierte Dienste stellen mitunter eine falsche Zeitzone ein; das wuerde den Standby verschieben. */
    fun timeZone(id: String) = root("service call alarm 3 s16 $id", "Zeitzone auf $id gestellt")

    /** Laeuft, sobald alle vorherigen Root-Befehle fertig sind. */
    fun after(action: () -> Unit) = worker.execute(action)

    fun root(command: String, log: String) = worker.execute { if (run(command) != null) Log.i("Wandpanel", log) }

    /** Blockiert, daher nur im Hintergrund aufrufen. Liefert die Ausgabe, null bei Zeitablauf oder Fehler. */
    fun run(command: String, seconds: Long = 5): String? = try {
        val p = ProcessBuilder("/system/xbin/su", "0", "sh").redirectErrorStream(true).start()
        val out = StringBuilder()
        val reader = Thread { try { p.inputStream.bufferedReader().forEachLine { out.append(it).append('\n') } } catch (e: Exception) { } }
        reader.start()
        p.outputStream.use { it.write("$command\nexit\n".toByteArray()) }
        if (p.waitFor(seconds, TimeUnit.SECONDS)) { reader.join(500); out.toString().trim() } else { p.destroy(); null }
    } catch (e: Exception) {
        Log.w("Wandpanel", "Root-Befehl fehlgeschlagen", e)
        null
    }

    /** Fuer Werte in Root-Befehlen. */
    fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"
}
