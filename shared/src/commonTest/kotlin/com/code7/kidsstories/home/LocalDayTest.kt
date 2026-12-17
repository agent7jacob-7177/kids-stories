package com.code7.kidsstories.home

import kotlin.test.Test
import kotlin.test.assertEquals

/** The KS_DAY_SHIFT parse behind the iPad simulator walks (task 1541). */
class LocalDayTest {
    @Test
    fun aShiftIsWholeDaysInSeconds() {
        assertEquals(2 * 86_400L, dayShiftSeconds("2"))
        assertEquals(-86_400L, dayShiftSeconds(" -1 "))
        assertEquals(366 * 86_400L, dayShiftSeconds("366"))
    }

    @Test
    fun noValueOrAnythingElseMeansNoShift() {
        listOf(null, "", " ", "two", "1.5", "2d", "367", "-400", "99999999999999999999").forEach {
            assertEquals(0L, dayShiftSeconds(it), "value $it")
        }
    }

    @Test
    fun aShiftOfTwoDaysMovesTodaysStoryTwoAhead() {
        val noon = 1_797_440_400L // 2026-12-16 12:00 New York, in epoch seconds
        val newYork = -5 * 3_600L
        val today = DayClock.localEpochDay(noon, newYork)
        assertEquals(today + 2, DayClock.localEpochDay(noon, newYork + dayShiftSeconds("2")))
    }
}
