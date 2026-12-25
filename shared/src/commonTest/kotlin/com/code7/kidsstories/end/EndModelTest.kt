package com.code7.kidsstories.end

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.SnowFixture
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.engine.allPaths
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class EndModelTest : PlatformTestBase() {
    private val repository = ContentRepository()

    @Test
    fun titleFollowsDayBedtimeAndFamilyRules() =
        runTest {
            val kit = repository.kit()
            val pip = repository.story("pips-big-paddle")
            val bo = repository.story("goodnight-bo")
            val snow = SnowFixture.story

            assertEquals("The End", endTitle(pip, bedtime = false, childName = "Zoe", kit = kit))
            assertEquals("Good night, Bo!", endTitle(bo, bedtime = true, childName = "Zoe", kit = kit))
            assertEquals("Good night, Bo!", endTitle(bo, bedtime = true, childName = "Zoe", kit = null))
            assertEquals(
                "The End · Merry Christmas, Zoe!",
                endTitle(snow, bedtime = false, childName = "Zoe", kit = kit),
            )
            assertEquals(
                "The End · Merry Christmas, friend!",
                endTitle(snow, bedtime = false, childName = "", kit = kit),
            )
            // Bedtime takes precedence over family pack, as in player.js showEnd().
            assertEquals("Good night, Bo!", endTitle(snow, bedtime = true, childName = "Zoe", kit = kit))
        }

    @Test
    fun endPageResolvesEveryPathOfAllStories() =
        runTest {
            for (id in repository.storyIds()) {
                val story = repository.story(id)
                for (p in allPaths(story)) {
                    val page = endPageFor(story, p)
                    assertNotNull(page, "$id path $p should resolve to an end page")
                    assertTrue(page.end, "$id path $p should end on an end page")
                }
            }
        }

    @Test
    fun onlyNonPublicFriendsAreTaggedFamily() =
        runTest {
            val kit = repository.kit()
            assertEquals(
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
                    ) +
                    listOf("matt", "misha"),
                kit.friends.keys.toList(),
            )
            for ((id, friend) in kit.friends) {
                if (id == "matt" || id == "misha") {
                    assertTrue(isFamilyFriend(friend), "$id should be Family")
                } else {
                    assertFalse(isFamilyFriend(friend), "$id should be public")
                }
            }
        }
}
