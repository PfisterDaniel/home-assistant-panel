"""Launcher der Rahmen aktualisieren: Home Assistant laedt ihn von GitHub, der Rahmen holt ihn hier ab."""

from __future__ import annotations

from datetime import timedelta
import logging
from typing import Any

from aiohttp import ClientError, ClientTimeout
from awesomeversion import AwesomeVersion

from homeassistant.components.update import UpdateDeviceClass, UpdateEntity, UpdateEntityFeature
from homeassistant.const import EntityCategory
from homeassistant.core import HomeAssistant
from homeassistant.exceptions import HomeAssistantError
from homeassistant.helpers.aiohttp_client import async_get_clientsession
from homeassistant.helpers.update_coordinator import DataUpdateCoordinator, UpdateFailed

from .const import APK_MAX, APK_NAME, DOMAIN, RELEASE_API, UPDATE_FROM
from .entity import FrameEntity, setup_frames
from .sprache import L

_LOGGER = logging.getLogger(__name__)
INTERVAL = timedelta(hours=6)


def read_release(data: Any) -> dict[str, Any]:
    """Angaben zum Launcher aus der Antwort von GitHub. ValueError, wenn etwas fehlt."""
    try:
        asset = next(a for a in data["assets"] if a["name"] == APK_NAME)
        kind, digest = asset["digest"].split(":")
        release = {
            "version": data["tag_name"].removeprefix("v"),
            "notes": data.get("body") or "",
            "page": data["html_url"],
            "url": asset["browser_download_url"],
            "size": int(asset["size"]),
            "sha256": digest,
        }
    except (StopIteration, KeyError, TypeError, AttributeError) as err:
        raise ValueError("Release ohne Launcher") from err
    if kind != "sha256" or not 0 < release["size"] <= APK_MAX or not AwesomeVersion(release["version"]).valid:
        raise ValueError("Angaben zum Launcher ungueltig")
    return release


class Releases(DataUpdateCoordinator[dict[str, Any]]):
    """Neuestes Release, eine Abfrage fuer alle Rahmen."""

    def __init__(self, hass: HomeAssistant, entry) -> None:
        super().__init__(hass, _LOGGER, config_entry=entry, name="Panel Releases", update_interval=INTERVAL)

    async def _async_update_data(self) -> dict[str, Any]:
        try:
            async with async_get_clientsession(self.hass).get(RELEASE_API, timeout=ClientTimeout(total=30)) as r:
                r.raise_for_status()
                release = read_release(await r.json())
        except (ClientError, TimeoutError, ValueError) as err:
            self.update_interval = timedelta(minutes=15)  # etwa beim Start ohne Internet
            raise UpdateFailed(str(err)) from err
        self.update_interval = INTERVAL
        return release


async def async_setup_entry(hass, entry, async_add_entities) -> None:
    releases = Releases(hass, entry)
    # Ohne Internet laeuft alles andere weiter, die naechste Abfrage kommt von selbst
    entry.async_create_background_task(hass, releases.async_refresh(), "wandpanel_releases")
    setup_frames(hass, entry, async_add_entities, lambda s, f: [Launcher(s, f, releases)])


class Launcher(FrameEntity, UpdateEntity):
    _attr_device_class = UpdateDeviceClass.FIRMWARE
    _attr_entity_category = EntityCategory.CONFIG

    def __init__(self, store, frame, releases: Releases) -> None:
        super().__init__(store, frame, "launcher")
        self.releases = releases

    async def async_added_to_hass(self) -> None:
        await super().async_added_to_hass()
        self.async_on_remove(self.releases.async_add_listener(self._updated))

    async def async_update(self) -> None:
        """„Nach Updates suchen“ in Home Assistant."""
        await self.releases.async_request_refresh()

    @property
    def available(self) -> bool:
        return True

    @property
    def capable(self) -> bool:
        """Aeltere Launcher koennen sich noch nicht selbst aktualisieren."""
        return self.frame.version is not None and AwesomeVersion(self.frame.version) >= UPDATE_FROM

    @property
    def supported_features(self) -> UpdateEntityFeature:
        base = UpdateEntityFeature.RELEASE_NOTES | UpdateEntityFeature.PROGRESS
        return base | UpdateEntityFeature.INSTALL if self.capable else base

    @property
    def in_progress(self) -> bool:
        return self.frame.update is not None

    @property
    def installed_version(self) -> str | None:
        return self.frame.version

    @property
    def latest_version(self) -> str | None:
        return self.releases.data["version"] if self.releases.data else None

    @property
    def release_url(self) -> str | None:
        return self.releases.data["page"] if self.releases.data else None

    @property
    def release_summary(self) -> str | None:
        if self.frame.version is None or self.capable:
            return None
        return L(
            f"Updates über WLAN gehen ab Launcher {UPDATE_FROM}. Bitte diesen Stand einmal per USB oder Karte installieren.",
            f"Updates over Wi-Fi need launcher {UPDATE_FROM} or later. Please install it once via USB or memory card.",
        )

    async def async_release_notes(self) -> str | None:
        return self.releases.data["notes"] if self.releases.data else None

    async def async_install(self, version: str | None, backup: bool, **kwargs: Any) -> None:
        release = self.releases.data
        if not release or not self.capable:
            raise HomeAssistantError(L("Kein Update verfügbar", "No update available"))
        if not self.frame.online:
            raise HomeAssistantError(L("Der Rahmen ist nicht verbunden", "The frame is not connected"))
        try:
            async with async_get_clientsession(self.hass).get(release["url"], timeout=ClientTimeout(total=120)) as r:
                r.raise_for_status()
                raw = await r.read()
        except (ClientError, TimeoutError) as err:
            raise HomeAssistantError(L("Download von GitHub fehlgeschlagen", "Download from GitHub failed")) from err
        await self.store.async_update_frame(self.frame, release, raw)
