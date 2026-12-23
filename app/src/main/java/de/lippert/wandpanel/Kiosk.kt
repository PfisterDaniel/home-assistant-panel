package de.lippert.wandpanel

import android.net.Uri
import org.json.JSONObject

/**
 * Nur das Dashboard zeigen: ohne Seitenleiste, Suche und Assistent, und ohne Weg in andere Bereiche
 * von Home Assistant. Die Reiter des Dashboards bleiben.
 */
object Kiosk {
    /** Bereich, in dem man bleiben darf: /dashboard-tablet/heizung -> /dashboard-tablet */
    fun base(path: String?): String = "/" + path.orEmpty().trim('/').substringBefore('/')

    fun script(url: String): String {
        val u = Uri.parse(url)
        val start = (u.encodedPath?.takeIf { it.length > 1 } ?: "/") + (u.encodedQuery?.let { "?$it" } ?: "")
        val base = base(u.encodedPath)
        return SCRIPT.replace("%START%", JSONObject.quote(start)).replace("%BASE%", JSONObject.quote(base))
    }

    /**
     * Heller oder dunkler Modus nur in dieser Seite. Das Ereignis „settheme“ des Frontends wuerde ihn beim
     * Benutzer speichern, den sich alle Rahmen teilen, und kommt deshalb nur als Ersatz infrage.
     */
    fun theme(dark: Boolean) = """(function () {
  window.wandpanelDark = $dark;
  function apply() {
    var ha = document.querySelector('home-assistant');
    if (!ha || !ha.hass) return;
    var now = ha.hass.selectedTheme || {}, dark = window.wandpanelDark;
    if (now.dark === dark) return;
    if (ha._updateHass && ha._applyTheme) {
      ha._updateHass({ selectedTheme: Object.assign({}, now, { dark: dark }) });
      ha._applyTheme(dark);
    } else ha.dispatchEvent(new CustomEvent('settheme', { detail: { dark: dark } }));
  }
  if (!window.wandpanelTheme) { window.wandpanelTheme = apply; setInterval(apply, 500); }
  apply();
})()"""

    const val READY = "window.wandpanelReady === true"
    const val HOME = "window.wandpanelHome && window.wandpanelHome()"

    /** Das Frontend ist geladen, hat aber keine Verbindung bekommen, etwa waehrend Home Assistant neu startet. */
    const val BROKEN = "(function () { var h = document.querySelector('home-assistant');" +
        " return !!h && !(h.hass && h.hass.states && h.hass.config); })()"
    /** Fehlerseite des Frontends, sofort erkennbar. */
    const val ERROR = "(function () { var h = document.querySelector('home-assistant');" +
        " var p = document.querySelector('ha-init-page') || h && h.shadowRoot && h.shadowRoot.querySelector('ha-init-page');" +
        " return !!(p && p.error); })()"

    /** Jeden Reiter einmal aufbauen, Home Assistant behaelt ihn danach im Speicher. */
    const val WARM = "window.wandpanelWarm && window.wandpanelWarm()"

    private const val SCRIPT = """(function () {
  if (window.wandpanelHome) return;
  var home = null, warming = 0;
  var start = %START%, base = %BASE%, since = Date.now();
  var css = '.toolbar ha-menu-button, .toolbar .action-items { display: none !important }' +
    ' .toolbar ha-tab-group-tab { font-size: 18px }';
  function go(path) {
    history.replaceState(null, '', path);
    window.dispatchEvent(new CustomEvent('location-changed', { detail: { replace: true } }));
  }
  function inside() {
    var p = location.pathname;
    return base === '/' || p === base || p.indexOf(base + '/') === 0;
  }
  function find() {
    var n = document.querySelector('home-assistant');
    var way = ['home-assistant-main', 'ha-panel-lovelace', 'hui-root'];
    for (var i = 0; n && i < way.length; i++) n = n.shadowRoot && n.shadowRoot.querySelector(way[i]);
    return n && n.shadowRoot;
  }
  function tick() {
    if (location.pathname.indexOf('/auth/') === 0) return;
    var ha = document.querySelector('home-assistant');
    if (!ha || !ha.hass) return;
    if (!ha.hass.kioskMode) window.dispatchEvent(new CustomEvent('hass-kiosk-mode', { detail: { enable: true } }));
    if (!inside()) go(start);
    var root = find();
    if (root && !root.getElementById('wandpanel')) {
      var s = document.createElement('style');
      s.id = 'wandpanel';
      s.textContent = css;
      root.appendChild(s);
    }
    if (root && root.querySelector('hui-view, hui-view-container > *')) {
      window.wandpanelReady = true;
      if (!home && inside()) home = location.pathname;
    }
  }
  window.wandpanelHome = function () {
    clearTimeout(warming);
    if (location.pathname !== home && location.pathname + location.search !== start) go(home || start);
  };
  window.wandpanelWarm = function () {
    var i = 0;
    (function next() {
      var root = find(), tabs = root ? root.querySelectorAll('ha-tab-group-tab') : [];
      if (++i < Math.min(tabs.length, 8)) { tabs[i].click(); warming = setTimeout(next, 5000); }
      else window.wandpanelHome();
    })();
  };
  window.addEventListener('location-changed', function () { setTimeout(tick, 0); });
  setInterval(tick, 500);
  tick();
})()"""
}
