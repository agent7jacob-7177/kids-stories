package com.code7.kidsstories

import android.graphics.BitmapFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.end.FriendsBook
import com.code7.kidsstories.keepsakes.AudioDevice
import com.code7.kidsstories.keepsakes.Capture
import com.code7.kidsstories.keepsakes.DrawingStudio
import com.code7.kidsstories.keepsakes.Keepsake
import com.code7.kidsstories.keepsakes.KeepsakeKind
import com.code7.kidsstories.keepsakes.KeepsakeStore
import com.code7.kidsstories.keepsakes.Keepsakes
import com.code7.kidsstories.keepsakes.MicAccess
import com.code7.kidsstories.keepsakes.Picture
import com.code7.kidsstories.keepsakes.VoicesScreen
import com.code7.kidsstories.keepsakes.rememberVisitor
import com.code7.kidsstories.narration.TimerNarrator
import com.code7.kidsstories.nav.VoicesPage
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHONE = "w640dp-h360dp-land-xhdpi"

/**
 * A saved drawing as a friend (task 1980): goldens of the book, its page and a story scene it visits, on tablet and
 * phone; tap and hold; and no child screen with a camera or record button. The drawing is an invented one.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class DrawingFriendScreenshotTest {
    @get:Rule(order = 0)
    val folder = TemporaryFolder()

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val repository = ContentRepository()
    private val kit: Kit = runBlocking { repository.kit() }
    private val played = mutableListOf<Sfx>()
    private val sounds =
        object : Sounds {
            override fun play(sfx: Sfx) {
                played += sfx
            }
        }

    private object FakeAudio : AudioDevice {
        override val sampleRate = 44_100

        override fun startCapture(
            limitMs: Int,
            workDir: String,
        ): Capture? = null

        override suspend fun encode(
            pcm: ShortArray,
            path: String,
        ) = false

        val heard = mutableListOf<String>()

        override fun play(path: String): Int {
            heard += "play"
            return 1_000
        }

        override fun stopPlaying() {
            heard += "stop"
        }
    }

    private object NoMic : MicAccess {
        override fun granted() = false

        override fun request(done: (Boolean) -> Unit) = error("the microphone is never asked for here")

        override fun openSettings() = Unit
    }

    private val keepsakes by lazy {
        Keepsakes.at(folder.root.resolve("keepsakes").path, folder.root.resolve("take").path, FakeAudio) { 20_815 }
    }
    private var file = ""

    private fun saveCat() {
        val photo = BitmapFactory.decodeFile("../tests/fixtures/drawings/cat.jpg")
        val pixels = IntArray(photo.width * photo.height)
        photo.getPixels(pixels, 0, photo.width, 0, 0, photo.width, photo.height)
        keepsakes.store.agree(20_815)
        // The same way as the app: cut out, then saved under a name with a friend's sound.
        val studio = DrawingStudio(keepsakes)
        studio.openCamera()
        runBlocking {
            studio.taken(Picture(photo.width, photo.height, pixels))
            check(studio.accept())
            check(studio.save("The orange cat", "pip"))
        }
        file = studio.savedFile!!
    }

    private fun book() {
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                FriendsBook(kit, setOf("pip"), sounds, onBack = {}, keepsakes = keepsakes)
            }
        }
    }

    private fun golden(name: String) = rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")

    private fun noGrownUpButtons() {
        listOf("record", "record-own", "shutter", "hub-drawing").forEach { rule.onNodeWithTag(it).assertDoesNotExist() }
    }

    @Test
    fun savedDrawingIsInTheBookAndCanBePetted() {
        saveCat()
        book()
        golden("drawing_friend_book_tablet")
        noGrownUpButtons()
        tapCell()
        golden("drawing_friend_page_tablet")
        noGrownUpButtons()
        played.clear()
        petAndTap()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun onAPhoneToo() {
        saveCat()
        book()
        golden("drawing_friend_book_phone")
        tapCell()
        golden("drawing_friend_page_phone")
        noGrownUpButtons()
    }

    private fun tapCell() {
        // The cell answers a touch, as the others in the book do.
        rule.onNodeWithTag("drawing-cell-$file").performTouchInput { click() }
        rule.waitForIdle()
    }

    private fun petAndTap() {
        val friend = rule.onNodeWithContentDescription("The orange cat")
        friend.performSemanticsAction(SemanticsActions.OnLongClick)
        rule.waitForIdle()
        assertEquals(listOf(Sfx.PURR), played)
        friend.performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(listOf(Sfx.PURR, Sfx.VOICE_PIP), played)
    }

    @Test
    fun withoutConsentTheBookShowsNoDrawing() {
        saveCat()
        keepsakes.store.turnOff()
        book()
        rule.onNodeWithTag("drawing-cell-$file").assertDoesNotExist()
    }

    private var opened: Pair<VoicesPage, String?>? = null

    private fun stored() {
        rule.setContent {
            VoicesScreen(
                keepsakes,
                VoicesPage.STORED,
                { page, item -> opened = page to item },
                {},
                {},
                {},
                sounds,
                NoMic,
            )
        }
        rule.onNodeWithTag("view-$file").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
    }

    @Test
    fun aGrownUpCanRecordItsSoundFromTheList() {
        saveCat()
        stored()
        rule.onNodeWithTag("record-own").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(VoicesPage.DRAWING_SOUND to file, opened)
    }

    @Test
    fun noRecordingFromTheListWithoutConsent() {
        saveCat()
        // A yes to an earlier text: the list still shows what is stored.
        folder.root.resolve("keepsakes/consent.json").writeText("""{"version":2,"day":1}""")
        stored()
        rule.onNodeWithTag("record-own").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = PHONE)
    fun theScreenForItsSound() {
        saveCat()
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                VoicesScreen(keepsakes, VoicesPage.DRAWING_SOUND, { _, _ -> }, {}, {}, {}, sounds, NoMic, item = file)
            }
        }
        rule.onNodeWithTag("record").assertExists()
        golden("drawing_friend_sound_phone")
    }

    @Test
    fun aMovingFriendRestsBetweenMoves() {
        saveCat()
        rule.mainClock.autoAdvance = false
        rule.setContent { FriendsBook(kit, emptySet(), sounds, onBack = {}, keepsakes = keepsakes) }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithTag("drawing-cell-$file").performTouchInput { click() }
        // Opens the page, then lets it move and rest a few times; a held press shows hearts, which go again.
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithContentDescription("The orange cat").performSemanticsAction(SemanticsActions.OnLongClick)
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("drawing-hearts", useUnmergedTree = true).assertExists()
        rule.mainClock.advanceTimeBy(15_000)
        rule.onNodeWithTag("drawing-hearts", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun openingItsPageDoesNotCutOffItsOwnSound() {
        saveCat()
        val own = folder.root.resolve("own.m4a").apply { writeText("sound") }
        val sound = KeepsakeStore.soundFileOfDrawing(file)
        keepsakes.store.save(Keepsake(KeepsakeKind.SOUND, sound, "Sound"), own.readBytes())
        book()
        FakeAudio.heard.clear()
        tapCell()
        rule.onNodeWithTag("drawing-page").assertExists()
        assertEquals("play", FakeAudio.heard.last())
        rule.onNodeWithTag("drawing-back").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("stop", FakeAudio.heard.last())
    }

    private fun scene() {
        val story: Story = runBlocking { repository.story("goodnight-bo") }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = story.pages[1].id),
                    kit = kit,
                    narrator = TimerNarrator(),
                    sounds = sounds,
                    progress = InMemoryProgressStore(),
                    childName = "friend",
                    onEnd = {},
                    visitor = rememberVisitor(keepsakes),
                )
            }
        }
        rule.mainClock.advanceTimeBy(2_000)
        rule.waitForIdle()
        rule.onNodeWithTag("visitor", useUnmergedTree = true).assertExists()
        noGrownUpButtons()
    }

    @Test
    fun itVisitsAStoryScene() {
        saveCat()
        scene()
        golden("drawing_friend_scene_tablet")
    }

    @Test
    @Config(qualifiers = PHONE)
    fun itVisitsAStorySceneOnAPhone() {
        saveCat()
        scene()
        golden("drawing_friend_scene_phone")
    }
}
