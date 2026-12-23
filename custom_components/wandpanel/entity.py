"""Gemeinsame Basis: ein Geraet je Rahmen."""

from __future__ import annotations

from collections.abc import Callable, Iterable
from typing import Any

from homeassistant.config_entries import ConfigEntry
from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers.device_registry import DeviceInfo
from homeassistant.helpers.dispatcher import async_dispatcher_connect
from homeassistant.helpers.entity import Entity
from homeassistant.helpers.entity_platform import AddConfigEntryEntitiesCallback

from .const import DOMAIN, SIGNAL_NEW, SIGNAL_UPDATE
from .store import Frame, PanelStore


class FrameEntity(Entity):
    """Eine Einstellung eines Rahmens."""

    _attr_has_entity_name = True
    _attr_should_poll = False

    def __init__(self, store: PanelStore, frame: Frame, key: str) -> None:
        self.store = store
        self.frame = frame
        self.key = key
        self._attr_translation_key = key
        self._attr_unique_id = f"{frame.id}_{key}"
        self._attr_device_info = DeviceInfo(
            identifiers={(DOMAIN, frame.id)}, name=frame.name, model="Panel"
        )

    @property
    def available(self) -> bool:
        return self.key in self.frame.settings

    @property
    def value(self) -> Any:
        return self.frame.settings.get(self.key)

    async def change(self, value: Any) -> None:
        await self.store.async_change(self.frame, {self.key: value})

    async def async_added_to_hass(self) -> None:
        self.async_on_remove(async_dispatcher_connect(self.hass, SIGNAL_UPDATE, self._updated))

    @callback
    def _updated(self) -> None:
        self.async_write_ha_state()


def setup_frames(
    hass: HomeAssistant,
    entry: ConfigEntry,
    add: AddConfigEntryEntitiesCallback,
    create: Callable[[PanelStore, Frame], Iterable[Entity]],
) -> None:
    """Entitaeten fuer vorhandene und spaeter gekoppelte Rahmen anlegen."""
    store: PanelStore = hass.data[DOMAIN]

    @callback
    def new(frame: Frame) -> None:
        add(create(store, frame))

    for frame in store.frames.values():
        new(frame)
    entry.async_on_unload(async_dispatcher_connect(hass, SIGNAL_NEW, new))
