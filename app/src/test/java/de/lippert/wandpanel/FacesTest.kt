package de.lippert.wandpanel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FacesTest {
    private fun visible(w: Int, h: Int, a: Faces.Area): Boolean {
        val (x, y, cw, ch) = Faces.focus(Look(), w, h, 1.6f, a).crop(w, h, 1.6f)
        return x <= a.left * w / 1000 + 1 && y <= a.top * h / 1000 + 1 && x + cw >= a.right * w / 1000 - 1 && y + ch >= a.bottom * h / 1000 - 1
    }

    @Test fun gesichtBleibtImBild() {
        assertTrue(visible(800, 1200, Faces.Area(400, 20, 600, 200)))
        assertTrue(visible(800, 1200, Faces.Area(400, 750, 600, 990)))
        assertTrue(visible(3000, 800, Faces.Area(0, 100, 150, 500)))
        assertTrue(visible(3000, 800, Faces.Area(800, 100, 990, 500)))
    }

    @Test fun zuGrossDannObererTeil() {
        val y = Faces.focus(Look(), 800, 1200, 1.6f, Faces.Area(100, 100, 900, 900)).crop(800, 1200, 1.6f)[1]
        assertTrue("Oberkante $y", y in 112..128)
    }

    @Test fun passendesBildUnveraendert() = assertEquals(Look(), Faces.focus(Look(), 1280, 800, 1.6f, Faces.Area(0, 0, 200, 200)))
}
