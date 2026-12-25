"""Schneller Modus: Dem Rahmen nur schicken, was sein Panel braucht.

Das Frontend laedt sonst alle Zusatzkarten und jede Entitaet des Hauses. Auf der schwachen Hardware der Rahmen
kostet das beim Start viele Sekunden und danach bei jeder Zustandsaenderung Rechenzeit.
Im Zweifel wird nichts weggelassen.
"""

from __future__ import annotations

from collections.abc import Iterator
from dataclasses import dataclass
import hashlib
import json
import logging
from pathlib import Path
import re
from typing import Any
from urllib.parse import unquote

from homeassistant.components import websocket_api
from homeassistant.components.frontend import DATA_EXTRA_MODULE_URL
from homeassistant.components.lovelace.const import LOVELACE_DATA
from homeassistant.core import HomeAssistant, callback
from homeassistant.exceptions import HomeAssistantError
from homeassistant.helpers import entity_registry as er

from .const import DOMAIN
from .store import Frame

_LOGGER = logging.getLogger(__name__)
ENTITY = re.compile(r"\b[a-z_]+\.[a-z0-9_]+")
ICON = re.compile(r"^([a-z][a-z0-9-]*):[a-z0-9-]+$")
ICONSET = re.compile(r"""customIcon(?:sets|s)(?:\[["'`]|\.)([a-z0-9-]+)""")
ALWAYS = ("sun.sun", "zone.home")
# Karten, die sich ihre Entitaeten selbst suchen
SEARCHING = {"custom:auto-entities", "area", "map", "home-summary", "custom:area-card-plus"}
# Zusaetze ohne eigene Karte, erkennbar an ihren Schluesseln in der Konfiguration
MARKERS = {"card-mod": ("card_mod",), "swipe-navigation": ("swipe_nav",), "config-template": ("config-template",)}


@dataclass(frozen=True)
class Lean:
    refs: frozenset[str] | None  # None: Entitaeten nicht eingrenzbar
    skip: tuple[str, ...]
    key: str

    def entities(self, hass: HomeAssistant) -> list[str] | None:
        """Alle genannten Entitaeten, die uebrigen ihrer Geraete und solche mit gleichem Namensanfang.

        Karten bilden Namen gern selbst: climate.heizung_bad_steuerung -> sensor.heizung_bad_temperatur.
        """
        if not self.refs:
            return None
        registry = er.async_get(hass)
        known = set(hass.states.async_entity_ids()) | set(registry.entities)
        stems: set[str] = set()
        devices: set[str] = set()
        for ref in self.refs:
            name = ref.split(".", 1)[1]
            stems.add(name)
            if "_" in (short := name.rpartition("_")[0]):  # letztes Wort darf abweichen
                stems.add(short)
            if (entry := registry.async_get(ref)) and entry.device_id:
                devices.add(entry.device_id)
        starts = tuple(s for s in stems if len(s) > 2)
        found = {i for i in known if i in self.refs or i.split(".", 1)[1].startswith(starts)}
        found.update(e.entity_id for e in registry.entities.values() if e.device_id in devices)
        for entity_id in tuple(found):  # Mitglieder von Gruppen
            members = (state.attributes.get("entity_id") if (state := hass.states.get(entity_id)) else None) or ()
            found.update(m for m in members if m in known) if isinstance(members, (list, tuple)) else None
        return sorted(found.union(ALWAYS))


def _walk(value: Any) -> Iterator[tuple[str, Any]]:
    """Alle Schluessel und Texte einer Konfiguration."""
    if isinstance(value, dict):
        for k, v in value.items():
            yield str(k), v
            yield from _walk(v)
    elif isinstance(value, list):
        for v in value:
            yield from _walk(v)
    elif isinstance(value, str):
        yield "", value


def _refs(config: dict[str, Any]) -> frozenset[str] | None:
    refs: set[str] = set()
    for key, value in _walk(config):
        if key == "strategy" or (key == "type" and value in SEARCHING):
            return None
        if key:
            refs.update(ENTITY.findall(key))
        elif "[[[" in value and "Object." in value:  # Vorlage durchsucht alle Entitaeten
            return None
        else:
            refs.update(ENTITY.findall(value))
    return frozenset(refs)


def _file(root: Path, url: str) -> Path | None:
    path = unquote(url)
    for prefix, folder in (("/hacsfiles/", root / "community"), ("/local/", root)):
        if path.startswith(prefix):
            file = (folder / path.removeprefix(prefix)).resolve()
            return file if file.is_relative_to(root.resolve()) else None
    return None


def _skip(root: Path, urls: list[str], types: set[str], icons: set[str], text: str) -> list[str]:
    """Dateien, die dieses Panel nicht braucht. Leer, wenn sich eine Karte nicht zuordnen laesst."""
    sources: dict[str, str] = {}
    for url in urls:
        try:
            if file := _file(root, url):
                sources[url] = file.read_text("utf-8", "ignore")
        except OSError:
            continue

    keep: set[str] = set()
    for name in types:
        quoted = rf"""["'`]{re.escape(name)}["'`]"""
        # Erst wer die Karte anmeldet, sonst (verkleinerter Code) wer ihren Namen nennt
        found = [u for u, s in sources.items() if re.search(r"define\(\s*" + quoted, s)] or [
            u for u, s in sources.items() if re.search(quoted, s)
        ]
        if not found:
            return []
        keep.update(found)
    for url, source in sources.items():
        stem = url.rsplit("/", 1)[-1].removesuffix(".js")
        if icons and "window.customIcon" in source and (not (own := set(ICONSET.findall(source))) or own & icons):
            keep.add(url)
        if any(k in stem and any(m in text for m in marks) for k, marks in MARKERS.items()):
            keep.add(url)
    todo = list(keep)
    while todo:  # Karten, die eine andere Karte verwenden
        source = sources[todo.pop()]
        for url in sources:
            stem = url.rsplit("/", 1)[-1].removesuffix(".js")
            if url not in keep and re.search(rf"""["'`<:]{re.escape(stem)}\b""", source):
                keep.add(url)
                todo.append(url)
    seen: set[str] = set()
    for url in sorted(keep):  # dieselbe Datei unter zwei Adressen nur einmal
        if sources[url] in seen:
            keep.discard(url)
        seen.add(sources[url])
    return sorted(set(urls) - keep)


async def async_lean(hass: HomeAssistant, path: str) -> Lean | None:
    """Bedarf eines Panels, None wenn unbekannt."""
    data = hass.data[LOVELACE_DATA]
    if (board := data.dashboards.get(path)) is None:
        return None
    try:
        config = await board.async_load(False)
    except HomeAssistantError:
        return None
    if hasattr(data.resources, "async_get_info"):
        await data.resources.async_get_info()  # laedt die Liste bei Bedarf
    urls = [r["url"] for r in data.resources.async_items() if r.get("type", r.get("res_type")) in ("module", "js")]
    if extra := hass.data.get(DATA_EXTRA_MODULE_URL):
        urls += list(extra.urls)
    versions = sorted(urls)
    urls = sorted({u.split("?")[0] for u in urls if u.startswith("/") and not u.startswith("/api/wandpanel")})
    text = json.dumps(config, sort_keys=True, default=str)
    refs = _refs(config)
    icons = {m[1] for _, v in _walk(config) if isinstance(v, str) and (m := ICON.match(v))}
    if refs:
        registry = er.async_get(hass)
        for entity_id in Lean(refs, (), "").entities(hass) or ():
            entry, state = registry.async_get(entity_id), hass.states.get(entity_id)
            for icon in (entry and entry.icon, state and state.attributes.get("icon")):
                if isinstance(icon, str) and (m := ICON.match(icon)):
                    icons.add(m[1])
    icons -= {"mdi", "hass", "hassio", "custom"}
    cache: dict[str, Lean] = hass.data[DOMAIN].lean
    mark = hashlib.sha256(json.dumps([text, versions, sorted(icons)]).encode()).hexdigest()[:16]
    if (old := cache.get(path)) and old.key == mark:
        return old
    types = {v.removeprefix("custom:") for k, v in _walk(config) if k == "type" and isinstance(v, str) and v.startswith("custom:")}
    skip = [] if refs is None else await hass.async_add_executor_job(_skip, Path(hass.config.path("www")), urls, types, icons, text)
    cache[path] = Lean(refs, tuple(skip), mark)
    return cache[path]


async def async_frame(hass: HomeAssistant, frame: Frame) -> Lean | None:
    """Bedarf aller Panels eines Rahmens zusammen."""
    needs = [await async_lean(hass, p) for p in list(hass.data[DOMAIN].pages(frame)) or [frame.path]]
    if None in needs:
        return None
    if len(needs) == 1:
        return needs[0]
    refs = None if any(n.refs is None for n in needs) else frozenset().union(*(n.refs for n in needs))
    skip = set(needs[0].skip).intersection(*(n.skip for n in needs[1:]))
    return Lean(refs, tuple(sorted(skip)), hashlib.sha256("".join(n.key for n in needs).encode()).hexdigest()[:16])


@callback
def protect(hass: HomeAssistant) -> None:
    """Rahmen im schnellen Modus nur die Entitaeten ihres Panels abonnieren lassen."""
    commands = hass.data.get(websocket_api.DOMAIN, {})
    if "subscribe_entities" not in commands:
        _LOGGER.warning("Der schnelle Modus steht in dieser Version von Home Assistant nicht zur Verfügung")
        return
    original, schema = commands["subscribe_entities"]

    @websocket_api.async_response
    async def limited(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
        store = hass.data[DOMAIN]
        frame = next((f for f in store.frames.values() if f.login and f.login == connection.refresh_token_id), None)
        if frame and frame.lean:
            try:
                if (lean := await async_frame(hass, frame)) and (ids := lean.entities(hass)):
                    msg = {**msg, "entity_ids": ids}
            except Exception:  # noqa: BLE001 lieber alles senden als nichts
                _LOGGER.exception("Bedarf des Panels nicht ermittelt")
        original(hass, connection, msg)

    @callback
    def subscribe(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
        store = hass.data.get(DOMAIN)
        if store and connection.user.id == store.user_id and "entity_ids" not in msg:
            limited(hass, connection, msg)
        else:
            original(hass, connection, msg)

    websocket_api.async_register_command(hass, "subscribe_entities", subscribe, schema)
