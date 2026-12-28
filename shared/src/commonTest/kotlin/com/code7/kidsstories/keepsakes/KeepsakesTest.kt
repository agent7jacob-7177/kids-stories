package com.code7.kidsstories.keepsakes

import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val RATE = 44_100

internal fun tone(
    seconds: Double,
    amplitude: Double,
): ShortArray =
    ShortArray((RATE * seconds).toInt()) {
        (amplitude * 32_767 * sin(2 * PI * 220 * it / RATE)).toInt().toShort()
    }

internal class FakeCapture(
    private val samples: ShortArray,
) : Capture {
    override var elapsedMs = 0
    override var level = 0.2f
    override var active = true
    var stops = 0

    override fun stop(): ShortArray {
        active = false
        stops++
        return samples
    }
}

internal class FakeDevice(
    var samples: ShortArray = tone(1.0, 0.3),
) : AudioDevice {
    override val sampleRate = RATE
    val played = mutableListOf<String>()

    /** What [play] says the file lasts; 0 is a file that cannot be played. */
    var length = 1_000
    var silences = 0
    var capture: FakeCapture? = null
    var onEncode: () -> Unit = {}

    override fun startCapture(
        limitMs: Int,
        workDir: String,
    ): Capture = FakeCapture(samples).also { capture = it }

    override suspend fun encode(
        pcm: ShortArray,
        path: String,
    ): Boolean {
        FileSystem.SYSTEM.write(path.toPath()) { write(encodeWav(pcm, RATE)) }
        onEncode()
        return true
    }

    override fun play(path: String): Int {
        played += path
        return length
    }

    override fun stopPlaying() {
        silences++
    }
}

class KeepsakesTest {
    private val fs = FileSystem.SYSTEM
    private val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "gh-keep-${Random.nextLong().toULong()}"
    private val root = dir / "keepsakes"
    private val take = dir / "take"
    private var excluded = 0
    private val store = KeepsakeStore(root, fs) { excluded++ }
    private val device = FakeDevice()

    private fun keepsakes() = Keepsakes(store, device, take.toString(), { 20_000 }, fs)

    @AfterTest
    fun clean() = fs.deleteRecursively(dir, mustExist = false)

    private fun source(text: String): Path {
        fs.createDirectories(dir)
        return (dir / "source").also { fs.write(it) { writeUtf8(text) } }
    }

    private fun item(file: String) = Keepsake(KeepsakeKind.NAME, file, "The name", day = 20_000, seconds = 1)

    @Test
    fun saveReplaceAndDeleteOne() {
        assertTrue(store.save(item(KeepsakeStore.NAME_FILE), source("one")))
        assertTrue(store.save(item("sounds/fern.m4a"), source("frog")))
        assertTrue(store.save(item(KeepsakeStore.NAME_FILE), source("longer")))
        assertEquals(2, store.items().size)
        assertEquals("longer", fs.read(store.playable(KeepsakeStore.NAME_FILE)!!) { readUtf8() })
        assertEquals(3, excluded)
        assertTrue(store.delete(KeepsakeStore.NAME_FILE))
        assertNull(store.playable(KeepsakeStore.NAME_FILE))
        assertEquals(listOf("sounds/fern.m4a"), store.items().map { it.item.file })
        assertFalse(fs.exists(root / KeepsakeStore.NAME_FILE))
    }

    @Test
    fun deleteAllKeepsConsentAndTurnOffDoesNot() {
        assertFalse(store.consented())
        store.agree(20_000)
        store.save(item(KeepsakeStore.NAME_FILE), source("one"))
        store.save(item("voices/pip/p1.m4a"), source("page"))
        assertTrue(store.deleteAll())
        assertTrue(store.items().isEmpty())
        assertTrue(store.consented())
        store.save(item(KeepsakeStore.NAME_FILE), source("one"))
        assertTrue(store.turnOff())
        assertFalse(store.consented())
        assertFalse(fs.exists(root))
    }

    @Test
    fun aChangedConsentTextAsksAgain() {
        fs.createDirectories(root)
        fs.write(root / "consent.json") { writeUtf8("""{"version":${KeepsakeStore.CONSENT_VERSION - 1},"day":1}""") }
        assertFalse(store.consented())
        store.agree(20_000)
        assertTrue(store.consented())
    }

    @Test
    fun brokenAndMissingFilesAreMarkedAndNotPlayed() {
        store.save(item(KeepsakeStore.NAME_FILE), source("whole"))
        fs.write(root / KeepsakeStore.NAME_FILE) { writeUtf8("x") }
        assertTrue(store.items().single().broken)
        keepsakes().playName()
        fs.delete(root / KeepsakeStore.NAME_FILE)
        assertTrue(store.items().single().broken)
        keepsakes().playName()
        assertTrue(device.played.isEmpty())
    }

    @Test
    fun aLostIndexStillShowsWhatIsStored() {
        store.save(item(KeepsakeStore.NAME_FILE), source("whole"))
        fs.write(root / "index.json") { writeUtf8("{not json") }
        val found = store.items().single()
        assertEquals(KeepsakeStore.NAME_FILE, found.item.file)
        assertFalse(found.broken)
    }

    @Test
    fun recordingStopsAtTheLimitAndIsStoredOnlyOnSave() =
        runTest {
            device.samples = tone(7.0, 0.3)
            val recorder = TakeRecorder(keepsakes(), 5_000)
            recorder.start()
            device.capture!!.elapsedMs = 4_999
            assertFalse(recorder.poll())
            device.capture!!.elapsedMs = 5_000
            assertTrue(recorder.poll())
            recorder.stop()
            assertEquals(TakeState.REVIEW, recorder.state)
            // Never longer than the limit, whatever the device handed over.
            assertTrue(fs.metadata(take / "take.m4a").size!! <= 44 + 5 * RATE * 2)
            assertTrue(store.items().isEmpty())
            assertTrue(recorder.save(KeepsakeKind.NAME, KeepsakeStore.NAME_FILE, "The name"))
            assertEquals(
                5,
                store
                    .items()
                    .single()
                    .item.seconds,
            )
            assertFalse(fs.exists(take / "take.m4a"))
        }

    @Test
    fun discardClosesTheMicrophoneAndDropsTheTake() =
        runTest {
            val recorder = TakeRecorder(keepsakes(), 5_000)
            recorder.start()
            recorder.discard()
            assertEquals(1, device.capture!!.stops)
            assertEquals(TakeState.READY, recorder.state)
            // A discard while the take is being written wins.
            device.onEncode = { recorder.discard() }
            recorder.start()
            recorder.stop()
            assertEquals(TakeState.READY, recorder.state)
            assertFalse(fs.exists(take / "take.m4a"))
        }

    @Test
    fun aTakeLeftOverIsDeletedAtTheNextLaunch() {
        fs.createDirectories(take)
        fs.write(take / "take.m4a") { writeUtf8("old") }
        keepsakes()
        assertFalse(fs.exists(take / "take.m4a"))
    }

    @Test
    fun silenceIsCutAtBothEndsAndTheVoiceReachesTheNarratorsLevel() {
        val raw = ShortArray(RATE) + tone(0.5, 0.03) + ShortArray(RATE)
        val out = assertNotNull(trimAndLevel(raw, RATE))
        // The tone and 80 ms on each side.
        assertTrue(abs(out.size - (RATE * 0.66).toInt()) < RATE / 20, "length ${out.size}")
        val voice = rms(out, RATE / 10, RATE / 2)
        assertTrue(abs(voice - Level.TARGET_RMS) < 0.02f, "level $voice")
    }

    @Test
    fun aLoudTakeNeverClipsAndSilenceIsNothing() {
        val out = assertNotNull(trimAndLevel(tone(0.5, 1.0), RATE))
        assertTrue(out.maxOf { abs(it.toInt()) } < 30_000)
        assertNull(trimAndLevel(ShortArray(RATE), RATE))
        assertNull(trimAndLevel(tone(1.0, 0.002), RATE))
        assertNull(trimAndLevel(ShortArray(0), RATE))
    }

    @Test
    fun wavSurvivesARoundTrip() {
        val pcm = shortArrayOf(0, 1, -1, Short.MAX_VALUE, Short.MIN_VALUE)
        assertContentEquals(pcm, decodeWav(encodeWav(pcm, RATE)))
        assertEquals(0, decodeWav(ByteArray(3)).size)
    }
}
