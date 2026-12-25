package de.lippert.wandpanel

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

import org.json.JSONObject
import java.io.ByteArrayInputStream

/** WebView mit automatischem Neuversuch, wenn Server oder WLAN fehlen. */
class Dashboard(context: Context, private val prefs: Prefs) : FrameLayout(context) {
    private val ui = Handler(Looper.getMainLooper())
    private val status = TextView(context).apply {
        setTextColor(Color.LTGRAY)
        setBackgroundColor(Color.BLACK)
        textSize = 20f
        gravity = Gravity.CENTER
        text = L("Dashboard wird geladen …", "Loading dashboard …")
    }
    private val login = Login(Credentials(context), prefs)
    private var web: WebView? = null
    private var failed = false
    private var active = false
    private var signingIn = false
    private val retry = Runnable { load() }
    /** Noch nicht geladen, das naechste Antippen wuerde dauern. */
    val cold get() = web == null && prefs.hasPanel
    private var warmed: (() -> Unit)? = null
    @Volatile private var skip = emptySet<String>()
    @Volatile private var host: String? = null
    private val stopWarm = Runnable { endWarm() }
    private var waited = 0
    private var loaded = false
    /** Ladeanzeige stehen lassen, bis das Dashboard ohne Seitenleiste fertig ist, hoechstens 30 Sekunden. */
    private val ready = object : Runnable {
        override fun run() {
            val v = web ?: return
            v.evaluateJavascript("${Kiosk.READY} ? 1 : ${Kiosk.ERROR} || $waited > 75 && ${Kiosk.BROKEN} ? 2 : 0") {
                if (web !== v || failed || signingIn || loaded) return@evaluateJavascript // Seite kann mehrfach fertig werden
                if (it == "2") return@evaluateJavascript unreachable(L("Home Assistant startet noch", "Home Assistant is still starting"), 10_000)
                if (it == "1" || ++waited > 76) {
                    loaded = true
                    status.visibility = View.GONE
                    if (warmed != null) v.evaluateJavascript(Kiosk.WARM, null)
                } else ui.postDelayed(this, 400)
            }
        }
    }

    init { setBackgroundColor(Color.BLACK) }

    /** Hell oder dunkel ohne neues Laden umstellen. */
    fun theme() { if (!signingIn) web?.evaluateJavascript(Kiosk.theme(prefs.text("theme") != "light"), null) }

    /** Erst beim ersten Bedarf erzeugen, danach im Speicher halten. */
    fun show() {
        active = true
        warmed = null
        ui.removeCallbacks(stopWarm)
        if (web == null) { create(); load() } else if (failed) load()
        else if (loaded) web?.let { v -> // waehrend der Diashow kann Home Assistant neu gestartet worden sein
            v.evaluateJavascript(Kiosk.BROKEN) { if (web === v && it == "true") load() }
            if (prefs.flag("kiosk")) v.evaluateJavascript(Kiosk.HOME, null)
        }
        else if (prefs.flag("kiosk")) web?.evaluateJavascript(Kiosk.HOME, null) // immer mit der ersten Seite beginnen
        web?.onResume()
        web?.resumeTimers()
    }

    /** Laden und jeden Reiter einmal aufbauen, danach pausieren. */
    fun warm(done: () -> Unit) {
        if (!cold) return done()
        warmed = done
        create()
        load()
        web?.onResume()
        web?.resumeTimers()
        ui.postDelayed(stopWarm, 60_000)
    }

    private fun endWarm() {
        val done = warmed ?: return
        hide()
        if (failed) drop() // beim naechsten Anlass erneut
        done()
    }

    private fun drop() {
        ui.removeCallbacks(retry)
        ui.removeCallbacks(ready)
        removeAllViews()
        web?.destroy()
        web = null
    }

    fun hide() {
        active = false
        warmed = null
        ui.removeCallbacks(stopWarm)
        web?.onPause()
        web?.pauseTimers()
        CookieManager.getInstance().flush()
    }

    fun back() { web?.let { if (it.canGoBack()) it.goBack() } }

    fun reload() { if (web != null) { if (active) load() else { hide(); drop() } } }

    /** Neue Zugangsdaten: alte Sitzung vergessen und neu anmelden. */
    fun loginChanged() {
        login.reset()
        prefs.forgetLogin = true
        WebStorage.getInstance().deleteOrigin(origin())
        removeAllViews()
        web?.destroy()
        web = null
        if (active) show()
    }

    private fun unreachable(why: String, wait: Long) {
        Log.w("Wandpanel", why.replace('\n', ' '))
        failed = true
        status.text = L("$why\n\nNeuer Versuch in ${wait / 1000} Sekunden", "$why\n\nRetrying in ${wait / 1000} seconds")
        status.visibility = View.VISIBLE
        ui.removeCallbacks(retry)
        ui.postDelayed(retry, wait)
    }

    private fun origin() = Uri.parse(prefs.url).let { "${it.scheme}://${it.encodedAuthority}" }

    private fun load() {
        ui.removeCallbacks(retry)
        failed = false
        loaded = false
        signingIn = false
        host = Uri.parse(prefs.url).encodedAuthority
        skip = try { JSONObject(prefs.lean).getJSONArray("skip").let { a -> (0 until a.length()).map { a.getString(it) } }.toSet() } catch (e: Exception) { emptySet() }
        if (!prefs.hasPanel) {
            status.text = L("Noch kein Panel zugewiesen\n\nWähle es in Home Assistant unter „Wandpanel“ für diesen Rahmen aus.", "No panel assigned yet\n\nChoose one for this frame in Home Assistant under “Wandpanel”.")
            status.visibility = View.VISIBLE
            web?.loadUrl("about:blank")
            return
        }
        if (prefs.flag("kiosk")) { status.text = L("Dashboard wird geladen …", "Loading dashboard …"); status.visibility = View.VISIBLE }
        // deleteOrigin laesst localStorage stehen, daher die alte Sitzung in einer leeren Seite derselben Herkunft loeschen
        if (prefs.forgetLogin) web?.loadDataWithBaseURL(origin() + "/", FORGET, "text/html", "utf-8", null)
        else web?.loadUrl(prefs.url)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun create() {
        removeAllViews()
        val w = WebView(context)
        w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false) // auch hinter der Diashow im Speicher halten
        w.setBackgroundColor(Color.BLACK)
        w.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
        }
        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) =
                r.url.scheme !in setOf("http", "https") ||
                    prefs.flag("kiosk") && r.isForMainFrame && r.url.encodedAuthority != Uri.parse(prefs.url).encodedAuthority

            /** Zusatzkarten, die das Panel nicht verwendet, durch ein leeres Modul ersetzen. */
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? =
                if (r.url.encodedAuthority == host && r.url.encodedPath in skip)
                    WebResourceResponse("application/javascript", "utf-8", ByteArrayInputStream(ByteArray(0)))
                else null

            override fun onPageStarted(v: WebView, url: String, icon: Bitmap?) {
                val mine = login.handle(url, prefs.url) { r ->
                    if (web !== v) return@handle
                    signingIn = false
                    when {
                        r.session != null -> v.evaluateJavascript("if (location.origin === ${JSONObject(r.session).get("hassUrl").let { JSONObject.quote(it.toString()) }}) localStorage.setItem('hassTokens', ${JSONObject.quote(r.session)})") {
                            if (web === v) v.loadUrl(prefs.url)
                        }
                        r.url != null -> v.loadUrl(r.url)
                        login.mine(Uri.parse(url)) -> { // ohne Zutun weiter versuchen
                            status.text = L("${r.error}\n\nNeuer Versuch in 35 Sekunden", "${r.error}\n\nRetrying in 35 seconds")
                            status.visibility = View.VISIBLE
                            failed = true
                            ui.removeCallbacks(retry)
                            ui.postDelayed(retry, 35_000)
                        }
                        else -> {
                            status.visibility = View.GONE
                            Toast.makeText(context, r.error, Toast.LENGTH_LONG).show()
                        }
                    }
                }
                if (mine) {
                    signingIn = true
                    status.text = L("Anmeldung bei Home Assistant …", "Signing in to Home Assistant …")
                    status.visibility = View.VISIBLE
                }
            }

            override fun onPageFinished(v: WebView, url: String) {
                if (failed || signingIn || !prefs.hasPanel) return
                if (prefs.forgetLogin) {
                    v.evaluateJavascript("localStorage.getItem('hassTokens') === null && document.title === 'forget'") {
                        if (web !== v) return@evaluateJavascript
                        prefs.forgetLogin = false
                        if (it == "true") Log.i("Wandpanel", "Alte Sitzung vergessen") else Log.w("Wandpanel", "Alte Sitzung nicht gelöscht")
                        v.loadUrl(prefs.url)
                    }
                    return
                }
                v.evaluateJavascript(Kiosk.theme(prefs.text("theme") != "light"), null)
                if (prefs.flag("kiosk") && Uri.parse(url).path?.startsWith("/auth/") != true) {
                    v.evaluateJavascript(Kiosk.script(prefs.url, prefs.pages), null)
                    waited = 0
                    ui.removeCallbacks(ready)
                    ui.post(ready)
                } else status.visibility = View.GONE
            }

            override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) {
                if (!r.isForMainFrame) return
                unreachable(L("Dashboard nicht erreichbar\n${prefs.url}\n${e.description}", "Dashboard cannot be reached\n${prefs.url}\n${e.description}"), 15_000)
            }

            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean {
                removeAllViews()
                v.destroy()
                web = null
                if (active) show()
                return true
            }
        }
        addView(w, LayoutParams(-1, -1))
        addView(status, LayoutParams(-1, -1))
        web = w
    }

    private companion object {
        const val FORGET = "<html><head><title>forget</title><script>localStorage.removeItem('hassTokens')</script></head><body style='background:#000'></body></html>"
    }
}
