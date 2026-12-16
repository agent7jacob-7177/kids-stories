@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.stage.TargetRef

/**
 * The hint system (player.js `hint()`): a golden glow on every target and a hand finger pointing at the first one.
 *
 * The host calls [show] at [HelpTimings.hintMs] and [clear] when the moment completes or the page changes.
 * The finger must never take touches (it is drawn above everything but has no pointer events).
 *
 * The glow is a pulsing golden circle centred on each target. The finger is drawn at the side of the first target,
 * rotated if the target is in the lower half of the stage.
 */
class Hints {
    /** True from the hint timer until the moment is done. */
    var shown by mutableStateOf(false)
        private set

    /** The targets the hint points at, while [shown]. */
    var targets: List<TargetRef> by mutableStateOf(emptyList())
        private set

    /** The animation progress of the glow pulse (0..1). */
    private var glowT by mutableStateOf(0f)

    fun show(
        moment: HelpMoment,
        scope: HelpScope,
    ) {
        targets = moment.hintTargets(scope)
        shown = true
        glowT = 0f
    }

    fun clear() {
        shown = false
        targets = emptyList()
        glowT = 0f
    }

    /** Draws the hint on the stage. */
    @Composable
    fun Overlay(scope: HelpScope) {
        if (!shown || targets.isEmpty()) return
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val unit = maxWidth / ArtGeometry.STAGE_W
            // Animate glow pulse
            val glowAnim = remember { Animatable(0f) }
            LaunchedEffect(shown) {
                while (shown) {
                    glowAnim.animateTo(1f, tween(1600, easing = LinearEasing))
                    if (!shown) {
                        glowAnim.snapTo(0f)
                        return@LaunchedEffect
                    }
                    glowAnim.animateTo(0f, tween(1600, easing = LinearEasing))
                }
            }
            val pulse = glowAnim.value
            // Glow on each target
            targets.forEach { target ->
                scope.refs.bounds(target)?.let { rect ->
                    Glow(rect, pulse, unit)
                }
            }
            // Finger pointing at first target
            targets.firstOrNull()?.let { firstTarget ->
                scope.refs.bounds(firstTarget)?.let { rect ->
                    Finger(rect, unit)
                }
            }
        }
    }
}

/** The golden glow that pulses around a target. */
@Composable
private fun Glow(
    rect: androidx.compose.ui.geometry.Rect,
    pulse: Float,
    unit: Dp,
) {
    val cx = rect.center.x
    val cy = rect.center.y
    val w = rect.width
    val h = rect.height
    val gw = (w + 34f).coerceAtLeast(70f)
    val gh = (h + 34f).coerceAtLeast(60f)
    val radius = (gw + gh) / 4f * (1f + 0.08f * pulse)

    Canvas(Modifier.fillMaxSize()) {
        val px = unit.toPx()
        val r = radius * px * (1f + 0.08f * pulse)
        // Outer glow (soft golden)
        val alpha = 0.7f * (1f - 0.3f * pulse)
        drawCircle(
            Color(0xFFFFD54A).copy(alpha = alpha),
            r,
            Offset(cx * px, cy * px),
        )
        // Inner bright ring
        drawCircle(
            Color(0xFFFFE27A).copy(alpha = 0.8f - 0.2f * pulse),
            r * 0.6f,
            Offset(cx * px, cy * px),
        )
    }
}

/** The hand finger pointing at a target, from the side. */
@Composable
private fun Finger(
    rect: androidx.compose.ui.geometry.Rect,
    unit: Dp,
) {
    val cx = rect.center.x
    val cy = rect.center.y
    val w = rect.width
    val h = rect.height
    val low = cy > ArtGeometry.STAGE_H * 0.63f

    // Position the finger to the side of the target (never over it or the text)
    val fingerX = cx + w * (if (low) 0.5f else 0.34f)
    val fingerY = cy + (if (low) -h * 0.05f else h * 0.22f)

    // Use graphicsLayer for rotation and position; no pointer events
    val density = androidx.compose.ui.platform.LocalDensity.current
    val fingerPxX = with(density) { fingerX * unit.toPx() - 32f * unit.toPx() }
    val fingerPxY = with(density) { fingerY * unit.toPx() - 32f * unit.toPx() }

    Box(
        modifier =
            Modifier
                .offset(
                    x = fingerPxX.dp,
                    y = fingerPxY.dp,
                ).size(64.dp, 80.dp)
                .graphicsLayer {
                    rotationZ = if (low) -62f else 0f
                },
    ) {
        Canvas(
            modifier = Modifier.fillMaxSize(),
        ) {
            drawHand(size = IntSize(size.width.toInt(), size.height.toInt()))
        }
    }
}

/** Draw the hand icon from the prototype's ART.HAND, scaled and translated to fit. */
private fun DrawScope.drawHand(size: IntSize) {
    // Build the hand path (from prototype's ART.HAND SVG), scaled to canvas
    val scaleX = size.width / 64f
    val scaleY = size.height / 80f

    val handPath =
        Path().apply {
            moveTo(22f * scaleX, 6f * scaleY)
            cubicTo(22f * scaleX, 0f * scaleY, 32f * scaleX, 0f * scaleY, 32f * scaleX, 6f * scaleY)
            lineTo(32f * scaleX, 34f * scaleY)
            lineTo(36f * scaleX, 30f * scaleY)
            cubicTo(38f * scaleX, 26f * scaleY, 46f * scaleX, 27f * scaleY, 46f * scaleX, 33f * scaleY)
            lineTo(46f * scaleX, 36f * scaleY)
            cubicTo(58f * scaleX, 32f * scaleY, 56f * scaleX, 33f * scaleY, 56f * scaleX, 39f * scaleY)
            lineTo(56f * scaleX, 41f * scaleY)
            cubicTo(58f * scaleX, 38f * scaleY, 64f * scaleX, 40f * scaleY, 64f * scaleX, 46f * scaleY)
            lineTo(62f * scaleX, 62f * scaleY)
            cubicTo(60f * scaleX, 72f * scaleY, 52f * scaleX, 78f * scaleY, 42f * scaleX, 78f * scaleY)
            lineTo(34f * scaleX, 78f * scaleY)
            cubicTo(26f * scaleX, 78f * scaleY, 20f * scaleX, 74f * scaleY, 16f * scaleX, 68f * scaleY)
            lineTo(4f * scaleX, 50f * scaleY)
            cubicTo(0f * scaleX, 44f * scaleY, 6f * scaleX, 38f * scaleY, 12f * scaleX, 42f * scaleY)
            lineTo(22f * scaleX, 50f * scaleY)
            close()
        }

    // Translate to center the hand
    val dx = size.width / 2f - 32f * scaleX
    val dy = size.height / 2f - 32f * scaleY

    val translatedPath =
        Path().apply {
            addPath(handPath, Offset(dx, dy))
        }

    drawPath(translatedPath, Color(0xFFF5F5F0))
    drawPath(
        translatedPath,
        Color(0xFF3B2F2F),
        style = Stroke(3.5f * scaleX.coerceAtLeast(scaleY)),
    )
}
