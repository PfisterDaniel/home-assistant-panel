"""Bilder und Kopplung verwalten."""

from __future__ import annotations

import asyncio
import hashlib
import json
import hmac
import io
import re
import secrets
import shutil
import time
from collections.abc import Callable
from datetime import datetime
from pathlib import Path
from typing import Any
from urllib.parse import urlsplit

from PIL import Image, ImageOps

from homeassistant.components import persistent_notification
from homeassistant.components.lovelace.const import LOVELACE_DATA
from homeassistant.const import EVENT_HOMEASSISTANT_STOP
from homeassistant.core import callback, HomeAssistant
from homeassistant.exceptions import HomeAssistantError
from homeassistant.helpers import device_registry as dr
from homeassistant.helpers.dispatcher import async_dispatcher_connect, async_dispatcher_send
from homeassistant.helpers.event import async_call_later
from homeassistant.helpers.storage import Store
from homeassistant.util import dt as dt_util

from .sprache import L
from .const import (
    UPDATE_SECONDS,
    WAIT_SECONDS,
    CODE_ATTEMPTS,
    CODE_SECONDS,
    DOMAIN,
    GUEST_IMAGES,
    GUEST_SECONDS,
    IMAGE_SIZE,
    INVITE_IMAGES,
    MIN_FREE,
    MAX_PIXELS,
    ONLINE_SECONDS,
    SIGNAL_NEW,
    SIGNAL_UPDATE,
    THUMB_SIZE,
)


class ShareLimit(Exception):
    """Zu viele Bilder ueber einen Link oder zu wenig Speicherplatz."""


class InvalidImage(Exception):
    """Datei ist kein lesbares Bild."""


def _hash(token: str) -> str:
    return hashlib.sha256(token.encode()).hexdigest()


def _taken(img: Image.Image) -> int:
    """Aufnahmezeit aus den Metadaten in Sekunden, 0 wenn unbekannt."""
    try:
        exif = img.getexif()
        text = exif.get_ifd(0x8769).get(0x9003) or exif.get(0x0132)
        return int(datetime.strptime(str(text).strip("\0 "), "%Y:%m:%d %H:%M:%S").timestamp())
    except Exception:  # noqa: BLE001 - fehlende oder kaputte Angaben sind kein Hindernis
        return 0


def _convert(raw: bytes) -> tuple[bytes, bytes, int]:
    """Drehung anwenden, verkleinern, Metadaten (z. B. GPS) entfernen."""
    try:
        with Image.open(io.BytesIO(raw)) as src:
            if src.width * src.height > MAX_PIXELS:
                raise InvalidImage(L("Bild hat zu viele Pixel", "The image has too many pixels"))
            taken = _taken(src)
            src.draft("RGB", (IMAGE_SIZE[0] * 2, IMAGE_SIZE[1] * 2))
            img = ImageOps.exif_transpose(src)
            if img.mode in ("RGBA", "LA", "P"):
                rgba = img.convert("RGBA")
                img = Image.new("RGB", rgba.size)
                img.paste(rgba, mask=rgba.getchannel("A"))
            img = img.convert("RGB")
            img.thumbnail(IMAGE_SIZE, Image.Resampling.LANCZOS)
            full = io.BytesIO()
            img.save(full, "JPEG", quality=88, optimize=True)
            img.thumbnail(THUMB_SIZE, Image.Resampling.LANCZOS)
            thumb = io.BytesIO()
            img.save(thumb, "JPEG", quality=80)
    except InvalidImage:
        raise
    except Exception as err:  # Pillow wirft je nach Format sehr verschiedene Fehler
        raise InvalidImage(L("Datei ist kein lesbares Bild", "The file is not a readable image")) from err
    return full.getvalue(), thumb.getvalue(), taken


def _number(low: int, high: int) -> Callable[[Any], int]:
    def check(value: Any) -> int:
        if isinstance(value, bool) or not isinstance(value, (int, float)) or not low <= value <= high:
            raise ValueError(L(f"Zahl von {low} bis {high} erwartet", f"Number from {low} to {high} expected"))
        return int(value)

    return check


def _flag(value: Any) -> bool:
    if not isinstance(value, bool):
        raise ValueError(L("Ja oder Nein erwartet", "Yes or no expected"))
    return value


def _url(value: Any) -> str:
    if not isinstance(value, str) or len(value) > 255 or not re.match(r"https?://[^/\s]+", value.strip()):
        raise ValueError(L("Die Adresse muss mit http:// oder https:// beginnen", "The address must start with http:// or https://"))
    return value.strip()


def _text(limit: int, required: bool = False) -> Callable[[Any], str]:
    def check(value: Any) -> str:
        if not isinstance(value, str) or len(value.strip()) > limit or (required and not value.strip()):
            raise ValueError(L(f"Text mit höchstens {limit} Zeichen erwartet", f"Text of at most {limit} characters expected"))
        return value.strip()

    return check


def _choice(*options: str) -> Callable[[Any], str]:
    def check(value: Any) -> str:
        if value not in options:
            raise ValueError(L("Unbekannte Auswahl", "Unknown choice"))
        return value

    return check


VIEW = {"rotate": 0, "fit": "", "x": 50, "y": 50, "zoom": 100}


def check_view(value: Any) -> dict[str, Any]:
    """Drehung, Darstellung und Ausschnitt eines Bildes. Leer = unveraendert."""
    if not isinstance(value, dict):
        raise ValueError(L("Ungültige Ansicht", "Invalid view"))
    checks = {"rotate": _number(0, 270), "fit": _choice("", "fill", "fit"), "x": _number(0, 100), "y": _number(0, 100), "zoom": _number(100, 300)}
    view = {**VIEW, **{k: check(value[k]) for k, check in checks.items() if k in value}}
    if view["rotate"] % 90:
        raise ValueError(L("Drehung nur in Schritten von 90 Grad", "Rotation only in steps of 90 degrees"))
    return {} if view == VIEW else view


def all_photos() -> str:
    return L("Alle Fotos", "All photos")



def check_albums(value: Any) -> list[str]:
    """Namen der Alben eines Bildes. Ein Album besteht, solange mindestens ein Bild darin liegt."""
    if not isinstance(value, list) or len(value) > 50:
        raise ValueError(L("Ungültige Alben", "Invalid albums"))
    names = [_text(60, True)(v) for v in value]
    if all_photos() in names:
        raise ValueError(L(f"„{all_photos()}“ ist als Name vergeben", f"“{all_photos()}” is not available as a name"))
    return sorted(dict.fromkeys(names), key=str.casefold)


def _plans(value: Any) -> list[dict[str, Any]]:
    if not isinstance(value, list) or len(value) > 6 or not all(isinstance(p, dict) for p in value):
        raise ValueError(L("Höchstens 7 Zeitpläne", "7 schedules at most"))
    minute = _number(0, 1439)
    return [
        {"on": _flag(p.get("on", True)), "from": minute(p.get("from")), "to": minute(p.get("to")), "days": _number(0, 127)(p.get("days"))}
        for p in value
    ]


THEMES = ("dark", "light")
BACKGROUNDS = ("blur", "black", "gradient")
ORDERS = ("random", "added", "taken")
VIDEOS = ("loop", "once", "next")

# Namen wie im Launcher (Prefs.kt). Uhrzeiten in Minuten seit Mitternacht, Tage als Bits ab Montag
SETTINGS: dict[str, Callable[[Any], Any]] = {
    "name": _text(60, True),
    "place": _text(60),
    "url": _url,
    "slide": _number(3, 86400),
    "idle": _number(5, 3600),
    "standby": _flag,
    "from": _number(0, 1439),
    "to": _number(0, 1439),
    "days": _number(0, 127),
    "more": _plans,
    "brightness": _number(1, 100),
    "fill": _flag,
    "background": _choice(*BACKGROUNDS),
    "order": _choice(*ORDERS),
    "newest": _flag,
    "caption": _flag,
    "sender": _flag,  # „Von …“ bei Fotos, die per Handy kamen
    "clock": _flag,
    "weather": _flag,
    "weather_entity": _text(255),
    "unit": _choice("C", "F"),
    "collage": _flag,
    "collage_max": _number(2, 4),
    "volume": _number(0, 100),
    "video": _choice(*VIDEOS),
    "autoplay": _flag,
    "automute": _flag,
    "album": _text(60),
    "faces": _flag,
    "theme": _choice(*THEMES),
}


def check_settings(values: Any, strict: bool = True) -> dict[str, Any]:
    """Nur bekannte Einstellungen uebernehmen. strict: ValueError bei ungueltigen Werten, sonst auslassen."""
    if not isinstance(values, dict):
        if strict:
            raise ValueError(L("Einstellungen fehlen", "Settings are missing"))
        return {}
    result = {}
    for key, check in SETTINGS.items():
        if key in values:
            try:
                result[key] = check(values[key])
            except ValueError:
                if strict:
                    raise
    return result


class Frame:
    """Ein gekoppelter Rahmen."""

    def __init__(self, data: dict[str, Any]) -> None:
        self.id: str = data["id"]
        self.name: str = data["name"]
        self.token: str = data["token"]
        self.settings: dict[str, Any] = data.get("settings", {})
        self.rev: int = data.get("rev", 0)
        self.seen: float | None = None
        self.seen_at: str | None = None
        self.acked: int | None = None
        self.version: str | None = None
        self.login: str | None = data.get("login")  # ID des Refresh-Tokens fuer das Dashboard
        self.more: list[str] = data.get("more", [])  # weitere Panels, am Rahmen durch Wischen erreichbar
        self.lean: bool = data.get("lean", True)  # nur Karten und Entitaeten des Panels laden
        self.alarm: dict[str, Any] | None = data.get("alarm")  # steht gerade auf dem Rahmen
        self.update: dict[str, Any] | None = None  # angestossenes Update des Launchers
        self.alarm_end: str | None = None  # wodurch der letzte Alarm endete
        self.status: dict[str, float] = {}  # Messwerte des Geraets
        self.albums: list[str] = []  # Alben mit Fotos, die nur auf dem Rahmen liegen
        self.base: str | None = None  # Adresse, unter der dieser Rahmen Home Assistant erreicht

    def data(self) -> dict[str, Any]:
        return {"id": self.id, "name": self.name, "token": self.token, "settings": self.settings, "rev": self.rev, "login": self.login, "lean": self.lean, "more": self.more, "alarm": self.alarm}

    @property
    def online(self) -> bool:
        return self.seen is not None and time.monotonic() - self.seen < ONLINE_SECONDS

    @property
    def ready(self) -> bool:
        """Der Rahmen hat seine Einstellungen schon einmal gemeldet."""
        return "url" in self.settings

    @property
    def path(self) -> str:
        """Erster Teil des Pfads der Dashboard-Adresse: http://ha:8123/flur-panel/licht -> flur-panel"""
        return urlsplit(self.settings.get("url", "")).path.strip("/").split("/")[0]

    def touch(self) -> None:
        self.seen = time.monotonic()
        self.seen_at = dt_util.utcnow().isoformat()

    def public(self) -> dict[str, Any]:
        return {
            "id": self.id,
            "name": self.name,
            "path": self.path,
            "online": self.online,
            "last_seen": self.seen_at,
            "settings": self.settings,
            "ready": self.ready,
            "synced": self.acked == self.rev,
            "version": self.version,
            "albums": self.albums,
            "lean": self.lean,
        }


def check_status(values: Any) -> dict[str, float]:
    """Nur bekannte Messwerte in sinnvollen Grenzen."""
    limits = {"cpu": (0, 100), "ram": (0, 100), "temperature": (-40, 150), "storage": (0, 100000), "wifi": (-120, 0)}
    if not isinstance(values, dict):
        return {}
    return {
        k: v
        for k, (low, high) in limits.items()
        if isinstance(v := values.get(k), (int, float)) and not isinstance(v, bool) and low <= v <= high
    }


class _Store(Store[dict[str, Any]]):
    async def _async_migrate_func(
        self, old_major_version: int, old_minor_version: int, old_data: dict[str, Any]
    ) -> dict[str, Any]:
        """Version 1 kannte genau einen Rahmen, bis 2.1 gehoerte ein Bild allen, keinem oder einem Rahmen."""
        if old_major_version == 2:
            images = [
                {**{k: v for k, v in i.items() if k != "frame"}, "frames": None if (f := i.get("frame")) is None else [f] if f else []}
                for i in old_data.get("images", [])
            ]
            return {**old_data, "images": images}
        frames = []
        if old_data.get("token"):
            frames.append({"id": secrets.token_hex(8), "name": L("Bilderrahmen", "Photo frame"), "token": old_data["token"]})
        return {"frames": frames, "images": [{**i, "frames": None} for i in old_data.get("images", [])]}


class PanelStore:
    """Dateien unter <config>/wandpanel, Verzeichnis in .storage.

    image["frames"]: None = alle Rahmen, auch kuenftige, sonst die Liste ihrer IDs.
    """

    def __init__(self, hass: HomeAssistant) -> None:
        self.hass = hass
        self.root = Path(hass.config.path(DOMAIN))
        self._store = _Store(hass, 2, DOMAIN, private=True, minor_version=2)
        self._convert_lock = asyncio.Lock()
        self.images: list[dict[str, Any]] = []
        self.frames: dict[str, Frame] = {}
        self.invites: list[dict[str, Any]] = []
        self._guests: dict[str, dict[str, Any]] = {}  # QR-Codes der Rahmen, nur im Speicher
        self._received: dict[str, tuple[str, int]] = {}  # Bilder je Link und Tag
        self._panels: list[str] = []
        self.lean: dict[str, Any] = {}  # Bedarf je Panel, siehe lean.py
        self.user_id: str | None = None  # Benutzer, mit dem die Rahmen ihr Dashboard oeffnen
        self.login_lock = asyncio.Lock()
        self._code: str | None = None
        self._code_until = 0.0
        self._code_tries = 0
        self._alarm_timers: dict[str, Callable[[], None]] = {}

    async def async_load(self) -> None:
        data = await self._store.async_load() or {}
        self.user_id = data.get("user")
        self.invites = data.get("invites", [])
        self.frames = {f["id"]: Frame(f) for f in data.get("frames", [])}
        self.images = await self.hass.async_add_executor_job(self._existing, data.get("images", []))
        if "panels" in data:
            self._panels = data["panels"]
        else:  # was die Rahmen bisher zeigen, wird beim ersten Mal uebernommen
            self._panels = [p for p in dict.fromkeys(f.path for f in self.frames.values()) if self._dashboard(p)]

        for frame in self.frames.values():
            self._alarm_timer(frame)

    def close(self) -> None:
        for cancel in self._alarm_timers.values():
            cancel()
        self._alarm_timers.clear()

    # Update des Launchers

    @property
    def apk(self) -> Path:
        return self.root / "launcher.apk"

    async def async_update_frame(self, frame: Frame, release: dict[str, Any], raw: bytes) -> None:
        """Rahmen aktualisieren und warten, bis er sich mit der neuen Version meldet."""
        if frame.update is not None:
            raise HomeAssistantError(L("Das Update läuft schon", "The update is already running"))
        if len(raw) != release["size"] or hashlib.sha256(raw).hexdigest() != release["sha256"]:
            raise HomeAssistantError(L("Die geladene Datei ist beschädigt", "The downloaded file is damaged"))

        def save() -> None:
            part = self.apk.with_suffix(".part")
            part.write_bytes(raw)
            part.replace(self.apk)

        done = asyncio.Event()

        @callback
        def updated() -> None:
            if frame.version == release["version"] or (frame.update or {}).get("error") or self.frames.get(frame.id) is not frame:
                done.set()

        frame.update = {"id": secrets.token_hex(8), **{k: release[k] for k in ("version", "size", "sha256")}}
        remove = async_dispatcher_connect(self.hass, SIGNAL_UPDATE, updated)
        try:
            await self.hass.async_add_executor_job(save)
            async_dispatcher_send(self.hass, SIGNAL_UPDATE)
            async with asyncio.timeout(UPDATE_SECONDS):
                await done.wait()
            if error := frame.update.get("error"):
                raise HomeAssistantError(error)
        except TimeoutError as err:
            raise HomeAssistantError(L("Der Rahmen hat das Update nicht bestätigt", "The frame did not confirm the update")) from err
        finally:
            remove()
            frame.update = None
            async_dispatcher_send(self.hass, SIGNAL_UPDATE)

    @staticmethod
    def update_for(frame: Frame) -> dict[str, Any] | None:
        """Nur solange die neue Version nicht laeuft und nichts fehlgeschlagen ist."""
        u = frame.update
        return None if u is None or "error" in u or frame.version == u["version"] else u

    @callback
    def async_update_failed(self, frame: Frame, data: Any) -> None:
        if frame.update and isinstance(data, dict) and data.get("id") == frame.update["id"]:
            frame.update["error"] = str(data.get("text") or L("Update fehlgeschlagen", "Update failed"))[:200]
            async_dispatcher_send(self.hass, SIGNAL_UPDATE)

    # Alarmmeldungen

    def _alarm_timer(self, frame: Frame) -> None:
        if cancel := self._alarm_timers.pop(frame.id, None):
            cancel()
        if frame.alarm is None or (until := frame.alarm["until"]) is None:
            return

        async def expired(_now: Any) -> None:
            self._alarm_timers.pop(frame.id, None)
            await self.async_alarm_end(frame, "timeout")

        self._alarm_timers[frame.id] = async_call_later(self.hass, max(0, until - time.time()), expired)

    async def async_alarm(self, frame: Frame, alarm: dict[str, Any], duration: int) -> None:
        """Alarm auf den Rahmen bringen, ein vorhandener wird ersetzt. duration 0 = bis er quittiert wird."""
        frame.alarm = {**alarm, "id": secrets.token_hex(8), "sent": time.time(), "until": time.time() + duration if duration else None}
        frame.alarm_end = None
        await self._alarm_changed(frame)

    async def async_alarm_end(self, frame: Frame, by: str, alarm_id: Any = None) -> None:
        if frame.alarm is None or alarm_id not in (None, frame.alarm["id"]):
            return
        frame.alarm = None
        frame.alarm_end = by
        await self._alarm_changed(frame)

    async def _alarm_changed(self, frame: Frame) -> None:
        self._alarm_timer(frame)
        async_dispatcher_send(self.hass, SIGNAL_UPDATE)  # zuerst zum Rahmen, dann auf die Platte
        if frame.id in self.frames:
            await self._save()

    def alarm_for(self, frame: Frame) -> dict[str, Any] | None:
        """Fuer den Rahmen mit Restzeit und Alter statt Uhrzeiten, seine Uhr kann falsch gehen."""
        if (a := frame.alarm) is None:
            return None
        left = None if a["until"] is None else max(1, round(a["until"] - time.time()))
        return {k: a[k] for k in ("id", "title", "message", "level", "icon", "volume")} | {"left": left, "age": max(0, round(time.time() - a["sent"]))}

    def _existing(self, images: list[dict[str, Any]]) -> list[dict[str, Any]]:
        self.root.mkdir(parents=True, exist_ok=True)
        return [i for i in images if self.path(i["id"]).is_file()]

    async def _save(self) -> None:
        await self._store.async_save(
            {"frames": [f.data() for f in self.frames.values()], "images": self.images, "panels": list(self.panels()), "user": self.user_id, "invites": self.invites}
        )

    async_save = _save

    # Panels: gewoehnliche Dashboards von Home Assistant, nur ohne Eintrag in der Seitenleiste

    def _dashboard(self, path: str) -> dict[str, Any] | None:
        """Angaben zu einem in der Oberflaeche angelegten Dashboard."""
        board = self.hass.data[LOVELACE_DATA].dashboards.get(path) if path else None
        return board.config if board is not None and board.mode == "storage" else None

    def panels(self) -> dict[str, str]:
        """Pfad und eindeutiger Name. Anderswo geloeschte Dashboards fallen heraus."""
        result: dict[str, str] = {}
        for path in self._panels:
            if config := self._dashboard(path):
                title = config.get("title") or path
                result[path] = f"{title} ({path})" if title in result.values() else title
        return result

    async def async_add_panel(self, path: Any) -> None:
        if not isinstance(path, str) or self._dashboard(path) is None:
            raise HomeAssistantError(L("Dashboard nicht gefunden", "Dashboard not found"))
        if path not in self._panels:
            self._panels.append(path)
            await self._save()
        async_dispatcher_send(self.hass, SIGNAL_UPDATE)

    def pages(self, frame: Frame) -> dict[str, str]:
        """Panels dieses Rahmens mit Namen, das erste erscheint beim Antippen. Leer bei eigener Adresse."""
        known = self.panels()
        return {p: known[p] for p in (frame.path, *frame.more) if p in known} if frame.path in known else {}

    async def async_assign(self, frame: Frame, path: Any) -> None:
        """Dieses Panel zuerst zeigen. Gehoert es schon zum Rahmen, tauscht es nur den Platz."""
        pages = list(self.pages(frame))
        await self.async_set_panels(frame, [path, *(p for p in (pages if path in pages else pages[1:]) if p != path)])

    async def async_set_panels(self, frame: Frame, paths: Any) -> None:
        """Alle Panels des Rahmens festlegen, das erste erscheint beim Antippen."""
        known = self.panels()
        if not isinstance(paths, list) or not paths or not all(isinstance(p, str) and p in known for p in paths):
            raise HomeAssistantError(L("Panel nicht gefunden", "Panel not found"))
        if not frame.ready:
            raise HomeAssistantError(L("Der Rahmen hat seine Einstellungen noch nicht gemeldet", "The frame has not reported its settings yet"))
        path, *more = dict.fromkeys(paths)
        if more != frame.more:
            frame.more = more
            await self._save()
            async_dispatcher_send(self.hass, SIGNAL_UPDATE)
        if frame.path != path:
            now = urlsplit(frame.settings["url"])
            await self.async_change(frame, {"url": f"{frame.base or f'{now.scheme}://{now.netloc}'}/{path}"})

    async def async_set_lean(self, frame: Frame, value: Any) -> None:
        if not isinstance(value, bool):
            raise ValueError(L("Ungültiger Wert", "Invalid value"))
        frame.lean = value
        await self._save()
        async_dispatcher_send(self.hass, SIGNAL_UPDATE)

    # Bilder

    def path(self, image_id: str, thumb: bool = False) -> Path:
        return self.root / f"{image_id}{'.thumb' if thumb else ''}.jpg"

    def image(self, image_id: str) -> dict[str, Any] | None:
        return next((i for i in self.images if i["id"] == image_id), None)

    def images_for(self, frame: Frame) -> list[str]:
        return [i["id"] for i in self.images if not i.get("pending") and (i["frames"] is None or frame.id in i["frames"])]

    def stamp(self, frame: Frame) -> str:
        """Aendert sich, sobald der Rahmen etwas abholen soll."""
        state = [frame.rev, frame.lean, list(self.pages(frame).items()), self.meta(frame), frame.alarm and frame.alarm["id"], frame.update and frame.update["id"]]
        return hashlib.sha256(json.dumps(state, sort_keys=True).encode()).hexdigest()[:16]

    async def async_wait(self, frame: Frame, stamp: Any) -> bool:
        """Auf eine Aenderung fuer den Rahmen warten, damit sie sofort ankommt."""
        news = asyncio.Event()
        stop = False

        @callback
        def updated() -> None:
            news.set()

        @callback
        def stopping(_event: Any) -> None:
            nonlocal stop
            stop = True
            news.set()

        remove = [
            async_dispatcher_connect(self.hass, SIGNAL_UPDATE, updated),
            self.hass.bus.async_listen(EVENT_HOMEASSISTANT_STOP, stopping),
        ]
        try:
            async with asyncio.timeout(WAIT_SECONDS):
                while not stop and self.frames.get(frame.id) is frame:
                    if self.stamp(frame) != stamp:
                        return True
                    await news.wait()
                    news.clear()
        except TimeoutError:
            pass
        finally:
            for call in remove:
                call()
        return False

    def check_frames(self, value: Any) -> list[str] | None:
        """Rahmen eines Bildes. ValueError, wenn einer nicht gekoppelt ist."""
        if value is None:
            return None
        if not isinstance(value, list) or not all(isinstance(f, str) and f in self.frames for f in value):
            raise ValueError(L("Rahmen nicht gefunden", "Frame not found"))
        return [f for f in self.frames if f in value]

    async def async_add(self, name: str, raw: bytes, frames: list[str] | None, extra: dict[str, Any] | None = None) -> dict[str, Any]:
        async with self._convert_lock:  # nacheinander, schont den Speicher
            full, thumb, taken = await self.hass.async_add_executor_job(_convert, raw)
            image_id = hashlib.sha256(full).hexdigest()[:32]
            if image := self.image(image_id):
                if extra and extra.get("pending"):  # ohne Freigabe aendert sich an vorhandenen Bildern nichts
                    return image
                shown = image["frames"]  # dasselbe Bild fuer weitere Rahmen
                both = None if shown is None or frames is None else shown + [f for f in frames if f not in shown]
                if both != shown:
                    image["frames"] = both
                    await self._save()
                return image

            def write() -> None:
                self.path(image_id, True).write_bytes(thumb)
                self.path(image_id).write_bytes(full)

            await self.hass.async_add_executor_job(write)
            image = {"id": image_id, "name": name[:200], "added": dt_util.utcnow().isoformat(), "frames": frames, "caption": "", "taken": taken, **(extra or {})}
            self.images.append(image)
            await self._save()
            return image

    async def async_update_image(self, image: dict[str, Any], values: dict[str, Any]) -> None:
        image.update(values)
        await self._save()

    # Fotos per Link

    def share(self, token: str) -> dict[str, Any] | None:
        """Gueltige Einladung oder gueltiger QR-Code zu einem Link."""
        if (guest := self._guests.get(token)) is not None:
            return guest if time.monotonic() < guest["end"] else None
        invite = next((i for i in self.invites if hmac.compare_digest(i["token"].encode(), token.encode())), None)
        if invite is None or (invite["until"] and dt_util.now().date().isoformat() > invite["until"]):
            return None
        return invite

    def new_guest(self, frame: Frame) -> str:
        """Link fuer den QR-Code am Rahmen, der vorige dieses Rahmens gilt dann nicht mehr."""
        now = time.monotonic()
        self._guests = {t: g for t, g in self._guests.items() if g["end"] > now and g["frames"] != [frame.id]}
        token = secrets.token_urlsafe(16)
        self._guests[token] = {"id": token, "guest": True, "name": "", "frames": [frame.id], "album": "", "approve": False, "end": now + GUEST_SECONDS}
        return token

    async def async_save_invite(self, data: dict[str, Any]) -> dict[str, Any]:
        """Einladung anlegen oder aendern, der Link bleibt dabei gleich."""
        name, album, until = data.get("name"), data.get("album", ""), data.get("until") or None
        if not isinstance(name, str) or not (name := " ".join(name.split())) or len(name) > 40:
            raise ValueError(L("Gib einen Namen mit höchstens 40 Zeichen ein", "Enter a name with up to 40 characters"))
        if not isinstance(album, str):
            raise ValueError(L("Ungültiges Album", "Invalid album"))
        album = check_albums([album])[0] if album.strip() else ""
        if until is not None and (not isinstance(until, str) or dt_util.parse_date(until) is None):
            raise ValueError(L("Ungültiges Datum", "Invalid date"))
        values = {"name": name, "frames": self.check_frames(data.get("frames")), "album": album, "approve": data.get("approve") is True, "until": dt_util.parse_date(until).isoformat() if until else None}
        if data.get("id"):
            if (invite := next((i for i in self.invites if i["id"] == data["id"]), None)) is None:
                raise ValueError(L("Einladung nicht gefunden", "Invitation not found"))
            invite.update(values)
        else:
            invite = {"id": secrets.token_hex(8), "token": secrets.token_urlsafe(16), "created": dt_util.utcnow().isoformat(), "count": 0, **values}
            self.invites.append(invite)
        await self._save()
        return invite

    async def async_remove_invite(self, invite_id: str) -> bool:
        left = [i for i in self.invites if i["id"] != invite_id]
        if len(left) == len(self.invites):
            return False
        self.invites = left
        await self._save()
        return True

    async def async_receive(self, invite: dict[str, Any], name: str, raw: bytes, caption: str, sender: str) -> None:
        """Bild von der Upload-Seite uebernehmen."""
        guest = bool(invite.get("guest"))
        day = "" if guest else dt_util.now().date().isoformat()
        seen, count = self._received.get(invite["id"], (day, 0))
        count = count if seen == day else 0
        if count >= (GUEST_IMAGES if guest else INVITE_IMAGES):
            raise ShareLimit
        self._received[invite["id"]] = (day, count + 1)  # auch Fehlversuche kosten Rechenzeit
        if (await self.hass.async_add_executor_job(shutil.disk_usage, self.root)).free < MIN_FREE:
            raise ShareLimit
        # Zeigt ein Rahmen nur ein Album, muss das Bild auch darin liegen
        frames = [f for f in self.frames.values() if invite["frames"] is None or f.id in invite["frames"]]
        albums = sorted({a for a in (invite["album"], *(f.settings.get("album", "") for f in frames)) if a}, key=str.casefold)
        extra = {"caption": caption, "from": sender if guest else invite["name"], "albums": check_albums(albums)}
        if invite["approve"]:
            extra["pending"] = True
        image = await self.async_add(name or L("Foto", "Photo"), raw, invite["frames"], extra)
        if not guest:
            invite["count"] = invite.get("count", 0) + 1
            await self._save()
        if image.get("pending"):
            persistent_notification.async_create(
                self.hass,
                L(f"Neue Fotos von {extra['from']} warten auf der Seite [Wandpanel](/wandpanel) auf deine Freigabe.", f"New photos from {extra['from']} are waiting for your approval on the page [Wandpanel](/wandpanel)."),
                L("Fotos für den Bilderrahmen", "Photos for the photo frame"),
                "wandpanel_freigabe",
            )

    async def async_frame_images(self, frame: Frame, images: Any) -> None:
        """Genau diese Bilder auf dem Rahmen zeigen, die anderen Rahmen behalten ihre."""
        if not isinstance(images, list) or not all(isinstance(i, str) for i in images):
            raise ValueError(L("Ungültige Bilder", "Invalid images"))
        chosen = set(images)
        for image in self.images:
            if image.get("pending"):
                continue
            shown = image["frames"]
            if (image["id"] in chosen) == (shown is None or frame.id in shown):
                continue
            image["frames"] = [*shown, frame.id] if image["id"] in chosen else [f for f in (self.frames if shown is None else shown) if f != frame.id]
        await self._save()

    async def async_views(self, frame: Frame, views: Any) -> None:
        """Am Rahmen gedrehte oder zugeschnittene Bilder uebernehmen."""
        if not isinstance(views, dict):
            return
        changed = False
        for image_id in self.images_for(frame):
            if image_id not in views or (image := self.image(image_id)) is None:
                continue
            try:
                view = check_view(views[image_id])
            except ValueError:
                continue
            if view != image.get("view", {}):
                image["view"] = view
                changed = True
        if changed:
            await self._save()

    def albums(self, frame: Frame) -> list[str]:
        """Alben, die dieser Rahmen zeigen kann."""
        shown = set(self.images_for(frame))
        names = {a for i in self.images if i["id"] in shown for a in i.get("albums", [])}
        return sorted(names.union(frame.albums), key=str.casefold)

    async def async_save_album(self, old: str, name: str, images: list[str]) -> None:
        """Album anlegen, umbenennen oder fuellen. Ohne Namen wird es aufgeloest, die Bilder bleiben."""
        if name:
            check_albums([name])
        for image in self.images:
            names = [a for a in image.get("albums", []) if a not in (old, name)]
            if name and image["id"] in images:
                names.append(name)
            image["albums"] = check_albums(names)
        await self._save()
        for frame in self.frames.values():
            if old and old != name and frame.settings.get("album") == old and old not in frame.albums:
                await self.async_change(frame, {"album": name})
        async_dispatcher_send(self.hass, SIGNAL_UPDATE)

    async def async_albums(self, frame: Frame, own: Any, changed: Any) -> None:
        """Alben vom Rahmen: Namen seiner eigenen Fotos und dort geaenderte Zuordnungen."""
        update = False
        try:
            names = check_albums(own)
        except ValueError:
            names = frame.albums
        if names != frame.albums:
            frame.albums = names
            update = True
        saved = False
        for image_id in self.images_for(frame) if isinstance(changed, dict) else ():
            if image_id not in changed or (image := self.image(image_id)) is None:
                continue
            try:
                albums = check_albums(changed[image_id])
            except ValueError:
                continue
            if albums != image.get("albums", []):
                image["albums"] = albums
                saved = True
        if saved:
            await self._save()
        if saved or update:
            async_dispatcher_send(self.hass, SIGNAL_UPDATE)

    async def async_delete(self, image_id: str) -> bool:
        if self.image(image_id) is None:
            return False
        self.images = [i for i in self.images if i["id"] != image_id]
        await self._save()

        def remove() -> None:
            self.path(image_id).unlink(missing_ok=True)
            self.path(image_id, True).unlink(missing_ok=True)

        await self.hass.async_add_executor_job(remove)
        return True

    async def async_remove_all(self) -> None:
        await self._store.async_remove()
        await self.hass.async_add_executor_job(lambda: shutil.rmtree(self.root, ignore_errors=True))

    # Rahmen

    def new_code(self) -> str:
        self._code = f"{secrets.randbelow(10**6):06d}"
        self._code_until = time.monotonic() + CODE_SECONDS
        self._code_tries = 0
        return self._code

    def frame_for(self, token: str) -> Frame | None:
        digest = _hash(token)
        return next((f for f in self.frames.values() if hmac.compare_digest(digest, f.token)), None)

    async def async_pair(self, code: str, old_token: str) -> str | None:
        """Code einmalig gegen ein Token tauschen. Ein bereits bekannter Rahmen bleibt derselbe."""
        if self._code is None or time.monotonic() > self._code_until:
            return None
        if not hmac.compare_digest(code.encode(), self._code.encode()):
            self._code_tries += 1
            if self._code_tries >= CODE_ATTEMPTS:
                self._code = None
            return None
        self._code = None
        token = secrets.token_urlsafe(32)
        frame = self.frame_for(old_token) if old_token else None
        if known := frame is not None:
            frame.token = _hash(token)
        else:
            names = {f.name for f in self.frames.values()}
            n = 1
            while (name := L("Bilderrahmen", "Photo frame") if n == 1 else L(f"Bilderrahmen {n}", f"Photo frame {n}")) in names:
                n += 1
            frame = Frame({"id": secrets.token_hex(8), "name": name, "token": _hash(token)})
            self.frames[frame.id] = frame
        frame.touch()
        await self._save()
        if not known:
            async_dispatcher_send(self.hass, SIGNAL_NEW, frame)
        return token

    async def async_sync(self, frame: Frame, rev: int, dirty: bool, values: dict[str, Any], version: str, status: Any = None) -> None:
        """Am Rahmen geaenderte Werte uebernehmen, ausser Home Assistant hat inzwischen selbst geaendert."""
        was = (frame.online, frame.acked, frame.version, frame.status)
        frame.touch()
        frame.status = check_status(status)
        frame.version = version
        if dirty and rev == frame.rev:
            new = {**frame.settings, **values}
        else:  # nur ergaenzen, was hier noch fehlt
            new = {**values, **frame.settings}
        new.setdefault("name", frame.name)
        new.setdefault("sender", True)  # kennen Launcher bis 4.3 nicht, wirkt trotzdem
        # Nach einem Launcher-Update stehen neue Einstellungen dort auf Vorgabe: einmal neu schicken
        stale = was[2] != version and rev == frame.rev and any(new[k] != v for k, v in values.items())
        if new != frame.settings or stale:
            # Kennt der Rahmen schon alles, gilt der neue Stand als uebernommen
            known = all(values.get(k) == v for k, v in new.items() if k in values or k != "sender")
            await self._apply(frame, new)
            frame.acked = frame.rev if known else rev
            async_dispatcher_send(self.hass, SIGNAL_UPDATE)
            return
        frame.acked = rev
        if was != (True, frame.acked, version, frame.status):
            async_dispatcher_send(self.hass, SIGNAL_UPDATE)

    async def _apply(self, frame: Frame, new: dict[str, Any]) -> None:
        renamed = new.get("name", frame.name) != frame.name
        frame.settings = new
        frame.name = new.get("name", frame.name)
        frame.rev += 1
        await self._save()
        if renamed:
            registry = dr.async_get(self.hass)
            for device in registry.async_get_devices(identifiers={(DOMAIN, frame.id)}):
                registry.async_update_device(device.id, name=frame.name)

    async def async_change(self, frame: Frame, values: dict[str, Any]) -> None:
        """Werte aus Home Assistant, der Rahmen holt sie beim naechsten Abgleich."""
        if not frame.ready:
            raise HomeAssistantError(L("Der Rahmen hat seine Einstellungen noch nicht gemeldet", "The frame has not reported its settings yet"))
        new = {**frame.settings, **values}
        if new != frame.settings:
            await self._apply(frame, new)
        async_dispatcher_send(self.hass, SIGNAL_UPDATE)

    def weather_places(self) -> list[dict[str, str]]:
        return [{"id": s.entity_id, "name": s.name} for s in self.hass.states.async_all("weather")]

    def weather(self, frame: Frame) -> dict[str, Any]:
        """Aktuelles Wetter und waehlbare Orte fuer den Rahmen."""
        places = self.weather_places()
        result: dict[str, Any] = {"places": places}
        entity = frame.settings.get("weather_entity") or (places[0]["id"] if places else "")
        state = self.hass.states.get(entity) if entity else None
        if state and isinstance(temperature := state.attributes.get("temperature"), (int, float)):
            result |= {
                "temperature": temperature,
                "unit": state.attributes.get("temperature_unit", "°C"),
                "condition": state.state,
            }
        return result

    def meta(self, frame: Frame) -> dict[str, dict[str, Any]]:
        """Beschreibung und Zeitpunkte der Bilder, fuer Anzeige und Reihenfolge."""
        shown = set(self.images_for(frame))
        sender = frame.settings.get("sender", True)
        result = {}
        for image in self.images:
            if image["id"] in shown:
                added = dt_util.parse_datetime(image["added"])
                result[image["id"]] = {
                    "caption": "\n".join(filter(None, (image.get("caption", ""), sender and image.get("from") and L(f"Von {image['from']}", f"From {image['from']}")))),
                    "added": int(added.timestamp()) if added else 0,
                    "taken": image.get("taken", 0),
                    "view": image.get("view", {}),
                    "albums": image.get("albums", []),
                }
        return result

    async def async_remove_frame(self, frame: Frame) -> None:
        """Zugang entziehen. Nur ihm zugeordnete Bilder bleiben, erscheinen aber auf keinem anderen Rahmen."""
        self.frames.pop(frame.id, None)
        self._guests = {t: g for t, g in self._guests.items() if g["frames"] != [frame.id]}
        for image in [*self.images, *self.invites]:
            if image["frames"] is not None:
                image["frames"] = [f for f in image["frames"] if f != frame.id]
        await self._save()
        registry = dr.async_get(self.hass)
        for device in registry.async_get_devices(identifiers={(DOMAIN, frame.id)}):
            registry.async_remove_device(device.id)
