"""HTTP-Schnittstelle fuer die Oberflaeche und den Rahmen."""

from __future__ import annotations

from http import HTTPStatus
from typing import Any

from aiohttp import web

from homeassistant.core import HomeAssistant
from homeassistant.exceptions import HomeAssistantError
from homeassistant.helpers.http import KEY_HASS, HomeAssistantView

from . import access, lean
from .sprache import L
from .const import CODE_SECONDS, DOMAIN, MAX_UPLOAD
from .store import Frame, InvalidImage, PanelStore, check_albums, check_settings, check_view

TOKEN_HEADER = "X-Wandpanel-Token"


def _store(request: web.Request) -> PanelStore:
    store = request.app[KEY_HASS].data.get(DOMAIN)
    if store is None:
        raise web.HTTPServiceUnavailable
    return store


async def _json(request: web.Request) -> dict[str, Any]:
    """JSON-Objekt aus der Anfrage, sonst leer."""
    try:
        data = await request.json()
    except ValueError:
        return {}
    return data if isinstance(data, dict) else {}


def _admin(request: web.Request) -> bool:
    return request["hass_user"].is_admin


def _frame(request: web.Request) -> Frame | None:
    return _store(request).frame_for(request.headers.get(TOKEN_HEADER, ""))


class ImagesView(HomeAssistantView):
    """Uebersicht und Upload (angemeldete Benutzer)."""

    url = "/api/wandpanel/images"
    name = "api:wandpanel:images"

    async def get(self, request: web.Request) -> web.Response:
        store = _store(request)
        return self.json({"images": store.images, "panels": [{"path": p, "title": t} for p, t in store.panels().items()], "frames": [f.public() | {"panels": list(store.pages(f))} for f in store.frames.values()], "weather": store.weather_places()})

    async def post(self, request: web.Request) -> web.Response:
        store = _store(request)
        target = request.query.get("frame")
        try:
            frames = store.check_frames(None if target is None else [target] if target else [])
        except ValueError as err:
            return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        if not request.content_type.startswith("multipart/"):
            return self.json_message(L("Datei fehlt", "File is missing"), HTTPStatus.BAD_REQUEST)
        part = await (await request.multipart()).next()
        if part is None or part.name != "file":
            return self.json_message(L("Datei fehlt", "File is missing"), HTTPStatus.BAD_REQUEST)
        raw = bytearray()
        while chunk := await part.read_chunk(65536):
            raw += chunk
            if len(raw) > MAX_UPLOAD:
                return self.json_message(L("Datei ist zu groß (max. 40 MB)", "The file is too large (max. 40 MB)"), HTTPStatus.REQUEST_ENTITY_TOO_LARGE)
        try:
            return self.json(await store.async_add(part.filename or L("Bild", "Image"), bytes(raw), frames))
        except InvalidImage as err:
            return self.json_message(str(err), HTTPStatus.UNSUPPORTED_MEDIA_TYPE)


class ImageView(HomeAssistantView):
    """Vorschau, Zuordnung und Loeschen."""

    url = "/api/wandpanel/images/{image_id}"
    name = "api:wandpanel:image"

    async def get(self, request: web.Request, image_id: str) -> web.StreamResponse:
        store = _store(request)
        if store.image(image_id) is None:
            return self.json_message(L("Nicht gefunden", "Not found"), HTTPStatus.NOT_FOUND)
        return web.FileResponse(store.path(image_id, thumb=True))

    async def post(self, request: web.Request, image_id: str) -> web.Response:
        store = _store(request)
        data = await _json(request)
        if (image := store.image(image_id)) is None:
            return self.json_message(L("Nicht gefunden", "Not found"), HTTPStatus.NOT_FOUND)
        caption = data.get("caption", "")
        if not isinstance(caption, str) or len(caption) > 200:
            return self.json_message(L("Beschreibung ist zu lang (max. 200 Zeichen)", "The caption is too long (max. 200 characters)"), HTTPStatus.BAD_REQUEST)
        values = {k: data[k] for k in ("caption",) if k in data}
        if data.get("pending") is False:
            values["pending"] = False
        if "frames" in data:
            try:
                values["frames"] = store.check_frames(data["frames"])
            except ValueError as err:
                return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        if "view" in data:
            try:
                values["view"] = check_view(data["view"])
            except ValueError as err:
                return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        if "albums" in data:
            try:
                values["albums"] = check_albums(data["albums"])
            except ValueError as err:
                return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        await store.async_update_image(image, values)
        return self.json(image)

    async def delete(self, request: web.Request, image_id: str) -> web.Response:
        if not await _store(request).async_delete(image_id):
            return self.json_message(L("Nicht gefunden", "Not found"), HTTPStatus.NOT_FOUND)
        return self.json({"ok": True})


class CodeView(HomeAssistantView):
    """Kopplungscode erzeugen (nur Administratoren)."""

    url = "/api/wandpanel/code"
    name = "api:wandpanel:code"

    async def post(self, request: web.Request) -> web.Response:
        if not _admin(request):
            return self.json_message(L("Nur für Administratoren", "Administrators only"), HTTPStatus.FORBIDDEN)
        return self.json({"code": _store(request).new_code(), "seconds": CODE_SECONDS})


class FrameView(HomeAssistantView):
    """Rahmen umbenennen, einstellen, entfernen (nur Administratoren)."""

    url = "/api/wandpanel/frames/{frame_id}"
    name = "api:wandpanel:frame"

    async def post(self, request: web.Request, frame_id: str) -> web.Response:
        if not _admin(request):
            return self.json_message(L("Nur für Administratoren", "Administrators only"), HTTPStatus.FORBIDDEN)
        store = _store(request)
        if (frame := store.frames.get(frame_id)) is None:
            return self.json_message(L("Nicht gefunden", "Not found"), HTTPStatus.NOT_FOUND)
        data = await _json(request)
        try:
            if "panel" in data:
                await store.async_assign(frame, data["panel"])
            elif "panels" in data:
                await store.async_set_panels(frame, data["panels"])
            elif "lean" in data:
                await store.async_set_lean(frame, data["lean"])
            else:
                await store.async_change(frame, check_settings(data.get("settings", {})))
        except (ValueError, HomeAssistantError) as err:
            return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        return self.json(frame.public())

    async def delete(self, request: web.Request, frame_id: str) -> web.Response:
        if not _admin(request):
            return self.json_message(L("Nur für Administratoren", "Administrators only"), HTTPStatus.FORBIDDEN)
        store = _store(request)
        if (frame := store.frames.get(frame_id)) is None:
            return self.json_message(L("Nicht gefunden", "Not found"), HTTPStatus.NOT_FOUND)
        access.revoke(request.app[KEY_HASS], frame)
        await store.async_remove_frame(frame)
        return self.json({"ok": True})


class AlbumsView(HomeAssistantView):
    """Album anlegen, umbenennen, fuellen oder aufloesen."""

    url = "/api/wandpanel/albums"
    name = "api:wandpanel:albums"

    async def post(self, request: web.Request) -> web.Response:
        data = await _json(request)
        old, name, images = data.get("old", ""), data.get("name"), data.get("images", [])
        if not isinstance(old, str) or not isinstance(name, str) or not isinstance(images, list):
            return self.json_message(L("Ungültiges Album", "Invalid album"), HTTPStatus.BAD_REQUEST)
        name = name.strip()
        if name and not images:
            return self.json_message(L("Wähle mindestens ein Bild aus", "Choose at least one image"), HTTPStatus.BAD_REQUEST)
        store = _store(request)
        if name and name != old and any(name in i.get("albums", []) for i in store.images):
            return self.json_message(L("Ein Album mit diesem Namen gibt es schon", "An album with this name already exists"), HTTPStatus.BAD_REQUEST)
        try:
            await store.async_save_album(old, name, images)
        except ValueError as err:
            return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        return self.json({"ok": True})


class FrameImagesView(HomeAssistantView):
    """Bilder eines Rahmens auf einmal festlegen."""

    url = "/api/wandpanel/frame_images"
    name = "api:wandpanel:frame_images"

    async def post(self, request: web.Request) -> web.Response:
        data = await _json(request)
        store = _store(request)
        if (frame := store.frames.get(str(data.get("frame")))) is None:
            return self.json_message(L("Rahmen nicht gefunden", "Frame not found"), HTTPStatus.NOT_FOUND)
        try:
            await store.async_frame_images(frame, data.get("images"))
        except ValueError as err:
            return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        return self.json({"ok": True})


class PanelsView(HomeAssistantView):
    """Ein Dashboard als Panel fuehren (nur Administratoren). Anlegen und Loeschen erledigt die Oberflaeche ueber Home Assistant."""

    url = "/api/wandpanel/panels"
    name = "api:wandpanel:panels"

    async def post(self, request: web.Request) -> web.Response:
        if not _admin(request):
            return self.json_message(L("Nur für Administratoren", "Administrators only"), HTTPStatus.FORBIDDEN)
        try:
            await _store(request).async_add_panel((await _json(request)).get("path"))
        except HomeAssistantError as err:
            return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        return self.json({"ok": True})


class PairView(HomeAssistantView):
    """Rahmen tauscht den Code gegen sein Token."""

    url = "/api/wandpanel/frame/pair"
    name = "api:wandpanel:frame:pair"
    requires_auth = False

    async def post(self, request: web.Request) -> web.Response:
        code = (await _json(request)).get("code")
        old = request.headers.get(TOKEN_HEADER, "")
        token = await _store(request).async_pair(code, old) if isinstance(code, str) else None
        if token is None:
            return self.json_message(L("Code falsch oder abgelaufen", "Code wrong or expired"), HTTPStatus.FORBIDDEN)
        return self.json({"token": token})


class SyncView(HomeAssistantView):
    """Regelmaessiger Abgleich: Einstellungen in beide Richtungen, Bilderliste zum Rahmen."""

    url = "/api/wandpanel/frame/sync"
    name = "api:wandpanel:frame:sync"
    requires_auth = False

    async def post(self, request: web.Request) -> web.Response:
        store = _store(request)
        if (frame := _frame(request)) is None:
            return self.json_message(L("Nicht gekoppelt", "Not paired"), HTTPStatus.FORBIDDEN)
        data = await _json(request)
        rev = data.get("rev")
        frame.base = f"{request.scheme}://{request.host}"
        if isinstance(done := data.get("alarm_done"), str):
            await store.async_alarm_end(frame, "acknowledged", done)
        await store.async_sync(
            frame,
            rev if isinstance(rev, int) else -1,
            data.get("dirty") is True,
            check_settings(data.get("settings"), strict=False),
            str(data.get("version", ""))[:20],
            data.get("status"),
        )
        await store.async_views(frame, data.get("views"))
        await store.async_albums(frame, data.get("own_albums", []), data.get("albums"))
        need = await lean.async_frame(request.app[KEY_HASS], frame) if frame.lean else None
        store.async_update_failed(frame, data.get("update_error"))
        return self.json({"stamp": store.stamp(frame), "update": store.update_for(frame), "alarm": store.alarm_for(frame), "lean": {"key": need.key, "skip": need.skip} if need else {}, "views": True, "login": True, "albums": True, "panel": ", ".join(store.pages(frame).values()), "pages": [{"path": f"/{p}", "title": t} for p, t in store.pages(frame).items()], "rev": frame.rev, "settings": frame.settings, "images": store.images_for(frame), "meta": store.meta(frame), "weather": store.weather(frame)})


class WaitView(HomeAssistantView):
    """Haelt die Anfrage offen, bis es fuer den Rahmen etwas Neues gibt."""

    url = "/api/wandpanel/frame/wait"
    name = "api:wandpanel:frame:wait"
    requires_auth = False

    async def post(self, request: web.Request) -> web.Response:
        store = _store(request)
        if (frame := _frame(request)) is None:
            return self.json_message(L("Nicht gekoppelt", "Not paired"), HTTPStatus.FORBIDDEN)
        return self.json({"changed": await store.async_wait(frame, (await _json(request)).get("stamp"))})


class LoginView(HomeAssistantView):
    """Anmeldung am Dashboard ohne Benutzername und Passwort."""

    url = "/api/wandpanel/frame/login"
    name = "api:wandpanel:frame:login"
    requires_auth = False

    async def post(self, request: web.Request) -> web.Response:
        store = _store(request)
        if (frame := _frame(request)) is None:
            return self.json_message(L("Nicht gekoppelt", "Not paired"), HTTPStatus.FORBIDDEN)
        client_id = (await _json(request)).get("client_id")
        if not isinstance(client_id, str) or not client_id.startswith(("http://", "https://")) or len(client_id) > 255:
            return self.json_message(L("client_id fehlt", "client_id is missing"), HTTPStatus.BAD_REQUEST)
        return self.json({"refresh_token": await access.async_login(request.app[KEY_HASS], store, frame, client_id)})


class FrameUpdateView(HomeAssistantView):
    """Launcher fuer einen Rahmen, dessen Update angestossen ist."""

    url = "/api/wandpanel/frame/update"
    name = "api:wandpanel:frame:update"
    requires_auth = False

    async def get(self, request: web.Request) -> web.StreamResponse:
        store = _store(request)
        if (frame := _frame(request)) is None:
            return self.json_message(L("Nicht gekoppelt", "Not paired"), HTTPStatus.FORBIDDEN)
        if frame.update is None:
            return self.json_message(L("Nicht gefunden", "Not found"), HTTPStatus.NOT_FOUND)
        return web.FileResponse(store.apk)


class FrameImageView(HomeAssistantView):
    """Bild fuer den Rahmen."""

    url = "/api/wandpanel/frame/images/{image_id}"
    name = "api:wandpanel:frame:image"
    requires_auth = False

    async def get(self, request: web.Request, image_id: str) -> web.StreamResponse:
        store = _store(request)
        if (frame := _frame(request)) is None:
            return self.json_message(L("Nicht gekoppelt", "Not paired"), HTTPStatus.FORBIDDEN)
        if image_id not in store.images_for(frame):
            return self.json_message(L("Nicht gefunden", "Not found"), HTTPStatus.NOT_FOUND)
        return web.FileResponse(store.path(image_id))


def register(hass: HomeAssistant) -> None:
    for view in (ImagesView, ImageView, CodeView, FrameView, AlbumsView, FrameImagesView, PanelsView, PairView, SyncView, WaitView, LoginView, FrameUpdateView, FrameImageView):
        hass.http.register_view(view())
