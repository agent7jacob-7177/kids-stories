@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private object ColorConst {
    const val MIN_X = 140f
    const val MAX_X = 1040f
    const val MIN_Y = 150f
    const val RISE_ABOVE_PROP = 66f
    const val DOT_SIZE = 66f
    const val DOT_BORDER = 5f
    const val DOT_OUTLINE = 2f
    const val DOT_LIP = 6f
    const val DOT_GAP = 16f
    const val PILL_PAD_X = 16f
    const val PILL_PAD_Y = 12f
    const val MIN_HIT_DP = 96f
    const val PICK_SPARKLES = 6
    const val POP_MS = 450
    const val UNKNOWN_COLOR = 0xFFCCCCCCL
}

/**
 * player.js `HELPS.color`: shows a floating pill of colour swatches above the target prop; tapping a swatch
 * recolours the target (via engine memory) and fills `{color}` with the raw kit colour id.
 */
class ColorMoment(
    override val spec: HelpSpec.Color,
    private val env: HelpEnv,
) : HelpMoment {
    private val ref: TargetRef = env.refOf(spec.target)
    private var picked by mutableStateOf(false)
    private var pressedIndex by mutableIntStateOf(-1)

    @Suppress("LongMethod")
    @Composable
    override fun Overlay(scope: HelpScope) {
        if (picked || spec.options.isEmpty()) return
        var resolvedCenter by remember(ref, scope.refs) { mutableStateOf(scope.refs.bounds(ref)?.center) }
        val center = scope.refs.bounds(ref)?.center ?: resolvedCenter
        if (center == null) {
            LaunchedEffect(ref, scope.refs) {
                while (resolvedCenter == null) {
                    withFrameNanos { }
                    resolvedCenter = scope.refs.bounds(ref)?.center
                }
            }
            return
        }

        val animate = LocalAnimateScene.current
        val pop = remember { Animatable(if (animate) 0f else 1f) }
        LaunchedEffect(animate) {
            if (animate) {
                pop.animateTo(1f, tween(ColorConst.POP_MS, easing = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)))
            } else {
                pop.snapTo(1f)
            }
        }

        val anchor = anchorFor(center)
        val px = anchor.x
        val py = anchor.y

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val unit = maxWidth / ArtGeometry.STAGE_W
            val count = spec.options.size
            val dotSize = unit * ColorConst.DOT_SIZE
            val dotGap = unit * ColorConst.DOT_GAP
            val dotStep = dotSize + dotGap
            val pillW =
                unit * (ColorConst.PILL_PAD_X * 2f + ColorConst.DOT_SIZE * count + ColorConst.DOT_GAP * (count - 1))
            val pillH = unit * (ColorConst.PILL_PAD_Y * 2f + ColorConst.DOT_SIZE)
            val hitHalf = max((ColorConst.MIN_HIT_DP / 2f).dp, dotSize / 2f)
            val hitW = max(pillW, dotStep * (count - 1) + hitHalf * 2f)
            val hitH = max(pillH, hitHalf * 2f)

            val density = LocalDensity.current
            val dotStepPx = with(density) { dotStep.toPx() }
            val hitHalfPx = with(density) { hitHalf.toPx() }
            val coroutines = rememberCoroutineScope()

            Box(
                Modifier
                    .offset(unit * px - hitW / 2f, unit * py - hitH / 2f)
                    .size(hitW, hitH)
                    .pointerInput(spec.options, dotStepPx, hitHalfPx) {
                        detectTapGestures(
                            onPress = { pos ->
                                val hit = nearestSwatchIndex(pos, size, count, dotStepPx, hitHalfPx)
                                if (hit >= 0) {
                                    pressedIndex = hit
                                    tryAwaitRelease()
                                    pressedIndex = -1
                                }
                            },
                            onTap = { pos ->
                                val hit = nearestSwatchIndex(pos, size, count, dotStepPx, hitHalfPx)
                                if (hit >= 0) coroutines.launch { pick(spec.options[hit], scope) }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier
                        .size(pillW, pillH)
                        .graphicsLayer {
                            val p = pop.value
                            alpha = p.coerceIn(0f, 1f)
                            val s = 0.3f + 0.7f * p
                            scaleX = s
                            scaleY = s
                        }.drawBehind {
                            val radius = size.height / 2f
                            val u = size.height / (ColorConst.PILL_PAD_Y * 2f + ColorConst.DOT_SIZE)
                            drawRoundShadow(
                                Color.Black.copy(alpha = 0.20f),
                                dy = 14f * u,
                                blur = 30f * u,
                                radius = radius,
                            )
                            drawRoundRect(
                                Color.Black.copy(alpha = 0.08f),
                                topLeft = Offset(0f, 8f * u),
                                size = size,
                                cornerRadius = CornerRadius(radius),
                            )
                            drawRoundRect(
                                Color.White.copy(alpha = 0.95f),
                                size = size,
                                cornerRadius = CornerRadius(radius),
                            )
                        }.padding(horizontal = unit * ColorConst.PILL_PAD_X, vertical = unit * ColorConst.PILL_PAD_Y),
                    horizontalArrangement = Arrangement.spacedBy(dotGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    spec.options.forEachIndexed { index, colorId ->
                        SwatchDot(
                            colorId = colorId,
                            size = dotSize,
                            pressed = pressedIndex == index,
                            onSemanticClick = { pick(colorId, scope) },
                        )
                    }
                }
            }
        }
    }

    /** Where the pill's centre is for a target centred at [center] (player.js: `place(pal, ...)`). */
    internal fun anchorFor(center: Offset): Offset {
        val propH = ArtGeometry.PROPS[spec.target]?.h ?: 0f
        return Offset(
            center.x.coerceIn(ColorConst.MIN_X, ColorConst.MAX_X),
            (center.y - propH / 2f - ColorConst.RISE_ABOVE_PROP).coerceAtLeast(ColorConst.MIN_Y),
        )
    }

    /** The centre of each swatch, in stage units: the row is centred on the pill's anchor. */
    internal fun swatchCenters(center: Offset): List<Offset> {
        val anchor = anchorFor(center)
        val step = ColorConst.DOT_SIZE + ColorConst.DOT_GAP
        val count = spec.options.size
        return List(count) { Offset(anchor.x + (it - (count - 1) / 2f) * step, anchor.y) }
    }

    internal fun pick(
        color: String,
        scope: HelpScope,
    ) {
        if (picked || color !in spec.options) return
        picked = true
        env.fx.centerOf(scope.refs, ref)?.let { env.fx.sparkles(it, ColorConst.PICK_SPARKLES) }
        scope.sounds.play(Sfx.SPARKLE)
        scope.complete(HelpResult.ColorPicked(color))
    }

    // Scene taps outside the swatches do not pick a colour and pass through to normal stage reactions.
    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean = false

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(ref)

    override fun hintSpots(scope: HelpScope): List<HintSpot> {
        val center = scope.refs.bounds(ref)?.center
        val box = Size(ColorConst.DOT_SIZE, ColorConst.DOT_SIZE)
        return if (picked ||
            center == null
        ) {
            emptyList()
        } else {
            swatchCenters(center).map { HintSpot(it, box, HintStyle.RING) }
        }
    }

    override suspend fun auto(scope: HelpScope) {
        val first = spec.options.firstOrNull() ?: return
        scope.fingerTap(
            scope.refs
                .bounds(ref)
                ?.center
                ?.let { swatchCenters(it).first() },
        )
        pick(first, scope)
    }
}

@Composable
private fun SwatchDot(
    colorId: String,
    size: Dp,
    pressed: Boolean,
    onSemanticClick: () -> Unit,
) {
    val animate = LocalAnimateScene.current
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed, animate) {
        if (!animate) {
            scale.snapTo(1f)
        } else if (pressed) {
            scale.animateTo(0.88f, tween(70))
        } else {
            scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        }
    }
    val swatchColor = Color(ArtGeometry.PAINT[colorId] ?: ColorConst.UNKNOWN_COLOR)
    Canvas(
        Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }.semantics {
                contentDescription = colorId
                role = Role.Button
                onClick(label = colorId) {
                    onSemanticClick()
                    true
                }
            },
    ) {
        val k = this.size.width / ColorConst.DOT_SIZE
        val r = this.size.width / 2f
        val c = Offset(r, r)
        drawCircle(Color.Black.copy(alpha = 0.12f), radius = r + ColorConst.DOT_OUTLINE * k, center = c)
        drawCircle(Color.White, radius = r, center = c)
        val innerR = r - ColorConst.DOT_BORDER * k
        drawCircle(swatchColor, radius = innerR, center = c)
        drawBottomLip(c, innerR, ColorConst.DOT_LIP * k)
    }
}

private fun DrawScope.drawBottomLip(
    centre: Offset,
    radius: Float,
    lip: Float,
) {
    val full =
        Path().apply {
            addOval(Rect(centre.x - radius, centre.y - radius, centre.x + radius, centre.y + radius))
        }
    val shifted =
        Path().apply {
            addOval(Rect(centre.x - radius, centre.y - radius - lip, centre.x + radius, centre.y + radius - lip))
        }
    val crescent = Path.combine(PathOperation.Difference, full, shifted)
    drawPath(crescent, Color.Black.copy(alpha = 0.12f))
}

private fun nearestSwatchIndex(
    pos: Offset,
    boxSize: IntSize,
    count: Int,
    dotStepPx: Float,
    hitHalfPx: Float,
): Int {
    if (count <= 0 || abs(pos.y - boxSize.height / 2f) > hitHalfPx) return -1
    val firstX = boxSize.width / 2f - dotStepPx * (count - 1) / 2f
    var best = -1
    var bestDx = Float.MAX_VALUE
    for (i in 0 until count) {
        val dx = abs(pos.x - (firstX + i * dotStepPx))
        if (dx <= hitHalfPx && dx < bestDx) {
            bestDx = dx
            best = i
        }
    }
    return best
}
