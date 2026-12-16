@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.player

import androidx.compose.ui.geometry.Rect
import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.help.FakeNarrator
import com.code7.kidsstories.help.FakeSounds
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StorySessionTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private suspend fun TestScope.pass(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private class Rig(
        val session: StorySession,
        val progress: InMemoryProgressStore,
        val unconsumed: MutableList<TargetRef?>,
        val ends: MutableList<String>,
        val sounds: FakeSounds,
        val narrator: FakeNarrator,
    )

    private suspend fun TestScope.rig(storyId: String): Rig {
        val progress = InMemoryProgressStore()
        val unconsumed = mutableListOf<TargetRef?>()
        val ends = mutableListOf<String>()
        val sounds = FakeSounds()
        val narrator = FakeNarrator()
        val session =
            StorySession(
                story = repository.story(storyId),
                kit = repository.kit(),
                childName = "Aditi",
                narrator = narrator,
                sounds = sounds,
                progress = progress,
                timings = HelpTimings(),
                coroutines = backgroundScope,
                onUnconsumedTap = { unconsumed += it },
                onEnd = { ends += it },
            )
        session.showPage()
        return Rig(session, progress, unconsumed, ends, sounds, narrator)
    }

    @Test
    fun aConsumedTapDoesNotReachOnUnconsumedTapAndAnUnconsumedOneDoes() =
        runTest {
            val r = rig("pips-big-paddle")
            pass(1_000)
            r.session.onSceneTap(TargetRef.Friend("nobody"))
            assertEquals(listOf<TargetRef?>(TargetRef.Friend("nobody")), r.unconsumed)
            r.session.onSceneTap(null)
            assertEquals(2, r.unconsumed.size)
            // Tap the moment's targets in order until it is done: a real moment (count) needs one tap per item.
            var taps = 0
            for (target in r.session.host.moment
                .hintTargets(r.session.host.scope)) {
                if (r.session.host.done) break
                r.session.onSceneTap(target)
                taps++
            }
            assertEquals(2, r.unconsumed.size, "tapping the target is consumed")
            assertTrue(r.session.host.done)
            assertTrue(taps >= 1)
            assertTrue(r.sounds.played.count { it == Sfx.POP } >= 2 + taps, "every tap pops")
        }

    @Test
    fun theArrowOnlyWorksAfterTheHelpAndMovesOn() =
        runTest {
            val r = rig("pips-big-paddle")
            pass(1_000)
            val first = r.session.state.page.id
            r.session.next()
            assertEquals(first, r.session.state.page.id)
            r.session.host.moment
                .auto(r.session.host.scope)
            pass(2_000)
            assertTrue(r.session.host.nextUnlocked)
            r.session.next()
            assertTrue(first != r.session.state.page.id)
        }

    @Test
    fun theSpeakerRereadsAndAWordTapSaysTheWord() =
        runTest {
            val r = rig("pips-big-paddle")
            pass(100)
            r.narrator.said.clear()
            r.session.speak()
            runCurrent()
            assertEquals(listOf(r.session.state.text), r.narrator.said)
            r.session.sayWord(1)
            runCurrent()
            assertEquals(
                r.session.state.text
                    .split(Regex("\\s+"))
                    .filter { it.isNotEmpty() }[1],
                r.narrator.said.last(),
            )
        }

    @Test
    fun everyStoryPlaysThroughAllFourPathsWithTheStubsAndRecordsEachPath() =
        runTest {
            for (id in repository.storyIds()) {
                val story = repository.story(id)
                val paths = allPaths(story)
                assertEquals(4, paths.size, id)
                val progress = InMemoryProgressStore()
                for (sig in paths) {
                    val r = rig(id)
                    var choices = sig
                    var guard = 0
                    while (r.ends.isEmpty() && guard++ < 40) {
                        pass(1_000)
                        val s = r.session
                        val help = s.state.page.help
                        if (help is HelpSpec.Choose) {
                            s.host.complete(HelpResult.Chosen(choices.first().digitToInt()))
                            choices = choices.drop(1)
                            continue
                        }
                        // Real moments place things on their targets (rub area, count bubbles, drag drop point),
                        // so give every hint target a box, as the scene would.
                        s.host.moment.hintTargets(s.host.scope).forEachIndexed { i, ref ->
                            val x = 200f + i * 150f
                            s.refs.put(ref, Rect(x, 300f, x + 100f, 400f))
                        }
                        backgroundScope.launch { s.host.moment.auto(s.host.scope) }
                        // A real moment's auto takes its own time (count: about 1.2 s per item); wait up to 20 s.
                        var waited = 0L
                        while (!s.host.done && waited < 20_000L) {
                            pass(500)
                            waited += 500
                        }
                        assertTrue(s.host.done, "$id $sig ${s.state.page.id} help ${help::class.simpleName}")
                        pass(1_000)
                        if (!s.state.page.end) {
                            assertTrue(s.host.nextUnlocked, "$id $sig ${s.state.page.id} arrow")
                            s.next()
                        }
                    }
                    assertEquals(listOf(sig), r.ends, "$id $sig")
                    assertEquals(setOf(sig), r.progress.pathsFound(id), "$id $sig stored")
                    assertTrue(r.progress.friendsMet().isNotEmpty())
                    progress.addPathFound(id, sig)
                }
                assertEquals(paths.toSet(), progress.pathsFound(id), id)
            }
        }

    @Test
    fun aNewStorySessionStartsOnPageOneWithTheArrowLocked() =
        runTest {
            val r = rig("goodnight-bo")
            pass(10)
            assertEquals(1, r.session.state.pageNumber)
            assertFalse(r.session.host.nextUnlocked)
        }
}
