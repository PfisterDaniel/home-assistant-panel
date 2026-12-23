"""Beginn und Ende des Standby."""

from __future__ import annotations

from datetime import time

from homeassistant.components.time import TimeEntity
from homeassistant.const import EntityCategory

from .entity import FrameEntity, setup_frames


async def async_setup_entry(hass, entry, async_add_entities) -> None:
    setup_frames(hass, entry, async_add_entities, lambda s, f: [Clock(s, f, "from"), Clock(s, f, "to")])


class Clock(FrameEntity, TimeEntity):
    _attr_entity_category = EntityCategory.CONFIG

    @property
    def native_value(self) -> time | None:
        return None if self.value is None else time(self.value // 60, self.value % 60)

    async def async_set_value(self, value: time) -> None:
        await self.change(value.hour * 60 + value.minute)
