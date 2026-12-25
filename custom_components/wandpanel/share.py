"""Fotos per Link annehmen: Einladungen, Upload-Seite ohne Anmeldung und QR-Code am Rahmen."""

from __future__ import annotations

import asyncio
from http import HTTPStatus
import json
import secrets
from typing import Any
from urllib.parse import quote

from aiohttp import BodyPartReader, web
import segno

from homeassistant.core import HomeAssistant
from homeassistant.helpers.http import KEY_HASS, HomeAssistantView
from homeassistant.helpers.network import NoURLAvailableError, get_url

from .const import GUEST_SECONDS, MAX_UPLOAD
from .http import _admin, _frame, _json, _store
from .share_page import PAGE
from .sprache import L
from .store import InvalidImage, ShareLimit

_uploads = asyncio.Semaphore(4)  # begrenzt den Speicher fuer gleichzeitige Uploads


def link(hass: HomeAssistant, token: str) -> dict[str, Any]:
    """Adresse zum Weitergeben. external ist False, wenn sie nur im Heimnetz gilt."""
    external = True
    try:
        base = get_url(hass, allow_internal=False, prefer_external=True)
    except NoURLAvailableError:
        external = False
        base = get_url(hass)
    url = f"{base}/api/wandpanel/share/{quote(token)}"
    rows = ["".join("1" if dark else "0" for dark in row) for row in segno.make(url, error="m", micro=False).matrix_iter(border=4)]
    return {"url": url, "qr": rows, "external": external}


def _clean(text: str, limit: int) -> str:
    return " ".join("".join(c if c.isprintable() else " " for c in text).split())[:limit]


async def _read(part: BodyPartReader, limit: int) -> bytes | None:
    """Teil einer Anfrage lesen, None wenn er zu gross ist."""
    raw = bytearray()
    while chunk := await part.read_chunk(65536):
        raw += chunk
        if len(raw) > limit:
            return None
    return bytes(raw)


class ShareView(HomeAssistantView):
    """Upload-Seite. Der Link berechtigt nur zum Senden, er zeigt keine vorhandenen Bilder."""

    url = "/api/wandpanel/share/{token}"
    name = "api:wandpanel:share"
    requires_auth = False

    async def get(self, request: web.Request, token: str) -> web.Response:
        store = _store(request)
        invite = store.share(token)
        nonce = secrets.token_urlsafe(16)
        names = [f.name for f in store.frames.values() if invite and (invite["frames"] is None or f.id in invite["frames"])]
        info = {"valid": invite is not None, "frames": names, "guest": bool(invite and invite.get("guest")), "approve": bool(invite and invite["approve"])}
        data = json.dumps(info).replace("<", "\\u003c")
        return web.Response(
            text=PAGE.replace("%NONCE%", nonce).replace("%DATA%", data),
            content_type="text/html",
            status=HTTPStatus.OK if invite else HTTPStatus.NOT_FOUND,
            headers={
                "Content-Security-Policy": f"default-src 'none'; style-src 'nonce-{nonce}'; script-src 'nonce-{nonce}'; img-src blob:; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'",
                "Referrer-Policy": "no-referrer",
                "Cache-Control": "no-store",
                "X-Robots-Tag": "noindex",
            },
        )

    async def post(self, request: web.Request, token: str) -> web.Response:
        store = _store(request)
        if store.share(token) is None:
            return self.json_message("expired", HTTPStatus.NOT_FOUND)
        if not request.content_type.startswith("multipart/"):
            return self.json_message("missing", HTTPStatus.BAD_REQUEST)
        texts = {"caption": "", "name": ""}
        async with _uploads:
            reader = await request.multipart()
            while (part := await reader.next()) is not None:
                if not isinstance(part, BodyPartReader):
                    break
                if part.name in texts:
                    if (raw := await _read(part, 2000)) is None:
                        return self.json_message("text", HTTPStatus.BAD_REQUEST)
                    texts[part.name] = raw.decode("utf-8", "replace")
                elif part.name == "file":
                    if (raw := await _read(part, MAX_UPLOAD)) is None:
                        return self.json_message("large", HTTPStatus.REQUEST_ENTITY_TOO_LARGE)
                    # Waehrend des Hochladens kann die Einladung gesperrt worden sein
                    if (invite := store.share(token)) is None:
                        return self.json_message("expired", HTTPStatus.NOT_FOUND)
                    try:
                        await store.async_receive(invite, _clean(part.filename or "", 200), raw, _clean(texts["caption"], 200), _clean(texts["name"], 40))
                    except InvalidImage:
                        return self.json_message("image", HTTPStatus.UNSUPPORTED_MEDIA_TYPE)
                    except ShareLimit:
                        return self.json_message("limit", HTTPStatus.TOO_MANY_REQUESTS)
                    return self.json({"ok": True})
        return self.json_message("missing", HTTPStatus.BAD_REQUEST)


class InvitesView(HomeAssistantView):
    """Einladungen anzeigen, anlegen und aendern (nur Administratoren)."""

    url = "/api/wandpanel/invites"
    name = "api:wandpanel:invites"

    async def get(self, request: web.Request) -> web.Response:
        if not _admin(request):
            return self.json_message(L("Nur für Administratoren", "Administrators only"), HTTPStatus.FORBIDDEN)
        store, hass = _store(request), request.app[KEY_HASS]
        return self.json([{k: v for k, v in i.items() if k != "token"} | {"valid": store.share(i["token"]) is not None} | link(hass, i["token"]) for i in store.invites])

    async def post(self, request: web.Request) -> web.Response:
        if not _admin(request):
            return self.json_message(L("Nur für Administratoren", "Administrators only"), HTTPStatus.FORBIDDEN)
        try:
            invite = await _store(request).async_save_invite(await _json(request))
        except ValueError as err:
            return self.json_message(str(err), HTTPStatus.BAD_REQUEST)
        return self.json({"id": invite["id"]})


class InviteView(HomeAssistantView):
    """Einladung sperren (nur Administratoren)."""

    url = "/api/wandpanel/invites/{invite_id}"
    name = "api:wandpanel:invite"

    async def delete(self, request: web.Request, invite_id: str) -> web.Response:
        if not _admin(request):
            return self.json_message(L("Nur für Administratoren", "Administrators only"), HTTPStatus.FORBIDDEN)
        if not await _store(request).async_remove_invite(invite_id):
            return self.json_message(L("Nicht gefunden", "Not found"), HTTPStatus.NOT_FOUND)
        return self.json({"ok": True})


class GuestView(HomeAssistantView):
    """Kurz gueltiger Link fuer den QR-Code am Rahmen."""

    url = "/api/wandpanel/frame/guest"
    name = "api:wandpanel:frame:guest"
    requires_auth = False

    async def post(self, request: web.Request) -> web.Response:
        if (frame := _frame(request)) is None:
            return self.json_message(L("Nicht gekoppelt", "Not paired"), HTTPStatus.FORBIDDEN)
        return self.json(link(request.app[KEY_HASS], _store(request).new_guest(frame)) | {"seconds": GUEST_SECONDS})


def register(hass: HomeAssistant) -> None:
    for view in (ShareView, InvitesView, InviteView, GuestView):
        hass.http.register_view(view())
