@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.friends

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.help.DragMoment
import com.code7.kidsstories.help.FakeNarrator
import com.code7.kidsstories.help.FakeSounds
import com.code7.kidsstories.help.HelpEnv
import com.code7.kidsstories.help.HelpFx
import com.code7.kidsstories.help.HelpScope
import com.code7.kidsstories.help.RubMoment
import com.code7.kidsstories.help.friendVoice
import com.code7.kidsstories.help.react
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FriendLifeTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private class Rig(
        val kit: Kit,
        scope: CoroutineScope,
        now: () -> Long,
        ids: List<String> = listOf("pip", "bo", "matt"),
    ) {
        val refs = SceneRefs()
        val sounds = FakeSounds()
        val fx = HelpFx()
        val life = FriendLife(now)

        init {
            ids.forEachIndexed {
                i,
                id,
                ->
                refs.put(TargetRef.Friend(id), Rect(100f + i * 300f, 400f, 240f + i * 300f, 600f))
            }
            refs.put(TargetRef.Celestial, Rect(900f, 60f, 1050f, 210f))
            life.bind(LifeStage({ refs }, fx, sounds, kit, scope))
            fx.life = life
        }

        fun tap(id: String = "pip") = life.onTap(TargetRef.Friend(id))

        fun zCount() = fx.shown().count { it == "ZZ" }
    }

    private suspend fun TestScope.rig(ids: List<String> = listOf("pip", "bo", "matt")) =
        Rig(repository.kit(), backgroundScope, { testScheduler.currentTime }, ids)

    @Test
    fun aTapPlaysTheFriendsOwnVoiceItsWordAndTheNextMoveInTheCycle() =
        runTest {
            val r = rig()
            r.tap("pip")
            assertEquals(listOf(Sfx.VOICE_PIP), r.sounds.played)
            assertEquals(listOf("BUBBLE:Quack!"), r.fx.shown())
            // pip's moves are [waddle, flap]; the prototype takes moves[tapCount % size], so the first tap is `flap`.
            assertEquals(ArtGeometry.FRIENDS.getValue("pip").moves, listOf("waddle", "flap"))
            assertEquals(listOf("flap"), r.fx.moveNames())
            r.tap("pip")
            assertEquals(listOf("waddle"), r.fx.moveNames())
            r.tap("pip")
            assertEquals(listOf("flap"), r.fx.moveNames())
            assertEquals(listOf(Sfx.VOICE_PIP, Sfx.VOICE_PIP, Sfx.VOICE_PIP), r.sounds.played)
        }

    @Test
    fun aFriendWithOneMoveRepeatsIt() =
        runTest {
            val r = rig()
            r.tap("bo")
            assertEquals(listOf("hop2"), r.fx.moveNames())
            r.tap("bo")
            assertEquals(listOf("hop2"), r.fx.moveNames())
        }

    @Test
    fun mattSparklesWhenTapped() =
        runTest {
            val r = rig()
            r.tap("matt")
            assertEquals(Sfx.VOICE_MATT, r.sounds.played.single())
            assertEquals(5, r.fx.shown().count { it == "SPARK" })
            r.tap("pip")
            assertEquals(5, r.fx.shown().count { it == "SPARK" }, "only Matt and Misha sparkle")
        }

    @Test
    fun theSixthTapWithinEightSecondsRestsInsteadAndTapsWhileRestingOnlyShowZs() =
        runTest {
            val r = rig()
            repeat(5) {
                r.tap("pip")
                advanceTimeBy(1_000)
            }
            assertEquals(5, r.sounds.played.size)
            assertNull(r.life.lookOf("pip").pose)
            r.fx.clearForTest()
            r.sounds.played.clear()

            r.tap("pip") // the sixth, 5 s after the first
            assertEquals(Pose.SLEEPY, r.life.lookOf("pip").pose)
            assertEquals(listOf(Sfx.PURR), r.sounds.played, "the rest purrs and does not use the voice")
            assertEquals(3, r.zCount())
            assertEquals(emptyList(), r.fx.moveNames())
            assertFalse(r.fx.shown().any { it.startsWith("BUBBLE") })

            advanceTimeBy(1_000)
            r.fx.clearForTest()
            r.tap("pip")
            r.tap("pip")
            assertEquals(6, r.zCount(), "taps while resting only show z's")
            assertEquals(listOf(Sfx.PURR), r.sounds.played)
            assertEquals(emptyList(), r.fx.moveNames())

            // Rest lasts 2.6 s from the sixth tap.
            advanceTimeBy(1_599)
            runCurrent()
            assertEquals(Pose.SLEEPY, r.life.lookOf("pip").pose)
            advanceTimeBy(2)
            runCurrent()
            assertNull(r.life.lookOf("pip").pose, "rest is over after 2.6 s")
            r.sounds.played.clear()
            r.tap("pip")
            assertEquals(listOf(Sfx.VOICE_PIP), r.sounds.played, "and it answers again")
        }

    @Test
    fun tapsSpreadOverMoreThanEightSecondsNeverRest() =
        runTest {
            val r = rig()
            repeat(12) {
                r.tap("pip")
                advanceTimeBy(2_000)
            }
            assertEquals(12, r.sounds.played.count { it == Sfx.VOICE_PIP })
            assertNull(r.life.lookOf("pip").pose)
        }

    @Test
    fun restingOneFriendDoesNotRestAnother() =
        runTest {
            val r = rig()
            repeat(6) { r.tap("pip") }
            assertEquals(Pose.SLEEPY, r.life.lookOf("pip").pose)
            r.sounds.played.clear()
            r.tap("bo")
            assertEquals(listOf(Sfx.VOICE_BO), r.sounds.played)
        }

    @Test
    fun aMomentsOwnBigReactionDoesNotCountTowardTheRest() =
        runTest {
            val r = rig()
            val env = HelpEnv(r.kit, fx = r.fx)
            repeat(10) { env.react(r.refs, r.sounds, "pip") }
            r.tap("pip")
            assertNull(r.life.lookOf("pip").pose)
            assertEquals(Sfx.VOICE_PIP, r.sounds.played.last())
        }

    @Test
    fun petShowsTheHappyFaceFourHeartsAndPurrForOneAndAHalfSeconds() =
        runTest {
            val r = rig()
            r.life.pet("pip")
            assertTrue(r.life.lookOf("pip").bliss)
            assertEquals(4, r.fx.shown().count { it == "HEART" })
            assertEquals(listOf(Sfx.PURR), r.sounds.played)
            advanceTimeBy(1_499)
            runCurrent()
            assertTrue(r.life.lookOf("pip").bliss)
            advanceTimeBy(2)
            runCurrent()
            assertFalse(r.life.lookOf("pip").bliss)
        }

    @Test
    fun sunTapShowsTheHappyFaceForOneAndAHalfSecondsWithSparkles() =
        runTest {
            val r = rig()
            r.life.onTap(TargetRef.Celestial)
            assertTrue(r.life.celestialBliss)
            assertEquals(5, r.fx.shown().count { it == "SPARK" })
            assertEquals(listOf(Sfx.SPARKLE), r.sounds.played)
            advanceTimeBy(1_501)
            runCurrent()
            assertFalse(r.life.celestialBliss)
        }

    @Test
    fun aTemporaryPoseGoesBackAndAKeptPoseStaysForThePage() =
        runTest {
            val r = rig()
            r.life.pose("pip", Pose.WORRIED)
            r.life.pose("pip", Pose.SLEEPY, 1_000)
            assertEquals(Pose.SLEEPY, r.life.lookOf("pip").pose)
            advanceTimeBy(1_001)
            runCurrent()
            assertEquals(Pose.WORRIED, r.life.lookOf("pip").pose)
            r.life.newPage()
            assertNull(r.life.lookOf("pip").pose)
        }

    @Test
    fun atBedtimeAFriendGivenTheBlanketGoesSleepyForThePageWithZs() =
        runTest {
            val r = rig()
            val env = HelpEnv(r.kit, bedtime = true, fx = r.fx)
            val moment = DragMoment(HelpSpec.Drag("blanket", "bo", "Tuck Bo in!"), env)
            r.refs.put(TargetRef.Prop("blanket", 0), Rect(100f, 500f, 276f, 570f))
            val scope = HelpScope(r.refs, r.sounds, FakeNarrator(), complete = {})
            moment.startDrag(scope)
            moment.moveTo(r.refs, Offset(470f, 500f))
            assertTrue(moment.drop(scope))
            assertEquals(Pose.SLEEPY, r.life.lookOf("bo").pose)
            assertEquals(3, r.zCount())
            advanceTimeBy(60_000)
            runCurrent()
            assertEquals(Pose.SLEEPY, r.life.lookOf("bo").pose, "kept for the page")
        }

    @Test
    fun inTheDayTheBlanketLeavesTheFriendHappy() =
        runTest {
            val r = rig()
            val env = HelpEnv(r.kit, bedtime = false, fx = r.fx)
            val moment = DragMoment(HelpSpec.Drag("blanket", "bo", "Tuck Bo in!"), env)
            r.refs.put(TargetRef.Prop("blanket", 0), Rect(100f, 500f, 276f, 570f))
            val scope = HelpScope(r.refs, r.sounds, FakeNarrator(), complete = {})
            moment.startDrag(scope)
            moment.moveTo(r.refs, Offset(470f, 500f))
            assertTrue(moment.drop(scope))
            assertNull(r.life.lookOf("bo").pose)
            assertEquals(0, r.zCount())
        }

    @Test
    fun atBedtimeARubbedFriendIsBlissfulThenSleepyWithZsAfter1300Ms() =
        runTest {
            val r = rig()
            val env = HelpEnv(r.kit, bedtime = true, fx = r.fx)
            val moment = RubMoment(HelpSpec.Rub("pip", "Rub Pip!"), env)
            var done = false
            val scope = HelpScope(r.refs, r.sounds, FakeNarrator(), complete = { done = true })
            backgroundScope.launch { moment.auto(scope) }
            while (!done) advanceTimeBy(5)
            assertTrue(r.life.lookOf("pip").bliss)
            assertNull(r.life.lookOf("pip").pose)
            assertEquals(0, r.zCount())
            advanceTimeBy(1_280) // the loop above may have run up to 5 ms past the finish
            runCurrent()
            assertEquals(0, r.zCount())
            advanceTimeBy(30)
            runCurrent()
            assertFalse(r.life.lookOf("pip").bliss)
            assertEquals(Pose.SLEEPY, r.life.lookOf("pip").pose)
            assertEquals(3, r.zCount())
        }

    @Test
    fun inTheDayARubbedFriendIsBlissfulAndThenHappyAgain() =
        runTest {
            val r = rig()
            val env = HelpEnv(r.kit, bedtime = false, fx = r.fx)
            val moment = RubMoment(HelpSpec.Rub("pip", "Rub Pip!"), env)
            var done = false
            val scope = HelpScope(r.refs, r.sounds, FakeNarrator(), complete = { done = true })
            backgroundScope.launch { moment.auto(scope) }
            while (!done) advanceTimeBy(5)
            advanceTimeBy(2_000)
            runCurrent()
            assertFalse(r.life.lookOf("pip").bliss)
            assertNull(r.life.lookOf("pip").pose)
            assertEquals(0, r.zCount())
        }

    @Test
    fun everyKitFriendHasItsOwnVoice() =
        runTest {
            val kit = repository.kit()
            val voices = kit.friends.keys.associateWith { friendVoice(it) }
            assertEquals(kit.friends.keys, voices.keys)
            assertTrue(voices.values.all { it.name.startsWith("VOICE_") }, "$voices")
            assertEquals(voices.size, voices.values.toSet().size, "no two friends share a voice")
            assertNotEquals(Sfx.BOING, voices.getValue("pip"))
            kit.friends.keys.forEach { id -> assertEquals("voice_$id", friendVoice(id).fileName) }
        }

    @Test
    fun lifeDoesNothingBeforeItIsBound() {
        val life = FriendLife { 0L }
        life.onTap(TargetRef.Friend("pip"))
        life.pet("pip")
        life.onTap(TargetRef.Celestial)
        assertEquals(Pose.HAPPY, life.lookOf("pip").pose ?: Pose.HAPPY)
        assertFalse(life.celestialBliss)
    }
}
