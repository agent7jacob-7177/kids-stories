@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.displayName
import com.code7.kidsstories.engine.FOOD_ITEMS
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import kotlin.math.hypot

private object DragConst {
    const val NEAR_RADIUS = 160f
    const val HIT_MIN_DP = 96f
    const val SPRING_BACK_MS = 350
    const val EAT_SHRINK_MS = 400
    const val AUTO_DRAG_MS = 1300L
    const val AUTO_ARC_LIFT = 80f
    const val DRAG_SHADOW_DY = 16f
    const val DRAG_SHADOW_ALPHA = 0.25f
    const val FRIEND_FOOT_FRAC = 198f / 208f
    const val SETTLE_DX_FRIEND = 70f
    const val SETTLE_DX_PROP = 60f
    const val BLANKET_DROP_DY = 4f
    const val SPARKS_SNOWMAN = 8
    const val SPARKS_DEFAULT = 6
    const val HEARTS_FOOD = 3
    const val HEARTS_DEFAULT = 2
    const val YUM_TEXT = "Yum!"
}

private val SpringBackEasing = CubicBezierEasing(0.3f, 1.4f, 0.5f, 1f)

private class ItemMetrics(
    val ratio: Float,
    val visualW: Float,
    val visualH: Float,
    val drawW: Float,
    val drawH: Float,
)

/**
 * player.js `HELPS.drag`: drag [HelpSpec.Drag.item] to [HelpSpec.Drag.to].
 *
 * Dropped within [DragConst.NEAR_RADIUS] stage units of the target's centre, it attaches, plays the matching sound and
 * effects from `attach()`, and completes with [HelpResult.Done]. Dropped elsewhere, it springs back to its starting
 * position.
 */
@Suppress("TooManyFunctions")
class DragMoment(
    override val spec: HelpSpec.Drag,
    private val env: HelpEnv,
) : HelpMoment {
    private val itemRef = TargetRef.Prop(spec.item, 0)
    private val toRef = env.refOf(spec.to)

    internal var dragging by mutableStateOf(false)
        private set
    internal var offsetFromHome by mutableStateOf(Offset.Zero)
        private set

    private var finished by mutableStateOf(false)
    private var itemVisible by mutableStateOf(true)
    private var shrinking by mutableStateOf(false)
    private var dragAnchor by mutableStateOf(Offset.Zero)
    private var springJob: Job? = null

    /** Set by [Overlay] from `LocalAnimateScene`, for the drag and [auto], which run outside composition. */
    private var animate = true

    /**
     * At rest the overlay's copy sits exactly on the scene's (which keeps its ground shadow). Once the item is
     * pressed, moved or given away, only the overlay's copy may show, or a second item stays behind at home.
     */
    override val hiddenProps: Set<TargetRef.Prop>
        get() = if (dragging || finished || offsetFromHome != Offset.Zero) setOf(itemRef) else emptySet()

    @Composable
    override fun Overlay(scope: HelpScope) {
        var polledBounds by remember(scope.refs, itemRef) { mutableStateOf(scope.refs.bounds(itemRef)) }
        LaunchedEffect(scope.refs, itemRef) {
            while (polledBounds == null) {
                withFrameMillis { polledBounds = scope.refs.bounds(itemRef) }
            }
        }
        val animating = LocalAnimateScene.current
        SideEffect { animate = animating }
        val shrinkScale = remember { Animatable(1f) }
        LaunchedEffect(shrinking) {
            if (shrinking) {
                if (animating) shrinkScale.animateTo(0f, tween(DragConst.EAT_SHRINK_MS, easing = LinearEasing))
                itemVisible = false
            }
        }

        val homeBounds = scope.refs.bounds(itemRef) ?: polledBounds
        if (itemVisible && homeBounds != null) {
            ItemOverlayContent(scope, homeBounds, shrinkScale.value)
        }
    }

    @Composable
    private fun ItemOverlayContent(
        scope: HelpScope,
        homeBounds: Rect,
        shrinkScale: Float,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val unit = maxWidth / ArtGeometry.STAGE_W
            val unitPx = constraints.maxWidth.toFloat() / ArtGeometry.STAGE_W
            if (unitPx <= 0f) return@BoxWithConstraints

            val minHitUnits = with(LocalDensity.current) { DragConst.HIT_MIN_DP.dp.toPx() } / unitPx
            val metrics = metricsFor(homeBounds)
            val center = homeBounds.center + offsetFromHome

            DraggedItemImage(
                kind = spec.item,
                center = center,
                drawW = metrics.drawW,
                drawH = metrics.drawH,
                shadowOffsetY = DragConst.DRAG_SHADOW_DY * metrics.ratio,
                dragging = dragging,
                scale = shrinkScale,
                unit = unit,
            )

            // Only the item's hit area takes pointer input, so taps anywhere else still reach the scene below.
            if (!finished) {
                ItemDragHandle(
                    scope = scope,
                    homeCenter = homeBounds.center,
                    hitCenter = if (dragging) dragAnchor else center,
                    hitW = maxOf(metrics.visualW, minHitUnits),
                    hitH = maxOf(metrics.visualH, minHitUnits),
                    unit = unit,
                    unitPx = unitPx,
                )
            }
        }
    }

    @Composable
    private fun DraggedItemImage(
        kind: String,
        center: Offset,
        drawW: Float,
        drawH: Float,
        shadowOffsetY: Float,
        dragging: Boolean,
        scale: Float,
        unit: Dp,
    ) {
        val painter = painterResource(Art.prop(kind))
        Box(
            Modifier
                .offset(unit * (center.x - drawW / 2f), unit * (center.y - drawH / 2f))
                .size(unit * drawW, unit * drawH)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            if (dragging) {
                Image(
                    painter,
                    contentDescription = null,
                    modifier = Modifier.offset(unit * 0f, unit * shadowOffsetY).fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                    alpha = DragConst.DRAG_SHADOW_ALPHA,
                    colorFilter = ColorFilter.tint(Color.Black, BlendMode.SrcIn),
                )
            }
            Image(
                painter,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
            )
        }
    }

    @Composable
    private fun ItemDragHandle(
        scope: HelpScope,
        homeCenter: Offset,
        hitCenter: Offset,
        hitW: Float,
        hitH: Float,
        unit: Dp,
        unitPx: Float,
    ) {
        val tapSlop = LocalViewConfiguration.current.touchSlop
        val coroutines = rememberCoroutineScope()
        val itemLabel = spec.item.replace('-', ' ')
        val toLabel =
            when (val r = toRef) {
                is TargetRef.Friend -> env.kit.friends[r.id]?.displayName(r.id) ?: r.id
                is TargetRef.Prop -> r.kind.replace('-', ' ')
                TargetRef.Celestial -> "sun"
            }
        val actionLabel = "Give $itemLabel to $toLabel"
        Box(
            Modifier
                .offset(unit * (hitCenter.x - hitW / 2f), unit * (hitCenter.y - hitH / 2f))
                .size(unit * hitW, unit * hitH)
                .semantics {
                    contentDescription = actionLabel
                    role = Role.Button
                    onClick(label = actionLabel) {
                        finish(scope)
                        true
                    }
                }.pointerInput(scope, unitPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (finished) return@awaitEachGesture
                        down.consume()
                        springJob?.cancel()
                        val startOffset = offsetFromHome
                        dragAnchor = homeCenter + startOffset
                        startDrag(scope)
                        val draggedPastSlop = trackDrag(down.id, down.position, startOffset, unitPx, tapSlop)
                        val springBack: (Offset) -> Unit = { from ->
                            if (!animate) {
                                offsetFromHome = Offset.Zero
                            } else {
                                springJob =
                                    coroutines.launch {
                                        Animatable(from, Offset.VectorConverter).animateTo(
                                            Offset.Zero,
                                            tween(DragConst.SPRING_BACK_MS, easing = SpringBackEasing),
                                        ) { offsetFromHome = value }
                                    }
                            }
                        }
                        if (draggedPastSlop) {
                            drop(scope, springBack)
                        } else {
                            dragging = false
                            if (offsetFromHome != Offset.Zero) springBack(offsetFromHome)
                        }
                    }
                },
        )
    }

    private suspend fun AwaitPointerEventScope.trackDrag(
        pointerId: PointerId,
        downPos: Offset,
        startOffset: Offset,
        unitPx: Float,
        tapSlop: Float,
    ): Boolean {
        var draggedPastSlop = false
        var active = true
        while (active) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == pointerId }
            if (change == null || !change.pressed) {
                change?.consume()
                active = false
            } else {
                change.consume()
                val deltaPx = change.position - downPos
                if (deltaPx.getDistance() > tapSlop) draggedPastSlop = true
                offsetFromHome = startOffset + deltaPx / unitPx
            }
        }
        return draggedPastSlop
    }

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean = target == itemRef

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(itemRef)

    override fun hintSpots(scope: HelpScope): List<HintSpot> {
        val item = env.fx.centerOf(scope.refs, itemRef) ?: return emptyList()
        val size = ArtGeometry.PROPS[spec.item]?.let { Size(it.w + HintConst.PROP_PAD, it.h + HintConst.PROP_PAD) }
        val first = scope.spotFor(itemRef)?.copy(center = item + offsetFromHome, size = size ?: Size(70f, 60f))
        return listOfNotNull(first, scope.spotFor(toRef))
    }

    override suspend fun auto(scope: HelpScope) {
        if (finished) return
        val start = env.fx.centerOf(scope.refs, itemRef)
        val target = env.fx.centerOf(scope.refs, toRef)
        if (start != null && target != null) {
            carryAlongArc(start, target, scope)
        } else {
            delay(DragConst.AUTO_DRAG_MS)
        }
        if (!finished) finish(scope)
    }

    /** player.js `auto()`: the finger takes the item up, over an arc, to the target. */
    private suspend fun carryAlongArc(
        start: Offset,
        target: Offset,
        scope: HelpScope,
    ) {
        val mid = Offset((start.x + target.x) / 2f, minOf(start.y, target.y) - DragConst.AUTO_ARC_LIFT)
        try {
            scope.finger.path(listOf(start, mid, target), DragConst.AUTO_DRAG_MS) { point ->
                // Reduce motion: the item does not travel; [finish] puts it where it belongs.
                if (!finished && animate) {
                    dragging = true
                    moveTo(scope.refs, point)
                }
            }
        } finally {
            dragging = false
        }
    }

    internal fun startDrag(scope: HelpScope) {
        if (finished) return
        dragging = true
        scope.sounds.play(Sfx.POP)
    }

    internal fun moveTo(
        refs: SceneRefs,
        center: Offset,
    ) {
        if (finished) return
        val home = env.fx.centerOf(refs, itemRef) ?: Offset.Zero
        offsetFromHome = center - home
    }

    internal fun drop(
        scope: HelpScope,
        animateSpring: ((from: Offset) -> Unit)? = null,
    ): Boolean {
        if (finished) return false
        dragging = false
        val center = currentCenter(scope.refs)
        val landed = center != null && isNear(scope.refs, center)
        if (landed) {
            finish(scope)
        } else if (animateSpring != null) {
            animateSpring(offsetFromHome)
        } else {
            offsetFromHome = Offset.Zero
        }
        return landed
    }

    private fun currentCenter(refs: SceneRefs): Offset? = env.fx.centerOf(refs, itemRef)?.let { it + offsetFromHome }

    private fun isNear(
        refs: SceneRefs,
        itemCenter: Offset,
    ): Boolean {
        val targetCenter = env.fx.centerOf(refs, toRef) ?: return false
        return hypot(itemCenter.x - targetCenter.x, itemCenter.y - targetCenter.y) < DragConst.NEAR_RADIUS
    }

    private fun finish(scope: HelpScope) {
        if (finished) return
        finished = true
        dragging = false
        attach(scope)
        scope.complete(HelpResult.Done)
    }

    private fun attach(scope: HelpScope) {
        val isFriend = toRef is TargetRef.Friend
        when {
            spec.to == "snowman" && (spec.item == "carrot" || spec.item == "scarf") -> attachSnowman(scope)
            isFriend && spec.item in FOOD_ITEMS -> attachFood(scope)
            isFriend && spec.item == "blanket" -> attachBlanket(scope)
            else -> attachBeside(scope, isFriend)
        }
    }

    private fun attachSnowman(scope: HelpScope) {
        itemVisible = false
        scope.sounds.play(Sfx.BOING)
        env.fx.centerOf(scope.refs, toRef)?.let { env.fx.sparkles(it, DragConst.SPARKS_SNOWMAN) }
    }

    private fun attachFood(scope: HelpScope) {
        shrinking = true
        scope.sounds.play(Sfx.CRUNCH)
        env.fx.topOf(scope.refs, toRef)?.let { top ->
            env.fx.bubble(top, DragConst.YUM_TEXT, big = true)
            env.fx.hearts(top, DragConst.HEARTS_FOOD)
        }
    }

    private fun attachBlanket(scope: HelpScope) {
        val home = env.fx.centerOf(scope.refs, itemRef)
        val targetBounds = scope.refs.bounds(toRef)
        if (home != null && targetBounds != null) {
            offsetFromHome = settledCenterForBlanket(targetBounds, scaleOf(scope.refs)) - home
        }
        scope.sounds.play(Sfx.PURR)
        env.fx.topOf(scope.refs, toRef)?.let { top ->
            env.fx.hearts(top, DragConst.HEARTS_DEFAULT)
            if (env.bedtime) {
                // player.js `attach`: at bedtime the friend given the blanket is sleepy for the rest of the page.
                (toRef as? TargetRef.Friend)?.let { env.fx.pose(it.id, Pose.SLEEPY) }
                env.fx.zzz(top)
            }
        }
    }

    private fun attachBeside(
        scope: HelpScope,
        isFriend: Boolean,
    ) {
        val home = env.fx.centerOf(scope.refs, itemRef)
        val targetBounds = scope.refs.bounds(toRef)
        val settled =
            if (home != null && targetBounds != null) {
                settledCenterBeside(targetBounds, isFriend, scaleOf(scope.refs)).also {
                    offsetFromHome = it - home
                }
            } else {
                targetBounds?.center
            }
        scope.sounds.play(Sfx.SPARKLE)
        if (settled != null) env.fx.sparkles(settled, DragConst.SPARKS_DEFAULT)
        if (isFriend) env.fx.topOf(scope.refs, toRef)?.let { env.fx.hearts(it, DragConst.HEARTS_DEFAULT) }
    }

    private fun metricsFor(homeBounds: Rect): ItemMetrics {
        val geo = ArtGeometry.PROPS[spec.item]
        val pad = ArtGeometry.PROP_PAD
        return if (geo != null && geo.w > 0f) {
            val ratio = homeBounds.width / geo.w
            ItemMetrics(
                ratio = ratio,
                visualW = geo.w * ratio,
                visualH = geo.h * ratio,
                drawW = (geo.w + 2f * pad) * ratio,
                drawH = (geo.h + 2f * pad) * ratio,
            )
        } else {
            ItemMetrics(1f, homeBounds.width, homeBounds.height, homeBounds.width, homeBounds.height)
        }
    }

    private fun scaleOf(refs: SceneRefs): Float {
        val geo = ArtGeometry.PROPS[spec.item]
        val bounds = refs.bounds(itemRef)
        return if (geo != null && geo.w > 0f && bounds != null) bounds.width / geo.w else 1f
    }

    private fun settledCenterForBlanket(
        targetBounds: Rect,
        scale: Float,
    ): Offset {
        val propH = (ArtGeometry.PROPS[spec.item]?.h ?: 0f) * scale
        val footY = targetBounds.top + targetBounds.height * DragConst.FRIEND_FOOT_FRAC
        return Offset(targetBounds.center.x, footY + DragConst.BLANKET_DROP_DY * scale - propH / 2f)
    }

    private fun settledCenterBeside(
        targetBounds: Rect,
        isFriend: Boolean,
        scale: Float,
    ): Offset {
        val propH = (ArtGeometry.PROPS[spec.item]?.h ?: 0f) * scale
        val dx = (if (isFriend) DragConst.SETTLE_DX_FRIEND else DragConst.SETTLE_DX_PROP) * scale
        val baseY =
            if (isFriend) {
                targetBounds.top + targetBounds.height * DragConst.FRIEND_FOOT_FRAC
            } else {
                targetBounds.bottom
            }
        return Offset(targetBounds.center.x + dx, baseY - propH / 2f)
    }
}
