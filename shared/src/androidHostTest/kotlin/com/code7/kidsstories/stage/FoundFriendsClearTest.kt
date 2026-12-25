package com.code7.kidsstories.stage

import com.code7.kidsstories.content.ContentJson
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Page
import com.code7.kidsstories.content.Story
import java.io.File
import kotlin.math.abs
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

    /** What is wrong on [page] once its hidden friend has been found (empty: nothing). */
    private fun problemsOn(page: Page): List<String> = (page.help as? HelpSpec.Find)?.let { check(page, it) }.orEmpty()

    private fun check(
        page: Page,
        help: HelpSpec.Find,
    ): List<String> {
        val layout = layoutScene(page.scene, revealed = setOf(help.target))
        val found = layout.friends.firstOrNull { it.id == help.target }
        if (found == null) return listOf("${help.target} is missing")
        val out = ArrayList<String>()
        val own = FriendBox.of(found)
        for (other in layout.friends.filter { it !== found }) {
            val covered = own.overlap(FriendBox.of(other))
            if (covered > MAX_COVER) out += "${found.id} and ${other.id} overlap ${(covered * 100).toInt()}%"
        }
        // Measured from the prop it hid behind: the arc starts where the friend was seen, which depends on its drawing.
        val prop = layout.props.first { it.kind in HIDE_KINDS }
        if (found.arcFrom == null || abs(found.x - (prop.x + SceneConstants.HIDDEN_DX)) > MAX_DISTANCE) {
            out += "${found.id} comes out at x=${found.x}, far from where it hid (${prop.x})"
        }
        return out
    }

    @Test
    fun aFoundFriendNeverCoversAnotherAndStaysNearItsHidingProp() {
        val all = stories()
        assertTrue(all.size == 12, "expected the 10 pilot and 2 sample stories, found ${all.size}")
        val findPages = all.sumOf { (_, story) -> story.pages.count { it.help is HelpSpec.Find } }
        assertTrue(findPages >= 10, "walked only $findPages find pages")
        val problems =
            all.flatMap { (name, story) ->
                story.pages.flatMap { page -> problemsOn(page).map { "$name ${page.id}: $it" } }
            }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
    }

    private companion object {
        const val MAX_COVER = 0.25f
        const val MAX_DISTANCE = 400f
    }
}
