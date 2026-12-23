package com.code7.kidsstories.home

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.pack.DailySchedule
import com.code7.kidsstories.pack.MemoryScheduleStorage
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Task 1984: the app has two bundled stories. With no network and no pack, on a new install the child sees on days
 * 1 to 5 (today's gift, the shelf, tomorrow's silhouette):
 *
 * | day | gift                 | shelf                | tomorrow's friend |
 * |-----|----------------------|----------------------|-------------------|
 * | 1   | Goodnight, Bo        | empty                | Pip               |
 * | 2   | Pip and the Big Pond | Goodnight, Bo        | Olive             |
 * | 3   | Goodnight, Bo (again) | Pip and the Big Pond | Pip               |
 * | 4   | Pip and the Big Pond | Goodnight, Bo        | Olive             |
 * | 5   | Goodnight, Bo        | Pip and the Big Pond | Pip               |
 *
 * From day 3 the two stories repeat, one a day (`docs/PACK_FORMAT.md` section 5); a third story added later by a
 * pack or a new release takes the next day's place.
 */
class FirstDaysTest : PlatformTestBase() {
    private data class Day(
        val today: String,
        val shelf: List<String>,
        val tomorrow: String,
    )

    private suspend fun days(count: Int): List<Day> {
        val repository = ContentRepository()
        val stories = repository.storyIds().map { repository.story(it) }
        var day = 20_000L
        val schedule = DailySchedule(MemoryScheduleStorage(), { day }, { repository.scheduleIds() })
        return (1..count).map {
            val plan = checkNotNull(planHome(schedule.view(), stories, emptySet()))
            Day(plan.today.id, plan.shelf.map { s -> s.id }, plan.tomorrow).also { day++ }
        }
    }

    @Test
    fun daysOneToFiveWithTwoStoriesAndNoNetwork() =
        runTest {
            val bo = "goodnight-bo"
            val pip = "pips-big-paddle"
            val seen = days(5)
            assertEquals(listOf(bo, pip, bo, pip, bo), seen.map { it.today })
            assertEquals(listOf(emptyList(), listOf(bo), listOf(pip), listOf(bo), listOf(pip)), seen.map { it.shelf })
        }

    @Test
    fun tomorrowsSilhouetteIsAPublicFriendEveryDay() =
        runTest {
            assertEquals(listOf("pip", "olive", "pip", "olive", "pip"), days(5).map { it.tomorrow })
        }
}
