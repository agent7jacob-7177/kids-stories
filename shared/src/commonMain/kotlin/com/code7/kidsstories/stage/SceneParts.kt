@file:Suppress("MagicNumber")

package com.code7.kidsstories.stage

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.SettingLayer
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.art.generated.CelestialGeo
import com.code7.kidsstories.art.generated.SettingGeo
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.engine.StoryMemory
import org.jetbrains.compose.resources.painterResource
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** player.css:239 `cubic-bezier(.25,1.35,.5,1)` and CSS `ease-in-out`. */
internal val PopEasing = CubicBezierEasing(0.25f, 1.35f, 0.5f, 1f)
internal val DriftEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** Accessibility metadata and activation hook for an interactive scene target. */
class TargetA11y(
    val label: String,
    val state: String? = null,
    val onActivate: () -> Unit,
)

/** Sizes and the clocks that every drawn piece needs. */
@Suppress("LongParameterList")
internal class SceneCtx(
    val unit: Dp,
    val unitPx: Float,
    val look: Look,
    val refs: SceneRefs,
    val memory: StoryMemory,
    val pop: Animatable<Float, *>,
    val time: LongState,
    val night: Boolean,
    /** Snow on the ground: ground shadows are stronger and cooler so white friends and props stand out (task 1966). */
    val snow: Boolean = false,
    /** False in goldens: nothing idles (no ray spin, no firefly float). */
    val animate: Boolean = true,
    /** Inside a room: no night wash on it, no twinkles on its walls, friends keep their colours. */
    val indoors: Boolean = false,
    val targetA11y: (TargetRef) -> TargetA11y? = { null },
) {
    fun u(v: Float): Dp = unit * v
}

/**
 * The scene's two clocks: `time` (ms) for drift, twinkles and snow, which runs only when [running]; and the pop-up
 * entrance, which plays once per scene. Both stand at their end (or [SceneConstants.FROZEN_MS]) when [animate] is
 * false.
 */
@Composable
internal fun rememberSceneClocks(
    scene: Scene,
    animate: Boolean,
    running: Boolean,
): Pair<LongState, Animatable<Float, *>> {
    val time = remember { mutableLongStateOf(SceneConstants.FROZEN_MS) }
    if (animate && running) {
        LaunchedEffect(scene) {
            var start = -1L
            while (true) {
                withFrameMillis { now ->
                    if (start < 0) start = now
                    time.longValue = now - start
                }
            }
        }
    }
    val pop = remember(scene, animate) { Animatable(if (animate) 0f else SceneConstants.POP_TOTAL_MS) }
    LaunchedEffect(scene, animate) {
        if (animate) {
            pop.snapTo(0f)
            pop.animateTo(
                SceneConstants.POP_TOTAL_MS,
                tween(SceneConstants.POP_TOTAL_MS.toInt(), easing = LinearEasing),
            )
        }
    }
    return time to pop
}

/**
 * One scene layer: drawn [SceneConstants.LAYER_SCALE] larger about the stage centre, as the prototype's `.layer`
 * is.
 */
@Composable
internal fun SceneLayer(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            scaleX = SceneConstants.LAYER_SCALE
            scaleY = SceneConstants.LAYER_SCALE
        },
        content = content,
    )
}

/** The pop-up entrance of player.css `popup`: folds up from the bottom edge, after [delayMs]. */
internal fun Modifier.pop(
    ctx: SceneCtx,
    delayMs: Float,
): Modifier =
    graphicsLayer {
        val local = ((ctx.pop.value - delayMs) / SceneConstants.POP_MS).coerceIn(0f, 1f)
        if (local < 1f) {
            rotationX = SceneConstants.POP_START_DEG * (1f - PopEasing.transform(local))
            cameraDistance = SceneConstants.POP_CAMERA * ctx.unitPx
            alpha = (local / SceneConstants.POP_OPACITY_AT).coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(0.5f, 1f)
        }
    }

/**
 * A drawing with the paper look's drop shadow under it (see [Look], [ShadowDepth]). [modifier] sizes and mirrors
 * both.
 */
@Composable
internal fun PaperImage(
    painter: Painter,
    ctx: SceneCtx,
    modifier: Modifier = Modifier.fillMaxSize(),
    colorFilter: ColorFilter? = null,
    depth: ShadowDepth = ShadowDepth.PROP,
) {
    val tint = ColorFilter.tint(ctx.look.shadowColor, BlendMode.SrcIn)
    val shadow = depth.taps()
    for (tap in shadow.offsets) {
        Image(
            painter,
            null,
            Modifier.offset(ctx.u(tap.x), ctx.u(tap.y)).then(modifier),
            contentScale = ContentScale.FillBounds,
            alpha = shadow.alpha,
            colorFilter = tint,
        )
    }
    Image(painter, null, modifier, contentScale = ContentScale.FillBounds, colorFilter = colorFilter)
}

/** An invisible marker, with no pointer handling, whose live position is what [SceneRefs.bounds] reports. */
@Composable
internal fun TrackBounds(
    ref: TargetRef,
    order: Int,
    ctx: SceneCtx,
    modifier: Modifier,
) {
    val a11y = ctx.targetA11y(ref)
    val a11yModifier =
        if (a11y != null) {
            Modifier.semantics {
                contentDescription = a11y.label
                role = Role.Button
                a11y.state?.let { stateDescription = it }
                onClick(label = a11y.label) {
                    a11y.onActivate()
                    true
                }
            }
        } else {
            Modifier
        }
    Box(modifier.then(a11yModifier).onGloballyPositioned { ctx.refs.attach(ref, order, it) })
    DisposableEffect(ref) { onDispose { ctx.refs.detach(ref) } }
}
