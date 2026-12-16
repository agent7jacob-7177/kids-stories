package com.code7.kidsstories.help

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize

/**
 * Watches every finger over this element without consuming anything and without hiding the scene below from it
 * (siblings still get the same touches). [onMove] gets each drag step: where the finger is now and how far it moved
 * since the last event, both in pixels of this element. [onUp] is called when a finger lifts.
 */
internal fun Modifier.observePointers(
    onMove: (position: Offset, delta: Offset) -> Unit,
    onUp: () -> Unit = {},
): Modifier = this then ObserveElement(onMove, onUp)

private class ObserveElement(
    val onMove: (Offset, Offset) -> Unit,
    val onUp: () -> Unit,
) : ModifierNodeElement<ObserveNode>() {
    override fun create() = ObserveNode(onMove, onUp)

    override fun update(node: ObserveNode) {
        node.onMove = onMove
        node.onUp = onUp
    }

    override fun hashCode() = 31 * onMove.hashCode() + onUp.hashCode()

    override fun equals(other: Any?) = other is ObserveElement && other.onMove == onMove && other.onUp == onUp

    override fun InspectorInfo.inspectableProperties() {
        name = "observePointers"
    }
}

private class ObserveNode(
    var onMove: (Offset, Offset) -> Unit,
    var onUp: () -> Unit,
) : Modifier.Node(),
    PointerInputModifierNode {
    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass != PointerEventPass.Main) return
        for (c in pointerEvent.changes) {
            if (c.pressed && c.previousPressed && c.position != c.previousPosition) {
                onMove(c.position, c.position - c.previousPosition)
            } else if (!c.pressed && c.previousPressed) {
                onUp()
            }
        }
    }

    override fun onCancelPointerInput() = onUp()

    override fun sharePointerInputWithSiblings() = true
}
