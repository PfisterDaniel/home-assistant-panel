"""Adresse des Dashboards."""

from __future__ import annotations

from homeassistant.components.text import TextEntity
from homeassistant.const import EntityCategory
from homeassistant.exceptions import ServiceValidationError

from .entity import FrameEntity, setup_frames
from .store import check_settings


async def async_setup_entry(hass, entry, async_add_entities) -> None:
    setup_frames(hass, entry, async_add_entities, lambda s, f: [Address(s, f, "url")])


class Address(FrameEntity, TextEntity):
    _attr_entity_category = EntityCategory.CONFIG

    @property
    def native_value(self) -> str | None:
        return self.value

    async def async_set_value(self, value: str) -> None:
        try:
            await self.change(check_settings({"url": value})["url"])
        except ValueError as err:
            raise ServiceValidationError(str(err)) from err
