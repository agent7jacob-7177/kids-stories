package com.code7.kidsstories.pack

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The case table of `tests/test_pack_schedule.py`, case for case. Days are numbers; 20_000 is "January 1". */
class ScheduleRulesTest {
    private val d1 = 20_000L

    private fun run(
        total: Int,
        days: List<Long>,
        start: ScheduleState = ScheduleState(),
    ): ScheduleState = days.fold(start) { s, d -> advance(s, d, total) }

    private fun pos(
        s: ScheduleState,
        total: Int,
    ) = todaysPosition(s, total)

    @Test
    fun firstOpenUnlocksOne() {
        val s = advance(ScheduleState(), d1, 5)
        assertEquals(1, s.unlocked)
        assertEquals(0, pos(s, 5))
    }

    @Test
    fun sameDayTwiceGivesNothing() = assertEquals(1, run(5, listOf(d1, d1, d1)).unlocked)

    @Test
    fun oneStoryADay() {
        val s = run(5, listOf(d1, d1 + 1, d1 + 2))
        assertEquals(3, s.unlocked)
        assertEquals(2, pos(s, 5))
    }

    @Test
    fun missedDaysAllUnlockAndTodayIsTheNewest() {
        val s = run(10, listOf(d1, d1 + 4))
        assertEquals(5, s.unlocked)
        assertEquals(4, pos(s, 10))
    }

    @Test
    fun afterTheLastStoryTheShelfRepeatsOneADay() {
        var s = run(3, listOf(d1, d1 + 1, d1 + 2))
        assertEquals(3, s.unlocked)
        assertEquals(2, pos(s, 3))
        val positions =
            (3L..6L).map { n ->
                s = advance(s, d1 + n, 3)
                pos(s, 3)
            }
        assertEquals(listOf(0, 1, 2, 0), positions)
        assertEquals(3, s.unlocked)
    }

    @Test
    fun daysPastTheEndAreNotBankedForNewStories() {
        var s = run(3, listOf(d1, d1 + 19)) // all out, then 16 idle days
        s = advance(s, d1 + 20, 8) // a pack with 5 more arrives
        assertEquals(4, s.unlocked)
        assertEquals(3, pos(s, 8))
    }

    @Test
    fun clockMovedBackNeverLocksAndGivesNothing() {
        val s = run(10, listOf(d1, d1 + 3))
        val back = advance(s, d1 + 1, 10)
        assertEquals(4, back.unlocked)
        assertEquals(s.unlocked, back.unlocked)
        assertEquals(d1 + 1, back.lastDay)
        assertEquals(5, advance(back, d1 + 2, 10).unlocked) // back on real time: one a day again
    }

    @Test
    fun clockMovedFarForwardIsCapped() =
        assertEquals(1 + ScheduleLimits.MAX_GAIN, run(100, listOf(d1, d1 + 1096)).unlocked)

    @Test
    fun totalShrinksNeverGoesOver() {
        val s = run(10, (0L until 7L).map { d1 + it })
        assertEquals(4, advance(s, d1 + 7, 4).unlocked)
    }

    @Test
    fun emptyPackChangesNothing() {
        assertEquals(ScheduleState(), advance(ScheduleState(), d1, 0))
        assertNull(pos(ScheduleState(), 0))
    }

    @Test
    fun tomorrowIsTheNextToUnlockThenTheNextRepeat() {
        var s = run(3, listOf(d1))
        assertEquals(1, tomorrowsPosition(s, 3))
        s = run(3, listOf(d1, d1 + 2), s)
        assertEquals(2, pos(s, 3)) // 3 unlocked
        assertEquals(0, tomorrowsPosition(s, 3)) // the first repeat
        s = advance(s, d1 + 3, 3)
        assertEquals(0, pos(s, 3))
        assertEquals(1, tomorrowsPosition(s, 3))
    }
}
