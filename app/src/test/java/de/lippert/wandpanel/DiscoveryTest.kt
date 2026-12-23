package de.lippert.wandpanel

import org.junit.Assert.assertEquals
import org.junit.Test

class DiscoveryTest {
    @Test fun adresse() {
        assertEquals("http://10.0.0.2:8123", Discovery.address("http://10.0.0.2:8123/", "10.0.0.9", 8123))
        assertEquals("https://ha.example.org", Discovery.address("https://ha.example.org", "10.0.0.9", 8123))
        assertEquals("http://10.0.0.9:8123", Discovery.address("http://homeassistant.local:8123", "10.0.0.9", 8123))
        assertEquals("http://10.0.0.9:8124", Discovery.address("", "10.0.0.9", 8124))
        assertEquals("http://[fe80::1]:8123", Discovery.address("", "fe80::1%wlan0", 8123))
    }
}
