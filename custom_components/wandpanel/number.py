"""Zeiten, Helligkeit und Lautstaerke."""

from __future__ import annotations

from homeassistant.components.number import NumberEntity, NumberMode
from homeassistant.const import PERCENTAGE, EntityCategory, UnitOfTime

from .entity import FrameEntity, setup_frames


async def async_setup_entry(hass, entry, async_add_entities) -> None:
    setup_frames(
        hass, entry, async_add_entities, lambda s, f: [
            Seconds(s, f, "slide", 3, 86400),
            Seconds(s, f, "idle", 5, 3600),
            Percent(s, f, "brightness", 1),
            Percent(s, f, "volume", 0),
        ]
    )


class Seconds(FrameEntity, NumberEntity):
    _attr_entity_category = EntityCategory.CONFIG
    _attr_mode = NumberMode.BOX
    _attr_native_step = 1
    _attr_native_unit_of_measurement = UnitOfTime.SECONDS

    def __init__(self, store, frame, key: str, low: int, high: int) -> None:
        super().__init__(store, frame, key)
        self._attr_native_min_value = low
        self._attr_native_max_value = high

    @property
    def native_value(self) -> int | None:
        return self.value

    async def async_set_native_value(self, value: float) -> None:
        await self.change(int(value))


class Percent(Seconds):
    _attr_mode = NumberMode.SLIDER
    _attr_native_unit_of_measurement = PERCENTAGE

    def __init__(self, store, frame, key: str, low: int) -> None:
        super().__init__(store, frame, key, low, 100)
