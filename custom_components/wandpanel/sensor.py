"""Messwerte des Rahmens: Auslastung, Temperatur, Speicher und WLAN."""

from __future__ import annotations

from homeassistant.components.sensor import SensorDeviceClass, SensorEntity, SensorStateClass
from homeassistant.const import (
    PERCENTAGE,
    SIGNAL_STRENGTH_DECIBELS_MILLIWATT,
    EntityCategory,
    UnitOfInformation,
    UnitOfTemperature,
)

from .entity import FrameEntity, setup_frames


async def async_setup_entry(hass, entry, async_add_entities) -> None:
    setup_frames(
        hass, entry, async_add_entities, lambda s, f: [
            Measured(s, f, "cpu", PERCENTAGE, None, "mdi:chip"),
            Measured(s, f, "ram", PERCENTAGE, None, "mdi:memory"),
            Measured(s, f, "temperature", UnitOfTemperature.CELSIUS, SensorDeviceClass.TEMPERATURE, None),
            Measured(s, f, "storage", UnitOfInformation.GIGABYTES, SensorDeviceClass.DATA_SIZE, None),
            Measured(s, f, "wifi", SIGNAL_STRENGTH_DECIBELS_MILLIWATT, SensorDeviceClass.SIGNAL_STRENGTH, None),
        ]
    )


class Measured(FrameEntity, SensorEntity):
    _attr_entity_category = EntityCategory.DIAGNOSTIC
    _attr_state_class = SensorStateClass.MEASUREMENT

    def __init__(self, store, frame, key: str, unit: str, kind: SensorDeviceClass | None, icon: str | None) -> None:
        super().__init__(store, frame, key)
        self._attr_native_unit_of_measurement = unit
        self._attr_device_class = kind
        self._attr_icon = icon

    @property
    def available(self) -> bool:
        return self.frame.online and self.key in self.frame.status

    @property
    def native_value(self) -> float | None:
        return self.frame.status.get(self.key)
