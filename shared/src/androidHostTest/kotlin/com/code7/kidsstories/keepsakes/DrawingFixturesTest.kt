package com.code7.kidsstories.keepsakes

import android.graphics.BitmapFactory
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.system.measureTimeMillis

/**
 * The cut-out on twelve invented drawings that a script "photographed" (`tools/drawings/make_fixtures.py`): thick,
 * thin and pale lines, an open outline, several parts, coloured paper, a shadow, a tilted sheet, noise, a yellow
 * lamp, and two drawings that go from edge to edge. The PNG beside each says what is crayon (red) and what is inside
 * the drawing (green).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DrawingFixturesTest {
    private val folder = File("../tests/fixtures/drawings")

    private fun load(name: String): Picture = BitmapFactory.decodeFile(File(folder, name).path).toPicture()

    private class Score(
        val name: String,
        val line: Double,
        val inside: Double,
        val extra: Double,
    ) {
        override fun toString() = "%s: line %.3f, inside %.3f, extra %.3f".format(name, line, inside, extra)
    }

    private fun score(name: String): Score {
        val truth = load("$name.png")
        val cut = DrawingCutOut.cut(load("$name.jpg"))
        assertNotNull(name, cut)
        val kept = BooleanArray(truth.argb.size) { cut!!.argb[it] ushr 24 > 127 }
        val line = Mask(truth.width, truth.height, BooleanArray(kept.size) { truth.argb[it] shr 16 and 255 > 127 })
        val inside = Mask(truth.width, truth.height, BooleanArray(kept.size) { truth.argb[it] shr 8 and 255 > 127 })
        val all = line.or(inside)

        // A small edge of paper around the drawing is wanted, and narrow corners between its lines may be filled.
        val near = all.grown(14f)
        return Score(
            name,
            line.on.indices.count { line.on[it] && kept[it] } / line.count().toDouble(),
            inside.on.indices.count { inside.on[it] && kept[it] } / inside.count().toDouble(),
            kept.indices.count { kept[it] && !near.on[it] } / all.count().toDouble(),
        )
    }

    @Test
    fun theDrawingStaysAndThePaperTableAndShadowsGo() {
        val names = folder.listFiles { file -> file.extension == "jpg" }!!.map { it.nameWithoutExtension }.sorted()
        assertTrue("$names", names.size == 12)
        val scores = names.map(::score)
        println(scores.joinToString("\n"))
        val poor = scores.filter { it.line < 0.98 || it.inside < 0.96 || it.extra > 0.01 }
        assertTrue(poor.joinToString("\n"), poor.isEmpty())
    }

    @Test
    fun aFullSizePhotoIsQuick() {
        val small = load("rocket.jpg")
        val photo =
            Picture(
                1024,
                768,
                IntArray(1024 * 768) { small.argb[it / 1024 * 480 / 768 * 640 + it % 1024 * 640 / 1024] },
            )
        val best = (1..4).minOf { measureTimeMillis { DrawingCutOut.cut(photo) } }
        println("cut-out of 1024 x 768: $best ms")
        // About 0.2 s on a desktop computer. A slow phone is up to ten times slower and may take 2 s.
        assertTrue("$best ms", best < 1_000)
    }
}
