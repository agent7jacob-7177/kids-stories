@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.help

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tests for FindMoment. */
class FindMomentTest : PlatformTestBase() {
    companion object {
        private val repo = ContentRepository()
    }

    /** Minimal rig to construct a FindMoment with tracked scope. */
    private class Rig(
        val target: String = "fern",
        val hideIn: String = "log",
        val kit: com.code7.kidsstories.content.Kit =
            runBlocking { repo.kit() },
        val fx: HelpFx = HelpFx(),
    ) {
        val narrator = FakeNarrator()
        val sounds = FakeSounds()
        val revealed = mutableListOf<String>()
        val results = mutableListOf<HelpResult>()
        val refs = SceneRefs()

        val env =
            HelpEnv(
                kit = kit,
                fx = fx,
            )

        val spec =
            HelpSpec.Find(
                target = target,
                hideIn = hideIn,
                prompt = "Find the friend!",
                after = "Peekaboo!",
            )

        val moment = FindMoment(spec, env)

        val scope =
            HelpScope(
                refs = refs,
                sounds = sounds,
                narrator = narrator,
                complete = { results += it },
                reveal = { revealed += it },
            )

        val targetRef: TargetRef = TargetRef.Friend(target)
        val hideRef: TargetRef = env.refOf(hideIn)
    }

    @Test
    fun tapOnTheRightTargetCompletesWithDone() =
        runTest {
            val rig = Rig()
            val consumed = rig.moment.onTap(rig.hideRef, rig.scope)
            assertTrue(consumed)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
            assertTrue(rig.revealed.contains(rig.target))
        }

    @Test
    fun tapOnTheFriendTargetAlsoCompletes() =
        runTest {
            val rig = Rig()
            val consumed = rig.moment.onTap(rig.targetRef, rig.scope)
            assertTrue(consumed)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
        }

    @Test
    fun tapElsewhereIsNotConsumedAndDoesNotComplete() =
        runTest {
            val rig = Rig()
            val consumed = rig.moment.onTap(TargetRef.Friend("other"), rig.scope)
            assertFalse(consumed)
            assertEquals(emptyList<HelpResult>(), rig.results)
            assertFalse(rig.revealed.contains(rig.target))
        }

    @Test
    fun autoCompletesTheMoment() =
        runTest {
            val rig = Rig()
            rig.moment.auto(rig.scope)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
            assertTrue(rig.revealed.contains(rig.target))
        }

    @Test
    fun hintTargetsReturnsTheHideProp() =
        runTest {
            val rig = Rig()
            val targets = rig.moment.hintTargets(rig.scope)
            assertEquals(listOf(rig.hideRef), targets)
        }

    @Test
    fun autoCallsRevealBeforeCompleting() =
        runTest {
            val rig = Rig()
            rig.moment.auto(rig.scope)
            assertTrue(rig.revealed.contains(rig.target))
        }

    @Test
    fun tapCallsRevealBeforeCompleting() =
        runTest {
            val rig = Rig()
            rig.moment.onTap(rig.hideRef, rig.scope)
            assertTrue(rig.revealed.contains(rig.target))
        }

    @Test
    fun tapOnHideRefCompletes() =
        runTest {
            val rig = Rig()
            val consumed = rig.moment.onTap(rig.hideRef, rig.scope)
            assertTrue(consumed)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
        }
}
