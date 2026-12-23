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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.GrassRow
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

// Numbers here are ported from player.js and player.css (see SceneConstants for the named ones).

@Composable
internal fun SkyLayer(
    scene: Scene,
    geo: SettingGeo,
    ctx: SceneCtx,
    celestialBliss: Boolean = false,
) {
    val (top, bottom) = (geo.sky[scene.time] ?: geo.sky.values.first()).map { Color(it) }
    SceneLayer {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to top, SceneConstants.SKY_BOTTOM_STOP to bottom, 1f to bottom),
            ),
        )
        if (ctx.night) Twinkles(ctx)
        if (geo.clouds && scene.time == "day") SceneConstants.CLOUDS.forEach { Cloud(it, ctx) }
        val sun = geo.celestial[scene.time]
        if (sun != null && !ctx.night) Celestial(sun, ctx, celestialBliss)
    }
}

@Composable
private fun Celestial(
    c: CelestialGeo,
    ctx: SceneCtx,
    bliss: Boolean,
) {
    val box = Modifier.offset(ctx.u(c.x - c.size / 2), ctx.u(c.y - c.size / 2)).size(ctx.u(c.size))
    Box(box) {
        if (c.kind == "sun" && ctx.animate) {
            // player.css `.celestial .rays`: the rays turn once in 40 s about the sun's centre; the disc stays.
            Image(
                painterResource(Art.sunRays),
                null,
                Modifier.fillMaxSize().graphicsLayer {
                    rotationZ =
                        ctx.time.longValue % SceneConstants.SUN_SPIN_MS.toLong() / SceneConstants.SUN_SPIN_MS * 360f
                },
                contentScale = ContentScale.FillBounds,
            )
            Image(
                painterResource(Art.sunDisc(bliss)),
                null,
                Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
            )
        } else {
            val art =
                if (c.kind != "sun") {
                    Art.moon
                } else if (bliss) {
                    Art.sunBliss
                } else {
                    Art.sun
                }
            Image(painterResource(art), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
        TrackBounds(TargetRef.Celestial, SceneConstants.ORDER_CELESTIAL, ctx, Modifier.fillMaxSize())
    }
}

@Composable
private fun Cloud(
    c: SceneConstants.CloudSpec,
    ctx: SceneCtx,
) {
    val w = SceneConstants.CLOUD_BASE_W * c.scale
    val h = SceneConstants.CLOUD_BASE_H * c.scale
    Image(
        painterResource(Art.cloud),
        null,
        Modifier
            .offset(ctx.u(c.x - w / 2), ctx.u(c.y - h / 2))
            .size(ctx.u(w), ctx.u(h))
            .graphicsLayer {
                // player.css `drift`: back and forth over 110 units, ease-in-out, the duration set per cloud.
                val cycle = ctx.time.longValue / (c.driftSeconds * 1000f) % 2f
                val p = DriftEasing.transform(if (cycle < 1f) cycle else 2f - cycle)
                translationX =
                    (
                        SceneConstants.CLOUD_DRIFT_FROM +
                            (SceneConstants.CLOUD_DRIFT_TO - SceneConstants.CLOUD_DRIFT_FROM) * p
                    ) *
                    ctx.unitPx
            },
        contentScale = ContentScale.FillBounds,
    )
}

@Composable
private fun Twinkles(ctx: SceneCtx) {
    Canvas(Modifier.fillMaxSize()) {
        val k = size.width / ArtGeometry.STAGE_W
        for (i in 0 until SceneConstants.TWINKLE_COUNT) {
            val x = (i * SceneConstants.TWINKLE_X_MUL + SceneConstants.TWINKLE_X_ADD) % ArtGeometry.STAGE_W
            val y = SceneConstants.TWINKLE_Y_ADD + (i * SceneConstants.TWINKLE_Y_MUL) % SceneConstants.TWINKLE_Y_MOD
            // player.css `tw`: opacity .25 to 1 and back every 2.8 s, started after a delay; before it starts it is
            // fully on.
            val local =
                ctx.time.longValue / 1000f - (i % SceneConstants.TWINKLE_DELAY_MOD) * SceneConstants.TWINKLE_DELAY_STEP
            val alpha =
                if (local < 0f) {
                    1f
                } else {
                    val cycle = local / SceneConstants.TWINKLE_SECONDS % 1f
                    val p = DriftEasing.transform(if (cycle < 0.5f) cycle * 2f else 2f - cycle * 2f)
                    SceneConstants.TWINKLE_MIN_ALPHA + (1f - SceneConstants.TWINKLE_MIN_ALPHA) * p
                }
            val half = SceneConstants.TWINKLE_SIZE / 2
            drawCircle(Color.White.copy(alpha = alpha), half * k, Offset((x + half) * k, (y + half) * k))
        }
    }
}

@Composable
internal fun BackdropLayer(
    scene: Scene,
    layer: SettingLayer,
    delayMs: Float,
    ctx: SceneCtx,
) {
    val res = Art.settingLayer(scene.setting, scene.time, layer) ?: return
    SceneLayer {
        Box(Modifier.fillMaxSize().pop(ctx, delayMs)) {
            PaperImage(
                painterResource(res),
                ctx,
                depth = if (layer == SettingLayer.FAR) ShadowDepth.FAR else ShadowDepth.MID,
            )
        }
    }
}

/**
 * The front grass (task 1966): two rows of tufts along the bottom edge, drawn over the friends and props, under the
 * time tint, the light and the grain. It is two images and takes no touch (no pointer input, no [TrackBounds]), so
 * taps and drags go through it to the scene, and no spot, prop or hint is placed where it grows (the lowest spot is y 656, the grass starts near y 760).
 */
@Composable
internal fun GrassLayer(
    scene: Scene,
    ctx: SceneCtx,
) {
    val tint = grassTint(scene.time)
    SceneLayer {
        Box(Modifier.fillMaxSize().pop(ctx, SceneConstants.POP_DELAY_FRIENDS)) {
            PaperImage(
                painterResource(Art.grass(scene.setting, GrassRow.BACK)),
                ctx,
                colorFilter = tint,
                depth = ShadowDepth.GRASS_BACK,
            )
            PaperImage(
                painterResource(Art.grass(scene.setting, GrassRow.FRONT)),
                ctx,
                colorFilter = tint,
                depth = ShadowDepth.GRASS_FRONT,
            )
        }
    }
}

/**
 * The time tint is multiplied over the scene below the friends (see [tintFor]); the grass is above it, so it is
 * multiplied by the same colour here: an opaque colour of `1 - a + a * c` per channel, applied as a modulate.
 */
private fun grassTint(time: String): ColorFilter? {
    val t = tintFor(time) ?: return null

    fun f(c: Float) = 1f - t.alpha + t.alpha * c
    return ColorFilter.tint(Color(f(t.red), f(t.green), f(t.blue)), BlendMode.Modulate)
}

@Composable
internal fun EmitLayer(
    scene: Scene,
    geo: SettingGeo,
    layout: SceneLayout,
    snowmanItems: Set<String>,
    ctx: SceneCtx,
    celestialBliss: Boolean = false,
    glowProps: Set<TargetRef.Prop> = emptySet(),
) {
    SceneLayer {
        if (geo.snow) Snow(ctx)
        val moon = geo.celestial[scene.time]
        if (moon != null && ctx.night) Celestial(moon, ctx, celestialBliss)
        layout.props.filter { it.inEmit }.forEachIndexed {
            i,
            p,
            ->
            // A counted star or firefly glows like any counted prop (player.css `.prop.counted .pp`).
            val glow = TargetRef.Prop(p.kind, p.index) in glowProps
            if (p.kind == "firefly" && ctx.animate) {
                // player.css `float`: the firefly drifts 8 right and 14 up and back every 3 s.
                Box(Modifier.fillMaxSize().graphicsLayer { translate(ctx, FireflyFloat.at(ctx.time.longValue)) }) {
                    PropItem(p, SceneConstants.ORDER_EMIT + i, snowmanItems, ctx, glow = glow)
                }
            } else {
                PropItem(p, SceneConstants.ORDER_EMIT + i, snowmanItems, ctx, glow = glow)
            }
        }
        if (scene.time != "day") {
            if (ctx.night) geo.windowGlow?.let { Halo(it.x, it.y, ctx) }
            layout.props.filter { it.kind == "lantern" }.forEach {
                Halo(
                    it.x,
                    it.y - SceneConstants.HALO_LANTERN_RISE,
                    ctx,
                    dim = ctx.memory.lanternDim,
                )
            }
        }
    }
}

@Composable
private fun Halo(
    x: Float,
    y: Float,
    ctx: SceneCtx,
    dim: Boolean = false,
) {
    val r = SceneConstants.HALO_SIZE
    val alpha = if (dim) 0.3f else 1f
    // A dimmed halo (`.halo.dim`) does not move.
    val pulse =
        if (ctx.animate && !dim) {
            Modifier.graphicsLayer {
                val scale = haloPulseScale(ctx.time.longValue)
                scaleX = scale
                scaleY = scale
            }
        } else {
            Modifier
        }
    Canvas(Modifier.offset(ctx.u(x - r / 2), ctx.u(y - r / 2)).size(ctx.u(r)).then(pulse)) {
        val radius = size.width / 2
        // `radial-gradient(circle, ...)` on a square reaches its last stop at the far corner, so its radius is the
        // half-diagonal.
        val brush =
            Brush.radialGradient(
                0f to Color(SceneConstants.HALO_INNER),
                SceneConstants.HALO_STOP_MID to Color(SceneConstants.HALO_MID),
                SceneConstants.HALO_STOP_END to Color(SceneConstants.HALO_OUTER),
                1f to Color(SceneConstants.HALO_OUTER),
                center = center,
                radius = radius * sqrt(2f),
            )
        // player.css says `mix-blend-mode:screen`, but the halo sits in its own isolated layer (.emit), where screen
        // has
        // nothing to blend with and the browser draws it as ordinary alpha. Plain alpha matches what the prototype
        // shows.
        drawCircle(brush, radius = radius, alpha = alpha)
    }
}

/** player.js:197 `rnd`: a fixed pseudo-random value per flake, so the snow looks the same every time. */
private fun rnd(
    i: Int,
    k: Int,
): Float {
    val v = sin(i * 12.9898 + k * 78.233) * 43758.5453
    return (v - floor(v)).toFloat()
}

@Composable
private fun Snow(ctx: SceneCtx) {
    Canvas(Modifier.fillMaxSize()) {
        val k = size.width / ArtGeometry.STAGE_W
        for (i in 0 until SceneConstants.FLAKE_COUNT) {
            val left = rnd(i, 1) * ArtGeometry.STAGE_W
            val seconds = 7f + rnd(i, 2) * 5f
            val phase = (ctx.time.longValue / 1000f + rnd(i, 3) * 12f) / seconds % 1f
            val dx: Float
            val dy: Float
            if (phase < 0.5f) {
                dx = SceneConstants.FLAKE_MID_DX * phase * 2f
                dy = SceneConstants.FLAKE_MID_DY * phase * 2f
            } else {
                val q = phase * 2f - 1f
                dx = SceneConstants.FLAKE_MID_DX + (SceneConstants.FLAKE_END_DX - SceneConstants.FLAKE_MID_DX) * q
                dy = SceneConstants.FLAKE_MID_DY + (SceneConstants.FLAKE_END_DY - SceneConstants.FLAKE_MID_DY) * q
            }
            val d = 5f + rnd(i, 4) * 6f
            drawCircle(
                Color.White.copy(alpha = SceneConstants.FLAKE_ALPHA),
                d / 2 * k,
                Offset((left + dx + d / 2) * k, (SceneConstants.FLAKE_TOP + dy + d / 2) * k),
            )
        }
    }
}

/** player.css `@keyframes float` (ease-in-out): 0 at the ends, 1 at the middle of the 3 s. */
internal object FireflyFloat {
    fun at(ms: Long): Float {
        val cycle = ms / SceneConstants.FIREFLY_FLOAT_MS % 1f
        return DriftEasing.transform(if (cycle < 0.5f) cycle * 2f else 2f - cycle * 2f)
    }
}

private fun androidx.compose.ui.graphics.GraphicsLayerScope.translate(
    ctx: SceneCtx,
    p: Float,
) {
    translationX = SceneConstants.FIREFLY_DX * p * ctx.unitPx
    translationY = SceneConstants.FIREFLY_DY * p * ctx.unitPx
}
