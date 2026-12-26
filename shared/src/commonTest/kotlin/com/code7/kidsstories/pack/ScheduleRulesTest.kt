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

    private fun runPlayable(
        playable: List<Boolean>,
        days: List<Long>,
        start: ScheduleState = ScheduleState(),
    ): ScheduleState = days.fold(start) { s, d -> advance(s, d, playable) }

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

    @Test
    fun skippedStoriesRepeatFromTheStartAndTomorrowFollows() {
        val playable = List(12) { true } + List(30) { false }
        val s12 = runPlayable(playable, (0L until 12L).map { d1 + it })
        assertEquals(12, s12.unlocked)
        assertEquals(11, todaysPosition(s12, playable))
        assertEquals(0, tomorrowsPosition(s12, playable))

        val s13 = advance(s12, d1 + 12, playable)
        assertEquals(13, s13.unlocked)
        assertEquals(0, todaysPosition(s13, playable))
        assertEquals(1, tomorrowsPosition(s13, playable))

        val s14 = advance(s13, d1 + 13, playable)
        assertEquals(14, s14.unlocked)
        assertEquals(1, todaysPosition(s14, playable))
        assertEquals(2, tomorrowsPosition(s14, playable))

        val s25 = runPlayable(playable, (14L until 25L).map { d1 + it }, s14)
        assertEquals(25, s25.unlocked)
        assertEquals(0, todaysPosition(s25, playable))
        assertEquals(1, tomorrowsPosition(s25, playable))
    }

    @Test
    fun playableStoryAfterAGapOfSkippedOnes() {
        val playable = listOf(true, true, true, false, false, false, true, false, false)
        var s = ScheduleState()
        val seen = ArrayList<Int?>()
        val nexts = ArrayList<Int?>()
        for (n in 0L until 9L) {
            s = advance(s, d1 + n, playable)
            seen += todaysPosition(s, playable)
            nexts += tomorrowsPosition(s, playable)
        }
        assertEquals(listOf<Int?>(0, 1, 2, 0, 1, 2, 6, 0, 1), seen)
        assertEquals(listOf<Int?>(1, 2, 0, 1, 2, 6, 0, 1, 2), nexts)
    }

    @Test
    fun nothingPlayableButTheBundledTwo() {
        val playable = listOf(true, true) + List(40) { false }
        var s = ScheduleState()
        val seen = ArrayList<Int?>()
        val nexts = ArrayList<Int?>()
        for (n in 0L until 6L) {
            s = advance(s, d1 + n, playable)
            seen += todaysPosition(s, playable)
            nexts += tomorrowsPosition(s, playable)
        }
        assertEquals(listOf<Int?>(0, 1, 0, 1, 0, 1), seen)
        assertEquals(listOf<Int?>(1, 0, 1, 0, 1, 0), nexts)
    }

    @Test
    fun clockMovedBackDuringSkippedStories() {
        val playable = List(12) { true } + List(30) { false }
        val s14 = runPlayable(playable, (0L until 14L).map { d1 + it })
        val back = advance(s14, d1 + 9, playable)
        assertEquals(14, back.unlocked)
        assertEquals(d1 + 9, back.lastDay)
        assertEquals(2, back.replay)
        assertEquals(1, todaysPosition(back, playable))
        assertEquals(2, tomorrowsPosition(back, playable))

        val next = advance(back, d1 + 10, playable)
        assertEquals(15, next.unlocked)
        assertEquals(2, todaysPosition(next, playable))
        assertEquals(3, tomorrowsPosition(next, playable))
    }

    @Test
    fun appUpdatedOnDay15UnlocksSkippedStoriesAndShowsNewest() {
        val oldPlayable = List(12) { true } + List(30) { false }
        val newPlayable = List(42) { true }
        val s14 = runPlayable(oldPlayable, (0L until 14L).map { d1 + it })
        assertEquals(14, s14.unlocked)
        assertEquals(1, todaysPosition(s14, oldPlayable))

        val s15 = advance(s14, d1 + 14, newPlayable)
        assertEquals(15, s15.unlocked)
        assertEquals(0, s15.replay)
        assertEquals(14, todaysPosition(s15, newPlayable))
        assertEquals(15, tomorrowsPosition(s15, newPlayable))
    }
}
