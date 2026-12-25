@file:Suppress("MagicNumber")

package com.code7.kidsstories.stage

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.art.generated.Pt
import com.code7.kidsstories.engine.GivenLook
import org.jetbrains.compose.resources.painterResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** art.js `peekAt` and player.css `@keyframes peek`: where a hidden friend sits and how it peeks. */
internal object PeekMotion {
    /** At rest the eyes are this far below the hiding prop's top edge (task 2424); [RISE] brings them over it. */
    const val SINK = 8f

    /** With no hiding prop on the page, the friend just stands this far low. */
    const val DROP = 34f

    /** It rises this far, 75% through each 2.8 s cycle, and is back down at 60% and 100%. */
    const val RISE = 16f
    const val CYCLE_MS = 2800f
    private const val UP_START = 0.6f
    private const val UP_TOP = 0.75f

    /** How far above rest the friend is at [ms] (0 to [RISE], upward). Each keyframe step eases in and out. */
    fun lift(ms: Long): Float {
        val c = ms / CYCLE_MS % 1f
        return RISE *
            when {
                c < UP_START -> 0f
                c < UP_TOP -> DriftEasing.transform((c - UP_START) / (UP_TOP - UP_START))
                else -> 1f - DriftEasing.transform((c - UP_TOP) / (1f - UP_TOP))
            }
    }

    /** Offset from the friend's resting place, in stage units, down positive. [animate] false is the golden's rest. */
    fun offsetY(
        ms: Long,
        animate: Boolean,
    ): Float = if (animate) -lift(ms) else 0f
}

/** player.js `reveal`: the friend goes from behind its prop to the free spot over 650 ms, ease-in-out. */
internal object RevealArc {
    const val MS = 650
    const val APEX = 110f

    /**
     * Where the friend's feet are at fraction [t] (0 to 1) of the time. Like the prototype's three keyframes
     * (start, the midpoint of the x range at [APEX] above the higher end, end), eased as a whole.
     */
    fun at(
        from: Pt,
        to: Pt,
        t: Float,
    ): Pt {
        val e = DriftEasing.transform(t.coerceIn(0f, 1f))
        val mid = Pt((from.x + to.x) / 2f, minOf(from.y, to.y) - APEX)
        return if (e < 0.5f) lerp(from, mid, e * 2f) else lerp(mid, to, e * 2f - 1f)
    }

    private fun lerp(
        a: Pt,
        b: Pt,
        f: Float,
    ) = Pt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
}

/**
 * Moves a friend that has just been revealed along [RevealArc] (`translation` from its landing place, read while
 * drawing). A friend with no [PlacedFriend.arcFrom], or a scene that does not animate, stays put.
 */
@Composable
internal fun Modifier.revealArc(
    f: PlacedFriend,
    ctx: SceneCtx,
): Modifier {
    val from = f.arcFrom ?: return this
    val to = Pt(f.x, f.y)
    val progress = remember { Animatable(if (ctx.animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (ctx.animate) progress.animateTo(1f, tween(RevealArc.MS, easing = LinearEasing))
    }
    return graphicsLayer {
        val p = RevealArc.at(from, to, progress.value)
        translationX = (p.x - to.x) * ctx.unitPx
        translationY = (p.y - to.y) * ctx.unitPx
    }
}

/**
 * A friend hiding behind its prop (player.css `.friend.hiding`): placed by its eyes against the prop's top edge, cut
 * off at [clipY] (stage units, the prop's base), no shadow, peeking up.
 */
@Composable
internal fun PeekingFriendItem(
    f: PlacedFriend,
    ctx: SceneCtx,
    clipY: Float?,
) {
    val w = ArtGeometry.FRIEND_BOX_W * f.scale
    val h = ArtGeometry.FRIEND_BOX_H * f.scale
    val box = ArtGeometry.FRIEND_VIEW_BOX
    val footFrac = -box[1] / box[3]
    val painter = painterResource(Art.friend(f.id, f.pose))
    val nightFilter = remember(ctx.night) { if (ctx.night && !ctx.indoors) nightFriendFilter() else null }
    Box(
        Modifier
            .offset(ctx.u(f.x - w / 2), ctx.u(f.y - h * footFrac))
            .size(ctx.u(w), ctx.u(h))
            .drawWithContent {
                if (clipY == null) {
                    drawContent()
                } else {
                    val cut = (clipY - (f.y - h * footFrac)) * ctx.unitPx
                    clipRect(-size.width, -size.height, size.width * 2, cut) { this@drawWithContent.drawContent() }
                }
            }.pop(ctx, SceneConstants.POP_DELAY_FRIENDS),
    ) {
        val mirrored = Modifier.fillMaxSize().graphicsLayer { scaleX = if (f.mirror) -1f else 1f }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationY = PeekMotion.offsetY(ctx.time.longValue, ctx.animate) * ctx.unitPx
            },
        ) {
            PaperImage(painter, ctx, mirrored, nightFilter, ShadowDepth.FRIEND)
            f.worn.firstOrNull { it.look == GivenLook.WORN }?.let { scarf ->
                Box(mirrored) { FriendScarf(f.id, scarf.color, painter, nightFilter) }
            }
            FriendHeldThings(f.worn, w, h, footFrac, ctx)
        }
    }
}

/** One step of a glow: tinted copies of the drawing [r] units out, in [color] at [alpha]. */
private class GlowRing(
    val r: Float,
    val color: Color,
    val alpha: Float,
)

// player.css `.prop.counted .pp`: drop-shadow(0 0 8px #fff6a0) drop-shadow(0 0 3px #fff). Modifier.blur does nothing
// before Android 12, so the blur is stood in for by tinted copies of the drawing at three distances.
private val GlowRings =
    listOf(
        GlowRing(8.5f, Color(0xFFFFF6A0), 0.16f),
        GlowRing(5.5f, Color(0xFFFFF6A0), 0.28f),
        GlowRing(2.5f, Color.White, 0.4f),
    )

/** The glow of a counted prop: drawn first, so the drawing and its paper shadow sit over it. */
@Composable
internal fun CountedGlow(
    painter: Painter,
    ctx: SceneCtx,
) {
    Box(Modifier.fillMaxSize()) {
        for (ring in GlowRings) {
            val tint = ColorFilter.tint(ring.color, BlendMode.SrcIn)
            for (i in 0 until SceneConstants.GLOW_DIRECTIONS) {
                val a = i * 2f * PI.toFloat() / SceneConstants.GLOW_DIRECTIONS
                Image(
                    painter,
                    null,
                    Modifier.fillMaxSize().graphicsLayer {
                        translationX = cos(a) * ring.r * ctx.unitPx
                        translationY = sin(a) * ring.r * ctx.unitPx
                    },
                    contentScale = ContentScale.FillBounds,
                    alpha = ring.alpha,
                    colorFilter = tint,
                )
            }
        }
    }
}

/** player.css `ffpulse` (ease-in-out): the firefly's glow goes .55, 1, .55 over 1.6 s. */
internal fun fireflyGlowAlpha(ms: Long): Float {
    val c = ms / SceneConstants.FIREFLY_PULSE_MS % 1f
    val p = DriftEasing.transform(if (c < 0.5f) c * 2f else 2f - c * 2f)
    return SceneConstants.FIREFLY_PULSE_MIN + (1f - SceneConstants.FIREFLY_PULSE_MIN) * p
}

/** player.css `glow` (ease-in-out): a lantern or window halo scales 1, 1.08, 1 over 3.2 s. */
internal fun haloPulseScale(ms: Long): Float {
    val c = ms / SceneConstants.HALO_PULSE_MS % 1f
    val p = DriftEasing.transform(if (c < 0.5f) c * 2f else 2f - c * 2f)
    return 1f + (SceneConstants.HALO_PULSE_SCALE - 1f) * p
}

/** The firefly with its glow pulsing (task 1482, split layers task 1522); the still drawing is [PaperImage] alone. */
@Composable
internal fun FireflyImage(ctx: SceneCtx) {
    Image(
        painterResource(Art.fireflyGlow),
        null,
        Modifier.fillMaxSize().graphicsLayer { alpha = fireflyGlowAlpha(ctx.time.longValue) },
        contentScale = ContentScale.FillBounds,
    )
    PaperImage(painterResource(Art.fireflyBody), ctx)
}
