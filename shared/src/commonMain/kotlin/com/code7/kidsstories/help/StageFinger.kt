@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.player.LocalAnimateScene
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

internal object FingerConst {
    /** player.js `#finger`: a 64 x 80 box whose fingertip, at (27, 4), is the point it is placed at. */
    const val BOX_W = 64f
    const val BOX_H = 80f
    const val TIP_X = 27f
    const val TIP_Y = 4f
    const val MOVE_MS = 600L
    const val PRESS_MS = 170L
    const val RELEASE_MS = 140L
    const val PATH_END_MS = 150L
    const val TICK_MS = 16L
    const val FADE_MS = 250
    const val PRESS_VISUAL_MS = 120
    const val PRESS_SCALE = 0.84f
    const val PRESS_DROP = 5f
    const val COME_FROM_X = 140f
    const val COME_FROM_Y = 160f
    const val SHADOW_DY = 5f
    const val SHADOW_ALPHA = 0.3f
    const val LOW_ROTATION = -62f
}

private val MoveEasing = CubicBezierEasing(0.4f, 0.1f, 0.3f, 1f)

/**
 * The one finger on the stage (player.js `#finger`), for the hint taps and for the auto help. It is [HelpFinger]:
 * the suspend calls move its state and wait for the real time the move takes (so virtual time works in tests);
 * [Draw] animates what is drawn. It takes no touches.
 */
class StageFinger : HelpFinger {
    /** True while the hand is up. */
    var visible by mutableStateOf(false)
        private set

    /** The point the fingertip is at (or gliding to), in stage units. */
    var position by mutableStateOf(Offset.Zero)
        private set

    var pressed by mutableStateOf(false)
        private set

    /** Degrees; the still hand for goldens is turned -62 when it points from low on the stage. */
    var rotation by mutableFloatStateOf(0f)
        private set

    /** 0 = snap to [position]; else glide there over this many ms. */
    private var glideMs by mutableLongStateOf(0L)
    private var glideFrom: Offset? by mutableStateOf(null)
    private var moveSeq by mutableIntStateOf(0)

    /** Set by [Draw] from `LocalAnimateScene`, for [path], which runs outside composition. */
    private var animate = true

    /** Puts the hand down, still, at [at] (the static hint for goldens, player.js `SHOT`). */
    fun place(
        at: Offset,
        rotationDegrees: Float = 0f,
    ) {
        glideMs = 0
        glideFrom = null
        position = at
        rotation = rotationDegrees
        pressed = false
        visible = true
        moveSeq++
    }

    override fun hide() {
        visible = false
        pressed = false
        rotation = 0f
    }

    /** `fingerTo`: glides to [at] over [ms]; from 140 right and 160 below when the hand was hidden. */
    suspend fun moveTo(
        at: Offset,
        ms: Long = FingerConst.MOVE_MS,
    ) {
        glideFrom = if (visible) null else at + Offset(FingerConst.COME_FROM_X, FingerConst.COME_FROM_Y)
        rotation = 0f
        glideMs = ms
        position = at
        visible = true
        moveSeq++
        delay(ms)
    }

    override suspend fun tap(
        at: Offset,
        keep: Boolean,
    ) {
        moveTo(at)
        pressed = true
        delay(FingerConst.PRESS_MS)
        pressed = false
        delay(FingerConst.RELEASE_MS)
        if (!keep) hide()
    }

    override suspend fun path(
        points: List<Offset>,
        ms: Long,
        onStep: (Offset) -> Unit,
    ) {
        if (points.isEmpty()) return
        moveTo(points[0])
        pressed = true
        val steps = (ms / FingerConst.TICK_MS).toInt().coerceAtLeast(1)
        for (k in 1..steps) {
            delay(ms / steps)
            val p = pointAlong(points, k / steps.toFloat())
            // Reduce motion: the hand stays at the start; the caller still gets every step.
            if (animate) {
                glideMs = 0
                glideFrom = null
                position = p
                moveSeq++
            }
            onStep(p)
        }
        pressed = false
        delay(FingerConst.PATH_END_MS)
        hide()
    }

    /** Draws the hand over the whole stage. Nothing is drawn while it is hidden and faded out. */
    @Composable
    fun Draw() {
        val animate = LocalAnimateScene.current
        SideEffect { this.animate = animate }
        val alpha by animateFloatAsState(
            if (visible) 1f else 0f,
            if (animate) tween(FingerConst.FADE_MS) else tween(0),
        )
        val press by animateFloatAsState(
            if (pressed && animate) 1f else 0f,
            if (animate) tween(FingerConst.PRESS_VISUAL_MS) else tween(0),
        )
        val glide = remember { Animatable(position, Offset.VectorConverter) }
        LaunchedEffect(moveSeq) {
            val ms = glideMs
            if (ms > 0 && animate) {
                glideFrom?.let { glide.snapTo(it) }
                glide.animateTo(position, tween(ms.toInt(), easing = MoveEasing))
            } else {
                glide.snapTo(position)
            }
        }
        if (alpha <= 0f) return
        val at = if (glideMs > 0 && animate) glide.value else position
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val unit = maxWidth / ArtGeometry.STAGE_W
            val boxW = unit * FingerConst.BOX_W
            val boxH = unit * FingerConst.BOX_H
            val left = unit * (at.x - FingerConst.TIP_X)
            val top = unit * (at.y - FingerConst.TIP_Y)
            val hand = painterResource(Art.hand)
            Box(
                Modifier
                    .offset(left, top)
                    .size(boxW, boxH)
                    .graphicsLayer {
                        this.alpha = alpha
                        rotationZ = rotation
                        val s = 1f - (1f - FingerConst.PRESS_SCALE) * press
                        scaleX = s
                        scaleY = s
                        translationY = FingerConst.PRESS_DROP * press * size.height / FingerConst.BOX_H
                    },
            ) {
                Image(
                    hand,
                    null,
                    Modifier.offset(y = unit * FingerConst.SHADOW_DY).fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                    alpha = FingerConst.SHADOW_ALPHA,
                    colorFilter = ColorFilter.tint(Color.Black, BlendMode.SrcIn),
                )
                Image(hand, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            }
        }
    }
}
