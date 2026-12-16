package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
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
 * Real touches on a real `StoryScreen` wired the way `App.kt` wires the friends' life (task 1335): a tap on Bo reaches
 * `onUnconsumedTap` and the life answers with his voice; a hold on Pip pets her and is not a tap; a press that moves
 * more than 14 units is no hold.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class FriendLifeTouchTest {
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

    private val life = FriendLife()
    private val sounds = RecordingSounds()
    private val unconsumed = mutableListOf<TargetRef?>()

    private fun show() {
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
                    friendModifier = { id -> Modifier.friendLife(id, life) },
                    onUnconsumedTap = {
                        unconsumed += it
                        life.onTap(it)
                    },
                    onEnd = {},
                    life = life,
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    private val bo get() = stageOffset(320f, 560f)
    private val pip get() = stageOffset(600f, 587f)

    @Test
    fun aTapOnBoReachesOnUnconsumedTapAndHeAnswersWithHisVoice() {
        show()
        rule.onRoot().performTouchInput { click(bo) }
        rule.mainClock.advanceTimeBy(100)
        assertEquals(listOf<TargetRef?>(TargetRef.Friend("bo")), unconsumed)
        assertTrue(Sfx.VOICE_BO in sounds.played)
        assertTrue(Sfx.POP in sounds.played)
    }

    @Test
    fun aHoldOnPipPetsHerAndItsReleaseIsNotATap() {
        show()
        rule.onRoot().performTouchInput { down(pip) }
        rule.mainClock.advanceTimeBy(600)
        assertTrue("held 520 ms: petted", life.lookOf("pip").bliss)
        assertTrue(Sfx.PURR in sounds.played)
        rule.onRoot().performTouchInput { up() }
        rule.mainClock.advanceTimeBy(100)
        assertTrue("the release is no tap, so the screen did not see one", unconsumed.isEmpty())
        assertFalse(Sfx.POP in sounds.played)
        assertFalse(Sfx.VOICE_PIP in sounds.played)
    }

    @Test
    fun aPressThatMovesMoreThan14UnitsIsNoHold() {
        show()
        rule.onRoot().performTouchInput {
            down(pip)
            moveBy(Offset(30f * k, 0f))
        }
        rule.mainClock.advanceTimeBy(700)
        rule.onRoot().performTouchInput { up() }
        rule.mainClock.advanceTimeBy(100)
        assertFalse(life.lookOf("pip").bliss)
        assertFalse(Sfx.PURR in sounds.played)
    }

    @Test
    fun aQuickPressOnPipIsStillATap() {
        show()
        rule.onRoot().performTouchInput { click(pip) }
        rule.mainClock.advanceTimeBy(100)
        assertFalse(life.lookOf("pip").bliss)
        assertFalse(Sfx.PURR in sounds.played)
    }
}
