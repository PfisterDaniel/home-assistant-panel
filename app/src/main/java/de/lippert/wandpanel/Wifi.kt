package de.lippert.wandpanel

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import java.net.Inet4Address
import java.net.NetworkInterface

/** WLAN-Suche und Verbindung. Android verlangt fuer die Suche die Standortberechtigung und eingeschaltete Ortung. */
class Wifi(private val context: Context) {
    data class Net(val ssid: String, val level: Int, val secured: Boolean, val enterprise: Boolean, val known: Boolean, val active: Boolean)

    private val manager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    var enabled: Boolean
        get() = manager.isWifiEnabled
        set(v) { manager.isWifiEnabled = v }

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
            manager.startScan()
            Thread.sleep(3500)
            val known = manager.configuredNetworks.orEmpty().map { it.SSID.trim('"') }
            val now = current
            return manager.scanResults.filter { it.SSID.isNotEmpty() }.groupBy { it.SSID }.map { (ssid, r) ->
                val best = r.maxByOrNull { it.level }!!
                Net(ssid, WifiManager.calculateSignalLevel(best.level, 5), best.capabilities.contains(Regex("WPA|WEP")),
                    best.capabilities.contains("EAP"), ssid in known, ssid == now)
            }.sortedWith(compareByDescending<Net> { it.active }.thenByDescending { it.level })
        } finally {
            if (off) Backlight.run("settings put secure location_providers_allowed -gps")
        }
    }

    /** Blockiert bis zu 20 s. Bei Fehlschlag wird das vorherige Netz wieder verbunden. */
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
        manager.enableNetwork(id, true)
        manager.reconnect()
        for (i in 1..20) {
            Thread.sleep(1000)
            if (current == ssid && address() != null) {
                manager.configuredNetworks.orEmpty().forEach { manager.enableNetwork(it.networkId, false) }
                return L("Mit $ssid verbunden", "Connected to $ssid")
            }
        }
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
        fun address(): String? = try {
            NetworkInterface.getByName("wlan0")?.inetAddresses?.toList()?.firstOrNull { it is Inet4Address }?.hostAddress
        } catch (e: Exception) { null }

        fun mac(): String? = try {
            NetworkInterface.getByName("wlan0")?.hardwareAddress?.joinToString(":") { "%02x".format(it) }
        } catch (e: Exception) { null }
    }
}
