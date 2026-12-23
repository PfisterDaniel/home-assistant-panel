package de.lippert.wandpanel

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.util.Log

/** Sucht Home Assistant im Netzwerk. Es meldet sich dort per mDNS mit Name, Version und Adresse. */
class Discovery(context: Context, private val found: (Instance) -> Unit) {
    data class Instance(val name: String, val url: String, val version: String)

    private val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val lock = (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager)
        .createMulticastLock("wandpanel").apply { setReferenceCounted(false) }
    private val ui = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private var stopped = false
    private var listening = false

    private val listener = object : NsdManager.DiscoveryListener {
        override fun onServiceFound(s: NsdServiceInfo) { ui.post { queue.addLast(s); next() } }
        override fun onServiceLost(s: NsdServiceInfo) = Unit
        override fun onDiscoveryStarted(t: String) { ui.post { listening = true; if (stopped) end() } }
        override fun onDiscoveryStopped(t: String) = Unit
        override fun onStartDiscoveryFailed(t: String, e: Int) { Log.w("Wandpanel", "Netzwerksuche nicht möglich ($e)") }
        override fun onStopDiscoveryFailed(t: String, e: Int) = Unit
    }

    fun start() {
        try {
            lock.acquire()
            nsd.discoverServices("_home-assistant._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) { Log.w("Wandpanel", "Netzwerksuche", e) }
    }

    fun stop() {
        if (stopped) return
        stopped = true
        queue.clear()
        if (listening) end()
        if (lock.isHeld) lock.release()
    }

    private fun end() {
        listening = false
        try { nsd.stopServiceDiscovery(listener) } catch (e: Exception) { }
    }

    /** Android loest immer nur einen Dienst gleichzeitig auf. */
    private fun next() {
        if (resolving || stopped) return
        val s = queue.removeFirstOrNull() ?: return
        resolving = true
        nsd.resolveService(s, object : NsdManager.ResolveListener {
            override fun onResolveFailed(s: NsdServiceInfo, e: Int) = done(null)
            override fun onServiceResolved(s: NsdServiceInfo) {
                fun text(key: String) = s.attributes[key]?.let { String(it) }.orEmpty()
                done(s.host?.hostAddress?.let { Instance(text("location_name").ifEmpty { s.serviceName }, address(text("internal_url"), it, s.port), text("version")) })
            }
            private fun done(i: Instance?) { ui.post { resolving = false; if (!stopped) { i?.let(found); next() } } }
        })
    }

    companion object {
        /** Die in Home Assistant hinterlegte Adresse. Namen auf .local kennt Android 8 nicht, dann die IP-Adresse. */
        fun address(internal: String, host: String, port: Int): String {
            val name = Regex("https?://([^/:]+).*", RegexOption.IGNORE_CASE).matchEntire(internal.trim())?.groupValues?.get(1)
            if (name != null && !name.endsWith(".local", true)) return internal.trim().trimEnd('/')
            return "http://${if (':' in host) "[${host.substringBefore('%')}]" else host}:$port"
        }
    }
}
