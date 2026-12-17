@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.help

import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HelpHostTest {
    private class Rig(
        test: TestScope,
        val moment: FakeMoment = FakeMoment(),
        isEnd: Boolean = false,
        after: String? = "Hello, Pip!",
        rate: Float = 1f,
    ) {
        val narrator = FakeNarrator()
        val sounds = FakeSounds()
        val results = mutableListOf<HelpResult>()
        var ended = 0
        val host =
            HelpHost(
                moment = moment,
                coroutines = test.backgroundScope,
                refs = SceneRefs(),
                sounds = sounds,
                narrator = narrator,
                timings = HelpTimings(),
                helpDone = { results += it },
                afterText = { after },
                isEnd = isEnd,
                onEndReached = { ended++ },
                rate = rate,
            )
    }

    private suspend fun TestScope.pass(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun theBannerShowsAndTheNarratorSaysThePrompt() =
        runTest {
            val rig = Rig(this)
            rig.host.start("Tap Pip!")
            runCurrent()
            assertEquals(BannerState("Tap Pip!", BannerMode.PROMPT), rig.host.banner)
            assertEquals(listOf("Tap Pip!"), rig.narrator.said)
        }

    @Test
    fun theHintFiresAtHintMsNotBefore() =
        runTest {
            val rig = Rig(this)
            rig.host.start("Tap Pip!")
            pass(5_499)
            assertFalse(rig.host.hints.shown)
            pass(1)
            assertTrue(rig.host.hints.shown)
            assertEquals(listOf<TargetRef>(TargetRef.Friend("pip")), rig.host.hints.targets)
        }

    @Test
    fun atAutoMsItSaysLetsDoItTogetherAndRunsAuto() =
        runTest {
            val rig = Rig(this)
            rig.host.start("Tap Pip!")
            pass(15_999)
            assertFalse(rig.moment.autoRan)
            pass(1)
            assertEquals(BannerState(HostConst.LETS_DO_IT_TOGETHER, BannerMode.PROMPT), rig.host.banner)
            assertEquals(listOf("Tap Pip!", HostConst.LETS_DO_IT_TOGETHER), rig.narrator.said)
            assertFalse(rig.moment.autoRan) // after the line is said
            pass(400)
            assertTrue(rig.moment.autoRan)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
        }

    @Test
    fun aBedtimeHostSaysEveryLineAtTheStorysRate() =
        runTest {
            // The shared "Let's do it together!" clip only slows to 0.85 when the bedtime rate reaches the narrator
            // (ClipNarrator, task 1394); the host used to say its lines at 1f (review of tasks 1394-1395).
            val rig = Rig(this, rate = 0.82f)
            rig.host.start("Tap Pip!")
            pass(16_000) // the auto help says the shared line, then the fake moment completes
            pass(400)
            pass(400) // the after line
            assertEquals(listOf("Tap Pip!", HostConst.LETS_DO_IT_TOGETHER, "Hello, Pip!"), rig.narrator.said)
            assertEquals(listOf(0.82f, 0.82f, 0.82f), rig.narrator.rates)
        }

    @Test
    fun afterCompletionTheAfterLineIsSaidThenTheArrowUnlocks() =
        runTest {
            val rig = Rig(this)
            rig.host.start("Tap Pip!")
            pass(100)
            assertTrue(rig.host.onSceneTap(TargetRef.Friend("pip")))
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
            assertEquals(BannerState("Hello, Pip!", BannerMode.AFTER), rig.host.banner)
            assertFalse(rig.host.nextUnlocked)
            pass(0)
            assertEquals(listOf("Tap Pip!", "Hello, Pip!"), rig.narrator.said)
            pass(400)
            assertTrue(rig.host.nextUnlocked)
            assertFalse(rig.host.hints.shown)
            // The timers are gone: no auto later.
            pass(30_000)
            assertFalse(rig.moment.autoRan)
        }

    @Test
    fun aTapWhileTheNarratorIsStillSpeakingCounts() =
        runTest {
            val rig = Rig(this)
            rig.host.start("Tap Pip!")
            pass(100) // the prompt takes 400 ms
            assertTrue(rig.host.onSceneTap(TargetRef.Friend("pip")))
            assertTrue(rig.host.done)
        }

    @Test
    fun aTapBeforeStartStillCompletesAndStartIsThenIgnored() =
        runTest {
            val rig = Rig(this)
            assertTrue(rig.host.onSceneTap(TargetRef.Friend("pip")))
            rig.host.start("Tap Pip!")
            pass(1_000)
            assertEquals(listOf("Hello, Pip!"), rig.narrator.said)
        }

    @Test
    fun aChoosePickMovesStraightOnWithNothingSaid() =
        runTest {
            val rig = Rig(this)
            rig.host.start("Pick one!")
            pass(100)
            rig.host.complete(HelpResult.Chosen(1))
            assertEquals(listOf<HelpResult>(HelpResult.Chosen(1)), rig.results)
            pass(2_000)
            assertEquals(listOf("Pick one!"), rig.narrator.said)
            assertFalse(rig.host.nextUnlocked)
        }

    @Test
    fun completingTwiceDoesNothingTheSecondTime() =
        runTest {
            val rig = Rig(this)
            rig.host.complete(HelpResult.Done)
            rig.host.complete(HelpResult.Done)
            assertEquals(1, rig.results.size)
        }

    @Test
    fun noAfterLineUnlocksTheArrowAtOnce() =
        runTest {
            val rig = Rig(this, after = null)
            rig.host.complete(HelpResult.Done)
            pass(0)
            assertTrue(rig.host.nextUnlocked)
            assertNull(rig.host.banner)
        }

    @Test
    fun theEndPageWaitsThenReportsTheEnd() =
        runTest {
            val rig = Rig(this, isEnd = true)
            rig.host.complete(HelpResult.Done)
            pass(400)
            assertEquals(0, rig.ended)
            pass(900)
            assertEquals(1, rig.ended)
        }
}
