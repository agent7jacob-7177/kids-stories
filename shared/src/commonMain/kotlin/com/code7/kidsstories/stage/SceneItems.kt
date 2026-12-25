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
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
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
import com.code7.kidsstories.art.SettingLayer
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.art.generated.CelestialGeo
import com.code7.kidsstories.art.generated.PropGeo
import com.code7.kidsstories.art.generated.SettingGeo
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.engine.GivenLook
import com.code7.kidsstories.engine.StoryMemory
import org.jetbrains.compose.resources.painterResource
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

private val GroundZones = setOf("ground", "front")

@Composable
internal fun PropItem(
    p: PlacedProp,
    order: Int,
    snowmanItems: Set<String>,
    ctx: SceneCtx,
    hidden: Boolean = false,
    glow: Boolean = false,
) {
    val geo = ArtGeometry.PROPS.getValue(p.kind)
    val pad = ArtGeometry.PROP_PAD
    val color = ctx.memory.colors[p.kind]?.takeIf { it in ArtGeometry.PAINT }
    val ref = TargetRef.Prop(p.kind, p.index)
    val worn = snowmanItems + ctx.memory.attached["snowman"].orEmpty()
    Box(
        Modifier
            .offset(ctx.u(p.x - geo.w / 2 - pad), ctx.u(p.y - geo.h - pad))
            .size(ctx.u(geo.w + 2 * pad), ctx.u(geo.h + 2 * pad))
            .pop(ctx, SceneConstants.POP_DELAY_PROPS),
    ) {
        if (!hidden) {
            if (p.zone in GroundZones) PropGroundShadow(geo, ctx)
            val propRes =
                if (p.kind == "lantern" && ctx.memory.lanternDim) {
                    Art.lanternDim
                } else {
                    Art.prop(p.kind, color)
                }
            val painter = painterResource(propRes)
            if (glow) CountedGlow(painter, ctx)
            if (p.kind == "firefly" && ctx.animate) FireflyImage(ctx) else PaperImage(painter, ctx)
            if (p.kind == "snowman") {
                if ("carrot" in
                    worn
                ) {
                    Image(
                        painterResource(Art.snowmanNose),
                        null,
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds,
                    )
                }
                if ("scarf" in worn) {
                    val scarf = ctx.memory.colors["scarf"]?.takeIf { it in ArtGeometry.PAINT }
                    Image(
                        painterResource(Art.snowmanScarf(scarf)),
                        null,
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds,
                    )
                }
            }
        }
        TrackBounds(ref, order, ctx, Modifier.offset(ctx.u(pad), ctx.u(pad)).size(ctx.u(geo.w), ctx.u(geo.h)))
    }
}

/** The ellipse under a grounded prop (art.js `propSVG`), stronger and cooler on snow so white props stand out. */
@Composable
private fun PropGroundShadow(
    geo: PropGeo,
    ctx: SceneCtx,
) {
    val pad = ArtGeometry.PROP_PAD
    Canvas(Modifier.fillMaxSize()) {
        val k = size.width / (geo.w + 2 * pad)
        val rx = geo.w * (if (ctx.snow) SceneConstants.SNOW_PROP_SHADOW_RX else SceneConstants.PROP_SHADOW_RX) * k
        val ry = max(SceneConstants.PROP_SHADOW_MIN_RY, geo.w * SceneConstants.PROP_SHADOW_RY) * k
        drawOval(
            if (ctx.snow) {
                Color(SceneConstants.SNOW_SHADOW_COLOR).copy(alpha = SceneConstants.SNOW_PROP_SHADOW_ALPHA)
            } else {
                LookColors.GroundShadow.copy(alpha = SceneConstants.PROP_SHADOW_ALPHA)
            },
            Offset(size.width / 2 - rx, (pad + geo.h - 1f) * k - ry),
            Size(2 * rx, 2 * ry),
        )
    }
}

@Composable
internal fun FriendItem(
    f: PlacedFriend,
    order: Int,
    extra: Modifier,
    ctx: SceneCtx,
    look: FriendLook = FriendLook.None,
) {
    val w = ArtGeometry.FRIEND_BOX_W * f.scale
    val h = ArtGeometry.FRIEND_BOX_H * f.scale
    val box = ArtGeometry.FRIEND_VIEW_BOX
    val footFrac = -box[1] / box[3] // where the feet sit in the box, from the top
    val inWater = f.spot == "water"
    val pose = look.pose ?: f.pose
    val painter =
        painterResource(
            when {
                look.bliss -> Art.friendBliss(f.id)
                look.blink && pose != Pose.SLEEPY -> Art.friendBlink(f.id, pose)
                else -> Art.friend(f.id, pose)
            },
        )
    val nightFilter = remember(ctx.night) { if (ctx.night && !ctx.indoors) nightFriendFilter() else null }
    Box(
        Modifier
            .offset(ctx.u(f.x - w / 2), ctx.u(f.y - h * footFrac))
            .size(ctx.u(w), ctx.u(h))
            .then(extra)
            .pop(ctx, SceneConstants.POP_DELAY_FRIENDS),
    ) {
        if (f.spot != "tree" && !inWater) FriendShadow(ctx.snow)
        val mirrored = Modifier.fillMaxSize().graphicsLayer { scaleX = if (f.mirror) -1f else 1f }
        // player.css:67 `.in-water`: the bottom 15% is cut off, as if the friend stood in the water.
        val clip = if (inWater) Modifier.drawWithContent { clipAboveWater { drawContent() } } else Modifier
        Box(Modifier.fillMaxSize().then(clip)) {
            PaperImage(painter, ctx, mirrored, nightFilter, ShadowDepth.FRIEND)
            f.worn.firstOrNull { it.look == GivenLook.WORN }?.let { scarf ->
                Box(mirrored) { FriendScarf(f.id, scarf.color, painter, nightFilter) }
            }
        }
        FriendHeldThings(f.worn, w, h, footFrac, ctx)
        if (inWater) WaterRipple(f.scale)
        TrackBounds(TargetRef.Friend(f.id), order, ctx, Modifier.fillMaxSize())
    }
}

/** player.css:71: friends are a little darker and greyer at night. */
internal fun nightFriendFilter(): ColorFilter {
    val m = ColorMatrix()
    m.setToSaturation(SceneConstants.NIGHT_FRIEND_SATURATION)
    val b = SceneConstants.NIGHT_FRIEND_BRIGHTNESS
    m.timesAssign(
        ColorMatrix(floatArrayOf(b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f)),
    )
    return ColorFilter.colorMatrix(m)
}

private fun ContentDrawScope.clipAboveWater(draw: ContentDrawScope.() -> Unit) {
    val bottom = size.height * (1f - SceneConstants.WATER_CLIP_BOTTOM)
    val scope = this
    clipRect(-size.width, -size.height, 2 * size.width, bottom) { scope.draw() }
}

/** art.js:184: the ellipse under a friend's feet, in view-box units. */
@Composable
private fun FriendShadow(snow: Boolean) {
    val box = ArtGeometry.FRIEND_VIEW_BOX
    Canvas(Modifier.fillMaxSize()) {
        val kx = size.width / box[2]
        val ky = size.height / box[3]
        val rx = (if (snow) SceneConstants.SNOW_FRIEND_SHADOW_RX else SceneConstants.FRIEND_SHADOW_RX) * kx
        val ry = (if (snow) SceneConstants.SNOW_FRIEND_SHADOW_RY else SceneConstants.FRIEND_SHADOW_RY) * ky
        drawOval(
            if (snow) {
                Color(SceneConstants.SNOW_SHADOW_COLOR).copy(alpha = SceneConstants.SNOW_FRIEND_SHADOW_ALPHA)
            } else {
                LookColors.GroundShadow.copy(alpha = SceneConstants.FRIEND_SHADOW_ALPHA)
            },
            Offset(size.width / 2 - rx, (-box[1] - 1f) * ky - ry),
            Size(2 * rx, 2 * ry),
        )
    }
}

/** player.css:68: the white ring around a friend standing in water. */
@Composable
private fun WaterRipple(scale: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val k = size.width / ArtGeometry.FRIEND_BOX_W / scale
        val inset = SceneConstants.RIPPLE_INSET * size.width
        val bottom = size.height * (1f - SceneConstants.RIPPLE_INSET)
        val rh = SceneConstants.RIPPLE_HEIGHT * scale * k
        drawOval(
            Color.White.copy(alpha = SceneConstants.RIPPLE_ALPHA),
            Offset(inset, bottom - rh),
            Size(size.width - 2 * inset, rh),
            style = Stroke(SceneConstants.RIPPLE_STROKE * scale * k),
        )
    }
}
