package com.code7.kidsstories.home

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.SnowFixture
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.displayName
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Task 1984: Matt and Misha stay in the kit, but only an installed family pack that uses them shows them. */
class LibraryTest : PlatformTestBase() {
    private val repository = ContentRepository()
    private val publicFriends =
        listOf("pip", "fern", "tully", "olive", "bo", "hazel", "luna") +
            listOf(
                "dot",
                "pebble",
                "otto",
                "ember",
                "nell",
                "clover",
                "bramble",
                "skip",
                "gus",
                "finn",
                "maple",
                "willow",
            )

    @Test
    fun theBundledStoriesShowOnlyThePublicFriends() =
        runTest {
            val stories = repository.storyIds().map { repository.story(it) }
            val library = Library.of(repository.kit(), stories)
            assertEquals(
                publicFriends,
                library.kit.friends.keys
                    .toList(),
            )
            assertEquals(19, library.kit.friends.size)
            assertTrue(
                library.kit.friends.values
                    .none { "public" !in it.packs },
            )
        }

    @Test
    fun onlyAFamilyStoryMakesTheAppAskForTheName() =
        runTest {
            val stories = repository.storyIds().map { repository.story(it) }
            assertFalse(Library.of(repository.kit(), stories).usesChildName)
            val family = stories.first().copy(id = "family-test-story", pack = "family")
            assertTrue(Library.of(repository.kit(), stories + family).usesChildName)
        }

    @Test
    fun theFullKitStillHasThemForPackChecks() =
        runTest {
            assertEquals(21, repository.kit().friends.size)
        }

    @Test
    fun aFamilyStoryThatUsesThemShowsThemAndRemovingItHidesThemAgain() =
        runTest {
            val bundled = repository.storyIds().map { repository.story(it) }
            val kit = repository.kit()
            val family = SnowFixture.story.copy(id = "family-one", cast = listOf("matt", "luna"))
            val with = Library.of(kit, bundled + family)
            assertTrue("matt" in with.kit.friends)
            assertFalse("misha" in with.kit.friends, "only the friends the pack uses")
            // The pack is removed: the same call without its story hides them again.
            assertFalse("matt" in Library.of(kit, bundled).kit.friends)
        }

    @Test
    fun aFamilyFriendWithAnEmptyBundledNameIsShownByItsId() =
        runTest {
            val kit = repository.kit()
            assertEquals("", kit.friends.getValue("matt").name, "the store build carries no name for them")
            assertEquals("Matt", kit.friends.getValue("matt").displayName("matt"))
            assertEquals("Misha", kit.friends.getValue("misha").displayName("misha"))
            assertEquals("Pip", kit.friends.getValue("pip").displayName("pip"))
        }
}
