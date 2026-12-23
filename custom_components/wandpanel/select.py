"""Auswahl: Panel, Album, Darstellung, Hintergrund, Reihenfolge und Videowiedergabe."""

from __future__ import annotations

from homeassistant.components.frontend import EVENT_PANELS_UPDATED
from homeassistant.components.lovelace.const import EVENT_LOVELACE_UPDATED
from homeassistant.components.select import SelectEntity
from homeassistant.const import EntityCategory
from homeassistant.core import callback

from .entity import FrameEntity, setup_frames
from .store import BACKGROUNDS, ORDERS, THEMES, VIDEOS, all_photos

KEYS = {"theme": THEMES, "background": BACKGROUNDS, "order": ORDERS, "video": VIDEOS}


async def async_setup_entry(hass, entry, async_add_entities) -> None:
    setup_frames(hass, entry, async_add_entities, lambda s, f: [PanelChoice(s, f, "panel"), AlbumChoice(s, f, "album"), *(Choice(s, f, k) for k in KEYS)])


class Choice(FrameEntity, SelectEntity):
    _attr_entity_category = EntityCategory.CONFIG

    def __init__(self, store, frame, key: str) -> None:
        super().__init__(store, frame, key)
        self._attr_options = list(KEYS[key])

    @property
    def current_option(self) -> str | None:
        return self.value

    async def async_select_option(self, option: str) -> None:
        await self.change(option)


class AlbumChoice(FrameEntity, SelectEntity):
    """Welches Album die Diashow zeigt."""

    @property
    def options(self) -> list[str]:
        names = self.store.albums(self.frame)
        if self.value and self.value not in names:  # gerade leer, bleibt aber gewaehlt
            names.append(self.value)
        return [all_photos(), *names]

    @property
    def current_option(self) -> str | None:
        return self.value or all_photos()

    async def async_select_option(self, option: str) -> None:
        await self.change("" if option == all_photos() else option)


class PanelChoice(FrameEntity, SelectEntity):
    """Welches Panel der Rahmen zeigt."""

    @property
    def available(self) -> bool:
        return self.frame.ready

    @property
    def options(self) -> list[str]:
        return list(self.store.panels().values())

    @property
    def current_option(self) -> str | None:
        return self.store.panels().get(self.frame.path)

    async def async_added_to_hass(self) -> None:
        await super().async_added_to_hass()
        # Umbenannte und geloeschte Dashboards. Beim Loeschen kommt panels_updated noch vor dem Entfernen
        for event in (EVENT_PANELS_UPDATED, EVENT_LOVELACE_UPDATED):
            self.async_on_remove(self.hass.bus.async_listen(event, self._changed))

    @callback
    def _changed(self, event) -> None:
        self._updated()

    async def async_select_option(self, option: str) -> None:
        path = next((p for p, title in self.store.panels().items() if title == option), None)
        await self.store.async_assign(self.frame, path)
