package com.code7.kidsstories

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.FriendPlacement
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.PropPlacement
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.engine.StoryMemory
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.SceneView
import com.code7.kidsstories.stage.Stage
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Task 2424: every hiding prop with a hidden friend, at rest and at the top of the peek, written to
 * build/peek-sheet.png. The friends are a short, a middle and a tall one; `PEEK_SHEET=all` draws every friend.
 * Runs only when PEEK_SHEET is set; docs/design/peek-2424/ has the sheet.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class PeekContactSheetTest {
    @get:Rule
    val rule = createComposeRule()

    private val props =
        listOf(
            "bush" to "forest",
            "log" to "forest",
            "leaf-pile" to "forest",
            "snow-pile" to "snowy-hill",
            "driftwood-pile" to "cove",
            "quilt-bed" to "burrow",
            "boots" to "puddles",
        )

    @Test
    fun dump() {
        val mode = System.getenv("PEEK_SHEET")
        assumeTrue(mode != null)
        val friends = if (mode == "all") ArtGeometry.FRIENDS.keys.toList() else listOf("hazel", "pip", "bo")
        var scene by mutableStateOf<Scene?>(null)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize()) {
                scene?.let {
                    key(it) {
                        Stage { SceneView(it, StoryMemory(), SceneRefs(), modifier = Modifier.fillMaxSize()) }
                    }
                }
            }
        }
        val sheet = Bitmap.createBitmap(TILE_W * friends.size * 2, TILE_H * props.size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        val label =
            Paint().apply {
                color = Color.BLACK
                textSize = LABEL_SIZE
                isAntiAlias = true
            }
        // The first scene drawn has no art yet: draw one that is not captured.
        scene = Scene("forest", "day", emptyList(), listOf(PropPlacement("bush")))
        rule.mainClock.advanceTimeBy(REST_MS)
        rule.waitForIdle()
        rule.onRoot().captureToImage()
        props.forEachIndexed { row, (kind, setting) ->
            friends.forEachIndexed { col, who ->
                scene =
                    Scene(
                        setting,
                        "day",
                        listOf(FriendPlacement(who, "hidden", Pose.HAPPY)),
                        listOf(PropPlacement(kind)),
                    )
                listOf(REST_MS to "rest", PEAK_MS - REST_MS to "peek").forEachIndexed { i, (step, name) ->
                    rule.mainClock.advanceTimeBy(step)
                    rule.waitForIdle()
                    val shot = rule.onRoot().captureToImage().asAndroidBitmap()
                    val x = (col * 2 + i) * TILE_W
                    canvas.drawBitmap(
                        shot,
                        around(kind, setting),
                        Rect(x, row * TILE_H, x + TILE_W, (row + 1) * TILE_H),
                        null,
                    )
                    canvas.drawText("$kind, $who, $name", x + LABEL_PAD, row * TILE_H + LABEL_SIZE, label)
                }
            }
        }
        val out = File("../build/peek-sheet.png")
        out.parentFile?.mkdirs()
        out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The screen rectangle around the prop's place (the first of its slots, as the scene lays it out). */
    private fun around(
        kind: String,
        setting: String,
    ): Rect {
        val geo = ArtGeometry.SETTINGS.getValue(setting)
        val at = (geo.prefer[kind].orEmpty() + geo.zones.getValue(ArtGeometry.ZONE_OF.getValue(kind))).first()
        val k = 800f / ArtGeometry.STAGE_H * LAYER_SCALE
        val x = SCREEN_W / 2 + (at.x - ArtGeometry.STAGE_W / 2) * k
        val y = SCREEN_H / 2 + (at.y - ArtGeometry.STAGE_H / 2) * k
        return Rect(
            (x - TILE_W / 2).toInt(),
            (y - TILE_H + FOOT).toInt(),
            (x + TILE_W / 2).toInt(),
            (y + FOOT).toInt(),
        )
    }

    private companion object {
        const val REST_MS = 1_400L
        const val PEAK_MS = 2_100L
        const val SCREEN_W = 1280f
        const val SCREEN_H = 800f
        const val LAYER_SCALE = 1.04f
        const val TILE_W = 250
        const val TILE_H = 230
        const val FOOT = 40
        const val LABEL_SIZE = 14f
        const val LABEL_PAD = 4f
    }
}
