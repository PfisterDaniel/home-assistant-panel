package de.lippert.wandpanel

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatusTest {
    @Test fun load() {
        val a = Status.cpu("cpu  100 0 50 800 50 0 0 0 0 0")!!
        assertArrayEquals(longArrayOf(1000, 850), a)
        assertEquals(75, Status.load(a, Status.cpu("cpu  300 0 150 890 60 0 0 0 0 0")!!))
        assertNull(Status.load(a, a))
        assertNull(Status.cpu("su: not found"))
        assertNull(Status.cpu(""))
    }
}
