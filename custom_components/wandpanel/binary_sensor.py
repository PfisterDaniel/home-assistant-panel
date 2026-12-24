"""Verbindungsstatus."""

from __future__ import annotations

from datetime import datetime, timedelta

from homeassistant.components.binary_sensor import BinarySensorDeviceClass, BinarySensorEntity
from homeassistant.const import EntityCategory
from homeassistant.core import callback
from homeassistant.helpers.event import async_track_time_interval

from .entity import FrameEntity, setup_frames


async def async_setup_entry(hass, entry, async_add_entities) -> None:
    setup_frames(hass, entry, async_add_entities, lambda s, f: [Online(s, f, "online"), Alarm(s, f, "alarm_active")])


class Online(FrameEntity, BinarySensorEntity):
    _attr_device_class = BinarySensorDeviceClass.CONNECTIVITY
    _attr_entity_category = EntityCategory.DIAGNOSTIC

    @property
    def available(self) -> bool:
        return True

    @property
    def is_on(self) -> bool:
        return self.frame.online

    async def async_added_to_hass(self) -> None:
        await super().async_added_to_hass()
        self.async_on_remove(async_track_time_interval(self.hass, self._tick, timedelta(seconds=30)))

    @callback
    def _tick(self, now: datetime) -> None:
        self.async_write_ha_state()


class Alarm(FrameEntity, BinarySensorEntity):
    """An, solange eine Alarmmeldung auf dem Rahmen steht."""

    @property
    def available(self) -> bool:
        return True

    @property
    def is_on(self) -> bool:
        return self.frame.alarm is not None

    @property
    def extra_state_attributes(self) -> dict[str, str | None]:
        alarm = self.frame.alarm or {}
        return {k: alarm.get(k) for k in ("title", "message", "level")} | {"ended_by": self.frame.alarm_end}
