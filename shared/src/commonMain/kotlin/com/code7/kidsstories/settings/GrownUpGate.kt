@file:Suppress("MagicNumber")

package com.code7.kidsstories.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withTimeoutOrNull

private object GateConst {
    const val HOLD_MS = 3_000L
    const val HIT_DP = 96
    const val LOOK_DP = 58
}

/**
 * The small lock for grown-ups: hold it for 3 seconds to call [onOpen]. A short tap does nothing.
 * Stub from task 1337 (a plain hold, no progress ring); task 1340 fills it with the real gate.
 */
@Composable
fun GrownUpGate(onOpen: () -> Unit) {
    val latest = rememberUpdatedState(onOpen)
    var holding by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(GateConst.HIT_DP.dp)
            .semantics {
                role = Role.Button
                contentDescription = "Grown-ups: hold for 3 seconds"
            }.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    holding = true
                    // The block finishing means the finger came up (or the gesture was taken) before 3 s.
                    var letGo = false
                    withTimeoutOrNull(GateConst.HOLD_MS) {
                        waitForUpOrCancellation()
                        letGo = true
                    }
                    holding = false
                    if (!letGo) {
                        latest.value()
                        waitForUpOrCancellation()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(GateConst.LOOK_DP.dp)) {
            drawCircle(if (holding) Color(0xFFFFE0B2) else Color.White)
            val w = size.width
            val lock = Color(0xFF8E8AA6)
            drawRoundRect(lock, Offset(w * 0.3f, w * 0.48f), Size(w * 0.4f, w * 0.3f), CornerRadius(w * 0.07f))
            drawArc(
                lock,
                180f,
                180f,
                false,
                Offset(w * 0.36f, w * 0.24f),
                Size(w * 0.28f, w * 0.34f),
                style = Stroke(w * 0.07f, cap = StrokeCap.Butt),
            )
        }
    }
}
