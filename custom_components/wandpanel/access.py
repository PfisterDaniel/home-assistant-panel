"""Zugang der Rahmen: eigener Benutzer ohne Passwort, Panels nur fuer Rahmen und Administratoren."""

from __future__ import annotations

import logging
from typing import Any

from homeassistant.auth.const import GROUP_ID_USER
from homeassistant.auth.models import TOKEN_TYPE_NORMAL, User
from homeassistant.components import websocket_api
from homeassistant.core import HomeAssistant, callback

from .sprache import L
from .const import DOMAIN
from .store import Frame, PanelStore

_LOGGER = logging.getLogger(__name__)
USER_NAME = "Panel"
OLD_USER_NAME = "Wandpanel"  # bis 3.6


async def async_login(hass: HomeAssistant, store: PanelStore, frame: Frame, client_id: str) -> str:
    """Neues Refresh-Token fuer das Dashboard dieses Rahmens, das bisherige verfaellt.

    Der Benutzer hat keine Anmeldedaten: Niemand kann sich mit ihm auf der Anmeldeseite anmelden.
    """
    async with store.login_lock:
        user = await hass.auth.async_get_user(store.user_id) if store.user_id else None
        if user is None:
            user = await hass.auth.async_create_user(USER_NAME, group_ids=[GROUP_ID_USER], local_only=True)
            store.user_id = user.id
        revoke(hass, frame)
        token = await hass.auth.async_create_refresh_token(
            user, client_id, client_name=f"Panel {frame.id}", token_type=TOKEN_TYPE_NORMAL
        )
        frame.login = token.id
        await store.async_save()
        return token.token


async def async_rename_user(hass: HomeAssistant, store: PanelStore) -> None:
    """Den eigenen Benutzer aus frueheren Versionen auf den neuen Namen umstellen."""
    user = await hass.auth.async_get_user(store.user_id) if store.user_id else None
    if user and user.name == OLD_USER_NAME:
        await hass.auth.async_update_user(user, name=USER_NAME)


@callback
def revoke(hass: HomeAssistant, frame: Frame) -> None:
    """Sitzung des Rahmens beenden."""
    if frame.login and (token := hass.auth.async_get_refresh_token(frame.login)):
        hass.auth.async_remove_refresh_token(token)
    frame.login = None


async def async_remove_user(hass: HomeAssistant, user_id: str | None) -> None:
    if user_id and (user := await hass.auth.async_get_user(user_id)):
        await hass.auth.async_remove_user(user)


def _hidden(hass: HomeAssistant, user: User) -> set[str]:
    """Panels, die dieser Benutzer nicht oeffnen darf. Administratoren brauchen sie zum Bearbeiten."""
    store: PanelStore | None = hass.data.get(DOMAIN)
    if store is None or user.is_admin or user.id == store.user_id:
        return set()
    return set(store.panels())


class _WithoutPanels:
    """Verbindung, die gesperrte Panels aus der Antwort auf get_panels streicht."""

    def __init__(self, connection: websocket_api.ActiveConnection, hidden: set[str]) -> None:
        self._connection = connection
        self._hidden = hidden

    def __getattr__(self, name: str) -> Any:
        return getattr(self._connection, name)

    def send_message(self, message: Any) -> None:
        if isinstance(message, dict) and isinstance(message.get("result"), dict):
            message = {**message, "result": {k: v for k, v in message["result"].items() if k not in self._hidden}}
        self._connection.send_message(message)


@callback
def protect(hass: HomeAssistant) -> None:
    """Die beiden Befehle umhuellen, ueber die das Frontend Dashboards findet und laedt."""
    commands = hass.data.get(websocket_api.DOMAIN, {})
    if "get_panels" not in commands or "lovelace/config" not in commands:
        _LOGGER.error("Panels lassen sich in dieser Version von Home Assistant nicht sperren")
        return
    panels, panels_schema = commands["get_panels"]
    config, config_schema = commands["lovelace/config"]

    @callback
    def get_panels(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
        hidden = _hidden(hass, connection.user)
        panels(hass, _WithoutPanels(connection, hidden) if hidden else connection, msg)

    @callback
    def get_config(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
        if msg.get("url_path") in _hidden(hass, connection.user):
            connection.send_error(msg["id"], websocket_api.ERR_UNAUTHORIZED, L("Dieses Panel lässt sich nur auf einem Panel öffnen", "This panel can only be opened on a panel"))
            return
        config(hass, connection, msg)

    websocket_api.async_register_command(hass, "get_panels", get_panels, panels_schema)
    websocket_api.async_register_command(hass, "lovelace/config", get_config, config_schema)
