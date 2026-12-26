package com.code7.kidsstories.pack

import com.code7.kidsstories.home.DayClock
import com.code7.kidsstories.settings.PersistentScheduleStorage
import com.code7.kidsstories.settings.TempStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The schedule with a fixed, movable clock: instants in UTC seconds and a zone offset, as on a tablet. */
class DailyScheduleTest {
    private class Clock(
        var seconds: Long,
        var offset: Long = 0L,
    ) {
        val day = DayClock { DayClock.localEpochDay(seconds, offset) }
    }

    // 2027-01-01 12:00 UTC
    private val noon = 1_798_804_800L
    private val dayS = 86_400L
    private val ids = listOf("a", "b", "c", "d", "e")

    private fun schedule(
        clock: Clock,
        storage: ScheduleStorage = MemoryScheduleStorage(),
        sequence: List<String> = ids,
    ) = DailySchedule(storage, clock.day, { sequence })

    @Test
    fun firstDayShowsTheFirstStory() =
        runTest {
            val v = schedule(Clock(noon)).view()
            assertEquals(1, v.state.unlocked)
            assertEquals(0, v.todayPosition)
            assertEquals(1, v.tomorrowPosition)
        }

    @Test
    fun aMissedWeekUnlocksTogetherAndTodayIsTheNewest() =
        runTest {
            val clock = Clock(noon)
            val s = schedule(clock, sequence = (1..10).map { "s$it" })
            s.view()
            clock.seconds += 7 * dayS
            val v = s.view()
            assertEquals(8, v.state.unlocked)
            assertEquals(7, v.todayPosition)
            assertEquals(8, v.tomorrowPosition)
        }

    @Test
    fun aMissedThreeDaysKeepsTheOthersOnTheShelf() =
        runTest {
            val clock = Clock(noon)
            val s = schedule(clock, sequence = (1..10).map { "s$it" })
            s.view()
            clock.seconds += 3 * dayS
            val v = s.view()
            assertEquals(4, v.state.unlocked)
            assertEquals(3, v.todayPosition)
            assertEquals(4, v.tomorrowPosition)
        }

    @Test
    fun theLastStoryThenRepeatsStartingFromTheFirst() =
        runTest {
            val clock = Clock(noon)
            val s = schedule(clock)
            val today = ArrayList<Int?>()
            repeat(8) {
                today += s.view().todayPosition
                clock.seconds += dayS
            }
            assertEquals(listOf<Int?>(0, 1, 2, 3, 4, 0, 1, 2), today)
        }

    @Test
    fun midnightTurnsTheDayNotTwentyFourHours() =
        runTest {
            val clock = Clock(seconds = noon - 12 * 3_600L + 23 * 3_600L + 59 * 60L, offset = 0L) // 23:59 on Jan 1
            val s = schedule(clock)
            assertEquals(0, s.view().todayPosition)
            clock.seconds += 61 // 00:00:01 on Jan 2
            assertEquals(1, s.view().todayPosition)
            clock.seconds += 3_600 // later the same day
            assertEquals(1, s.view().todayPosition)
        }

    @Test
    fun aTimeZoneTripEastCanSkipADayAndWestRepeatsOneWithoutTakingAnyAway() =
        runTest {
            val clock = Clock(noon + 5 * 3_600L, offset = -5 * 3_600L) // New York, noon
            val s = schedule(clock)
            assertEquals(0, s.view().todayPosition)
            clock.offset = 9 * 3_600L // same instant in Tokyo: already the next local day
            val east = s.view()
            assertEquals(1, east.todayPosition)
            clock.offset = -8 * 3_600L // Los Angeles: the local date is a day behind again
            val west = s.view()
            assertEquals(2, west.state.unlocked)
            assertEquals(1, west.todayPosition)
            clock.seconds += dayS // the next real day gives the next story
            assertEquals(2, s.view().todayPosition)
        }

    @Test
    fun aClockSetBackTakesNothingAwayAndGoingForwardAgainGainsOnlyRealDays() =
        runTest {
            val clock = Clock(noon)
            val s = schedule(clock)
            s.view()
            clock.seconds += 3 * dayS
            assertEquals(4, s.view().state.unlocked)
            clock.seconds -= 3 * dayS // set back to the first day
            val back = s.view()
            assertEquals(4, back.state.unlocked)
            assertEquals(3, back.todayPosition) // still the newest unlocked
            clock.seconds += dayS // one day forward again
            assertEquals(5, s.view().state.unlocked)
        }

    @Test
    fun theCountSurvivesARestartAndABuild3UpgradeStartsAtOne() =
        runTest {
            val temp = TempStore()
            try {
                val clock = Clock(noon)
                // No schedule keys at all, as in a Build 3 file: this is a first run.
                val storage = PersistentScheduleStorage(temp.open())
                assertEquals(ScheduleState(), storage.load())
                val first = schedule(clock, storage)
                first.view()
                clock.seconds += 2 * dayS
                assertEquals(3, first.view().state.unlocked)
                temp.closeApp()
                val second = schedule(clock, PersistentScheduleStorage(temp.open()))
                assertEquals(3, second.view().state.unlocked)
                assertEquals(2, second.unlocked() - 1)
            } finally {
                temp.delete()
            }
        }

    @Test
    fun skippedStoriesRepeatUntilAppUpdatesAndThenUnlockWithoutReset() =
        runTest {
            val clock = Clock(noon)
            val seq = (0 until 42).map { "s$it" }
            var canPlay = List(12) { true } + List(30) { false }
            val storage = MemoryScheduleStorage()
            val s = DailySchedule(storage, clock.day, { seq }, playable = { canPlay })

            // Day 1..14 on old app
            val seen = ArrayList<Int?>()
            repeat(14) {
                seen += s.view().todayPosition
                clock.seconds += dayS
            }
            assertEquals<List<Int?>>((0..11).toList() + listOf(0, 1), seen)

            // App updates on day 15: all 42 playable; skipped stories 12..13 are unlocked and 14 is today's.
            canPlay = List(42) { true }
            val afterUpdate = s.view()
            assertEquals(15, afterUpdate.state.unlocked)
            assertEquals(0, afterUpdate.state.replay)
            assertEquals(14, afterUpdate.todayPosition)
            assertEquals(15, afterUpdate.tomorrowPosition)
        }
}
