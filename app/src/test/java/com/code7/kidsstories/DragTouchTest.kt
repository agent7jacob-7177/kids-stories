package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Real Compose touch tests for `DragMoment.Overlay` on `StoryScreen`: verifies that touches outside the item reach
 * the scene, dropping elsewhere springs back without completing, and dropping near the target attaches and completes.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class DragTouchTest {
    @get:Rule
    val rule = createComposeRule()

    private val repository = ContentRepository()
    private val k = 800f / ArtGeometry.STAGE_H
    private val left = (1280f - ArtGeometry.STAGE_W * k) / 2f

    private object QuickNarrator : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = onWord(-1)

        override fun stop() = Unit
    }

    private class RecordingSounds : Sounds {
        val played = mutableListOf<Sfx>()

        override fun play(sfx: Sfx) {
            played += sfx
        }
    }

    private fun stageOffset(
        x: Float,
        y: Float,
    ): Offset = Offset(left + x * k, y * k)

    private fun show(
        sounds: RecordingSounds,
        unconsumed: MutableList<TargetRef?>,
    ) {
        val story = runBlocking { repository.story("pips-big-paddle") }
        val kit = runBlocking { repository.kit() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = "p5"),
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = sounds,
                    progress = InMemoryProgressStore(),
                    childName = "Aditi",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                    onUnconsumedTap = { unconsumed += it },
                    onEnd = {},
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    @Test
    fun touchesOutsideItemReachSceneAndOnlyDropNearTargetCompletes() {
        val sounds = RecordingSounds()
        val unconsumed = mutableListOf<TargetRef?>()
        show(sounds, unconsumed)

        // Tap on empty sky and on Bo (left spot): neither is swallowed by the drag overlay.
        rule.onRoot().performTouchInput { click(stageOffset(900f, 80f)) }
        rule.onRoot().performTouchInput { click(stageOffset(320f, 560f)) }
        assertEquals(listOf(null, TargetRef.Friend("bo")), unconsumed)

        // Drag the flower (at ~465, 621) far away (to 150, 350): pops, springs back, does not complete.
        rule.onRoot().performTouchInput {
            swipe(stageOffset(465f, 621f), stageOffset(150f, 350f), durationMillis = 200)
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertTrue(Sfx.POP in sounds.played)
        assertFalse(Sfx.SPARKLE in sounds.played)

        // Drag the flower from its home back to Pip (at ~600, 587): attaches and plays Sfx.SPARKLE.
        rule.onRoot().performTouchInput {
            swipe(stageOffset(465f, 621f), stageOffset(600f, 587f), durationMillis = 200)
        }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
        assertTrue(Sfx.SPARKLE in sounds.played)
    }
}
