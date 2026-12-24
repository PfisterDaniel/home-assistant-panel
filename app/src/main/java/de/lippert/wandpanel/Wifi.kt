package de.lippert.wandpanel

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.SupplicantState
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.os.SystemClock
import java.net.Inet4Address
import java.net.NetworkInterface

/** WLAN-Suche und Verbindung. Android verlangt fuer die Suche die Standortberechtigung und eingeschaltete Ortung. */
class Wifi(private val context: Context) {
    data class Net(val ssid: String, val level: Int, val secured: Boolean, val enterprise: Boolean, val known: Boolean, val active: Boolean)

    private val manager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    var enabled: Boolean
        get() = manager.isWifiEnabled
        set(v) { manager.isWifiEnabled = v }

    /** Blockiert, bis WLAN bereit ist, hoechstens 10 s. */
    fun turnOn(): Boolean {
        if (!enabled) enabled = true
        for (i in 1..40) { if (enabled) return true; Thread.sleep(250) }
        return enabled
    }

    val current: String? get() = manager.connectionInfo?.takeIf { it.networkId >= 0 }?.ssid?.trim('"')?.takeIf { it != "<unknown ssid>" }
    val signal: Int get() = WifiManager.calculateSignalLevel(manager.connectionInfo?.rssi ?: -100, 5)
    val speed: Int get() = manager.connectionInfo?.linkSpeed ?: 0

    /** Blockiert einige Sekunden. */
    fun scan(): List<Net> {
        if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            Backlight.run("pm grant ${context.packageName} android.permission.ACCESS_COARSE_LOCATION")
        val had = Backlight.run("settings get secure location_providers_allowed").orEmpty()
        val off = had.isEmpty() || had == "null"
        if (off) Backlight.run("settings put secure location_providers_allowed +gps")
        try {
            // Kurz nach dem Einschalten ist die erste Suche oft leer
            for (i in 1..3) {
                manager.startScan()
                Thread.sleep(3500)
                if (manager.scanResults.any { it.SSID.isNotEmpty() }) break
            }
            val known = known()
            val now = current
            return manager.scanResults.filter { it.SSID.isNotEmpty() }.groupBy { it.SSID }.map { (ssid, r) ->
                val best = r.maxByOrNull { it.level }!!
                Net(ssid, WifiManager.calculateSignalLevel(best.level, 5), best.capabilities.contains(Regex("WPA|WEP")),
                    best.capabilities.contains("EAP"), ssid in known, ssid == now)
            }.sortedWith(compareByDescending<Net> { it.active }.thenByDescending { it.level }).also { last = it }
        } finally {
            if (off) Backlight.run("settings put secure location_providers_allowed -gps")
        }
    }

    private fun known() = manager.configuredNetworks.orEmpty().map { it.SSID.trim('"') }

    /** Ergebnis der letzten Suche mit aktuellem Verbindungsstand, ohne zu warten. */
    fun recent(): List<Net> {
        val known = known()
        val now = current
        return last.map { it.copy(known = it.ssid in known, active = it.ssid == now) }.sortedByDescending { it.active }
    }

    /** Wertet die Meldungen von Android waehrend eines Verbindungsversuchs aus. */
    class Attempt {
        @Volatile var failed = false; private set
        @Volatile var started = false; private set
        private var handshake = false
        private var misses = 0

        fun on(state: String?, authError: Boolean) {
            when (state) {
                "ASSOCIATING", "ASSOCIATED" -> { started = true; handshake = false }
                "FOUR_WAY_HANDSHAKE" -> { started = true; handshake = true }
                "GROUP_HANDSHAKE", "COMPLETED" -> { started = true; handshake = false; misses = 0 }
                "DISCONNECTED", "INACTIVE", "SCANNING" -> if (started) {
                    // Abbruch bei der Passwortpruefung heisst falsches Passwort, sonst darf der Router einmal ablehnen
                    if (handshake) failed = true else if (state == "DISCONNECTED" && ++misses >= 2) failed = true
                }
            }
            if (authError && started) failed = true
        }

        /** Noch weiter warten? seconds seit Beginn. */
        fun waiting(seconds: Double) = !failed && seconds < (if (started) 20 else 10)
    }

    /** Kehrt zurueck, sobald die Verbindung steht oder scheitert. Bei Fehlschlag wird das vorherige Netz wieder verbunden. */
    fun connect(ssid: String, password: String?): String {
        val before = manager.connectionInfo?.networkId ?: -1
        val old = manager.configuredNetworks.orEmpty().firstOrNull { it.SSID == "\"$ssid\"" }
        val fresh = password != null || old == null
        val id = if (!fresh) old!!.networkId else {
            manager.addNetwork(WifiConfiguration().apply {
                SSID = "\"$ssid\""
                if (password.isNullOrEmpty()) allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE) else preSharedKey = "\"$password\""
            })
        }
        if (id < 0) return L("Netzwerk konnte nicht gespeichert werden", "The network could not be saved")
        manager.disconnect()
        val attempt = Attempt()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (isInitialStickyBroadcast) return // stammt von einer frueheren Verbindung
                attempt.on(i.getParcelableExtra<SupplicantState>(WifiManager.EXTRA_NEW_STATE)?.name, i.getIntExtra(WifiManager.EXTRA_SUPPLICANT_ERROR, 0) == WifiManager.ERROR_AUTHENTICATING)
            }
        }
        val app = context.applicationContext
        app.registerReceiver(receiver, IntentFilter(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION))
        try {
            manager.enableNetwork(id, true)
            manager.reconnect()
            val begin = SystemClock.elapsedRealtime()
            while (attempt.waiting((SystemClock.elapsedRealtime() - begin) / 1000.0)) {
                Thread.sleep(250)
                if (current == ssid && address() != null) {
                    manager.configuredNetworks.orEmpty().forEach { manager.enableNetwork(it.networkId, false) }
                    return L("Mit $ssid verbunden", "Connected to $ssid")
                }
            }
        } finally { app.unregisterReceiver(receiver) }
        if (fresh) manager.removeNetwork(id)
        if (before >= 0 && before != id) manager.enableNetwork(before, true)
        manager.configuredNetworks.orEmpty().forEach { manager.enableNetwork(it.networkId, false) }
        manager.reconnect()
        return L("Verbindung mit $ssid fehlgeschlagen. Bitte Passwort prüfen.", "Connection to $ssid failed. Please check the password.")
    }

    fun forget(ssid: String): Boolean {
        val n = manager.configuredNetworks.orEmpty().firstOrNull { it.SSID == "\"$ssid\"" } ?: return false
        return manager.removeNetwork(n.networkId)
    }

    companion object {
        @Volatile private var last = emptyList<Net>()

        fun address(): String? = try {
            NetworkInterface.getByName("wlan0")?.inetAddresses?.toList()?.firstOrNull { it is Inet4Address }?.hostAddress
        } catch (e: Exception) { null }

        fun mac(): String? = try {
            NetworkInterface.getByName("wlan0")?.hardwareAddress?.joinToString(":") { "%02x".format(it) }
        } catch (e: Exception) { null }
    }
}
