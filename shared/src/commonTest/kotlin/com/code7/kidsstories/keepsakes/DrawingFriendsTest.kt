package com.code7.kidsstories.keepsakes

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import okio.FileSystem
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a drawing needs to be a friend (task 1980): who may see it, what it sounds like, and what deleting takes. */
class DrawingFriendsTest : PlatformTestBase() {
    private val fs = FileSystem.SYSTEM
    private val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "gh-friend-${Random.nextLong().toULong()}"
    private val own = mutableListOf<String>()
    private val played = mutableListOf<Sfx>()
    private val device =
        object : AudioDevice {
            override val sampleRate = 44_100

            override fun startCapture(
                limitMs: Int,
                workDir: String,
            ): Capture? = null

            override suspend fun encode(
                pcm: ShortArray,
                path: String,
            ) = false

            override fun play(path: String): Int {
                own += path.substringAfter("keepsakes/")
                return 1_000
            }

            override fun stopPlaying() = Unit
        }
    private val sounds =
        object : Sounds {
            override fun play(sfx: Sfx) {
                played += sfx
            }
        }
    private val keepsakes = Keepsakes.at("$dir/keepsakes", "$dir/take", device)
    private val store = keepsakes.store
    private val drawing = KeepsakeStore.drawingFile("a1")
    private val sound = KeepsakeStore.soundFileOfDrawing(drawing)

    @AfterTest
    fun clean() = fs.deleteRecursively(dir, mustExist = false)

    private fun saveBoth() {
        store.save(Keepsake(KeepsakeKind.DRAWING, drawing, "Cat", voice = "pip"), byteArrayOf(1, 2, 3))
        store.save(Keepsake(KeepsakeKind.SOUND, sound, "Sound of Cat"), byteArrayOf(4, 5))
    }

    private fun item() = store.items().first { it.item.file == drawing }.item

    @Test
    fun theOwnSoundIsNamedByTheDrawing() = assertEquals("sounds/a1.m4a", sound)

    @Test
    fun noDrawingWithoutConsentOrAfterItWasTakenBack() {
        saveBoth()
        assertTrue(keepsakes.drawingFriends().isEmpty())
        store.agree(1)
        assertEquals(listOf(drawing), keepsakes.drawingFriends().map { it.file })
        store.turnOff()
        assertTrue(keepsakes.drawingFriends().isEmpty())
        assertTrue(store.items().isEmpty())
    }

    @Test
    fun deletingADrawingDeletesItsSoundToo() {
        store.agree(1)
        saveBoth()
        assertTrue(store.delete(drawing))
        assertTrue(store.items().isEmpty())
        assertFalse(fs.exists(dir / "keepsakes" / sound))
    }

    @Test
    fun deletingOnlyTheSoundKeepsTheDrawing() {
        store.agree(1)
        saveBoth()
        store.delete(sound)
        assertEquals(listOf(drawing), keepsakes.drawingFriends().map { it.file })
    }

    @Test
    fun deleteEverythingTakesDrawingsAndTheirSounds() {
        store.agree(1)
        saveBoth()
        store.deleteAll()
        assertTrue(store.items().isEmpty())
        assertTrue(keepsakes.drawingFriends().isEmpty())
    }

    @Test
    fun itsOwnSoundIsPlayedAndElseTheChosenFriends() {
        store.agree(1)
        saveBoth()
        keepsakes.playDrawing(item(), sounds, soundOn = true)
        assertEquals(listOf(sound), own)
        assertTrue(played.isEmpty())
        store.delete(sound)
        keepsakes.playDrawing(item(), sounds, soundOn = true)
        assertEquals(listOf(Sfx.VOICE_PIP), played)
    }

    @Test
    fun withSoundOffTheRecordingIsNotPlayed() {
        store.agree(1)
        saveBoth()
        keepsakes.playDrawing(item(), sounds, soundOn = false)
        assertTrue(own.isEmpty())
    }

    @Test
    fun aMissingOrBrokenDrawingIsSkipped() {
        store.agree(1)
        saveBoth()
        val saved = item()
        fs.delete(dir / "keepsakes" / drawing)
        assertTrue(keepsakes.drawingFriends().isEmpty())
        assertNull(keepsakes.drawingImage(saved, 100))
    }

    @Test
    fun aVisitorStandsAwayFromTheFriends() {
        assertEquals(1070f, visitSpot(listOf(120f, 500f)))
        assertEquals(110f, visitSpot(listOf(1000f)))
    }
}
