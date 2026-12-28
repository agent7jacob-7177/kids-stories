@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.keepsakes

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.engine.StoryEngine
import com.code7.kidsstories.help.FakeNarrator
import com.code7.kidsstories.help.FakeSounds
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.player.StorySession
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.Sfx
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val STORY = "pips-big-paddle"

class FamilyVoiceTest : PlatformTestBase() {
    private val fs = FileSystem.SYSTEM
    private val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "gh-voice-${Random.nextLong().toULong()}"
    private val root = dir / "keepsakes"
    private val store = KeepsakeStore(root, fs) {}
    private val device = FakeDevice()
    private val effects = FakeDevice()
    private val keepsakes = Keepsakes(store, device, (dir / "take").toString(), { 20_000 }, fs, effects)
    private val narrator = FakeNarrator()
    private var soundOn = true
    private val family = FamilyNarrator(narrator, keepsakes, STORY) { soundOn }

    @AfterTest
    fun clean() = fs.deleteRecursively(dir, mustExist = false)

    private fun record(
        file: String,
        text: String = "voice",
    ) {
        fs.createDirectories(dir)
        val source = dir / "source"
        fs.write(source) { writeUtf8(text) }
        assertTrue(store.save(Keepsake(KeepsakeKind.PAGE, file, "Pip, page 1", day = 1, seconds = 1), source))
    }

    private fun page(id: String) = KeepsakeStore.pageFile(STORY, id)

    private fun TestScope.pass(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    @Test
    fun pagesAreSavedReplacedAndDeletedOneByOneAndByStory() {
        record(page("a"), "one")
        record(page("a"), "longer")
        record(page("b"))
        record(KeepsakeStore.pageFile("goodnight-bo", "a"))
        assertEquals(3, store.items().size)
        assertTrue(store.delete(page("b")))
        assertFalse(keepsakes.hasRecordedPage(STORY, listOf("b")))
        assertTrue(store.deleteFolder(KeepsakeStore.storyFolder(STORY)))
        assertEquals(listOf("voices/goodnight-bo/a.m4a"), store.items().map { it.item.file })
    }

    @Test
    fun anIdNeverLeadsOutOfTheFolder() {
        assertEquals("voices/______x/___y.m4a", KeepsakeStore.pageFile("../../x", "../y"))
        assertEquals("sounds/___z.m4a", KeepsakeStore.soundFile("../z"))
    }

    @Test
    fun theNarratorReadsEveryPageThatHasNoWholeRecording() =
        runTest {
            record(page("recorded"))
            record(page("cut"))
            record(page("damaged"))
            record(page("gone"))
            fs.write(root / page("cut")) { writeUtf8("x") }
            fs.delete(root / page("gone"))
            listOf("none", "cut", "gone").forEach { family.sayPage(it, "line $it") }
            device.length = 0
            family.sayPage("damaged", "line damaged")
            assertEquals(listOf("line none", "line cut", "line gone", "line damaged"), narrator.said)
            device.length = 2_000
            family.sayPage("recorded", "line recorded")
            assertEquals(4, narrator.said.size)
            assertEquals((root / page("recorded")).toString(), device.played.last())
        }

    @Test
    fun withSoundOffTheRecordingIsNotPlayed() =
        runTest {
            record(page("a"))
            soundOn = false
            family.sayPage("a", "line")
            assertEquals(listOf("line"), narrator.said)
            assertTrue(device.played.isEmpty())
        }

    @Test
    fun theWordsLightUpOverTheRecordingAndOtherLinesWaitForItsEnd() =
        runTest {
            record(page("a"))
            device.length = 30_000
            val words = mutableListOf<Int>()
            backgroundScope.launch { family.sayPage("a", "one two three") { words += it } }
            backgroundScope.launch { family.say("after") }
            pass(15_000)
            assertEquals(listOf(0, 1), words)
            assertTrue(narrator.said.isEmpty())
            pass(16_000)
            assertEquals(listOf(0, 1, 2, -1), words)
            assertEquals(listOf("after"), narrator.said)
        }

    @Test
    fun aTapOnAWordStopsTheRecording() =
        runTest {
            record(page("a"))
            device.length = 30_000
            backgroundScope.launch { family.sayPage("a", "one two") }
            pass(100)
            family.sayWord("one two", 1)
            runCurrent()
            assertFalse(family.readingPage)
            assertEquals(listOf("two"), narrator.said)
        }

    private suspend fun TestScope.session(onEnd: () -> Unit = {}): StorySession {
        val repository = ContentRepository()
        return StorySession(
            repository.story(STORY),
            repository.kit(),
            "Zoe",
            family,
            FakeSounds(),
            InMemoryProgressStore(),
            HelpTimings(),
            backgroundScope,
            onUnconsumedTap = {},
            onEnd = { onEnd() },
        ).also { it.showPage() }
    }

    @Test
    fun thePageCannotBeTurnedBeforeTheRecordingHasEnded() =
        runTest {
            val first = ContentRepository().story(STORY).start
            record(page(first))
            device.length = 50_000
            val session = session()
            pass(1_000)
            session.host.complete(HelpResult.Done)
            pass(20_000)
            assertFalse(session.host.nextUnlocked)
            pass(31_000)
            assertTrue(session.host.nextUnlocked)
        }

    @Test
    fun aPickOnAChoosePageMovesOnOnlyWhenTheRecordingHasEnded() =
        runTest {
            val choice = ContentRepository().story(STORY).pages.first { it.help is HelpSpec.Choose }
            record(page(choice.id))
            device.length = 50_000
            val session = session()
            while (session.state.page.id != choice.id) {
                session.engine.helpDone()
                session.engine.next()
            }
            session.showPage()
            pass(1_000)
            assertTrue(family.readingPage)
            session.host.complete(HelpResult.Chosen(1))
            pass(20_000)
            assertEquals(choice.id, session.state.page.id)
            pass(31_000)
            assertEquals((choice.help as HelpSpec.Choose).options[1].next, session.state.page.id)
        }

    @Test
    fun aBranchingStoryFindsARecordingByPageIdNotByPlace() =
        runTest {
            val story = ContentRepository().story(STORY)
            val choice = story.pages.first { it.help is HelpSpec.Choose }
            val options = (choice.help as HelpSpec.Choose).options
            record(page(options[1].next))
            options.indices.forEach { pick ->
                val engine = StoryEngine(story, null)
                while (engine.state.value.page.id != choice.id) {
                    engine.helpDone()
                    engine.next()
                }
                engine.choose(pick)
                family.sayPage(engine.state.value.page.id, "branch $pick")
            }
            assertEquals(listOf("branch 0"), narrator.said)
            assertEquals(listOf((root / page(options[1].next)).toString()), device.played)
        }

    @Test
    fun aFriendsOwnSoundReplacesTheAppsSoundAndLeavesThePageAlone() {
        val app = FakeSounds()
        val own = OwnSounds(app, keepsakes)
        own.play(Sfx.VOICE_FERN)
        record(KeepsakeStore.soundFile("fern"))
        own.play(Sfx.VOICE_FERN)
        own.play(Sfx.POP)
        assertEquals(listOf(Sfx.VOICE_FERN, Sfx.POP), app.played)
        assertEquals(listOf((root / "sounds/fern.m4a").toString()), effects.played)
        assertTrue(device.played.isEmpty())
    }

    @Test
    fun aPageStopsAtSixtySecondsAndASoundAtTen() =
        runTest {
            listOf(Limits.PAGE_MS to 60_000, Limits.SOUND_MS to 10_000).forEach { (limit, expected) ->
                assertEquals(expected, limit)
                val recorder = TakeRecorder(keepsakes, limit)
                recorder.start()
                device.capture!!.elapsedMs = limit - 1
                assertFalse(recorder.poll())
                device.capture!!.elapsedMs = limit
                assertTrue(recorder.poll())
                recorder.discard()
            }
        }

    @Test
    fun aYesToAnEarlierTextIsAskedAgain() {
        fs.createDirectories(root)
        assertEquals(3, KeepsakeStore.CONSENT_VERSION)
        // 1 was the name only; 2 was either the voices text or the drawings text, never both.
        listOf(1, 2).forEach {
            fs.write(root / "consent.json") { writeUtf8("""{"version":$it,"day":1}""") }
            assertFalse(store.consented())
        }
    }
}
