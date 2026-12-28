@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.sound.countChime
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import com.code7.kidsstories.text.hiddenFromReaders
import com.code7.kidsstories.text.largeText
import kotlinx.coroutines.delay

private object CountConst {
    const val BADGE_SIZE = 64f
    const val FONT_SIZE = 38f
    const val NUMBER_RISE = 26f

    /** With enlarged text the badge grows with its number, up to this many units across. */
    const val MAX_BADGE_SIZE = 96f
    const val SHADOW_DY = 6f
    const val SHADOW_ALPHA = 0.12f
    const val POP_MS = 500
    const val AUTO_GAP_MS = 250L
}

private val NumberInk = Color(0xFFE8590C)

/**
 * player.js `HELPS.count` and `numberAt`: tap each prop of [HelpSpec.Count.kind] in any order to count them up;
 * each new item gets its number badge (`1`, `2`, ...) and plays the chime for its number (`countChime`, rising)
 * plus the prop's poke sound. Completes when every item is counted.
 */
@Suppress("TooManyFunctions")
class CountMoment(
    override val spec: HelpSpec.Count,
    private val env: HelpEnv,
) : HelpMoment {
    private val counted = mutableStateMapOf<Int, Int>()
    private var completed by mutableStateOf(false)

    internal fun numberFor(propIndex: Int): Int? = counted[propIndex]

    /** player.css `.prop.counted`: every counted prop glows. Snapshot state, so the scene redraws. */
    override val glowProps: Set<TargetRef.Prop>
        get() = counted.keys.mapTo(HashSet()) { TargetRef.Prop(spec.kind, it) }

    @Composable
    override fun Overlay(scope: HelpScope) {
        if (counted.isEmpty()) return
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val unit = maxWidth / ArtGeometry.STAGE_W
            for ((index, number) in counted) {
                key(index) {
                    NumberBadge(
                        ref = TargetRef.Prop(spec.kind, index),
                        number = number,
                        unit = unit,
                        scope = scope,
                    )
                }
            }
        }
    }

    @Composable
    private fun NumberBadge(
        ref: TargetRef.Prop,
        number: Int,
        unit: Dp,
        scope: HelpScope,
    ) {
        val top = rememberResolvedTop(env.fx, ref, scope.refs) ?: return
        val p = rememberPopProgress()
        val scale = 0.3f + 0.7f * p
        val font = fredokaFontFamily()
        val fit =
            largeText(
                listOf(number.toString()),
                TextStyle(fontFamily = font, fontWeight = FontWeight.Bold),
                (unit * CountConst.FONT_SIZE).value,
                maxWidth = unit * CountConst.MAX_BADGE_SIZE,
                maxHeight = unit * CountConst.MAX_BADGE_SIZE,
            )
        val badgeSize = unit * minOf(CountConst.BADGE_SIZE * fit.factor, CountConst.MAX_BADGE_SIZE)
        val radius = badgeSize / 2f
        val atDefault = with(LocalDensity.current) { (unit * CountConst.FONT_SIZE).toSp() }

        Box(
            Modifier
                .offset(
                    unit * top.x - radius,
                    unit * (top.y - ArtGeometry.PROP_PAD - CountConst.NUMBER_RISE) - radius,
                ).size(badgeSize)
                .graphicsLayer {
                    alpha = p.coerceIn(0f, 1f)
                    scaleX = scale
                    scaleY = scale
                },
            contentAlignment = Alignment.Center,
        ) {
            BadgeCircle()
            Text(
                text = number.toString(),
                modifier = Modifier.hiddenFromReaders(),
                style =
                    TextStyle(
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (fit.enlarged) fit.fontSize else atDefault,
                        lineHeight = if (fit.enlarged) fit.lineHeight else TextUnit.Unspecified,
                        color = NumberInk,
                        textAlign = TextAlign.Center,
                    ),
                softWrap = false,
            )
        }
    }

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean {
        if (target !is TargetRef.Prop || target.kind != spec.kind || target !in targets(scope.refs)) return false
        hit(target, scope)
        return true
    }

    override fun hintTargets(scope: HelpScope): List<TargetRef> = targets(scope.refs)

    override fun accessibleTargets(refs: SceneRefs): Set<TargetRef> = targets(refs).toSet()

    override fun targetState(ref: TargetRef): String? =
        (ref as? TargetRef.Prop)
            ?.takeIf { it.kind == spec.kind }
            ?.let { numberFor(it.index) }
            ?.let { "counted $it" }

    override fun hintSpots(scope: HelpScope): List<HintSpot> =
        targets(scope.refs).mapNotNull { scope.spotFor(it, done = it.index in counted) }

    override suspend fun auto(scope: HelpScope) {
        for (target in targets(scope.refs)) {
            if (completed) break
            autoStep(target, scope)
        }
        scope.finger.hide()
    }

    private suspend fun autoStep(
        target: TargetRef.Prop,
        scope: HelpScope,
    ) {
        if (target.index in counted) return
        scope.fingerTap(env.fx.centerOf(scope.refs, target), keep = true)
        if (completed) return
        hit(target, scope)
        if (!completed) delay(CountConst.AUTO_GAP_MS)
    }

    private fun targets(refs: SceneRefs): List<TargetRef.Prop> {
        val onStage =
            refs
                .all()
                .filterIsInstance<TargetRef.Prop>()
                .filter { it.kind == spec.kind }
                .sortedBy { it.index }
        return when {
            spec.n > 0 && onStage.size >= spec.n -> onStage.take(spec.n)
            spec.n > 0 -> (0 until spec.n).map { TargetRef.Prop(spec.kind, it) }
            else -> onStage
        }
    }

    private fun hit(
        target: TargetRef.Prop,
        scope: HelpScope,
    ) {
        if (completed || target.index in counted) return
        val number = counted.size + 1
        counted[target.index] = number
        scope.sounds.play(countChime(number))
        env.poke(scope.refs, scope.sounds, spec.kind, strong = false)
        if (counted.size >= targets(scope.refs).size) {
            completed = true
            scope.complete(HelpResult.Done)
        }
    }
}

@Composable
private fun rememberResolvedTop(
    fx: HelpFx,
    ref: TargetRef.Prop,
    refs: SceneRefs,
): Offset? {
    var resolved by remember(ref, refs) { mutableStateOf(fx.topOf(refs, ref)) }
    val top = fx.topOf(refs, ref) ?: resolved
    if (top == null) {
        LaunchedEffect(ref, refs) {
            while (resolved == null) {
                withFrameNanos { }
                resolved = fx.topOf(refs, ref)
            }
        }
    }
    return top
}

@Composable
private fun rememberPopProgress(): Float {
    val animate = LocalAnimateScene.current
    val pop = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(animate) {
        if (animate) {
            pop.animateTo(1f, tween(CountConst.POP_MS, easing = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)))
        } else {
            pop.snapTo(1f)
        }
    }
    return pop.value
}

@Composable
private fun BadgeCircle() {
    Canvas(Modifier.fillMaxSize()) {
        val u = size.width / CountConst.BADGE_SIZE
        val r = size.width / 2f
        drawCircle(
            color = Color.Black.copy(alpha = CountConst.SHADOW_ALPHA),
            radius = r,
            center = Offset(r, r + CountConst.SHADOW_DY * u),
        )
        drawCircle(
            color = Color.White,
            radius = r,
            center = Offset(r, r),
        )
    }
}
