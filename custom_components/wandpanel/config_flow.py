"""Einrichtung ueber die Oberflaeche."""

from __future__ import annotations

from typing import Any

from homeassistant.config_entries import ConfigFlow, ConfigFlowResult

from .const import DOMAIN


class WandpanelConfigFlow(ConfigFlow, domain=DOMAIN):
    """Nur bestaetigen, es gibt nichts einzugeben."""

    async def async_step_user(self, user_input: dict[str, Any] | None = None) -> ConfigFlowResult:
        if user_input is not None:
            return self.async_create_entry(title="Home Assistant Panel", data={})
        return self.async_show_form(step_id="user")
