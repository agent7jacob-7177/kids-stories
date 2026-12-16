@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.delay
import kotlin.math.hypot

private object RubConst {
    const val RUB_GOAL = 650f
    const val RUB_SPARK_EVERY = 40f
    const val RUB_REACH = 30f
    const val RUB_AUTO_MS = 1700L
    const val RUB_AUTO_SWINGS = 8
    const val RUB_BLISS_MS = 1300L
    const val RING_TOP_RISE = 40f
}

/** player.js `HELPS.rub`: rub back and forth over the friend or prop; a ring above it fills as you go. */
class RubMoment(
    override val spec: HelpSpec.Rub,
    private val env: HelpEnv,
) : HelpMoment {
    private val ref = env.refOf(spec.target)
    private var dist by mutableFloatStateOf(0f)
    private var lastSpark = 0f
    private var rubbing = false
    private var finished by mutableStateOf(false)
    private var completedAt: Offset? by mutableStateOf(null)

    @Composable
    override fun Overlay(scope: HelpScope) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val k = ArtGeometry.STAGE_W / constraints.maxWidth.toFloat()
            Box(
                Modifier.fillMaxSize().observePointers(
                    onMove = { pos, delta -> rub(scope, pos * k, delta.getDistance() * k) },
                    onUp = { rubbing = false },
                ),
            )
            if (dist > 0f && !finished) {
                val box = scope.refs.bounds(ref)
                if (box !=
                    null
                ) {
                    Ring(
                        box.center.x,
                        box.top + 30f - RubConst.RING_TOP_RISE,
                        (dist / RubConst.RUB_GOAL).coerceIn(0f, 1f),
                    )
                }
            }
        }
        val at = completedAt
        if (at != null && env.bedtime) {
            LaunchedEffect(at) {
                delay(RubConst.RUB_BLISS_MS)
                env.fx.zzz(at)
            }
        }
    }

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean {
        if (target != ref) return false
        scope.scopeCenter()?.let { env.fx.sparkles(it, 2) }
        return true
    }

    private fun HelpScope.scopeCenter() = env.fx.centerOf(refs, ref)

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(ref)

    override suspend fun auto(scope: HelpScope) {
        val c = scope.scopeCenter() ?: return
        // player.js: one point at the left, then eight swings between x-55 and x+55 with a little up and down.
        val points =
            listOf(Offset(c.x - 55f, c.y)) +
                List(RubConst.RUB_AUTO_SWINGS) { i ->
                    Offset(c.x + (if (i % 2 == 1) -55f else 55f), c.y + (i % 3) * 10f - 10f)
                }
        var last = points.first()
        rubbing = true
        scope.finger.path(points, RubConst.RUB_AUTO_MS) { p ->
            if (!finished) rub(scope, p, hypot(p.x - last.x, p.y - last.y))
            last = p
        }
        rubbing = false
        if (!finished) complete(scope)
    }

    /** One drag step of [d] units with the finger at [at] (stage units). */
    private fun rub(
        scope: HelpScope,
        at: Offset,
        d: Float,
    ) {
        if (finished) return
        val box = scope.refs.bounds(ref)
        if (!rubbing && (box == null || !box.inflate(RubConst.RUB_REACH).contains(at))) return
        rubbing = true
        dist += d
        if (dist - lastSpark > RubConst.RUB_SPARK_EVERY) {
            lastSpark = dist
            env.fx.sparkles(at, 1)
            scope.sounds.play(Sfx.BRUSH)
        }
        if (dist >= RubConst.RUB_GOAL) complete(scope)
    }

    private fun complete(scope: HelpScope) {
        if (finished) return
        finished = true
        val r = ref
        if (r is TargetRef.Friend) {
            env.fx.centerOf(scope.refs, r)?.let { env.fx.hearts(it, 3) }
            scope.sounds.play(Sfx.PURR)
            completedAt = env.fx.topOf(scope.refs, r)
        } else if (r is TargetRef.Prop) {
            env.poke(scope.refs, scope.sounds, r.kind, strong = true)
        }
        scope.complete(HelpResult.Done)
    }
}

/** player.js `.ring`: a white track with a yellow arc that fills from the top. */
@Composable
private fun Ring(
    cx: Float,
    cy: Float,
    progress: Float,
) {
    Canvas(Modifier.fillMaxSize()) {
        val k = size.width / ArtGeometry.STAGE_W
        val r = 50f * k
        val stroke = 10f * k
        val centre = Offset(cx * k, cy * k)
        val topLeft = Offset(centre.x - r, centre.y - r)
        drawCircle(Color.White.copy(alpha = .6f), r, centre, style = Stroke(stroke))
        drawArc(
            Color(0xFFFFD54A),
            -90f,
            360f * progress,
            false,
            topLeft,
            Size(2 * r, 2 * r),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}
