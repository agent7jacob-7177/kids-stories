package com.code7.kidsstories.home

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.progress.InMemoryProgressStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeModelTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private suspend fun stories(): List<Story> = repository.storyIds().map { repository.story(it) }

    @Test
    fun todayIsTheStoryAtEpochDayModCount() =
        runTest {
            val all = stories()
            assertEquals(3, all.size)
            // 20_000 % 3 == 2, 20_001 % 3 == 0, 20_002 % 3 == 1; day 0 is the first story.
            assertEquals(all[2].id, todayStory(all, 20_000)?.id)
            assertEquals(all[0].id, todayStory(all, 20_001)?.id)
            assertEquals(all[1].id, todayStory(all, 20_002)?.id)
            assertEquals(all[0].id, todayStory(all, 0)?.id)
        }

    @Test
    fun noStoriesMeansNoToday() = assertNull(todayStory(emptyList(), 5))

    @Test
    fun fixedClockGivesTheSameDay() = assertEquals(20_000L, DayClock.fixed(20_000).epochDay())

    @Test
    fun tomorrowsFriendIsNotInTodaysCast() =
        runTest {
            for (s in stories()) assertEquals(false, tomorrowFriend(s) in s.cast)
        }

    @Test
    fun shelfIsEmptyUntilAStoryIsRead() =
        runTest {
            val all = stories()
            val progress = InMemoryProgressStore()
            assertEquals(emptySet(), storiesRead(all, progress))
            assertEquals(emptyList(), shelf(all, storiesRead(all, progress)))
        }

    @Test
    fun shelfHoldsStoriesWithARecordedPathInLibraryOrder() =
        runTest {
            val all = stories()
            val progress = InMemoryProgressStore()
            progress.addPathFound("the-snowy-surprise", "")
            progress.addPathFound("goodnight-bo", "0")
            progress.addPathFound("goodnight-bo", "1")
            val read = storiesRead(all, progress)
            assertEquals(setOf("goodnight-bo", "the-snowy-surprise"), read)
            assertEquals(listOf("goodnight-bo", "the-snowy-surprise"), shelf(all, read).map { it.id })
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
