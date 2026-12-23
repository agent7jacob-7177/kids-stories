package com.code7.kidsstories.home

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Story
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeModelTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private suspend fun stories(): List<Story> = repository.storyIds().map { repository.story(it) }

    @Test
    fun fixedClockGivesTheSameDay() = assertEquals(20_000L, DayClock.fixed(20_000).epochDay())

    @Test
    fun tomorrowsFriendIsNotInTodaysCast() =
        runTest {
            for (s in stories()) assertEquals(false, tomorrowFriend(s) in s.cast)
        }

    @Test
    fun theDayTurnsOverAtLocalMidnightNotUtc() {
        // 2026-12-16 03:00 UTC is still 2026-12-15 (epoch day 20802) in New York (UTC-5) ...
        assertEquals(20802L, DayClock.localEpochDay(1_797_390_000L, -5 * 3_600L))
        // ... but already 2026-12-16 in UTC and in India (UTC+5:30).
        assertEquals(20803L, DayClock.localEpochDay(1_797_390_000L, 0L))
        assertEquals(20803L, DayClock.localEpochDay(1_797_390_000L, 19_800L))
        // Floor, not truncation, before 1970.
        assertEquals(-1L, DayClock.localEpochDay(-1L, 0L))
    }
}
