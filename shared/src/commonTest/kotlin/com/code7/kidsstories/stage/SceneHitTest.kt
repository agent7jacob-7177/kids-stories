package com.code7.kidsstories.stage

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.code7.kidsstories.content.FriendPlacement
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.PropPlacement
import com.code7.kidsstories.content.Scene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SceneHitTest {
    private val min = 96f
    private val margin = SceneConstants.HIT_MARGIN

    private fun rect(
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
    ) = Rect(Offset(cx - w / 2, cy - h / 2), Size(w, h))

    private fun refs(vararg targets: Pair<TargetRef, Rect>): SceneRefs =
        SceneRefs().also { r -> targets.forEachIndexed { i, (ref, b) -> r.put(ref, b, i) } }

    @Test
    fun nearestCentreWinsWhereAreasOverlap() {
        val pip = TargetRef.Friend("pip")
        val apple = TargetRef.Prop("apple", 0)
        // The apple's area reaches over Pip's, but the tap is nearer the apple's centre.
        val r = refs(pip to rect(300f, 600f, 150f, 150f), apple to rect(380f, 600f, 40f, 46f))
        assertEquals(apple, r.hitTest(Offset(370f, 600f)))
        assertEquals(pip, r.hitTest(Offset(320f, 600f)))
    }

    @Test
    fun anEqualDistanceGoesToTheOneDrawnOnTop() {
        val under = TargetRef.Prop("stone", 0)
        val over = TargetRef.Prop("stone", 1)
        val r = refs(under to rect(500f, 500f, 92f, 34f), over to rect(500f, 500f, 92f, 34f))
        assertEquals(over, r.hitTest(Offset(510f, 505f)))
    }

    @Test
    fun aTinyPropStillHasAnAreaOfAtLeast96() {
        val bounds = rect(600f, 600f, 36f, 44f) // an acorn
        val area = hitArea(bounds, min, margin)
        assertTrue(area.width >= min && area.height >= min, "area $area")
        assertEquals(bounds.center, area.center)
        val r = refs(TargetRef.Prop("acorn", 0) to bounds)
        r.minHitUnits = min
        // 47 units from the centre is inside the 96 wide area, well beyond the drawing's own 18.
        assertEquals(TargetRef.Prop("acorn", 0), r.hitTest(Offset(647f, 600f)))
        assertEquals(TargetRef.Prop("acorn", 0), r.hitTest(Offset(600f, 553f)))
    }

    @Test
    fun theMinimumFollowsTheScreenScale() {
        val r = refs(TargetRef.Prop("apple", 0) to rect(100f, 100f, 40f, 46f))
        r.minHitUnits = 160f // a small screen: 96 dp is more stage units
        assertEquals(TargetRef.Prop("apple", 0), r.hitTest(Offset(170f, 100f)))
        r.minHitUnits = 96f
        assertNull(r.hitTest(Offset(170f, 100f)))
    }

    @Test
    fun emptyStageGivesNull() {
        val r = refs(TargetRef.Friend("pip") to rect(300f, 600f, 150f, 150f))
        assertNull(r.hitTest(Offset(900f, 100f)))
        assertNull(SceneRefs().hitTest(Offset(10f, 10f)))
    }

    @Test
    fun boundsOfAnUnknownTargetIsNull() {
        val r = refs(TargetRef.Friend("pip") to rect(300f, 600f, 150f, 150f))
        assertNull(r.bounds(TargetRef.Friend("bo")))
        assertEquals(rect(300f, 600f, 150f, 150f), r.bounds(TargetRef.Friend("pip")))
    }

    @Test
    fun hitAreaNeverShrinksALargeDrawing() {
        val big = rect(500f, 500f, 196f, 112f)
        val area = hitArea(big, min, margin)
        assertTrue(area.width >= big.width + 2 * margin - 0.01f)
        assertFalse(area.width < min)
    }

    @Test
    fun layoutPutsPropsInTheirZonesAndSkipsHiddenFriends() {
        val scene =
            Scene(
                setting = "pond",
                time = "day",
                friends =
                    listOf(
                        FriendPlacement("pip", "left", Pose.HAPPY),
                        FriendPlacement("fern", "hidden", Pose.HAPPY),
                    ),
                props = listOf(PropPlacement("lily-pad", 3), PropPlacement("apple", 2)),
            )
        val layout = layoutScene(scene)
        assertEquals(listOf("pip"), layout.friends.map { it.id })
        assertEquals(listOf(0, 1, 2), layout.props.filter { it.kind == "lily-pad" }.map { it.index })
        val slots = layout.props.map { it.x to it.y }
        assertEquals(slots.size, slots.toSet().size, "every copy has its own slot")
        // Water zone first slot of the pond, then the tree zone.
        assertEquals(505f to 516f, layout.props.first().let { it.x to it.y })
        assertEquals(110f to 252f, layout.props.first { it.kind == "apple" }.let { it.x to it.y })
        // Pip faces left, so on the left spot it is mirrored.
        assertTrue(layout.friends.single().mirror)
    }

    @Test
    fun preferredSlotsComeFirst() {
        val scene = Scene("snowy-hill", "day", props = listOf(PropPlacement("snowman")))
        assertEquals(528f to 614f, layoutScene(scene).props.single().let { it.x to it.y })
    }
}
