package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.delay

/** One page's interactive help (player.js `HELPS.<type>`). The host creates it when the page is shown. */
interface HelpMoment {
    val spec: HelpSpec

    /** Its own drawings and gestures on the stage (count numbers, drag item, swatches, cards). Fills the stage. */
    @Composable
    fun Overlay(scope: HelpScope)

    /** A tap on the scene. True = consumed, so it does not reach `onUnconsumedTap`. */
    fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean

    /** Where the hint finger points, in order. */
    fun hintTargets(scope: HelpScope): List<TargetRef>

    /**
     * Where the hint glows and points, in order, in stage units (task 1370). It also reaches what only the overlay
     * draws (swatches, cards, the drag item where it is now). Default: the [hintTargets] at their scene bounds.
     */
    fun hintSpots(scope: HelpScope): List<HintSpot> = hintTargets(scope).mapNotNull { scope.spotFor(it) }

    /** Does the moment by itself after the timeout. */
    suspend fun auto(scope: HelpScope)

    /**
     * Props the scene must not draw right now because the moment draws them itself (the drag item while it is
     * carried, and once it is given away). The scene still lays them out, so their bounds stay known. Read in
     * composition, so a moment backs it with snapshot state. Added by the task 1332 review; default: none.
     */
    val hiddenProps: Set<TargetRef.Prop> get() = emptySet()

    /**
     * Props that glow right now (player.css `.prop.counted`: the count moment's counted props). Passed by
     * `StoryScreen` into `SceneView(glowProps = ...)`, so it should be backed by snapshot state. Default: none.
     */
    val glowProps: Set<TargetRef.Prop> get() = emptySet()

    /** Scene targets that should be exposed as interactive accessibility buttons for this moment. */
    fun accessibleTargets(refs: SceneRefs): Set<TargetRef> = emptySet()

    /** Optional accessibility state (such as `"counted 1"`) for an active target. */
    fun targetState(ref: TargetRef): String? = null

    /** Activates [ref] from an accessibility action (e.g. TalkBack double-tap). Returns true if handled. */
    fun onAccessibleActivate(
        ref: TargetRef,
        scope: HelpScope,
    ): Boolean = onTap(ref, scope)
}

/**
 * What a moment may use. [complete] ends the moment (the engine's `helpDone`). [reveal] is an addition to the
 * contract (default does nothing): it draws a hidden friend, for the find moment. [finger] (task 1370) shows the child
 * how in the auto help; the default has no hand and only keeps the old timing.
 */
class HelpScope(
    val refs: SceneRefs,
    val sounds: Sounds,
    val narrator: Narrator,
    val complete: (HelpResult) -> Unit,
    val reveal: (friendId: String) -> Unit = {},
    val finger: HelpFinger = NoFinger,
)

/** player.js `beginHelp`: the hint after 5.5 s, the "Let's do it together!" help after 16 s. */
data class HelpTimings(
    val hintMs: Long = 5_500,
    val autoMs: Long = 16_000,
)

/** How a hint spot is drawn: a pulsing ellipse ([GLOW], `.glow`) or a ring on the element ([RING], `.hinted`). */
enum class HintStyle { GLOW, RING }

/**
 * One place the hint glows and the finger can point at, in stage units: its [center], the [size] of the glow (props
 * `w+34` x `h+34`, friends x0.82 x0.86, a ring's own box), the [style], and [done] for items already finished
 * (the finger skips them). [radius] is the corner radius of a [HintStyle.RING]; null makes it fully round.
 */
data class HintSpot(
    val center: Offset,
    val size: Size,
    val style: HintStyle = HintStyle.GLOW,
    val done: Boolean = false,
    val radius: Float? = null,
)

/** The hint spot of a scene target, sized as player.js `hint()` does; null while the scene has no bounds for it. */
internal fun HelpScope.spotFor(
    ref: TargetRef,
    done: Boolean = false,
): HintSpot? {
    val box = refs.bounds(ref) ?: return null
    val size =
        when (ref) {
            is TargetRef.Prop -> {
                ArtGeometry.PROPS[ref.kind]?.let { Size(it.w + HintConst.PROP_PAD, it.h + HintConst.PROP_PAD) }
                    ?: box.size
            }

            is TargetRef.Friend -> {
                Size(box.width * HintConst.FRIEND_W, box.height * HintConst.FRIEND_H)
            }

            TargetRef.Celestial -> {
                box.size
            }
        }
    return HintSpot(box.center, size, HintStyle.GLOW, done)
}

internal object HintConst {
    const val PROP_PAD = 34f
    const val FRIEND_W = 0.82f
    const val FRIEND_H = 0.86f
}

/**
 * The hand of player.js `#finger`. The auto help uses it to show the child how: [tap] on a point, [path] along
 * points while the item is carried or rubbed. Points are stage units.
 */
interface HelpFinger {
    /** Moves in, presses and releases on [at]. Hides afterwards unless [keep]. */
    suspend fun tap(
        at: Offset,
        keep: Boolean = false,
    )

    /** Presses on the first point and moves along the rest over [ms], calling [onStep] with each position. */
    suspend fun path(
        points: List<Offset>,
        ms: Long,
        onStep: (Offset) -> Unit = {},
    )

    /** Fades the hand away. */
    fun hide() = Unit
}

/** No hand: keeps the timing of the auto help before the finger existed. */
object NoFinger : HelpFinger {
    private const val STEP_MS = 25L

    override suspend fun tap(
        at: Offset,
        keep: Boolean,
    ) = delay(MomentConst.AUTO_FINGER_MS)

    override suspend fun path(
        points: List<Offset>,
        ms: Long,
        onStep: (Offset) -> Unit,
    ) {
        val steps = (ms / STEP_MS).toInt().coerceAtLeast(1)
        for (k in 1..steps) {
            delay(ms / steps)
            onStep(pointAlong(points, k / steps.toFloat()))
        }
    }
}

/** The point at fraction [t] (0..1) of [points], each segment taking an equal share of the time. */
internal fun pointAlong(
    points: List<Offset>,
    t: Float,
): Offset {
    if (points.size < 2) return points.firstOrNull() ?: Offset.Zero
    val x = t.coerceIn(0f, 1f) * (points.size - 1)
    val i = x.toInt().coerceAtMost(points.size - 2)
    return lerp(points[i], points[i + 1], x - i)
}

/** The finger taps [at] in the auto help; without a point it only waits as long as the old auto help did. */
internal suspend fun HelpScope.fingerTap(
    at: Offset?,
    keep: Boolean = false,
) = if (at != null) finger.tap(at, keep) else delay(MomentConst.AUTO_FINGER_MS)
