"""Alarmmeldungen: je Rahmen eine Entitaet, dazu Aktionen mit allen Angaben fuer Automationen."""

from __future__ import annotations

import voluptuous as vol

from homeassistant.components.notify import DOMAIN as NOTIFY, NotifyEntity, NotifyEntityFeature
from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers import config_validation as cv
from homeassistant.helpers.service import async_register_platform_entity_service

from .const import ALARM_ICONS, ALARM_LEVELS, DOMAIN
from .entity import FrameEntity, setup_frames


@callback
def register(hass: HomeAssistant) -> None:
    async_register_platform_entity_service(
        hass,
        DOMAIN,
        "send_alarm",
        entity_domain=NOTIFY,
        schema={
            vol.Required("title"): vol.All(cv.string, vol.Length(min=1, max=120)),
            vol.Optional("message", default=""): vol.All(cv.string, vol.Length(max=500)),
            vol.Optional("level", default="alarm"): vol.In(ALARM_LEVELS),
            vol.Optional("icon"): vol.In(ALARM_ICONS),
            vol.Optional("volume", default=80): vol.All(vol.Coerce(int), vol.Range(0, 100)),
            vol.Optional("duration", default=0): vol.All(vol.Coerce(int), vol.Range(0, 86400)),
        },
        func="async_send_alarm",
    )
    async_register_platform_entity_service(hass, DOMAIN, "end_alarm", entity_domain=NOTIFY, schema={}, func="async_end_alarm")


async def async_setup_entry(hass, entry, async_add_entities) -> None:
    setup_frames(hass, entry, async_add_entities, lambda s, f: [Alarm(s, f, "alarm")])


class Alarm(FrameEntity, NotifyEntity):
    _attr_supported_features = NotifyEntityFeature.TITLE

    @property
    def available(self) -> bool:
        return True

    async def async_send_message(self, message: str, title: str | None = None) -> None:
        # Ohne Titel steht der Text gross da
        await self.async_send_alarm(title=(title or message)[:120], message=message[:500] if title else "")

    async def async_send_alarm(
        self, title: str, message: str = "", level: str = "alarm", icon: str | None = None, volume: int = 80, duration: int = 0
    ) -> None:
        await self.store.async_alarm(
            self.frame,
            {"title": title, "message": message, "level": level, "icon": icon or ALARM_LEVELS[level], "volume": volume},
            duration,
        )

    async def async_end_alarm(self) -> None:
        await self.store.async_alarm_end(self.frame, "home_assistant")
