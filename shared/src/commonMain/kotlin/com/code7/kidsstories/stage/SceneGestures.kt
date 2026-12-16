package com.code7.kidsstories.stage

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope

/**
 * The scene's one pointer detector. A tap is a release within [tapSlop] of the press, reported once as whatever
 * [refs] says is there (null on empty stage). A press that lands on a friend and is held (see [HoldDetector]) calls
 * [onHold] instead, and its release is not a tap (player.js `onUp`). Nothing disables input while things animate.
 */
@Suppress("LongParameterList")
internal fun Modifier.sceneGestures(
    refs: SceneRefs,
    unitPx: Float,
    tapSlop: Float,
    coroutines: CoroutineScope,
    onTap: (TargetRef?) -> Unit,
    onHold: (TargetRef.Friend) -> Unit,
): Modifier =
    pointerInput(refs, unitPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pressed = refs.hitTest(down.position / unitPx) as? TargetRef.Friend
            val hold =
                pressed?.let {
                    HoldDetector(coroutines) { onHold(it) }
                        .also { h -> h.press(down.position.x / unitPx, down.position.y / unitPx) }
                }
            val up = followUntilUp(down.id) { hold?.move(it.position.x / unitPx, it.position.y / unitPx) }
            // A held press already petted the friend: its release is not a tap.
            val held = hold?.release() == true
            if (!held && up != null && (up.position - down.position).getDistance() <= tapSlop) {
                onTap(refs.hitTest(up.position / unitPx))
            }
        }
    }

/** Follows pointer [id] until it lifts (returned), or until someone else consumes the touch or it vanishes (null). */
private suspend fun AwaitPointerEventScope.followUntilUp(
    id: PointerId,
    onMove: (PointerInputChange) -> Unit,
): PointerInputChange? {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == id }
        if (change == null || event.changes.any { it.isConsumed }) return null
        if (!change.pressed) return change
        onMove(change)
    }
}
