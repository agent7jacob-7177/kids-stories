package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.keepsakes.AudioDevice
import com.code7.kidsstories.keepsakes.Capture
import com.code7.kidsstories.keepsakes.KeepsakeKind
import com.code7.kidsstories.keepsakes.KeepsakeStore
import com.code7.kidsstories.keepsakes.Keepsakes
import com.code7.kidsstories.keepsakes.MicAccess
import com.code7.kidsstories.keepsakes.VoicesScreen
import com.code7.kidsstories.keepsakes.WhoReads
import com.code7.kidsstories.narration.TimerNarrator
import com.code7.kidsstories.nav.VoicesPage
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.settings.AppSettings
import com.code7.kidsstories.settings.SettingsScreen
import com.code7.kidsstories.sound.NoSounds
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * "Voices and drawings" (task 1977): goldens at tablet and small-phone size, the stop when the app leaves, and that no
 * child screen can record.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class KeepsakeScreenshotTest {
    @get:Rule(order = 0)
    val folder = TemporaryFolder()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private var stops = 0
    private var silences = 0
    private var home = 0
    private var closed = 0
    private val played = mutableListOf<String>()

    private val device =
        object : AudioDevice {
            override val sampleRate = 44_100

            override fun startCapture(
                limitMs: Int,
                workDir: String,
            ) = object : Capture {
                override val elapsedMs = 2_000
                override val level = 0.15f
                override val active = true

                override fun stop(): ShortArray {
                    stops++
                    return ShortArray(44_100) { if (it % 100 < 50) 8_000 else -8_000 }
                }
            }

            override suspend fun encode(
                pcm: ShortArray,
                path: String,
            ) = true

            override fun play(path: String): Int {
                played += path
                return 1_000
            }

            override fun stopPlaying() {
                silences++
            }
        }

    private class Mic(
        var allowed: Boolean,
    ) : MicAccess {
        var asked = 0

        override fun granted() = allowed

        override fun request(done: (Boolean) -> Unit) {
            asked++
            done(false)
        }

        override fun openSettings() = Unit
    }

    private val root by lazy { folder.root.resolve("keepsakes") }
    private val keepsakes by lazy {
        Keepsakes.at(root.path, folder.root.resolve("take").path, device) { 20_815 }
    }
    private val store: KeepsakeStore get() = keepsakes.store

    private val owner =
        object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }

    private fun show(
        page: VoicesPage,
        mic: Mic = Mic(true),
        item: String? = null,
    ) {
        owner.registry.currentState = Lifecycle.State.RESUMED
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                VoicesScreen(
                    keepsakes,
                    page,
                    { _, _ -> },
                    {},
                    { closed++ },
                    { home++ },
                    NoSounds,
                    mic,
                    item = item,
                    stories = stories,
                    friends = kit.friends,
                )
            }
        }
    }

    private fun consent() = store.agree(20_815)

    private fun stored() {
        consent()
        root.resolve("name.m4a").writeText("x".repeat(40_000))
        val line = """"kind":"NAME","file":"name.m4a","label":"The name","day":20815"""
        root.resolve("index.json").writeText("""{"items":[{$line,"bytes":40000,"seconds":3}]}""")
    }

    private fun tap(tag: String) {
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    private fun golden(name: String) = rule.onRoot().captureRoboImage("src/test/screenshots/keepsakes_$name.png")

    private fun phone() = RuntimeEnvironment.setQualifiers("w640dp-h360dp-land-mdpi")

    private fun consentPage(suffix: String) {
        show(VoicesPage.HUB)
        golden("consent_$suffix")
        tap("consent-no")
        assertEquals(1, closed)
        assertTrue(!store.consented())
        tap("consent-yes")
        assertTrue(store.consented())
        golden("hub_$suffix")
    }

    @Test
    fun consentAndHubOnATablet() = consentPage("tablet")

    @Test
    fun consentAndHubOnAPhone() {
        phone()
        consentPage("phone")
    }

    private fun recording(suffix: String) {
        consent()
        show(VoicesPage.NAME)
        golden("ready_$suffix")
        // The recording screen polls the microphone for ever, so the clock is moved by hand from here.
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("record").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        golden("recording_$suffix")
        rule.onNodeWithTag("recording-bar").assertExists()
        golden("recording_$suffix")
        rule.onNodeWithTag("stop").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        rule.onNodeWithTag("save").assertExists()
        golden("review_$suffix")
    }

    @Test
    fun recordingOnATablet() = recording("tablet")

    @Test
    fun recordingOnAPhone() {
        phone()
        recording("phone")
    }

    private fun list(suffix: String) {
        stored()
        show(VoicesPage.STORED)
        golden("stored_$suffix")
        tap("delete-name.m4a")
        golden("delete_one_$suffix")
        tap("keep")
        tap("delete-all")
        golden("delete_all_$suffix")
        tap("keep")
        tap("turn-off")
        golden("turn_off_$suffix")
        tap("confirm-yes")
        assertEquals(1, closed)
        assertTrue(!store.consented() && store.items().isEmpty())
        golden("nothing_$suffix")
    }

    @Test
    fun theListOnATablet() = list("tablet")

    @Test
    fun theListOnAPhone() {
        phone()
        list("phone")
    }

    private fun refused(suffix: String) {
        consent()
        val mic = Mic(false)
        show(VoicesPage.NAME, mic)
        tap("record")
        golden("mic_off_$suffix")
        assertEquals(1, mic.asked)
        assertTrue(store.consent().micRefused)
    }

    @Test
    fun aRefusedMicrophoneOnATablet() = refused("tablet")

    @Test
    fun aRefusedMicrophoneOnAPhone() {
        phone()
        refused("phone")
    }

    @Test
    fun leavingTheAppStopsTheMicrophoneAndClosesTheGrownUpArea() {
        consent()
        rule.mainClock.autoAdvance = false
        show(VoicesPage.NAME)
        rule.onNodeWithTag("record").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        rule.runOnUiThread { owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        assertEquals(1, stops)
        assertEquals(1, home)
        rule.onNodeWithTag("record").assertExists()
        assertTrue(store.items().isEmpty())
    }

    private val repository = ContentRepository()
    private val kit = runBlocking { repository.kit() }
    private val stories = runBlocking { repository.storyIds().map { repository.story(it) } }

    private fun assertNoRecordButton() {
        rule.waitForIdle()
        rule.onNodeWithTag("record").assertDoesNotExist()
    }

    @Test
    fun homeHasNoRecordButton() {
        rule.setContent {
            HomeScreen(kit, stories.first(), stories.drop(1), "Zoe", NoSounds, {}, {}, {}, animate = false)
        }
        assertNoRecordButton()
    }

    @Test
    fun theEndScreenHasNoRecordButton() {
        val story = stories.first { it.id == "pips-big-paddle" }
        val paths = allPaths(story)
        rule.setContent {
            EndScreen(story, paths.first(), setOf(paths.first()), paths, {}, {}, animate = false)
        }
        assertNoRecordButton()
    }

    private fun storedVoices() {
        consent()
        val lines = mutableListOf<String>()

        fun add(
            kind: String,
            file: String,
            label: String,
            bytes: Int,
        ) {
            root.resolve(file).apply { parentFile!!.mkdirs() }.writeText("x".repeat(bytes))
            val line = """"kind":"$kind","file":"$file","label":"$label","day":20815"""
            lines += """{$line,"bytes":$bytes,"seconds":4}"""
        }
        add("NAME", "name.m4a", "The name", 40_000)
        val story = stories.first { it.id == "pips-big-paddle" }
        story.pages.take(3).forEachIndexed { i, page ->
            val label = "${story.title}, page ${i + 1}"
            add("PAGE", KeepsakeStore.pageFile(story.id, page.id), label, 90_000)
        }
        add("SOUND", KeepsakeStore.soundFile("fern"), "Fern’s own sound", 50_000)
        root.resolve("index.json").writeText("""{"items":[${lines.joinToString(",")}]}""")
    }

    private fun voices(suffix: String) {
        storedVoices()
        show(VoicesPage.STORIES)
        golden("stories_$suffix")
    }

    @Test
    fun theStoriesOnATablet() = voices("tablet")

    @Test
    fun theStoriesOnAPhone() {
        phone()
        voices("phone")
    }

    private fun friendSounds(suffix: String) {
        storedVoices()
        show(VoicesPage.SOUNDS)
        golden("sounds_$suffix")
    }

    @Test
    fun theSoundsOnATablet() = friendSounds("tablet")

    @Test
    fun theSoundsOnAPhone() {
        phone()
        friendSounds("phone")
    }

    private fun oneSound(suffix: String) {
        consent()
        show(VoicesPage.SOUND, item = "fern")
        golden("sound_ready_$suffix")
    }

    @Test
    fun oneSoundOnATablet() = oneSound("tablet")

    @Test
    fun oneSoundOnAPhone() {
        phone()
        oneSound("phone")
    }

    private fun storyList(suffix: String) {
        storedVoices()
        show(VoicesPage.STORED)
        golden("stored_story_$suffix")
        val folder = KeepsakeStore.storyFolder("pips-big-paddle")
        rule.onNodeWithTag("delete-$folder").performScrollTo()
        tap("delete-$folder")
        golden("delete_story_$suffix")
        tap("confirm-yes")
        assertTrue(store.items().none { it.item.kind == KeepsakeKind.PAGE })
        assertEquals(2, store.items().size)
    }

    @Test
    fun aStorysPagesInTheListOnATablet() = storyList("tablet")

    @Test
    fun aStorysPagesInTheListOnAPhone() {
        phone()
        storyList("phone")
    }

    private fun onePage(suffix: String) {
        consent()
        show(VoicesPage.PAGES, item = "pips-big-paddle")
        golden("page_ready_$suffix")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("record").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        golden("page_recording_$suffix")
        rule.onNodeWithTag("stop").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        rule.onNodeWithTag("save").assertExists()
        golden("page_review_$suffix")
    }

    @Test
    fun aPageOnATablet() = onePage("tablet")

    @Test
    fun aPageOnAPhone() {
        phone()
        onePage("phone")
    }

    @Test
    fun leavingTheAppWhileRecordingAPageStopsTheMicrophone() {
        consent()
        rule.mainClock.autoAdvance = false
        show(VoicesPage.PAGES, item = "pips-big-paddle")
        rule.onNodeWithTag("record").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        rule.runOnUiThread { owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        assertEquals(1, stops)
        assertEquals(1, home)
        assertTrue(store.items().isEmpty())
    }

    private fun whoReads(suffix: String) {
        var family: Boolean? = null
        rule.setContent { WhoReads(NoSounds, { family = it }, {}) }
        golden("who_reads_$suffix")
        assertNoRecordButton()
        tap("reads-family")
        assertEquals(true, family)
        tap("reads-narrator")
        assertEquals(false, family)
    }

    @Test
    fun whoReadsOnATablet() = whoReads("tablet")

    @Test
    fun whoReadsOnAPhone() {
        phone()
        whoReads("phone")
    }

    @Test
    fun theStoryPlayerHasNoRecordButton() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            StoryScreen(
                story = stories.first { it.id == "pips-big-paddle" },
                kit = kit,
                narrator = TimerNarrator(),
                sounds = NoSounds,
                progress = InMemoryProgressStore(),
                childName = "Zoe",
                onEnd = {},
            )
        }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("record").assertDoesNotExist()
    }

    /** The app on its home screen, with three pages of "Pip and the Big Pond" and no name recorded. */
    private fun openAppWithVoices() {
        storedVoices()
        store.delete(KeepsakeStore.NAME_FILE)
        owner.registry.currentState = Lifecycle.State.RESUMED
        val container =
            AppContainer(
                settings = AppSettings(soundOn = true),
                progress = InMemoryProgressStore().also { read -> stories.forEach { markRead(read, it) } },
                keepsakes = keepsakes,
                narratorFactory = { TimerNarrator() },
                soundsFactory = { NoSounds },
            )
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { App(container) }
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("grown-up-gate").fetchSemanticsNodes().isNotEmpty() }
        rule.mainClock.autoAdvance = false
    }

    // Every story that is not today's gift stands on the shelf once it has been read.
    private fun markRead(
        progress: InMemoryProgressStore,
        story: Story,
    ) = runBlocking { progress.addPathFound(story.id, allPaths(story).first()) }

    private fun openStory(id: String) {
        val onShelf = rule.onAllNodesWithTag("book-$id").fetchSemanticsNodes().isNotEmpty()
        rule.onNodeWithTag(if (onShelf) "book-$id" else "gift").performSemanticsAction(SemanticsActions.OnClick)
        rule.mainClock.advanceTimeBy(3_000)
        rule.onNodeWithTag("grown-up-gate").assertDoesNotExist()
    }

    private fun pick(tag: String) {
        rule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(300)
    }

    private val firstPage: String
        get() {
            val file = KeepsakeStore.pageFile("pips-big-paddle", stories.first { it.id == "pips-big-paddle" }.start)
            return root.resolve(file).path
        }

    @Test
    fun aStoryWithARecordingAsksWhoReadsAndTheFamilyVoiceStopsWhenTheAppLeaves() {
        openAppWithVoices()
        openStory("pips-big-paddle")
        assertEquals(emptyList<String>(), played)
        pick("reads-family")
        rule.onNodeWithTag("reads-family").assertDoesNotExist()
        assertEquals(listOf(firstPage), played)
        val before = silences
        rule.runOnUiThread { owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE) }
        assertTrue("the recording went on behind another app", silences > before)
    }

    @Test
    fun theNarratorReadsWhenTheChildPicksTheNarrator() {
        openAppWithVoices()
        openStory("pips-big-paddle")
        pick("reads-narrator")
        rule.onNodeWithTag("reads-narrator").assertDoesNotExist()
        assertEquals(emptyList<String>(), played)
    }

    @Test
    fun aStoryWithoutARecordingDoesNotAsk() {
        openAppWithVoices()
        openStory("goodnight-bo")
        rule.onNodeWithTag("grown-up-gate").assertDoesNotExist()
        rule.onNodeWithTag("reads-family").assertDoesNotExist()
    }

    private fun openApp(soundOn: Boolean) {
        stored()
        val container =
            AppContainer(
                settings = AppSettings(soundOn = soundOn),
                keepsakes = keepsakes,
                soundsFactory = { NoSounds },
            )
        rule.setContent { App(container) }
        rule.waitUntil(5_000) { rule.onAllNodesWithTag("grown-up-gate").fetchSemanticsNodes().isNotEmpty() }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    @Test
    fun theNamePlaysWhenTheHomeScreenOpens() {
        openApp(soundOn = true)
        assertEquals(listOf(root.resolve("name.m4a").path), played)
    }

    @Test
    fun theNameIsSilentWithSoundOff() {
        openApp(soundOn = false)
        assertEquals(emptyList<String>(), played)
    }

    @Test
    fun theSettingsShowTheWayIn() {
        rule.setContent { SettingsScreen(AppSettings(), onBack = {}, onVoices = { closed++ }) }
        golden("settings_tablet")
        tap("voices-button")
        assertEquals(1, closed)
    }
}
