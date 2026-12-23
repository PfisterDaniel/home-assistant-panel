package de.lippert.wandpanel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StandbyTest {
    @org.junit.Before
    fun sprache() = java.util.Locale.setDefault(java.util.Locale.GERMANY)

    @Test fun overMidnight() {
        val from = 22 * 60; val to = 6 * 60
        assertFalse(Standby.active(from - 1, from, to))
        assertTrue(Standby.active(from, from, to))
        assertTrue(Standby.active(0, from, to))
        assertTrue(Standby.active(to - 1, from, to))
        assertFalse(Standby.active(to, from, to))
    }

    @Test fun sameDay() {
        assertFalse(Standby.active(539, 540, 600))
        assertTrue(Standby.active(540, 540, 600))
        assertFalse(Standby.active(600, 540, 600))
    }

    @Test fun equalTimesMeanOff() = assertFalse(Standby.active(100, 100, 100))

    @Test fun weekdays() {
        val from = 22 * 60; val to = 6 * 60; val friday = 1 shl 4
        assertTrue(Standby.active(4, from, from, to, friday))
        assertTrue(Standby.active(5, 60, from, to, friday)) // Samstag frueh gehoert zum Freitag
        assertFalse(Standby.active(4, 60, from, to, friday))
        assertFalse(Standby.active(5, from, from, to, friday))
        assertTrue(Standby.active(0, 60, from, to, 1 shl 6)) // Sonntag auf Montag
        assertFalse(Standby.active(5, 545, 540, 600, friday))
        assertEquals("Montag bis Freitag", Standby.days(31))
    }

    @Test fun parse() {
        assertEquals(1350, Standby.parse("22:30"))
        assertEquals("06:05", Standby.format(Standby.parse("6:05")!!))
        assertNull(Standby.parse("24:00")); assertNull(Standby.parse("7")); assertNull(Standby.parse("12:60"))
    }
}
