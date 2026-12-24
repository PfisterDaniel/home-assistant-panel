package de.lippert.wandpanel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AlarmTest {
    @Test fun keinAlarm() = assertEquals(null, Alarm.parse(null))

    @Test fun farbenJeStufe() {
        assertNotEquals(Alarm.colors("alarm").toList(), Alarm.colors("warning").toList())
        assertEquals(Alarm.colors("alarm").toList(), Alarm.colors("unbekannt").toList())
    }
}
