@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

private object GlowConst {
    const val MIN_W = 70f
    const val MIN_H = 60f
    const val RING = 6f
    const val SPREAD = 14f
    const val BLUR = 34f
    const val PULSE_MS = 550
    const val OPACITY_LOW = 0.55f
    const val SCALE_LOW = 0.94f
    const val SCALE_HIGH = 1.05f
    const val LAYERS = 24
    const val MARGIN = 70f
    const val TAPS = 2
    const val TAP_GAP_MS = 500L
    const val LOW_Y = 520f
    const val STATIC_X = 0.34f
    const val STATIC_X_LOW = 0.5f
    const val STATIC_Y = 0.22f
    const val STATIC_Y_LOW = -0.05f
    const val RING_SHRINK_W = 0.82f
    const val RING_SHRINK_H = 0.86f

    // `.dot.hinted` (small round swatches) and `.choice.hinted` (cards).
    const val DOT_RING = 5f
    const val DOT_BLUR = 22f
    const val DOT_SPREAD = 6f
    const val DOT_GLOW_ALPHA = 0.8f
    const val CARD_RING = 7f
    const val CARD_BLUR = 36f
    const val CARD_SPREAD = 10f
    const val CARD_GLOW_ALPHA = 0.75f
    const val SMALL_RING_BOX = 100f
}

private val RingColor = Color(0xF2FFEC8C)
private val GlowColor = Color(0xA6FFD65A)
private val SoftRingColor = Color(0xFFFFE27A)
private val PulseEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/**
 * The hint (player.js `hint()` and `clearHint()`): after the hint timer every [HintSpot] of the moment glows (a ring
 * and a soft halo around a see-through inside, pulsing; swatches and cards get a still ring), and the finger taps the
 * first spot not yet done, twice, then hides. A choose page gets rings and no finger. The glow stays until [clear].
 *
 * Goldens run with `LocalAnimateScene` false: then there is no tapping and the finger is placed still beside the
 * first spot (player.js's `SHOT` branch), so the picture does not depend on time.
 */
class Hints(
    val finger: StageFinger = StageFinger(),
) {
    /** True from the hint timer until the moment is done. */
    var shown by mutableStateOf(false)
        private set

    /** The targets the hint points at, while [shown]. */
    var targets: List<TargetRef> by mutableStateOf(emptyList())
        private set

    /** The spots the glow is drawn on, while [shown]. */
    var spots: List<HintSpot> by mutableStateOf(emptyList())
        private set

    /** Set by [Overlay] from `LocalAnimateScene`: false freezes everything for goldens. */
    private var animate = true
    private var moment: HelpMoment? = null
    private var momentScope: HelpScope? = null
    private var tapJob: Job? = null

    /**
     * Shows the hint. With [coroutines] (the host's, so virtual time works in tests) the finger taps; without it
     * only the glow shows.
     */
    fun show(
        moment: HelpMoment,
        scope: HelpScope,
        coroutines: CoroutineScope? = null,
    ) {
        this.moment = moment
        momentScope = scope
        targets = moment.hintTargets(scope)
        spots = moment.hintSpots(scope)
        shown = true
        if (moment.spec is HelpSpec.Choose) return
        if (!animate) {
            placeStaticFinger()
        } else if (coroutines != null) {
            tapJob?.cancel()
            tapJob = coroutines.launch { tapTwice() }
        }
    }

    private suspend fun tapTwice() {
        repeat(GlowConst.TAPS) {
            val m = moment
            val s = momentScope
            val all = if (m != null && s != null) m.hintSpots(s) else emptyList()
            val spot = all.firstOrNull { !it.done } ?: all.firstOrNull()
            if (spot != null) {
                finger.tap(spot.center, keep = true)
                delay(GlowConst.TAP_GAP_MS)
            }
        }
        finger.hide()
    }

    private fun placeStaticFinger() {
        val spot = spots.firstOrNull { !it.done } ?: spots.firstOrNull() ?: return
        val w = if (spot.style == HintStyle.RING) spot.size.width * GlowConst.RING_SHRINK_W else spot.size.width
        val h = if (spot.style == HintStyle.RING) spot.size.height * GlowConst.RING_SHRINK_H else spot.size.height
        val low = spot.center.y > GlowConst.LOW_Y
        finger.place(
            Offset(
                spot.center.x + w * (if (low) GlowConst.STATIC_X_LOW else GlowConst.STATIC_X),
                spot.center.y + h * (if (low) GlowConst.STATIC_Y_LOW else GlowConst.STATIC_Y),
            ),
            if (low) FingerConst.LOW_ROTATION else 0f,
        )
    }

    fun clear() {
        tapJob?.cancel()
        tapJob = null
        shown = false
        targets = emptyList()
        spots = emptyList()
        moment = null
        momentScope = null
        finger.hide()
    }

    private var pulseState: State<Float>? = null

    private fun friendBounds(): List<Rect> {
        val scope = momentScope ?: return emptyList()
        // Every friend on stage, not only the hint targets: a drag's destination friend is a spot too (DragMoment),
        // and friendGlow draws it behind that friend, so the overlay must skip it (one glow, not two).
        return scope.refs
            .all()
            .filterIsInstance<TargetRef.Friend>()
            .mapNotNull { scope.refs.bounds(it) }
    }

    /** True when [spot] sits on a friend, whose glow [friendGlow] draws behind the friend instead of the overlay. */
    internal fun isFriendSpot(spot: HintSpot): Boolean =
        friendBounds().any {
            (it.center - spot.center).getDistance() <
                1f
        }

    /**
     * The hint glow of friend [id], drawn behind the friend (player.css `.glow::before` is the friend element's first
     * child), so ears and tails that stick out of the ring cover it. Put it on the friend's own box through the scene's
     * `friendModifier`. Draws nothing while the hint is not shown or [id] is not a hint target. Everything is read in
     * the draw phase.
     */
    fun friendGlow(id: String): Modifier =
        Modifier.drawBehind {
            val scope = momentScope
            val bounds = scope?.refs?.bounds(TargetRef.Friend(id))
            val spot =
                if (shown &&
                    bounds != null
                ) {
                    spots.firstOrNull { (it.center - bounds.center).getDistance() < 1f }
                } else {
                    null
                }
            if (spot != null && bounds != null) {
                val k = size.width / bounds.width
                val p = pulseState?.value ?: 1f
                val w = maxOf(spot.size.width, GlowConst.MIN_W) * k
                val h = maxOf(spot.size.height, GlowConst.MIN_H) * k
                val rect = Rect(Offset((size.width - w) / 2f, (size.height - h) / 2f), Size(w, h))
                val s =
                    if (pulseState ==
                        null
                    ) {
                        1f
                    } else {
                        GlowConst.SCALE_LOW + (GlowConst.SCALE_HIGH - GlowConst.SCALE_LOW) * p
                    }
                val a = if (pulseState == null) 1f else GlowConst.OPACITY_LOW + (1f - GlowConst.OPACITY_LOW) * p
                scale(s, s, rect.center) {
                    drawHalo(
                        rect,
                        k,
                        GlowConst.RING,
                        GlowConst.SPREAD,
                        GlowConst.BLUR,
                        GlowColor.copy(alpha = GlowColor.alpha * a),
                        RingColor.copy(alpha = RingColor.alpha * a),
                        null,
                    )
                }
            }
        }

    /** Draws the glow and the one stage finger. */
    @Composable
    fun Overlay(
        @Suppress("UnusedParameter") scope: HelpScope,
    ) {
        val animating = LocalAnimateScene.current
        SideEffect { animate = animating }
        if (shown) {
            // The spots are read again here so a moving item (drag) or a counted one keeps its glow in place.
            val live = moment?.let { m -> momentScope?.let { m.hintSpots(it) } }?.takeIf { it.isNotEmpty() } ?: spots
            val pulse = if (animating) rememberPulse() else null
            SideEffect { pulseState = pulse }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val unit = maxWidth / ArtGeometry.STAGE_W
                // A friend's glow is drawn behind the friend, inside the scene (friendGlow), not over it.
                live.forEach { spot -> if (!isFriendSpot(spot)) SpotGlow(spot, unit, pulse) }
            }
        } else {
            SideEffect { pulseState = null }
        }
        finger.Draw()
    }
}

@Composable
private fun rememberPulse(): State<Float> {
    val t = rememberInfiniteTransition()
    // Returned as a State and read in graphicsLayer {} only, so a pulse frame redraws and does not recompose.
    return t.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(GlowConst.PULSE_MS, easing = PulseEasing), RepeatMode.Reverse),
    )
}

@Composable
private fun SpotGlow(
    spot: HintSpot,
    unit: Dp,
    pulse: State<Float>?,
) {
    val glow = spot.style == HintStyle.GLOW
    val w = if (glow) maxOf(spot.size.width, GlowConst.MIN_W) else spot.size.width
    val h = if (glow) maxOf(spot.size.height, GlowConst.MIN_H) else spot.size.height
    val boxW = w + 2 * GlowConst.MARGIN
    val boxH = h + 2 * GlowConst.MARGIN
    Box(
        Modifier
            .offset(unit * (spot.center.x - boxW / 2f), unit * (spot.center.y - boxH / 2f))
            .size(unit * boxW, unit * boxH)
            .graphicsLayer {
                if (glow && pulse != null) {
                    val p = pulse.value
                    alpha = GlowConst.OPACITY_LOW + (1f - GlowConst.OPACITY_LOW) * p
                    val s = GlowConst.SCALE_LOW + (GlowConst.SCALE_HIGH - GlowConst.SCALE_LOW) * p
                    scaleX = s
                    scaleY = s
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / boxW
            val rect = Rect(Offset(GlowConst.MARGIN * k, GlowConst.MARGIN * k), Size(w * k, h * k))
            if (glow) {
                drawHalo(rect, k, GlowConst.RING, GlowConst.SPREAD, GlowConst.BLUR, GlowColor, RingColor, null)
            } else {
                val small = minOf(w, h) < GlowConst.SMALL_RING_BOX
                val radius = (spot.radius ?: (minOf(w, h) / 2f)) * k
                if (small) {
                    drawHalo(
                        rect,
                        k,
                        GlowConst.DOT_RING,
                        GlowConst.DOT_SPREAD,
                        GlowConst.DOT_BLUR,
                        GlowColor.copy(alpha = GlowConst.DOT_GLOW_ALPHA),
                        SoftRingColor,
                        radius,
                    )
                } else {
                    drawHalo(
                        rect,
                        k,
                        GlowConst.CARD_RING,
                        GlowConst.CARD_SPREAD,
                        GlowConst.CARD_BLUR,
                        GlowColor.copy(alpha = GlowConst.CARD_GLOW_ALPHA),
                        SoftRingColor,
                        radius,
                    )
                }
            }
        }
    }
}

/** One stacked layer of a halo: the element's shape grown by [grow] units, drawn with [alpha]. */
internal class HaloLayer(
    val grow: Float,
    val alpha: Float,
)

/** The standard normal CDF (Abramowitz and Stegun 7.1.26, error under 1.5e-7). */
internal fun normalCdf(x: Float): Float {
    val z = abs(x) / sqrt(2f)
    val t = 1f / (1f + 0.3275911f * z)
    val poly = t * (0.254829592f + t * (-0.284496736f + t * (1.421413741f + t * (-1.453152027f + t * 1.061405429f))))
    val erf = 1f - poly * exp(-z * z)
    return if (x >= 0f) 0.5f * (1f + erf) else 0.5f * (1f - erf)
}

/** What a CSS `box-shadow` of [spread] and [blur] (sigma = blur / 2) and [alpha] shows [distance] outside the edge. */
internal fun haloTarget(
    distance: Float,
    spread: Float,
    blur: Float,
    alpha: Float,
): Float = alpha * normalCdf((spread - distance) / (blur / 2f))

/** The alpha the layers add up to [distance] units outside the element's edge. */
internal fun haloAlphaAt(
    layers: List<HaloLayer>,
    distance: Float,
): Float {
    var clear = 1f
    for (l in layers) if (l.grow > distance) clear *= 1f - l.alpha
    return 1f - clear
}

/**
 * The stacked layers of a CSS box-shadow glow outside the element. The shadow is the shape grown by [spread] and
 * blurred with a Gaussian of sigma [blur] / 2, so at distance d outside the edge it is
 * `alpha * cdf((spread - d) / sigma)`: soft near the element and long-tailed. The layers sit at even steps from the
 * edge to three sigma past the spread, and each one's alpha is chosen from the outermost inwards so that the stack
 * matches that curve in the middle of its step.
 */
internal fun haloLayers(
    spread: Float,
    blur: Float,
    alpha: Float,
    count: Int = GlowConst.LAYERS,
): List<HaloLayer> {
    val reach = spread + 1.5f * blur
    val step = reach / count
    val layers = ArrayList<HaloLayer>(count)
    var coverBeyond = 0f
    for (i in count downTo 1) {
        val cover = haloTarget((i - 0.5f) * step, spread, blur, alpha).coerceAtLeast(coverBeyond)
        val layerAlpha = if (coverBeyond >= 1f) 0f else 1f - (1f - cover) / (1f - coverBeyond)
        layers.add(HaloLayer(i * step, layerAlpha))
        coverBeyond = cover
    }
    return layers.reversed()
}

/**
 * CSS `box-shadow: 0 0 0 ring ringColor, 0 0 blur spread glowColor` around [rect], with nothing drawn inside it:
 * [radius] null is an ellipse, else a rounded rectangle. The blur is stacked layers, so both platforms look alike.
 */
@Suppress("LongParameterList")
private fun DrawScope.drawHalo(
    rect: Rect,
    k: Float,
    ring: Float,
    spread: Float,
    blur: Float,
    glowColor: Color,
    ringColor: Color,
    radius: Float?,
) {
    fun shape(grow: Float): Path {
        val r = rect.inflate(grow)
        return Path().apply {
            if (radius == null) {
                addOval(r)
            } else {
                addRoundRect(RoundRect(r, CornerRadius((radius + grow).coerceAtLeast(0f))))
            }
        }
    }
    clipPath(shape(0f), ClipOp.Difference) {
        for (layer in haloLayers(spread, blur, glowColor.alpha)) {
            drawPath(shape(layer.grow * k), glowColor.copy(alpha = layer.alpha))
        }
    }
    val mid = ring / 2f * k
    drawPath(shape(mid), ringColor, style = Stroke(ring * k))
}
