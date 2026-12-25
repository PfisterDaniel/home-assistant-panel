"""Bilder fuer den Panel-Bilderrahmen in Home Assistant verwalten."""

from __future__ import annotations

from pathlib import Path

from homeassistant.components import frontend, panel_custom
from homeassistant.components.http import StaticPathConfig
from homeassistant.config_entries import ConfigEntry
from homeassistant.const import Platform
from homeassistant.core import HomeAssistant
from homeassistant.helpers import config_validation as cv
from homeassistant.helpers.typing import ConfigType

from . import access, http, lean, notify, share, sprache
from .const import DOMAIN, PANEL_URL, STATIC_URL, VERSION
from .store import PanelStore

PLATFORMS = [Platform.BINARY_SENSOR, Platform.NOTIFY, Platform.NUMBER, Platform.SELECT, Platform.SENSOR, Platform.SWITCH, Platform.TEXT, Platform.TIME, Platform.UPDATE]

CONFIG_SCHEMA = cv.config_entry_only_config_schema(DOMAIN)


async def async_setup(hass: HomeAssistant, config: ConfigType) -> bool:
    """Einmalig je Start: Pfade lassen sich nicht wieder abmelden."""
    sprache.use(hass.config.language)
    await hass.http.async_register_static_paths(
        [StaticPathConfig(STATIC_URL, str(Path(__file__).parent / "frontend"), False)]
    )
    http.register(hass)
    share.register(hass)
    access.protect(hass)
    lean.protect(hass)
    notify.register(hass)
    return True


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    store = PanelStore(hass)
    await store.async_load()
    hass.data[DOMAIN] = store
    if entry.title in ("Wandpanel Bilderrahmen", "Wandpanel", "Panel"):  # Namen bis 3.1, bis 3.6 und bis 4.0.0
        hass.config_entries.async_update_entry(entry, title="Home Assistant Panel")
    await access.async_rename_user(hass, store)
    await panel_custom.async_register_panel(
        hass,
        frontend_url_path=PANEL_URL,
        webcomponent_name="wandpanel-panel",
        module_url=f"{STATIC_URL}/panel.js?v={VERSION}",
        sidebar_title="Wandpanel",
        sidebar_icon="mdi:image-frame",
        require_admin=False,
    )
    await hass.config_entries.async_forward_entry_setups(entry, PLATFORMS)
    return True


async def async_unload_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    if not await hass.config_entries.async_unload_platforms(entry, PLATFORMS):
        return False
    frontend.async_remove_panel(hass, PANEL_URL)
    hass.data.pop(DOMAIN).close()
    return True


async def async_remove_entry(hass: HomeAssistant, entry: ConfigEntry) -> None:
    """Beim Entfernen der Integration auch die hochgeladenen Bilder loeschen."""
    store = PanelStore(hass)
    await store.async_load()
    await access.async_remove_user(hass, store.user_id)
    await store.async_remove_all()
