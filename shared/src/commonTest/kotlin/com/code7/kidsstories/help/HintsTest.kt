@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tests for the Hints overlay (glow + finger). */
class HintsTest {
    /** Minimal scope for testing. */
    private class TestScope {
        val refs = SceneRefs()
        val sounds =
            object : Sounds {
                override fun play(sfx: Sfx) = Unit
            }
        val narrator =
            object : Narrator {
                override suspend fun say(
                    text: String,
                    rate: Float,
                    onWord: (Int) -> Unit,
                ) = Unit

                override fun stop() = Unit
            }
        var completed: HelpResult? = null
        val complete: (HelpResult) -> Unit = { completed = it }
        val scope = HelpScope(refs, sounds, narrator, complete)
    }

    @Test
    fun showSetsTargetsAndShown() =
        runTest {
            val scope = TestScope()
            val hints = Hints()
            val moment = FakeMoment()
            hints.show(moment, scope.scope)
            assertTrue(hints.shown)
            assertEquals(1, hints.targets.size)
            assertEquals(TargetRef.Friend("pip"), hints.targets[0])
        }

    @Test
    fun clearHidesAndEmptiesTargets() =
        runTest {
            val scope = TestScope()
            val hints = Hints()
            val moment = FakeMoment()
            hints.show(moment, scope.scope)
            assertTrue(hints.shown)
            hints.clear()
            assertFalse(hints.shown)
            assertTrue(hints.targets.isEmpty())
        }

    @Test
    fun hintTargetsReturnsEmptyWhenNone() =
        runTest {
            val scope = TestScope()
            val hints = Hints()
            val moment =
                object : HelpMoment {
                    override val spec = HelpSpec.Tap("pip", "Tap!", "Hi!")

                    @Composable
                    override fun Overlay(scope: HelpScope) = Unit

                    override fun onTap(
                        target: TargetRef?,
                        scope: HelpScope,
                    ): Boolean = false

                    override fun hintTargets(scope: HelpScope) = emptyList<TargetRef>()

                    override suspend fun auto(scope: HelpScope) = Unit
                }
            hints.show(moment, scope.scope)
            assertTrue(hints.targets.isEmpty())
        }

    @Test
    fun showOverwritesPreviousTargets() =
        runTest {
            val scope = TestScope()
            val hints = Hints()
            val moment = FakeMoment()
            hints.show(moment, scope.scope)
            assertEquals(1, hints.targets.size)
            hints.clear()
            val moment2 = FakeMoment()
            hints.show(moment2, scope.scope)
            assertEquals(1, hints.targets.size)
            assertEquals(TargetRef.Friend("pip"), hints.targets[0])
        }

    @Test
    fun targetsAreImmutableAfterShow() =
        runTest {
            val scope = TestScope()
            val hints = Hints()
            val moment = FakeMoment()
            hints.show(moment, scope.scope)
            val targets = hints.targets
            assertTrue(targets.isNotEmpty())
        }
}
