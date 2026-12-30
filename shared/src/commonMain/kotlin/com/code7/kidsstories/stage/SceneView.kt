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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.input.pointer.PointerInputChange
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
import com.code7.kidsstories.art.generated.SettingGeo
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.engine.GivenState
import com.code7.kidsstories.engine.StoryMemory
import org.jetbrains.compose.resources.painterResource
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Draws one story page's scene on the stage (docs/APP_ARCHITECTURE.md section 7). Put it inside [Stage], filling it.
 *
 * Layers, back to front, as player.js `renderScene` stacks them: sky gradient, sun (or twinkles at night), clouds, the
 * far and mid backdrops, props, the time-of-day tint, the emit layer (snow, the moon, sky and air props, lamp
 * glow), friends, and the paper grain. Hidden friends are not drawn.
 *
 * A tap is reported once, on release, as the friend or prop whose hit area it fell in (the nearest centre wins), or
 * null on empty stage. Nothing is drawn over the scene that could take a touch, and taps count while things move.
 * A tap that a [friendModifier] consumes is not reported.
 *
 * Beyond the contract's parameters: [animate] false freezes the cloud drift, twinkles, snow and the pop-up entrance
 * (goldens use it); [revealed] lists hidden friends (by id) to draw, stepped out beside their hiding place
 * (task 1329, for the find moment); [snowmanItems] lists what the snowman wears from the start (`"carrot"`,
 * `"scarf"`, see [snowmanStartItems]) on top of what [memory] says was attached; [hiddenProps] are laid out (their
 * bounds stay known) but not drawn, because a help moment draws them itself (the drag item, task 1332 review).
 *
 * Task 1335 added: [onHold] runs when a press on a friend has been held for 520 ms without moving more than 14 units
 * (the release is then not a tap); [friendLook] says how a friend looks now (a pose of its own, closed happy eyes,
 * mid-blink); [celestialBliss] draws the sun with its happy face (the moon has no face to change).
 *
 * Task 1482 added: a hidden friend that is not in [revealed] peeks from behind its hiding prop (player.css
 * `.friend.hiding`); a friend that is revealed arcs from there to its spot; [glowProps] are drawn with a glow; the
 * lantern and window halos and the firefly's glow pulse when [animate] is true.
 *
 * Task 2190 added: [given] is what the path so far has given away (`GivenRules`): given things leave the ground and
 * show on the friend (scarf worn, blanket over its feet, a present held in front) or at the prop they were dragged to.
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
fun SceneView(
    scene: Scene,
    memory: StoryMemory,
    refs: SceneRefs,
    look: Look = Look.PAPER,
    modifier: Modifier = Modifier,
    onTap: (TargetRef?) -> Unit = {},
    friendModifier: (id: String) -> Modifier = { Modifier },
    animate: Boolean = true,
    snowmanItems: Set<String> = emptySet(),
    revealed: Set<String> = emptySet(),
    hiddenProps: Set<TargetRef.Prop> = emptySet(),
    onHold: (TargetRef.Friend) -> Unit = {},
    friendLook: (id: String) -> FriendLook = { FriendLook.None },
    celestialBliss: Boolean = false,
    glowProps: Set<TargetRef.Prop> = emptySet(),
    given: GivenState = GivenState.None,
    /** Something of the app's own in the background: gets the places taken and one stage unit. Takes no touches. */
    visitor: (@Composable (List<Float>, Dp) -> Unit)? = null,
) {
    val layout = remember(scene, revealed, given) { layoutScene(scene, revealed, given) }
    val geo = requireNotNull(ArtGeometry.SETTINGS[scene.setting]) { "Unknown setting: ${scene.setting}" }
    val night = scene.time == "night"
    val animated =
        geo.snow || night || (geo.clouds && scene.time == "day") ||
            geo.celestial[scene.time]?.kind == "sun" || scene.props.any { it.kind == "firefly" } ||
            layout.peeking.isNotEmpty() || (scene.time != "day" && scene.props.any { it.kind == "lantern" })
    val (time, pop) = rememberSceneClocks(scene, animate, animated)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnHold by rememberUpdatedState(onHold)
    val coroutines = rememberCoroutineScope()

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val unit = maxWidth / ArtGeometry.STAGE_W
        val unitPx = with(density) { unit.toPx() }
        SideEffect { refs.minHitUnits = with(density) { SceneConstants.HIT_MIN_DP.dp.toPx() } / unitPx }
        val ctx = SceneCtx(unit, unitPx, look, refs, memory, pop, time, night, geo.snow, animate, geo.indoors)
        val tapSlop = LocalViewConfiguration.current.touchSlop
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .onGloballyPositioned { refs.attachRoot(it, unitPx) }
                .sceneGestures(refs, unitPx, tapSlop, coroutines, { currentOnTap(it) }, { currentOnHold(it) }),
        ) {
            SkyLayer(scene, geo, ctx, celestialBliss)
            BackdropLayer(scene, SettingLayer.FAR, SceneConstants.POP_DELAY_FAR, ctx)
            BackdropLayer(scene, SettingLayer.MID, SceneConstants.POP_DELAY_MID, ctx)
            // Away from the friends, and from the sun or moon, which can be tapped too.
            visitor?.invoke(layout.friends.map { it.x } + listOfNotNull(geo.celestial[scene.time]?.x), unit)
            SceneLayer {
                // player.js: a hiding friend is put in the prop layer just before its prop, so the prop hides it.
                layout.props.filterNot { it.inEmit }.forEachIndexed { i, p ->
                    layout.peeking.filter { it.behind == p }.forEach {
                        key(
                            it.friend.id,
                        ) { PeekingFriendItem(it.friend, ctx, it.clipY) }
                    }
                    val ref = TargetRef.Prop(p.kind, p.index)
                    PropItem(p, i, snowmanItems, ctx, hidden = ref in hiddenProps, glow = ref in glowProps)
                }
                layout.peeking.filter { it.behind == null }.forEach {
                    key(
                        it.friend.id,
                    ) { PeekingFriendItem(it.friend, ctx, it.clipY) }
                }
            }
            tintFor(scene.time, geo.indoors)?.let { tint ->
                Box(Modifier.fillMaxSize().drawBehind { drawRect(tint, blendMode = BlendMode.Multiply) })
            }
            EmitLayer(scene, geo, layout, snowmanItems, ctx, celestialBliss, glowProps = glowProps)
            SceneLayer {
                layout.friends.forEachIndexed { i, f ->
                    key(f.id) {
                        FriendItem(
                            f,
                            SceneConstants.ORDER_FRIENDS + i,
                            friendModifier(f.id).revealArc(f, ctx),
                            ctx,
                            friendLook(f.id),
                        )
                    }
                }
            }
            GrassLayer(scene, ctx)
            Box(Modifier.fillMaxSize().sceneLight())
            Box(Modifier.fillMaxSize().paperGrain(look))
        }
    }
}

internal fun tintFor(
    time: String,
    indoors: Boolean = false,
): Color? =
    when {
        indoors -> null

        // the art is already lamp-lit (the burrow)
        else -> outdoorTint(time)
    }

private fun outdoorTint(time: String): Color? =
    when (time) {
        "night" -> Color(SceneConstants.TINT_NIGHT)
        "sunset" -> Color(SceneConstants.TINT_SUNSET)
        else -> null
    }
