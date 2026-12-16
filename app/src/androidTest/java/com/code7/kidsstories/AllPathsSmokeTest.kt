package com.code7.kidsstories

import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Page
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.NoSounds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Plays every path of every bundled story from start to finish on the tablet AVD using [StoryScreen]'s real clock.
 */
@RunWith(AndroidJUnit4::class)
class AllPathsSmokeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private object QuickNarrator : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = onWord(-1)

        override fun stop() = Unit
    }

    private data class ActiveRun(
        val story: Story,
        val path: String,
    )

    @Test
    fun allPathsOfEveryBundledStoryPlayToEnd() {
        val repository = ContentRepository()
        val kit = runBlocking { repository.kit() }
        val storyIds = runBlocking { repository.storyIds() }
        assertTrue("Expected at least one bundled story", storyIds.isNotEmpty())

        var activeRun by mutableStateOf<ActiveRun?>(null)
        var endedPath by mutableStateOf<String?>(null)

        composeRule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                activeRun?.let { run ->
                    key(run.story.id, run.path) {
                        StoryScreen(
                            story = run.story,
                            kit = kit,
                            narrator = QuickNarrator,
                            sounds = NoSounds,
                            progress = InMemoryProgressStore(),
                            childName = CHILD_NAME,
                            timings = HelpTimings(hintMs = HINT_MS, autoMs = AUTO_MS),
                            onEnd = { endedPath = it },
                        )
                    }
                }
            }
        }

        for (storyId in storyIds) {
            val story = runBlocking { repository.story(storyId) }
            val paths = allPaths(story)
            assertTrue("Story '$storyId' has no paths", paths.isNotEmpty())
            Log.i(TAG, "Story $storyId: ${paths.size} paths")

            for (path in paths) {
                Log.i(TAG, "Starting story=$storyId path=$path")
                composeRule.runOnUiThread {
                    endedPath = null
                    activeRun = ActiveRun(story, path)
                }
                playPath(story, path, endedPathProvider = { endedPath })
                Log.i(TAG, "Finished story=$storyId path=$path")
            }
        }
    }

    private fun playPath(
        story: Story,
        path: String,
        endedPathProvider: () -> String?,
    ) {
        val pages = expectedPages(story, path)
        var choiceCursor = 0
        var pickedColor: String? = null

        for ((index, page) in pages.withIndex()) {
            val label = "story='${story.id}', path='$path', page='${page.id}'"
            val expectedCardText = fillText(page.text, pickedColor)
            awaitText(expectedCardText, "$label (card text)")

            val help = page.help
            when {
                help is HelpSpec.Choose -> {
                    val choiceIndex = path[choiceCursor++].digitToInt()
                    val optionLabel = fillText(help.options[choiceIndex].label, pickedColor)
                    awaitContentDescription(optionLabel, "$label (choice '$optionLabel')")
                    composeRule.onNodeWithContentDescription(optionLabel).performClick()
                }

                page.end -> {
                    if (help is HelpSpec.Color) pickedColor = help.options.firstOrNull()
                    awaitCondition("$label (onEnd)") { endedPathProvider() != null }
                    assertEquals(
                        "Wrong end path for $label",
                        path,
                        endedPathProvider(),
                    )
                }

                else -> {
                    if (help is HelpSpec.Color) pickedColor = help.options.firstOrNull()
                    help.after?.let { afterTemplate ->
                        awaitText(fillText(afterTemplate, pickedColor), "$label (after banner)")
                    }
                    val nextPage = pages[index + 1]
                    val nextText = fillText(nextPage.text, pickedColor)
                    advanceWithNextButton(expectedCardText, nextText, "$label -> next='${nextPage.id}'")
                }
            }
        }
    }

    /**
     * Clicks Next page until [nextPageText] shows. The hidden button ignores clicks until the help is done, so a click
     * may need repeating; it is repeated only while [currentPageText] still shows, because on a slow device a click
     * that did turn the page can take a while to render, and a second click could then skip the new page.
     */
    private fun advanceWithNextButton(
        currentPageText: String,
        nextPageText: String,
        context: String,
    ) {
        val deadline = SystemClock.uptimeMillis() + PAGE_TIMEOUT_MS
        while (true) {
            if (composeRule.onAllNodesWithText(currentPageText).fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithContentDescription(NEXT_PAGE_DESC).performClick()
            }
            val remaining = deadline - SystemClock.uptimeMillis()
            val waitSlice = remaining.coerceIn(1L, CLICK_RETRY_WAIT_MS)
            try {
                composeRule.waitUntil(timeoutMillis = waitSlice) {
                    composeRule.onAllNodesWithText(nextPageText).fetchSemanticsNodes().isNotEmpty()
                }
                return
            } catch (timeout: ComposeTimeoutException) {
                if (SystemClock.uptimeMillis() >= deadline) {
                    throw AssertionError(
                        "Timed out waiting for next page text '$nextPageText' at $context",
                        timeout,
                    )
                }
            }
        }
    }

    private fun awaitText(
        text: String,
        context: String,
    ) {
        awaitCondition("$context text '$text'") {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitContentDescription(
        description: String,
        context: String,
    ) {
        awaitCondition("$context contentDescription '$description'") {
            composeRule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun awaitCondition(
        context: String,
        condition: () -> Boolean,
    ) {
        try {
            composeRule.waitUntil(timeoutMillis = PAGE_TIMEOUT_MS, condition = condition)
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("Timed out at $context after ${PAGE_TIMEOUT_MS}ms", timeout)
        }
    }

    private fun expectedPages(
        story: Story,
        path: String,
    ): List<Page> {
        val byId = story.pages.associateBy { it.id }
        val pages = mutableListOf<Page>()
        var choiceCursor = 0
        var currentId: String? = story.start
        val seen = mutableSetOf<String>()
        while (currentId != null && currentId !in seen) {
            val page = byId[currentId] ?: error("Story '${story.id}' missing page '$currentId' on path '$path'")
            pages += page
            seen += page.id
            currentId =
                when (val help = page.help) {
                    is HelpSpec.Choose -> {
                        val digit =
                            path.getOrNull(choiceCursor)?.digitToIntOrNull()
                                ?: error("Path '$path' exhausted at choose page '${page.id}' in '${story.id}'")
                        choiceCursor++
                        help.options.getOrNull(digit)?.next
                            ?: error("Invalid choice $digit on page '${page.id}' in '${story.id}'")
                    }

                    else -> {
                        if (page.end) null else page.next
                    }
                }
        }
        check(choiceCursor == path.length) {
            "Path '$path' had unused choices ($choiceCursor/${path.length}) in '${story.id}'"
        }
        return pages
    }

    private fun fillText(
        template: String,
        color: String?,
    ): String =
        template
            .replace("{child}", CHILD_NAME)
            .replace("{color}", color.orEmpty())

    private companion object {
        const val TAG = "AllPathsSmokeTest"
        const val CHILD_NAME = "Aditi"
        const val HINT_MS = 200L
        const val AUTO_MS = 600L

        // Generous, because CI's software-rendered emulator can take over a second per frame. A passing run is not
        // slowed: every wait returns as soon as its condition holds.
        const val PAGE_TIMEOUT_MS = 60_000L

        const val CLICK_RETRY_WAIT_MS = 1_500L
        const val NEXT_PAGE_DESC = "Next page"
    }
}
