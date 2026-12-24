package com.code7.kidsstories.stage

import com.code7.kidsstories.content.ContentJson
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Story
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Task 2328: on every find page of the pilot batch and the samples (12 stories), the friend that comes out of hiding
 * stands clear of the friends already on the page (no body box covers more than 25% of another), and still near the
 * prop it hid behind.
 */
class FoundFriendsClearTest {
    private fun stories(): List<Pair<String, Story>> =
        listOf("samples", "batches/pilot").flatMap { dir ->
            File("../stories/$dir/edited")
                .listFiles { f -> f.extension == "json" }
                .orEmpty()
                .sortedBy { it.name }
                .map { f -> f.name to ContentJson.decodeFromString(Story.serializer(), f.readText()) }
        }

    @Test
    fun aFoundFriendNeverCoversAnotherAndStaysNearItsHidingProp() {
        val all = stories()
        assertTrue(all.size == 12, "expected the 10 pilot and 2 sample stories, found ${all.size}")
        var findPages = 0
        val problems = ArrayList<String>()
        for ((name, story) in all) {
            for (page in story.pages) {
                val help = page.help as? HelpSpec.Find ?: continue
                findPages++
                val layout = layoutScene(page.scene, revealed = setOf(help.target))
                val found = layout.friends.firstOrNull { it.id == help.target }
                if (found == null) {
                    problems += "$name ${page.id}: ${help.target} is not on the stage once found"
                    continue
                }
                val boxes = layout.friends.map { it to FriendBox.of(it) }
                for ((a, boxA) in boxes) {
                    for ((b, boxB) in boxes) {
                        if (a === b || a.id > b.id) continue
                        val covered = boxA.overlap(boxB)
                        if (covered >
                            MAX_COVER
                        ) {
                            problems +=
                                "$name ${page.id}: ${a.id} and ${b.id} overlap ${(covered * 100).toInt()}%"
                        }
                    }
                }
                val from = found.arcFrom
                if (from == null || kotlin.math.abs(found.x - from.x) > MAX_DISTANCE) {
                    problems +=
                        "$name ${page.id}: ${found.id} comes out at x=${found.x}, far from where it hid (${from?.x})"
                }
                val others = layout.friends.filter { it !== found }
                val own = FriendBox.of(found)
                if (others.any { FriendBox.of(it).overlap(own) > MAX_COVER }) {
                    problems +=
                        "$name ${page.id}: ${found.id} covers a friend"
                }
            }
        }
        assertTrue(findPages >= 10, "walked only $findPages find pages")
        if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
    }

    private companion object {
        const val MAX_COVER = 0.25f
        const val MAX_DISTANCE = 400f
    }
}
