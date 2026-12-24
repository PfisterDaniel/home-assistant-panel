package de.lippert.wandpanel

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiTest {
    private fun attempt(vararg states: String, auth: Boolean = false) = Wifi.Attempt().apply { states.forEach { on(it, false) }; if (auth) on(null, true) }

    @Test fun falschesPasswort() {
        assertTrue(attempt("DISCONNECTED", "SCANNING", "ASSOCIATING", "ASSOCIATED", "FOUR_WAY_HANDSHAKE", "DISCONNECTED").failed)
        assertTrue(attempt("ASSOCIATING", auth = true).failed)
    }

    @Test fun trennungVomAltenNetzZaehltNicht() {
        val a = attempt("DISCONNECTED", "INACTIVE", "SCANNING", "DISCONNECTED", auth = true)
        assertFalse(a.failed)
        assertTrue(a.waiting(9.0)); assertFalse(a.waiting(10.0)) // Netz nicht erreichbar
    }

    @Test fun routerLehntAb() {
        assertFalse(attempt("ASSOCIATING", "DISCONNECTED").failed)
        assertTrue(attempt("ASSOCIATING", "DISCONNECTED", "SCANNING", "ASSOCIATING", "DISCONNECTED").failed)
    }

    @Test fun verbunden() {
        val a = attempt("ASSOCIATING", "ASSOCIATED", "FOUR_WAY_HANDSHAKE", "GROUP_HANDSHAKE", "COMPLETED")
        assertFalse(a.failed); assertTrue(a.waiting(15.0)); assertFalse(a.waiting(20.0)) // keine Adresse
    }
}
