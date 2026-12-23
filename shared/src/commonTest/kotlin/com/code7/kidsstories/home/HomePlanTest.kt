package com.code7.kidsstories.home

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.pack.ScheduleState
import com.code7.kidsstories.pack.ScheduleView
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomePlanTest : PlatformTestBase() {
    private suspend fun stories(): List<Story> =
        ContentRepository()
            .let { r ->
                r.scheduleIds().map { r.story(it) } + r.story("the-snowy-surprise")
            }.distinctBy { it.id }

    private val ids = listOf("goodnight-bo", "pips-big-paddle", "later-1", "later-2")

    private fun view(
        unlocked: Int,
        replay: Int = 0,
        teasers: Map<String, String> = emptyMap(),
        sequence: List<String> = ids,
    ) = ScheduleView(sequence, teasers, ScheduleState(unlocked, 20_000L, replay))

    @Test
    fun noStoriesMeansNoHome() = assertNull(planHome(view(1), emptyList(), emptySet()))

    @Test
    fun todayIsTheNewestUnlockedAndEarlierOnesAreOnTheShelf() =
        runTest {
            val all = stories()
            val plan = checkNotNull(planHome(view(2), all, emptySet()))
            assertEquals("pips-big-paddle", plan.today.id)
            // goodnight-bo is earlier; the snowy story is not in the sequence and keeps its place on the shelf.
            assertEquals(listOf("goodnight-bo", "the-snowy-surprise"), plan.shelf.map { it.id })
        }

    @Test
    fun lockedStoriesStayOffTheShelfUnlessTheyWerePlayedBefore() =
        runTest {
            val all =
                stories().filter { it.id != "the-snowy-surprise" } + stories().first { it.id == "the-snowy-surprise" }
            val seq = listOf("goodnight-bo", "pips-big-paddle", "the-snowy-surprise")
            val first = checkNotNull(planHome(view(1, sequence = seq), all, emptySet()))
            assertEquals("goodnight-bo", first.today.id)
            assertEquals(emptyList(), first.shelf.map { it.id })
            val upgraded = checkNotNull(planHome(view(1, sequence = seq), all, setOf("the-snowy-surprise")))
            assertEquals(listOf("the-snowy-surprise"), upgraded.shelf.map { it.id })
        }

    @Test
    fun anUninstalledTodayShowsTheNewestUnlockedInstalledOne() =
        runTest {
            val all = stories()
            // Position 2 is today but only the bundled stories are installed.
            val plan = checkNotNull(planHome(view(3), all, emptySet()))
            assertEquals("pips-big-paddle", plan.today.id)
        }

    @Test
    fun tomorrowsSilhouetteIsTheNextStorysTeaserFriend() =
        runTest {
            val all = stories()
            val plan =
                checkNotNull(
                    planHome(
                        view(1, teasers = mapOf("pips-big-paddle" to "tully", "later-1" to "fern")),
                        all,
                        emptySet(),
                    ),
                )
            assertEquals("tully", plan.tomorrow)
            val later =
                checkNotNull(
                    planHome(
                        view(2, teasers = mapOf("pips-big-paddle" to "tully", "later-1" to "fern")),
                        all,
                        emptySet(),
                    ),
                )
            assertEquals("fern", later.tomorrow)
        }

    @Test
    fun withoutATeaserTheNextStorysOwnCastGivesTheFriend() =
        runTest {
            val all = stories()
            val next = all.first { it.id == "pips-big-paddle" }
            val today = all.first { it.id == "goodnight-bo" }
            val plan = checkNotNull(planHome(view(1), all, emptySet()))
            assertEquals(next.cast.first { it !in today.cast }, plan.tomorrow)
        }

    @Test
    fun afterTheLastStoryTodayIsARepeatAndTomorrowIsTheNextRepeat() =
        runTest {
            val all = stories()
            val seq = listOf("goodnight-bo", "pips-big-paddle", "the-snowy-surprise")
            val v = ScheduleView(seq, emptyMap(), ScheduleState(3, 20_000L, 2))
            val plan = checkNotNull(planHome(v, all, emptySet()))
            assertEquals("pips-big-paddle", plan.today.id)
            assertEquals(listOf("the-snowy-surprise", "goodnight-bo"), plan.shelf.map { it.id })
        }

    @Test
    fun theShelfIsNewestFirstAndUnlistedStoriesComeLast() =
        runTest {
            val base = stories().first()
            val ids = List(30) { "s$it" }
            val all = ids.map { base.copy(id = it) } + stories().first { it.id == "the-snowy-surprise" }
            val plan = checkNotNull(planHome(view(30, sequence = ids), all, emptySet()))
            assertEquals("s29", plan.today.id)
            assertEquals(ids.dropLast(1).reversed() + "the-snowy-surprise", plan.shelf.map { it.id })
        }
}
