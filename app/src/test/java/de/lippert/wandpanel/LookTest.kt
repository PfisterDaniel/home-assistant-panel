package de.lippert.wandpanel

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class LookTest {
    @Test fun mitte() = assertArrayEquals(intArrayOf(0, 100, 1600, 1000), Look().crop(1600, 1200, 1.6f))
    @Test fun rand() {
        assertArrayEquals(intArrayOf(0, 0, 1600, 1000), Look(y = 0).crop(1600, 1200, 1.6f))
        assertArrayEquals(intArrayOf(0, 200, 1600, 1000), Look(y = 100).crop(1600, 1200, 1.6f))
    }
    @Test fun zoom() = assertArrayEquals(intArrayOf(800, 500, 800, 500), Look(x = 100, y = 100, zoom = 200).crop(1600, 1000, 1.6f))
    @Test fun klein() = assertArrayEquals(intArrayOf(0, 0, 1, 1), Look(zoom = 300).crop(1, 1, 1.6f))
    @Test fun drehen() {
        val l = Look(x = 10, y = 30)
        assertEquals(Look(rotate = 90, x = 70, y = 10), l.turned())
        assertEquals(l, l.turned().turned().turned().turned())
    }
}
