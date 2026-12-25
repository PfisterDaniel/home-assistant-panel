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

    /** pages: Panels als [{path, title}], leer bei eigener Adresse. */
    fun script(url: String, pages: String): String {
        val u = Uri.parse(url)
        val start = (u.encodedPath?.takeIf { it.length > 1 } ?: "/") + (u.encodedQuery?.let { "?$it" } ?: "")
        val base = base(u.encodedPath)
        return SCRIPT.replace("%START%", JSONObject.quote(start)).replace("%BASE%", JSONObject.quote(base)).replace("%PAGES%", pages.replace("\u2028", " ").replace("\u2029", " "))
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
  var start = %START%, base = %BASE%, pages = %PAGES%, since = Date.now();
  var css = '.toolbar ha-menu-button, .toolbar .action-items { display: none !important }' +
    ' .toolbar ha-tab-group-tab { font-size: 18px }';
  function go(path) {
    history.replaceState(null, '', path);
    window.dispatchEvent(new CustomEvent('location-changed', { detail: { replace: true } }));
  }
  function under(base) {
    var p = location.pathname;
    return base === '/' || p === base || p.indexOf(base + '/') === 0;
  }
  function page() {
    for (var i = 0; i < pages.length; i++) if (under(pages[i].path)) return i;
    return -1;
  }
  function inside() { return under(base) || page() >= 0; }
  /** Name und Punkte unten in der Mitte, kurz nach dem Oeffnen und nach jedem Wechsel. */
  var hint = null, hiding = 0;
  function show(n) {
    if (pages.length < 2 || n < 0) return;
    if (!hint) {
      hint = document.createElement('div');
      hint.style.cssText = 'position:fixed;left:50%;bottom:20px;transform:translateX(-50%);z-index:9999;pointer-events:none;' +
        'max-width:80vw;padding:10px 20px;border-radius:24px;background:rgba(0,0,0,.72);color:#fff;text-align:center;' +
        'font:500 18px/1.3 Roboto,sans-serif;transition:opacity .3s;opacity:0';
      document.body.appendChild(hint);
    }
    hint.textContent = pages[n].title;
    var dots = document.createElement('div');
    dots.style.cssText = 'display:flex;justify-content:center;margin-top:8px';
    pages.forEach(function (_, i) {
      var d = document.createElement('i');
      d.style.cssText = 'width:8px;height:8px;margin:0 4px;border-radius:50%;background:#fff;opacity:' + (i === n ? 1 : .35);
      dots.appendChild(d);
    });
    hint.appendChild(dots);
    hint.style.opacity = 1;
    clearTimeout(hiding);
    hiding = setTimeout(function () { hint.style.opacity = 0; }, 2500);
  }
  function turn(step) {
    var n = page();
    if (pages.length < 2 || n < 0) return;
    clearTimeout(warming);
    n = (n + step + pages.length) % pages.length;
    go(pages[n].path === base ? home || start : pages[n].path);
    show(n);
  }
  /** Gehoert die Geste einem Regler, einer Karte zum Verschieben oder einem Fenster? */
  function taken(e) {
    var way = e.composedPath ? e.composedPath() : [];
    for (var i = 0; i < way.length; i++) {
      var n = way[i];
      if (!n.localName) continue;
      if (/slider|control-(select|switch|number)|map|swip|chart|graph|dialog|input|textarea|iframe/.test(n.localName)) return true;
      if (n.getAttribute('role') === 'slider' || n.draggable && n.localName !== 'a' && n.localName !== 'img') return true;
      if (n.scrollWidth > n.clientWidth + 4 && /auto|scroll/.test(getComputedStyle(n).overflowX) && n !== document.documentElement && n !== document.body) return true;
    }
    return false;
  }
  var from = null, to = null;
  function lift() {
    if (from && to) {
      var x = to.x - from.x, y = to.y - from.y;
      if (Math.abs(x) > innerWidth * .12 && Math.abs(x) > 2 * Math.abs(y) && Date.now() - from.t < 900) turn(x < 0 ? 1 : -1);
    }
    from = to = null;
  }
  if (pages.length > 1) {
    var how = { capture: true, passive: true };
    window.addEventListener('touchstart', function (e) {
      var t = e.touches[0];
      from = e.touches.length > 1 || taken(e) ? null : { x: t.clientX, y: t.clientY, t: Date.now() };
      to = null;
    }, how);
    window.addEventListener('touchmove', function (e) { if (from) to = { x: e.touches[0].clientX, y: e.touches[0].clientY }; }, how);
    window.addEventListener('touchend', lift, how);
    window.addEventListener('touchcancel', lift, how);
  }
  /** Besuchte Panels im Speicher behalten, damit der Wechsel sofort geht. */
  function keep() {
    var n = document.querySelector('home-assistant');
    n = n && n.shadowRoot && n.shadowRoot.querySelector('home-assistant-main');
    n = n && n.shadowRoot && n.shadowRoot.querySelector('partial-panel-resolver');
    var routes = n && n.routerOptions && n.routerOptions.routes;
    if (routes) pages.slice(0, 4).forEach(function (p) { var r = routes[p.path.slice(1)]; if (r) r.cache = true; });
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
    if (pages.length > 1) keep();
    if (!inside()) go(start);
    var root = find();
    if (root && !root.getElementById('wandpanel')) {
      var s = document.createElement('style');
      s.id = 'wandpanel';
      s.textContent = css;
      root.appendChild(s);
    }
    if (root && root.querySelector('hui-view, hui-view-container > *')) {
      if (!window.wandpanelReady) show(page());
      window.wandpanelReady = true;
      if (!home && under(base)) home = location.pathname;
    }
  }
  window.wandpanelHome = function () {
    clearTimeout(warming);
    if (location.pathname !== home && location.pathname + location.search !== start) go(home || start);
    show(page());
  };
  window.wandpanelWarm = function () {
    clearTimeout(warming); // sonst liefe eine zweite Kette weiter und wechselte spaeter von selbst das Panel
    var i = 0;
    (function next() {
      var root = find(), tabs = root ? root.querySelectorAll('ha-tab-group-tab') : [];
      if (++i < Math.min(tabs.length, 8)) { tabs[i].click(); warming = setTimeout(next, 5000); }
      else other(1);
    })();
    function other(n) {
      if (n >= Math.min(pages.length, 4)) return window.wandpanelHome();
      go(pages[n].path);
      warming = setTimeout(function () { other(n + 1); }, 5000);
    }
  };
  window.addEventListener('location-changed', function () { setTimeout(tick, 0); });
  setInterval(tick, 500);
  tick();
})()"""
}
