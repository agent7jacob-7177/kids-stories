package com.code7.kidsstories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.content.FriendPlacement
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.PropPlacement
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.engine.GivenLook
import com.code7.kidsstories.engine.GivenState
import com.code7.kidsstories.engine.GivenThing
import com.code7.kidsstories.engine.StoryMemory
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.SceneView
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Task 2190: what a friend looks like with a given thing. One golden per friend wearing a scarf (all nine, each in
 * another colour), one per thing (blanket over the feet, a present, a flower and a lantern held in front, an acorn
 * left on the blanket, cookies with one eaten), and the sheet of all of them in docs/design/given-things.png.
 * Each cell is a close crop of the pond's middle spot.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1400dp-h1200dp-land-mdpi")
class GivenScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private class Cell(
        val name: String,
        val scene: Scene,
        val given: GivenState,
        val focusX: Float = 600f,
        val focusY: Float = 570f,
        val dpPerUnit: Float = 1f,
    )

    private fun friendScene(
        id: String,
        vararg props: String,
    ) = Scene(
        "pond",
        "day",
        listOf(FriendPlacement(id, "middle", Pose.HAPPY)),
        props.map { PropPlacement(it) },
    )

    private val scarfColors =
        listOf("red", "blue", "green", "pink", "purple", "blue", "orange", "green", "yellow") +
            listOf("blue", "yellow", "red", "blue", "blue", "green", "blue", "purple", "green", "yellow", "red", "pink")

    private val friends =
        listOf("bo", "fern", "hazel", "luna", "olive", "pip", "tully", "matt", "misha") +
            listOf("dot", "pebble", "otto", "ember", "nell", "clover", "bramble", "skip", "gus", "finn", "maple") +
            "willow"

    private fun scarfCells() =
        friends.mapIndexed { i, id ->
            Cell(
                "scarf_$id",
                friendScene(id),
                GivenState(listOf(GivenThing("scarf", id, GivenLook.WORN, scarfColors[i])), mapOf("scarf" to 0)),
            )
        }

    private fun thing(
        kind: String,
        who: String,
        look: GivenLook,
        color: String? = null,
    ) = GivenState(listOf(GivenThing(kind, who, look, color)), mapOf(kind to 0))

    private fun thingCells() =
        listOf(
            Cell("blanket_over_bo", friendScene("bo", "blanket"), thing("blanket", "bo", GivenLook.OVER, "blue")),
            Cell("gift_held_luna", friendScene("luna", "gift"), thing("gift", "luna", GivenLook.HELD, "pink")),
            Cell("flower_held_pip", friendScene("pip", "flower"), thing("flower", "pip", GivenLook.HELD, "red")),
            Cell("lantern_held_hazel", friendScene("hazel", "lantern"), thing("lantern", "hazel", GivenLook.HELD)),
            Cell(
                "acorn_on_blanket",
                friendScene("tully", "blanket", "acorn"),
                thing("acorn", "blanket", GivenLook.STAYS),
                focusX = 466f,
                focusY = 570f,
                dpPerUnit = 0.8f,
            ),
            Cell(
                "cookie_eaten_olive",
                Scene(
                    "pond",
                    "day",
                    listOf(FriendPlacement("olive", "middle", Pose.HAPPY)),
                    listOf(PropPlacement("cookie", 4)),
                ),
                thing("cookie", "olive", GivenLook.GONE).copy(limits = mapOf("cookie" to 3)),
                focusX = 620f,
                dpPerUnit = 0.55f,
            ),
        )

    @Composable
    private fun CellView(
        cell: Cell,
        size: Float,
    ) {
        val s = cell.dpPerUnit
        Box(
            Modifier
                .size(size.dp)
                .clipToBounds()
                .background(Color.White)
                .testTag("cell-${cell.name}"),
        ) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .offset((-(cell.focusX - size / s / 2) * s).dp, (-(cell.focusY - size / s / 2) * s).dp)
                    .requiredSize((1180 * s).dp, (820 * s).dp),
            ) {
                SceneView(
                    cell.scene,
                    StoryMemory(),
                    SceneRefs(),
                    modifier = Modifier.requiredSize((1180 * s).dp, (820 * s).dp),
                    animate = false,
                    given = cell.given,
                )
            }
        }
    }

    private fun shoot(cells: List<Cell>) {
        val size = 230f
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                cells.chunked(6).forEach { row -> Row { row.forEach { CellView(it, size) } } }
            }
        }
        rule.waitForIdle()
        cells.forEach {
            rule
                .onNodeWithTag(
                    "cell-${it.name}",
                ).captureRoboImage("src/test/screenshots/given_${it.name}.png")
        }
    }

    @Test
    fun everyFriendWearsAScarf() = shoot(scarfCells())

    @Test
    fun everyThingGivenLooksRight() = shoot(thingCells())

    /** The sheet for the PR: every friend's scarf, then the six things. */
    @Test
    fun contactSheet() {
        val cells = scarfCells() + thingCells()
        val size = 230f
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                cells.chunked(6).forEach { row -> Row { row.forEach { CellView(it, size) } } }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/given_sheet.png")
    }
}
