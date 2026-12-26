package com.code7.kidsstories.home

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.SnowFixture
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
                r.scheduleIds().map { r.story(it) } + SnowFixture.story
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
            // goodnight-bo is earlier; the snow fixture is not in the sequence and keeps its place on the shelf.
            assertEquals(listOf("goodnight-bo", SnowFixture.ID), plan.shelf.map { it.id })
        }

    @Test
    fun lockedStoriesStayOffTheShelfUnlessTheyWerePlayedBefore() =
        runTest {
            val all =
                stories().filter { it.id != SnowFixture.ID } + SnowFixture.story
            val seq = listOf("goodnight-bo", "pips-big-paddle", SnowFixture.ID)
            val first = checkNotNull(planHome(view(1, sequence = seq), all, emptySet()))
            assertEquals("goodnight-bo", first.today.id)
            assertEquals(emptyList(), first.shelf.map { it.id })
            val upgraded = checkNotNull(planHome(view(1, sequence = seq), all, setOf(SnowFixture.ID)))
            assertEquals(listOf(SnowFixture.ID), upgraded.shelf.map { it.id })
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
    fun unknownTeaserFriendFallsBackToAKnownSilhouette() =
        runTest {
            val all = stories()
            val plan =
                checkNotNull(
                    planHome(
                        view(2, teasers = mapOf("later-1" to "bramble")),
                        all,
                        emptySet(),
                    ),
                )
            assertEquals(tomorrowFriend(plan.today), plan.tomorrow)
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
            val seq = listOf("goodnight-bo", "pips-big-paddle", SnowFixture.ID)
            val v = ScheduleView(seq, emptyMap(), ScheduleState(3, 20_000L, 2))
            val plan = checkNotNull(planHome(v, all, emptySet()))
            assertEquals("pips-big-paddle", plan.today.id)
            assertEquals(listOf(SnowFixture.ID, "goodnight-bo"), plan.shelf.map { it.id })
        }

    @Test
    fun theShelfIsNewestFirstAndUnlistedStoriesComeLast() =
        runTest {
            val base = stories().first()
            val ids = List(30) { "s$it" }
            val all = ids.map { base.copy(id = it) } + SnowFixture.story
            val plan = checkNotNull(planHome(view(30, sequence = ids), all, emptySet()))
            assertEquals("s29", plan.today.id)
            assertEquals(ids.dropLast(1).reversed() + SnowFixture.ID, plan.shelf.map { it.id })
        }

    @Test
    fun skippedStoriesRepeatInsteadOfShowingTheNewestInstalledStoryEveryDay() =
        runTest {
            val base = stories().first()
            val seq = List(42) { "s$it" }
            val playable = List(12) { true } + List(30) { false }
            val installed = seq.take(12).map { base.copy(id = it) }
            val teasers = seq.mapIndexed { i, id -> id to listOf("pip", "bo", "luna", "fern")[i % 4] }.toMap()

            val day13 =
                checkNotNull(
                    planHome(
                        ScheduleView(seq, teasers, ScheduleState(13, 20_000L, 1), playable),
                        installed,
                        emptySet(),
                    ),
                )
            assertEquals("s0", day13.today.id)
            assertEquals(teasers["s1"], day13.tomorrow)

            val day14 =
                checkNotNull(
                    planHome(
                        ScheduleView(seq, teasers, ScheduleState(14, 20_000L, 2), playable),
                        installed,
                        emptySet(),
                    ),
                )
            assertEquals("s1", day14.today.id)
            assertEquals(teasers["s2"], day14.tomorrow)
        }

    @Test
    fun unskippedNotDownloadedStoryStillShowsNewestInstalledStory() =
        runTest {
            val base = stories().first()
            val seq = List(15) { "s$it" }
            val playable = List(15) { true }
            // Stories 12 and 13 are playable by this app, just not downloaded yet (offline).
            val installed = seq.take(12).map { base.copy(id = it) }
            val plan =
                checkNotNull(
                    planHome(
                        ScheduleView(seq, emptyMap(), ScheduleState(14, 20_000L, 0), playable),
                        installed,
                        emptySet(),
                    ),
                )
            assertEquals("s11", plan.today.id)
        }
}
