"""Schalter: Schlafmodus und Diashow."""

from __future__ import annotations

from typing import Any

from homeassistant.components.switch import SwitchEntity
from homeassistant.const import EntityCategory

from .entity import FrameEntity, setup_frames

KEYS = ("standby", "fill", "clock", "weather", "caption", "sender", "collage", "faces")


async def async_setup_entry(hass, entry, async_add_entities) -> None:
    setup_frames(hass, entry, async_add_entities, lambda s, f: [Toggle(s, f, k) for k in KEYS])


class Toggle(FrameEntity, SwitchEntity):
    _attr_entity_category = EntityCategory.CONFIG

    @property
    def is_on(self) -> bool | None:
        return self.value

    async def async_turn_on(self, **kwargs: Any) -> None:
        await self.change(True)

    async def async_turn_off(self, **kwargs: Any) -> None:
        await self.change(False)
