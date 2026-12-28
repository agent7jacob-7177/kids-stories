package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.friends.FriendLife
import com.code7.kidsstories.friends.friendLife
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Reduce motion (`LocalAnimateScene` false) on a real `StoryScreen`: what is touched stays where it is, and the story
 * still goes on. The system's animator scale is left at 1 here, so only the app's switch can stop the motion, as on
 * iOS.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class ReduceMotionTouchTest {
    @get:Rule
    val rule = createComposeRule()

    private val stage = ReduceMotionStage()

    private fun show(
        timings: HelpTimings = stage.neverHelp,
        animate: Boolean = false,
    ) = stage.show(rule.mainClock, rule::setContent, timings, animate)

    /** The pixels of a part of the stage, given in stage units. */
    private fun pixels(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ): List<Int> {
        val map = rule.onRoot().captureToImage().toPixelMap()
        val a = stage.offset(left, top)
        val b = stage.offset(right, bottom)
        return (a.y.toInt() until b.y.toInt()).flatMap { y ->
            (a.x.toInt() until b.x.toInt()).map { x -> map[x, y].hashCode() }
        }
    }

    private fun assertStill(
        message: String,
        before: List<Int>,
        now: List<Int>,
    ) {
        val changed = before.indices.count { before[it] != now[it] }
        assertEquals("$message: pixels changed", 0, changed)
    }

    private fun nextShows() = rule.onNodeWithContentDescription("Next page")

    @Test
    fun aTappedFriendKeepsItsPlaceAndSize() {
        show()

        // Bo and the ground round him, below his speech bubble.
        fun bo() = pixels(230f, 500f, 410f, 660f)
        val before = bo()

        rule.onRoot().performTouchInput { click(stage.offset(320f, 560f)) }
        rule.mainClock.advanceTimeBy(350) // about half of a move
        assertStill("during the move", before, bo())
        rule.mainClock.advanceTimeBy(1_000)
        assertStill("after the move", before, bo())
        assertTrue(Sfx.VOICE_BO in stage.played)
    }

    @Test
    fun theDragMomentIsFinishedAndTheStoryGoesOn() {
        show()

        fun home() = pixels(430f, 590f, 500f, 650f)
        val before = home()

        // A miss: the flower is home at once, it does not spring back.
        rule.onRoot().performTouchInput {
            swipe(stage.offset(465f, 621f), stage.offset(150f, 350f), durationMillis = 200)
        }
        rule.mainClock.advanceTimeBy(48)
        assertStill("just after the miss", before, home())

        rule.onRoot().performTouchInput {
            swipe(stage.offset(465f, 621f), stage.offset(600f, 587f), durationMillis = 200)
        }
        rule.mainClock.advanceTimeBy(3_000)
        assertTrue(Sfx.SPARKLE in stage.played)
        nextShows().assertExists()
        nextShows().performTouchInput { click() }
        rule.mainClock.advanceTimeBy(1_000)
        nextShows().assertDoesNotExist() // the next page, with its own moment still to do
    }

    @Test
    fun theAutoHelpDoesNotCarryTheItemAcrossTheStage() {
        show(HelpTimings(hintMs = 600_000, autoMs = 1_000))

        // Above the straight line from the flower to Pip, where the arc of the carried flower goes.
        fun arc() = pixels(505f, 490f, 560f, 540f)
        val before = arc()
        repeat(60) {
            rule.mainClock.advanceTimeBy(100)
            assertStill("${(it + 1) * 100} ms", before, arc())
        }
        nextShows().assertExists()
    }

    /** With motion the auto help does carry the flower, and no copy of it stays behind at home. */
    @Test
    fun withMotionTheAutoHelpCarriesTheItemAndLeavesNoCopyAtHome() {
        show(HelpTimings(hintMs = 600_000, autoMs = 1_000), animate = true)

        fun home() = pixels(445f, 600f, 485f, 640f)
        val atRest = home()
        val seen =
            List(60) {
                rule.mainClock.advanceTimeBy(100)
                home()
            }
        val givenAway = seen.last()
        assertTrue("the flower has left home", givenAway != atRest)
        nextShows().assertExists()
        // Every look at home is the flower at rest (or lifted by the finger) or bare ground; bare ground comes
        // before the help is done, while the flower is in the air.
        val bare = seen.indexOfFirst { it == givenAway }
        assertTrue("home is bare while the flower is carried", bare in 0 until CarryLimit.SEEN_BY)
    }
}

private object CarryLimit {
    /** The auto help lands the flower at about look 19 (tenths of a second); home must be bare well before that. */
    const val SEEN_BY = 15
}

/**
 * The same page with the system's animations off (Android's "remove animations" sets the animator scale to 0, and
 * every Compose animation then ends on its first frame): a speech bubble must still stay long enough to be read.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class ReduceMotionBubbleTest {
    private object NoMotion : MotionDurationScale {
        override val scaleFactor = 0f
    }

    @get:Rule
    val rule =
        androidx.compose.ui.test.junit4
            .createComposeRule(effectContext = NoMotion)

    private val stage = ReduceMotionStage()

    @Test
    fun aSpeechBubbleStaysAsLongAsItDoesWithMotion() {
        stage.show(rule.mainClock, rule::setContent, stage.neverHelp)
        val word = runBlocking { ContentRepository().kit() }.friends.getValue("bo").sound

        rule.onRoot().performTouchInput { click(stage.offset(320f, 560f)) }

        // Looked at after every step: each look lays the stage out, which is what composes the bubble.
        fun shownAfter(steps: Int): Boolean {
            var shown = false
            repeat(steps) {
                rule.mainClock.advanceTimeBy(100)
                shown = rule.onAllNodesWithText(word).fetchSemanticsNodes().isNotEmpty()
            }
            return shown
        }
        assertTrue("still up after 1.2 s", shownAfter(12))
        assertTrue("gone after 2 s", !shownAfter(8))
    }
}

/** Page p5 of "Pip's big paddle" (drag the flower to Pip), wired as `App.kt` wires it. */
private class ReduceMotionStage {
    private val repository = ContentRepository()
    private val k = 800f / ArtGeometry.STAGE_H
    private val left = (1280f - ArtGeometry.STAGE_W * k) / 2f
    private val life = FriendLife()
    val played = mutableListOf<Sfx>()
    val neverHelp = HelpTimings(hintMs = 600_000, autoMs = 600_000)

    fun offset(
        x: Float,
        y: Float,
    ): Offset = Offset(left + x * k, y * k)

    fun show(
        clock: androidx.compose.ui.test.MainTestClock,
        setContent: (@androidx.compose.runtime.Composable () -> Unit) -> Unit,
        timings: HelpTimings,
        animate: Boolean = false,
    ) {
        val story = runBlocking { repository.story("pips-big-paddle") }
        val kit = runBlocking { repository.kit() }
        val narrator =
            object : Narrator {
                override suspend fun say(
                    text: String,
                    rate: Float,
                    onWord: (index: Int) -> Unit,
                ) = onWord(-1)

                override fun stop() = Unit
            }
        val sounds =
            object : Sounds {
                override fun play(sfx: Sfx) {
                    played += sfx
                }
            }
        clock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalAnimateScene provides animate) {
                StoryScreen(
                    story = story.copy(start = "p5"),
                    kit = kit,
                    narrator = narrator,
                    sounds = sounds,
                    progress = InMemoryProgressStore(),
                    childName = "Zoe",
                    timings = timings,
                    friendModifier = { id -> Modifier.friendLife(id, life) },
                    onUnconsumedTap = life::onTap,
                    onEnd = {},
                    life = life,
                )
            }
        }
        clock.advanceTimeBy(1_000)
    }
}
