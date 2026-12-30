package com.code7.kidsstories.keepsakes

import com.code7.kidsstories.PlatformTestBase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private object Ink {
    const val TABLE = 0x7A5230
    const val PAPER = 0xF4F2EC
    const val CRAYON = 0x2255CC
    const val OPAQUE = 0xFF shl 24
    const val RED = OPAQUE or 0xFF0000
    const val GREEN = OPAQUE or 0x00FF00
    const val BLUE = OPAQUE or 0x0000FF
}

private fun alpha(argb: Int) = argb ushr 24

/** A sheet on a brown table with a blue ring in the middle: white inside, and open at the right by [gap] pixels. */
private fun ringPhoto(gap: Int = 0): Picture {
    val w = 640
    val h = 480
    return Picture(
        w,
        h,
        IntArray(w * h) {
            val x = it % w
            val y = it / w
            val dx = x - 320
            val dy = y - 240
            val far = dx * dx + dy * dy
            val open = dx > 0 && dy * 2 in -gap until gap
            val color =
                when {
                    x < 40 || y < 40 || x >= 600 || y >= 440 -> Ink.TABLE
                    far in 100 * 100..108 * 108 && !open -> Ink.CRAYON
                    else -> Ink.PAPER
                }
            color or Ink.OPAQUE
        },
    )
}

private class NoAudio : AudioDevice {
    override val sampleRate = 44_100

    override fun startCapture(
        limitMs: Int,
        workDir: String,
    ): Capture? = null

    override suspend fun encode(
        pcm: ShortArray,
        path: String,
    ) = false

    override fun play(path: String) = Unit

    override fun stopPlaying() = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
class DrawingTest : PlatformTestBase() {
    private val fs = FileSystem.SYSTEM
    private val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "gh-draw-${Random.nextLong().toULong()}"
    private val root = dir / "keepsakes"
    private val store = KeepsakeStore(root, fs) {}
    private val keepsakes = Keepsakes(store, NoAudio(), (dir / "take").toString(), { 20_000 }, fs)

    @AfterTest
    fun clean() = fs.deleteRecursively(dir, mustExist = false)

    private fun files() =
        fs
            .listOrNull(dir)
            ?.let { fs.listRecursively(dir) }
            .orEmpty()
            .filter { fs.metadata(it).isRegularFile }
            .map { it.relativeTo(dir).toString() }
            .toSet()

    @Test
    fun theRingAndItsWhiteInsideStayAndThePaperAndTableGo() {
        for (gap in listOf(0, 20)) {
            val cut = assertNotNull(DrawingCutOut.cut(ringPhoto(gap)))
            assertEquals(640, cut.width)
            assertEquals(255, alpha(cut.argb[240 * 640 + 216]), "line, gap $gap")
            assertEquals(255, alpha(cut.argb[240 * 640 + 320]), "middle, gap $gap")
            assertEquals(0, alpha(cut.argb[240 * 640 + 180]), "paper, gap $gap")
            assertEquals(0, alpha(cut.argb[20 * 640 + 20]), "table, gap $gap")
        }
    }

    @Test
    fun anEmptySheetHasNoDrawing() {
        val sheet = Picture(640, 480, IntArray(640 * 480) { Ink.PAPER or Ink.OPAQUE })
        assertNull(DrawingCutOut.cut(sheet))
        assertNull(DrawingCutOut.cut(Picture(3, 2, IntArray(6) { Ink.PAPER or Ink.OPAQUE })))
    }

    @Test
    fun aLargePhotoIsMadeSmallerFirst() {
        val large = Picture(2048, 1536, IntArray(2048 * 1536) { Ink.PAPER or Ink.OPAQUE })
        val small = large.shrunkTo(DrawingCutOut.LONGEST)
        assertEquals(1024 to 768, small.width to small.height)
        assertEquals(Ink.PAPER or Ink.OPAQUE, small.argb[5])
    }

    @Test
    fun onlyWhatWasInsideTheFrameIsKept() {
        // The view is wider than the photo, so the photo is cut at the top and bottom, and then by the frame.
        val seen = Picture(400, 300, IntArray(400 * 300) { it / 400 }).insideFrame(800, 400, 640, 320)
        assertEquals(320 to 160, seen.width to seen.height)
        assertEquals(70, seen.argb.first())
        assertEquals(229, seen.argb.last())
    }

    @Test
    fun theEraserClearsWhatItGoesOverAndNothingElse() {
        val full = Picture(100, 60, IntArray(6_000) { Ink.OPAQUE })
        val out = full.erased(listOf(EraserStroke(listOf(20f, 30f, 60f, 30f), 5f)))
        assertEquals(0, alpha(out.argb[30 * 100 + 40]))
        assertEquals(0, alpha(out.argb[33 * 100 + 17]))
        assertEquals(255, alpha(out.argb[38 * 100 + 40]))
        assertEquals(255, alpha(out.argb[30 * 100 + 70]))
        assertEquals(255, alpha(full.argb[30 * 100 + 40]))
        // One tap, partly outside the picture, and a rub over everything.
        assertEquals(0, alpha(full.erased(listOf(EraserStroke(listOf(0f, 0f), 4f))).argb[0]))
        assertNull(full.erased(listOf(EraserStroke(listOf(0f, 30f, 100f, 30f), 80f))).trimmed())
    }

    @Test
    fun undoTakesBackTheLastRubAndOnlyThat() =
        runTest {
            val studio = cutRing()
            val rub = EraserStroke(listOf(212f, 240f, 212f, 250f), 15f)
            val all = EraserStroke(listOf(0f, 240f, 640f, 240f), 400f)
            studio.erase(rub)
            studio.erase(all)
            assertFalse(studio.accept())
            assertEquals(DrawingStage.CUT, studio.stage)
            studio.undo()
            assertEquals(listOf(rub), studio.strokes)
            assertTrue(studio.accept())
            val drawing = studio.drawing!!
            // Cut to its own size, with the hole of the first rub at the left.
            assertTrue(drawing.width in 200..225, "width ${drawing.width}")
            assertEquals(0, alpha(drawing.argb[drawing.height / 2 * drawing.width + 5]))
            assertEquals(255, alpha(drawing.argb[drawing.height / 2 * drawing.width + drawing.width / 2]))
        }

    private suspend fun cutRing(): DrawingStudio {
        val studio = DrawingStudio(keepsakes, newId = { "a1" })
        studio.openCamera()
        studio.taken(ringPhoto())
        assertEquals(DrawingStage.CUT, studio.stage)
        return studio
    }

    @Test
    fun savingStoresOnlyTheCutOutAndNothingBefore() =
        runTest {
            store.agree(20_000)
            val before = files()
            val studio = cutRing()
            studio.keepMoreOrLess(1)
            assertEquals(1, studio.keep)
            assertTrue(studio.accept())
            assertEquals(before, files())
            assertTrue(studio.save("  The orange   cat\n", "fern"))
            assertFalse(studio.holdsPicture)
            assertEquals(
                setOf("keepsakes/consent.json", "keepsakes/index.json", "keepsakes/drawings/a1.png"),
                files(),
            )
            val stored = store.items().single()
            assertFalse(stored.broken)
            assertEquals(KeepsakeKind.DRAWING, stored.item.kind)
            assertEquals("The orange cat", stored.item.label)
            assertEquals("fern", stored.item.voice)
            assertEquals(20_000, stored.item.day)
            val png = assertNotNull(store.read(stored.item.file))
            assertEquals(listOf("IHDR", "IDAT", "IEND"), blocks(png).distinct())
            assertTrue(png.decodeToImageBitmap().width in 200..225)
            assertTrue(store.delete(stored.item.file))
            assertNull(store.read(stored.item.file))
            assertFalse(fs.exists(root / "drawings/a1.png"))
        }

    @Test
    fun aPictureIsShownAndStoredWithItsOwnColours() {
        val clear = 0
        val picture = Picture(3, 2, intArrayOf(Ink.RED, Ink.GREEN, Ink.BLUE, clear, Ink.BLUE, Ink.RED))
        val png = assertNotNull(picture.toPng())
        for (image in listOf(picture.toImageBitmap(), png.decodeToImageBitmap())) {
            val seen = IntArray(6)
            image.readPixels(seen)
            assertEquals(3, image.width)
            assertEquals(2, image.height)
            assertEquals(picture.argb.toList(), seen.toList())
        }
    }

    @Test
    fun aBrokenDrawingIsMarkedAndNotRead() =
        runTest {
            val studio = cutRing()
            studio.accept()
            assertTrue(studio.save("", null))
            assertEquals(
                "My drawing",
                store
                    .items()
                    .single()
                    .item.label,
            )
            fs.write(root / "drawings/a1.png") { writeUtf8("x") }
            assertTrue(store.items().single().broken)
            assertNull(store.read("drawings/a1.png"))
        }

    @Test
    fun leavingWhileTheCutOutIsMadeDropsIt() =
        runTest {
            val studio = DrawingStudio(keepsakes, StandardTestDispatcher(testScheduler))
            studio.openCamera()
            val taking = launch { studio.taken(ringPhoto()) }
            studio.discard()
            taking.join()
            assertEquals(DrawingStage.READY, studio.stage)
            assertFalse(studio.holdsPicture)

            studio.openCamera()
            val second = launch { studio.taken(ringPhoto()) }
            runCurrent()
            studio.discard()
            second.join()
            assertEquals(DrawingStage.READY, studio.stage)
            assertFalse(studio.holdsPicture)
            assertTrue(files().isEmpty())
        }

    @Test
    fun aPictureWithoutADrawingAndACameraThatFailsSaySo() =
        runTest {
            val studio = DrawingStudio(keepsakes)
            studio.openCamera()
            studio.taken(Picture(640, 480, IntArray(640 * 480) { Ink.PAPER or Ink.OPAQUE }))
            assertEquals(DrawingStage.NOTHING_FOUND, studio.stage)
            assertFalse(studio.holdsPicture)
            studio.openCamera()
            studio.taken(null)
            assertEquals(DrawingStage.FAILED, studio.stage)
        }

    @Test
    fun aPngKeepsOnlyItsPixels() {
        fun block(
            name: String,
            content: ByteArray,
        ) = byteArrayOf(0, 0, 0, content.size.toByte()) + name.encodeToByteArray() + content + ByteArray(4)
        val start = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
        val head = block("IHDR", ByteArray(13))
        val data = block("IDAT", ByteArray(9))
        val end = block("IEND", ByteArray(0))
        val told = block("eXIf", ByteArray(20)) + block("tEXt", "Place".encodeToByteArray())
        assertContentEquals(start + head + data + end, onlyPixels(start + head + told + data + end))
        assertNull(onlyPixels(ByteArray(3)))
        assertNull(onlyPixels(start + head + data))
        assertNull(onlyPixels(start + byteArrayOf(127, 0, 0, 0) + ByteArray(20)))
    }

    @Test
    fun aLabelIsShortAndOnOneLine() {
        assertEquals("The cat ", drawingLabel(" The\n cat "))
        assertEquals(DrawingStudio.LABEL_LENGTH, drawingLabel("a".repeat(99)).length)
        assertEquals("Zoë’s owl 2", drawingLabel("Zoë’s owl <2>"))
    }

    private fun blocks(png: ByteArray): List<String> {
        val names = mutableListOf<String>()
        var at = 8
        while (at < png.size) {
            val length = (0 until 4).fold(0) { sum, k -> (sum shl 8) or (png[at + k].toInt() and 255) }
            names += png.decodeToString(at + 4, at + 8)
            at += 12 + length
        }
        return names
    }
}
