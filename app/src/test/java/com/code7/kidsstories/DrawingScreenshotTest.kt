package com.code7.kidsstories

import android.graphics.BitmapFactory
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.end.FriendsBook
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.keepsakes.AudioDevice
import com.code7.kidsstories.keepsakes.Capture
import com.code7.kidsstories.keepsakes.DrawingCamera
import com.code7.kidsstories.keepsakes.KeepsakeStore
import com.code7.kidsstories.keepsakes.Keepsakes
import com.code7.kidsstories.keepsakes.MicAccess
import com.code7.kidsstories.keepsakes.Picture
import com.code7.kidsstories.keepsakes.Shutter
import com.code7.kidsstories.keepsakes.VoicesScreen
import com.code7.kidsstories.nav.VoicesPage
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * "Take a picture of a drawing" (task 1979) with a camera that sees an invented drawing: goldens at tablet and
 * small-phone size, the camera going off, no photo left in any file, and no child screen with a camera button.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class DrawingScreenshotTest {
    @get:Rule(order = 0)
    val folder = TemporaryFolder()

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private var page by mutableStateOf(VoicesPage.DRAWING)
    private var home = 0
    private var back = 0
    private val played = mutableListOf<Sfx>()
    private val repository = ContentRepository()
    private val kit: Kit = runBlocking { repository.kit() }
    private val friends = kit.friends.filterValues { "public" in it.packs }

    private object NoAudio : AudioDevice {
        override val sampleRate = 44_100

        override fun startCapture(
            limitMs: Int,
            workDir: String,
        ): Capture? = null

        override suspend fun encode(
            pcm: ShortArray,
            path: String,
        ) = false

        override fun play(path: String) = 0

        override fun stopPlaying() = Unit
    }

    private object NoMic : MicAccess {
        override fun granted() = false

        override fun request(done: (Boolean) -> Unit) = error("the microphone is never asked for here")

        override fun openSettings() = Unit
    }

    /** Sees `cat.jpg`. [on] is true while its live picture is on screen. */
    private class FakeCamera(
        var allowed: Boolean,
        private val answer: Boolean = true,
    ) : DrawingCamera {
        var asked = 0
        var on = false
        var opened = 0
        private val photo = BitmapFactory.decodeFile("../tests/fixtures/drawings/cat.jpg")

        override fun granted() = allowed

        override fun request(done: (Boolean) -> Unit) {
            asked++
            allowed = answer
            done(answer)
        }

        override fun openSettings() = Unit

        @Composable
        override fun Live(
            modifier: Modifier,
            onReady: (Shutter?) -> Unit,
        ) {
            DisposableEffect(Unit) {
                on = true
                opened++
                onReady(
                    Shutter { done ->
                        val pixels = IntArray(photo.width * photo.height)
                        photo.getPixels(pixels, 0, photo.width, 0, 0, photo.width, photo.height)
                        done(Picture(photo.width, photo.height, pixels))
                    },
                )
                onDispose { on = false }
            }
            Image(photo.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop)
        }
    }

    private val root by lazy { folder.root.resolve("keepsakes") }
    private val keepsakes by lazy {
        Keepsakes.at(root.path, folder.root.resolve("take").path, NoAudio) { 20_815 }
    }
    private val store: KeepsakeStore get() = keepsakes.store

    private val owner =
        object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }

    private val sounds =
        object : Sounds {
            override fun play(sfx: Sfx) {
                played += sfx
            }
        }

    private fun show(camera: FakeCamera) {
        store.agree(20_815)
        owner.registry.currentState = Lifecycle.State.RESUMED
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                VoicesScreen(keepsakes, page, { _, _ -> }, { back++ }, {}, { home++ }, sounds, NoMic, friends, camera)
            }
        }
    }

    private fun tap(tag: String) {
        rule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
    }

    private fun waitFor(tag: String) =
        rule.waitUntil(20_000) { rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun golden(name: String) = rule.onRoot().captureRoboImage("src/test/screenshots/drawings_$name.png")

    private fun phone() = RuntimeEnvironment.setQualifiers("w640dp-h360dp-land-mdpi")

    /** Every file the app could have written, by its path. */
    private fun files(): Set<String> {
        val app = RuntimeEnvironment.getApplication()
        val places = listOfNotNull(folder.root, app.filesDir, app.cacheDir, app.noBackupFilesDir, app.externalCacheDir)
        return places.flatMap { place -> place.walk().filter(File::isFile).map { it.relativeTo(place).path } }.toSet()
    }

    private fun toCutOut(camera: FakeCamera) {
        show(camera)
        tap("take-picture")
        tap("shutter")
        waitFor("keep-it")
    }

    private fun flow(suffix: String) {
        val camera = FakeCamera(allowed = true)
        val before = files() + "keepsakes/consent.json"
        show(camera)
        golden("ready_$suffix")
        assertEquals("the camera is off before the press", 0, camera.opened)
        tap("take-picture")
        assertTrue(camera.on)
        rule.onNodeWithTag("camera-bar").assertExists()
        golden("camera_$suffix")
        tap("shutter")
        waitFor("keep-it")
        assertTrue("the camera is off after the picture", !camera.on)
        golden("cut_out_$suffix")

        tap("eraser")
        rule.onNodeWithTag("cut-out").performTouchInput {
            down(percentOffset(0.62f, 0.8f))
            moveTo(percentOffset(0.75f, 0.35f))
            up()
        }
        rule.waitForIdle()
        golden("eraser_$suffix")
        tap("undo")
        tap("eraser-done")
        tap("keep-it")
        rule.onNodeWithTag("drawing-label").performTextInput("The orange cat")
        tap("sound-fern")
        assertEquals(listOf(Sfx.VOICE_FERN), played)
        golden("name_$suffix")
        assertEquals("nothing is written before Save", before, files())
        tap("save")
        rule.waitUntil(20_000) { back == 1 }
        val stored = store.items().single().item
        assertEquals("The orange cat" to "fern", stored.label to stored.voice)
        val written = before + "keepsakes/index.json" + "keepsakes/${stored.file}"
        assertEquals("only the cut-out is written", written, files())

        page = VoicesPage.STORED
        rule.waitForIdle()
        golden("stored_$suffix")
        tap("view-${stored.file}")
        rule.onNodeWithTag("drawing-view").assertExists()
        golden("view_$suffix")
        rule.onNodeWithContentDescription("Back").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        tap("delete-${stored.file}")
        golden("delete_$suffix")
        tap("confirm-yes")
        assertEquals(before + "keepsakes/index.json", files())
        assertTrue(store.items().isEmpty())
    }

    @Test
    fun theFlowOnATablet() = flow("tablet")

    @Test
    fun theFlowOnAPhone() {
        phone()
        flow("phone")
    }

    @Test
    fun aBrokenDrawingIsMarkedAndCanOnlyBeDeleted() {
        root.resolve("drawings").mkdirs()
        root.resolve("drawings/b2.png").writeText("broken")
        val item = """{"kind":"DRAWING","file":"drawings/b2.png","label":"A fish","day":20814,"bytes":9000}"""
        root.resolve("index.json").writeText("""{"items":[$item]}""")
        page = VoicesPage.STORED
        show(FakeCamera(allowed = true))
        rule.onNodeWithText("The file is missing or damaged").assertExists()
        rule.onNodeWithTag("view-drawings/b2.png").assertDoesNotExist()
        tap("delete-drawings/b2.png")
        tap("confirm-yes")
        assertTrue(store.items().isEmpty())
    }

    private fun refused(suffix: String) {
        val camera = FakeCamera(allowed = false, answer = false)
        show(camera)
        assertEquals("not asked before the press", 0, camera.asked)
        tap("take-picture")
        golden("camera_off_$suffix")
        assertEquals(1, camera.asked)
        assertEquals(0, camera.opened)
        assertTrue(store.consent().cameraRefused && !store.consent().micRefused)
        // Asked only once: the next press goes to the same page.
        tap("open-settings")
        tap("take-picture")
        assertEquals(1, camera.asked)
        tap("camera-not-now")
        assertEquals(1, back)
    }

    @Test
    fun aRefusedCameraOnATablet() = refused("tablet")

    @Test
    fun aRefusedCameraOnAPhone() {
        phone()
        refused("phone")
    }

    @Test
    fun anAllowedCameraOpensAtTheFirstPress() {
        val camera = FakeCamera(allowed = false)
        show(camera)
        tap("take-picture")
        assertEquals(1, camera.asked)
        assertTrue(camera.on)
    }

    private fun leave(event: Lifecycle.Event) {
        rule.runOnUiThread { owner.registry.handleLifecycleEvent(event) }
        rule.waitForIdle()
    }

    @Test
    fun leavingTheAppTurnsTheCameraOffAndClosesTheGrownUpArea() {
        val camera = FakeCamera(allowed = true)
        show(camera)
        val before = files()
        tap("take-picture")
        leave(Lifecycle.Event.ON_PAUSE)
        assertTrue(!camera.on)
        assertEquals(1, home)
        assertEquals(before, files())
    }

    @Test
    fun leavingWithACutOutHidesItAndThenDropsIt() {
        toCutOut(FakeCamera(allowed = true))
        val before = files()
        leave(Lifecycle.Event.ON_PAUSE)
        rule.onNodeWithTag("drawing-covered").assertExists()
        rule.onNodeWithTag("cut-out").assertDoesNotExist()
        leave(Lifecycle.Event.ON_RESUME)
        rule.onNodeWithTag("cut-out").assertExists()
        leave(Lifecycle.Event.ON_PAUSE)
        leave(Lifecycle.Event.ON_STOP)
        assertEquals(1, home)
        assertEquals(before, files())
        assertTrue(store.items().isEmpty())
    }

    @Test
    fun backWithTheCameraOnClosesTheGrownUpArea() {
        val camera = FakeCamera(allowed = true)
        show(camera)
        tap("take-picture")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertTrue(!camera.on)
        assertEquals(1 to 0, home to back)
    }

    @Test
    fun takeAgainForgetsTheFirstPicture() {
        val camera = FakeCamera(allowed = true)
        toCutOut(camera)
        tap("again")
        assertTrue(camera.on)
        assertEquals(2, camera.opened)
        rule.onNodeWithTag("cut-out").assertDoesNotExist()
        assertTrue(store.items().isEmpty())
    }

    @Test
    @Config(sdk = [30])
    fun theSystemKeepsNoPictureOfTheScreen() {
        fun secure() = rule.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE
        show(FakeCamera(allowed = true))
        rule.waitForIdle()
        assertNotEquals(0, secure())
    }

    private fun assertNoCameraButton() {
        rule.waitForIdle()
        listOf("take-picture", "shutter", "hub-drawing").forEach { rule.onNodeWithTag(it).assertDoesNotExist() }
    }

    @Test
    fun homeHasNoCameraButton() {
        val stories = runBlocking { repository.storyIds().map { repository.story(it) } }
        rule.setContent {
            HomeScreen(kit, stories.first(), stories.drop(1), "Zoe", NoSounds, {}, {}, {}, animate = false)
        }
        assertNoCameraButton()
    }

    @Test
    fun theEndScreenHasNoCameraButton() {
        val story = runBlocking { repository.story("pips-big-paddle") }
        val paths = allPaths(story)
        rule.setContent { EndScreen(story, paths.first(), setOf(paths.first()), paths, {}, {}, animate = false) }
        assertNoCameraButton()
    }

    @Test
    fun theFriendsBookHasNoCameraButton() {
        rule.setContent { FriendsBook(kit, friends.keys, NoSounds, {}) }
        assertNoCameraButton()
    }
}
