package de.lippert.wandpanel

import org.junit.Assert.assertEquals
import org.junit.Test

class KioskTest {
    @Test fun bereich() {
        assertEquals("/wand-panel", Kiosk.base("/wand-panel"))
        assertEquals("/wand-panel", Kiosk.base("/wand-panel/heizung/"))
        assertEquals("/", Kiosk.base("/"))
        assertEquals("/", Kiosk.base(null))
    }
}
