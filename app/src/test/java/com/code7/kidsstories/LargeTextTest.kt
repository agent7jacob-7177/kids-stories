package com.code7.kidsstories

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.StoryCard
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.narration.wordRanges
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.stage.Stage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.roundToInt

private const val PHONE = "w640dp-h360dp-land-mdpi"
private const val DECORATION = "?"

/**
 * Android 14 and later (and Compose's copy of its tables) enlarge big text less than small text, up to 200 %. Above
 * the last table every size grows by the same factor, as it does on iOS, so this scale stands for iOS at 200 %.
 */
private const val EVEN = 2.05f

/** Large system text on Home, the end screen and the story screen (task 2809). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class LargeTextTest {
    @get:Rule
    val rule = createComposeRule()

    private val repository = ContentRepository()
    private val kit = runBlocking { repository.kit() }
    private val stories: List<Story> = runBlocking { with(TestStories) { repository.storiesWithFixture() } }
    private val pip = stories.first { it.id == "pips-big-paddle" }

    private var scale by mutableStateOf(1f)

    private fun show(content: @Composable () -> Unit) {
        rule.setContent {
            val base = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(base, scale),
                LocalAnimateScene provides false,
            ) {
                // A new composition for a new scale: a kept text node reports its old density.
                key(scale) { content() }
            }
        }
    }

    private fun layoutOf(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        return results.first()
    }

    private fun labels(): List<Pair<SemanticsNode, TextLayoutResult>> {
        rule.waitForIdle()
        return rule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it to layoutOf(it) }
    }

    private fun TextLayoutResult.text() = layoutInput.text.text

    /**
     * Whether a part of the text is not drawn. `hasVisualOverflow` is no good here: the layout that a plain `Text`
     * reports for its semantics is as wide as its constraints, not as its box, and so "overflows" at 100% too.
     */
    private fun TextLayoutResult.cutsOff() =
        didOverflowHeight ||
            getLineEnd(lineCount - 1) < layoutInput.text.length ||
            (0 until lineCount).any { getLineRight(it) - getLineLeft(it) > size.width + 1f }

    private fun TextLayoutResult.fontPx() = with(layoutInput.density) { layoutInput.style.fontSize.toPx() }

    @Test
    fun theLargestTestScaleEnlargesEveryBigTextEvenly() {
        val density = Density(1f, EVEN)
        for (sp in listOf(12f, 24f, 40f, 100f)) assertEquals(sp * EVEN, with(density) { sp.sp.toDp() }.value, 0.01f)
    }

    /** Checks every label on the screen; [expected] are some that must be among them, so none drops out unseen. */
    private fun check(vararg expected: String) {
        scale = 1f
        rule.waitForIdle()
        val atDefault = labels().associate { it.second.text() to it.second.fontPx() }
        assertEquals("labels not found", emptySet<String>(), expected.toSet() - atDefault.keys)
        val problems = mutableListOf<String>()
        for (s in listOf(1.5f, 2f, EVEN)) {
            scale = s
            val now = labels()
            assertEquals("labels at $s", atDefault.keys, now.map { it.second.text() }.toSet())
            now.forEach { (node, result) -> problems += problemsOf(node, result, s, atDefault) }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    /** What is wrong with one label at the system scale [s]. */
    private fun problemsOf(
        node: SemanticsNode,
        result: TextLayoutResult,
        s: Float,
        atDefault: Map<String, Float>,
    ): List<String> {
        val text = result.text()
        if (text == DECORATION) {
            // A picture, not a label: it keeps its size.
            val kept = abs(result.fontPx() - atDefault.getValue(text)) <= 0.1f
            return if (kept) emptyList() else listOf("the question mark changed size at $s")
        }
        val at = "'$text' at $s"
        val problems = mutableListOf<String>()
        for (word in Regex("\\S+").findAll(text)) {
            if (result.getLineForOffset(word.range.first) != result.getLineForOffset(word.range.last)) {
                problems += "$at splits '${word.value}'"
            }
        }
        if (result.cutsOff()) problems += "$at does not fit its box"
        val shown = node.boundsInRoot
        if (shown.width < node.size.width - 1f || shown.height < node.size.height - 1f) {
            problems += "$at is cut off: ${shown.size} of ${node.size}"
        }
        if (result.fontPx() < atDefault.getValue(text) - 0.1f) problems += "$at is smaller than at 100%"
        return problems
    }

    private fun showHome() =
        show {
            HomeScreen(
                kit = kit,
                today = pip,
                shelf = stories.filter { it.id in setOf("goodnight-bo", TestStories.SNOW_ID) },
                childName = "Zoe",
                sounds = NoSounds,
                onOpenStory = {},
                onFriendsBook = {},
                onSettings = {},
                animate = false,
            )
        }

    private fun showEnd() =
        show {
            val paths = allPaths(pip)
            EndScreen(
                story = pip,
                path = paths.first(),
                pathsFound = setOf(paths.first()),
                allPaths = paths,
                onReadAgain = {},
                onHome = {},
                sounds = NoSounds,
                childName = "Zoe",
                kit = kit,
                animate = false,
            )
        }

    @Test
    @Config(qualifiers = PHONE)
    fun homeLabelsStayWholeOnAPhone() {
        showHome()
        check("Animal Friends", "Today's story", "Goodnight, Bo", "Bedtime", "Family", DECORATION)
    }

    @Test
    fun homeLabelsStayWholeOnATablet() {
        showHome()
        check("Animal Friends", "Today's story", "Goodnight, Bo", "Bedtime", "Family", DECORATION)
    }

    @Test
    @Config(qualifiers = PHONE)
    fun endLabelsStayWholeOnAPhone() {
        showEnd()
        check("Read again", "Home", DECORATION)
    }

    @Test
    fun endLabelsStayWholeOnATablet() {
        showEnd()
        check("Read again", "Home", DECORATION)
    }

    @Test
    @Config(qualifiers = PHONE)
    fun thePromptAndTheChoiceLabelsStayWholeOnAPhone() {
        val page = pip.pages.first { it.id == "p3" }
        val silent =
            object : Narrator {
                override suspend fun say(
                    text: String,
                    rate: Float,
                    onWord: (index: Int) -> Unit,
                ) = onWord(-1)

                override fun stop() = Unit
            }
        rule.mainClock.autoAdvance = false
        show {
            StoryScreen(
                story = pip.copy(start = page.id),
                kit = kit,
                narrator = silent,
                sounds = NoSounds,
                progress = InMemoryProgressStore(),
                childName = "Zoe",
                timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                onEnd = {},
            )
        }

        // The card's text is left out: it scrolls, and has a test of its own.
        fun words(): List<Pair<SemanticsNode, TextLayoutResult>> {
            rule.mainClock.advanceTimeBy(1_000)
            return labels().filter { it.second.text() != page.text }
        }
        scale = 1f
        val atDefault = words().associate { it.second.text() to it.second.fontPx() }
        assertEquals("the prompt and two choices", 3, atDefault.size)
        val problems =
            listOf(1.5f, 2f, EVEN).flatMap { s ->
                scale = s
                words().flatMap { (node, result) -> problemsOf(node, result, s, atDefault) }
            }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    @Config(qualifiers = PHONE)
    fun theSystemScaleStopsAtTwo() {
        showHome()

        fun sizes() = labels().map { "${it.second.text()} ${it.second.fontPx().roundToInt()}" }.sorted()
        scale = EVEN
        val atTwo = sizes()
        scale = 3.1f
        assertEquals(atTwo, sizes())
    }

    /** The word [index] of [text] as it is drawn now, and the part of the card's text that can be seen. */
    private fun assertWordVisible(
        text: String,
        index: Int,
    ) {
        rule.waitForIdle()
        val node = rule.onNodeWithText(text).fetchSemanticsNode()
        val result = layoutOf(node)
        val range = wordRanges(text)[index]
        val box = result.getBoundingBox(range.first).translate(node.positionInRoot)
        val shown = node.boundsInRoot
        assertTrue(
            "word $index of the card is at ${box.top}..${box.bottom}, the card shows ${shown.top}..${shown.bottom}",
            box.top >= shown.top - 1f && box.bottom <= shown.bottom + 1f,
        )
    }

    @Test
    @Config(qualifiers = PHONE)
    fun theCardScrollsToTheWordBeingReadAndANewPageStartsAtTheTop() {
        val text =
            stories
                .filter { it.id != TestStories.SNOW_ID }
                .flatMap { it.pages }
                .maxBy { it.text.length }
                .text
        val words = wordRanges(text).size
        var page by mutableStateOf(text)
        var word by mutableStateOf(-1)
        var tapped = -1
        scale = EVEN
        show { Stage { StoryCard(page, word, true, false, {}, {}, { tapped = it }) } }
        assertWordVisible(text, 0)

        rule.runOnIdle { word = words - 1 }
        assertWordVisible(text, words - 1)

        // A tap after scrolling still finds the word under the finger.
        val node = rule.onNodeWithText(text).fetchSemanticsNode()
        val box = layoutOf(node).getBoundingBox(wordRanges(text)[words - 1].first)
        rule.onRoot().performTouchInput { click(node.positionInRoot + box.center) }
        rule.waitForIdle()
        assertEquals(words - 1, tapped)

        val next = "$text And then they all went home."
        rule.runOnIdle {
            word = -1
            page = next
        }
        assertWordVisible(next, 0)
    }

    @Test
    @Config(qualifiers = PHONE)
    fun aHelpMomentIsFinishedByTouchAtLargeTextAndTheStoryGoesOn() {
        val k = 360f / ArtGeometry.STAGE_H
        val left = (640f - ArtGeometry.STAGE_W * k) / 2f

        fun at(
            x: Float,
            y: Float,
        ) = Offset(left + x * k, y * k)
        val narrator =
            object : Narrator {
                override suspend fun say(
                    text: String,
                    rate: Float,
                    onWord: (index: Int) -> Unit,
                ) = onWord(-1)

                override fun stop() = Unit
            }
        scale = EVEN
        rule.mainClock.autoAdvance = false
        show {
            StoryScreen(
                story = pip.copy(start = "p5"),
                kit = kit,
                narrator = narrator,
                sounds = NoSounds,
                progress = InMemoryProgressStore(),
                childName = "Zoe",
                timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                onEnd = {},
            )
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithContentDescription("Read this page again").assertExists()
        // p5: the flower, the thing that lies lowest of all a child must touch, is carried to Pip.
        rule.onRoot().performTouchInput { swipe(at(465f, 621f), at(600f, 587f), durationMillis = 200) }
        rule.mainClock.advanceTimeBy(3_000)
        rule.onNodeWithContentDescription("Next page").performTouchInput { click() }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Who should Pip play with first?").assertExists()
    }
}
