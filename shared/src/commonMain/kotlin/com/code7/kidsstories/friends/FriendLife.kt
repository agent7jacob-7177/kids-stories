@file:Suppress("MagicNumber")

package com.code7.kidsstories.friends

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.help.HelpFx
import com.code7.kidsstories.help.friendVoice
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.DriftEasing
import com.code7.kidsstories.stage.FriendLook
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/** The timings of player.js `react`, `pet`, the blink and the breath. */
internal object LifeConst {
    const val TAP_WINDOW_MS = 8_000L
    const val TAPS_BEFORE_REST = 5
    const val REST_MS = 2_600L
    const val PET_MS = 1_500L
    const val PET_HEARTS = 4
    const val SUN_BLISS_MS = 1_500L
    const val SUN_SPARKLES = 5
    const val SPARKLES_FRIEND = 5
    const val RUB_BLISS_MS = 1_300L

    const val BREATH_MS = 3_400f
    const val BREATH_X = 0.015f
    const val BREATH_Y = 0.03f

    // player.css `@keyframes blink`: 92% open, 95% shut, 100% open, on a 5.2 s loop.
    const val BLINK_MS = 5_200L
    const val BLINK_FROM = 0.935f
    const val BLINK_TO = 0.97f
}

/** What [FriendLife] needs from the story screen it lives in: the page's refs, the shared drawings and sounds. */
class LifeStage(
    val refs: () -> SceneRefs,
    val fx: HelpFx,
    val sounds: Sounds,
    val kit: Kit,
    val scope: CoroutineScope,
)

/**
 * The animal friends come alive (docs/APP_ARCHITECTURE.md section 10, player.js `react`, `pet`, `setPose`).
 *
 * - A tap on a friend ([onTap], from `StoryScreen`'s `onUnconsumedTap`) plays its voice, shows its word and plays the
 *   next of its moves. Six taps within 8 s and it rests instead: sleepy for 2.6 s, z's and a purr; taps while it rests
 *   only show z's. "Never a noise button."
 * - A held press ([pet], from the scene's hold) gives it the happy closed-eyes face, 4 hearts and a purr for 1.5 s.
 * - Poses: [pose] and [bliss] are what a help moment reaches through [HelpFx] (the bedtime blanket, the rub).
 * - A tap on the sun or moon gives the sun its happy face for 1.5 s with sparkles.
 * - Idle: [RunIdle] drives the breath ([Modifier.friendLife]) and the blink ([lookOf]).
 *
 * Make one where `StoryScreen` is called. It keeps nothing between pages: [newPage] clears it. Time comes from the
 * [CoroutineScope] of the [LifeStage] and from [now], so tests run it on virtual time.
 */
@Suppress("TooManyFunctions")
class FriendLife(
    private val now: () -> Long = monotonicClock(),
) {
    private var stage: LifeStage? = null
    private val kept = mutableStateMapOf<String, Pose>()
    private val temporary = mutableStateMapOf<String, Pose>()
    private val blissful = mutableStateMapOf<String, Boolean>()
    private val resting = HashSet<String>()
    private val taps = HashMap<String, MutableList<Long>>()
    private val jobs = HashMap<String, Job>()
    private var sunJob: Job? = null
    private val idleMs = mutableLongStateOf(0L)
    private var blinking by mutableStateOf(false)

    /** True while the sun shows its happy face. */
    var celestialBliss by mutableStateOf(false)
        private set

    /** Called by `StoryScreen`; until it is, taps and holds do nothing. */
    fun bind(stage: LifeStage) {
        this.stage = stage
    }

    /** A new page: poses, rests and counts all start over (player.js builds new friend elements per page). */
    fun newPage() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        sunJob?.cancel()
        kept.clear()
        temporary.clear()
        blissful.clear()
        resting.clear()
        taps.clear()
        celestialBliss = false
    }

    /** How [id] looks now: a pose of its own, the happy closed eyes, or mid-blink. */
    fun lookOf(id: String): FriendLook =
        FriendLook(pose = temporary[id] ?: kept[id], bliss = blissful[id] == true, blink = blinking)

    /** A tap the help moment did not use (`StoryScreen`'s `onUnconsumedTap`). */
    fun onTap(target: TargetRef?) {
        when (target) {
            is TargetRef.Friend -> friendTapped(target.id)
            TargetRef.Celestial -> celestialTapped()
            else -> Unit
        }
    }

    /** A press on [id] held for 520 ms (player.js `pet`). The release is not a tap. */
    fun pet(id: String) {
        val s = stage ?: return
        bliss(id, LifeConst.PET_MS)
        s.fx.topOf(s.refs(), TargetRef.Friend(id))?.let { s.fx.hearts(it, LifeConst.PET_HEARTS) }
        s.sounds.play(Sfx.PURR)
    }

    /** [pose] for [ms], then back to what it was; or for the rest of the page when [ms] is null (`setPose`). */
    fun pose(
        id: String,
        pose: Pose,
        ms: Long? = null,
    ) {
        if (ms == null) {
            kept[id] = pose
            return
        }
        temporary[id] = pose
        later("pose:$id", ms) { temporary.remove(id) }
    }

    /** The happy closed-eyes face for [ms] (`.bliss`). */
    fun bliss(
        id: String,
        ms: Long,
    ) {
        blissful[id] = true
        later("bliss:$id", ms) { blissful.remove(id) }
    }

    /**
     * The rub finished on [id] (player.js `HELPS.rub` complete): the happy face for 1.3 s, and at bedtime then the
     * sleepy pose for the rest of the page, with z's.
     */
    fun rubbed(
        id: String,
        bedtime: Boolean,
    ) {
        val s = stage ?: return
        bliss(id, LifeConst.RUB_BLISS_MS)
        if (bedtime) {
            later("rub:$id", LifeConst.RUB_BLISS_MS) {
                pose(id, Pose.SLEEPY)
                s.fx.topOf(s.refs(), TargetRef.Friend(id))?.let { s.fx.zzz(it) }
            }
        }
    }

    private fun friendTapped(id: String) {
        val s = stage ?: return
        val at = now()
        val recent =
            taps.getOrPut(id) { mutableListOf() }.also { l ->
                l.removeAll { at - it >= LifeConst.TAP_WINDOW_MS }
            }
        when {
            id in resting -> {
                s.fx.topOf(s.refs(), TargetRef.Friend(id))?.let { s.fx.zzz(it) }
            }

            recent.size >= LifeConst.TAPS_BEFORE_REST -> {
                rest(s, id)
            }

            else -> {
                recent += at
                answer(s, id, recent.size)
            }
        }
    }

    /** The voice, the word and the move of a tap that was not the one that made it rest. */
    private fun answer(
        s: LifeStage,
        id: String,
        count: Int,
    ) {
        val ref = TargetRef.Friend(id)
        s.sounds.play(friendVoice(id))
        s.fx.topOf(s.refs(), ref)?.let {
            s.fx.bubble(
                it,
                s.kit.friends[id]
                    ?.sound
                    .orEmpty(),
                big = false,
            )
        }
        val moves = ArtGeometry.FRIENDS[id]?.moves.orEmpty()
        s.fx.move(id, if (moves.isEmpty()) "hop" else moves[count % moves.size])
        if (id == "matt" ||
            id == "misha"
        ) {
            s.fx.centerOf(s.refs(), ref)?.let { s.fx.sparkles(it, LifeConst.SPARKLES_FRIEND) }
        }
    }

    private fun rest(
        s: LifeStage,
        id: String,
    ) {
        resting += id
        taps.remove(id)
        pose(id, Pose.SLEEPY, LifeConst.REST_MS)
        s.fx.topOf(s.refs(), TargetRef.Friend(id))?.let { s.fx.zzz(it) }
        s.sounds.play(Sfx.PURR)
        later("rest:$id", LifeConst.REST_MS) { resting -= id }
    }

    private fun celestialTapped() {
        val s = stage ?: return
        celestialBliss = true
        s.sounds.play(Sfx.SPARKLE)
        s.fx.centerOf(s.refs(), TargetRef.Celestial)?.let { s.fx.sparkles(it, LifeConst.SUN_SPARKLES) }
        sunJob?.cancel()
        sunJob =
            s.scope.launch {
                delay(LifeConst.SUN_BLISS_MS)
                celestialBliss = false
            }
    }

    /** Runs [then] after [ms], replacing an earlier timer of the same [key]. */
    private fun later(
        key: String,
        ms: Long,
        then: () -> Unit,
    ) {
        val scope = stage?.scope ?: return
        jobs[key]?.cancel()
        jobs[key] =
            scope.launch {
                delay(ms)
                then()
            }
    }

    /** 0 to 1 and back every 3.4 s, eased (player.css `breathe`). */
    internal fun breath(): Float {
        val cycle = idleMs.longValue / LifeConst.BREATH_MS % 1f
        return DriftEasing.transform(if (cycle < 0.5f) cycle * 2f else 2f - cycle * 2f)
    }

    /**
     * The idle clock: the friends breathe and blink while this is in the composition and [animate] is true. Goldens
     * leave [animate] false, so they stay still.
     */
    @Composable
    fun RunIdle(animate: Boolean) {
        if (!animate) return
        LaunchedEffect(this) {
            var start = -1L
            while (true) {
                withFrameMillis { t ->
                    if (start < 0) start = t
                    idleMs.longValue = t - start
                    val phase = idleMs.longValue % LifeConst.BLINK_MS / LifeConst.BLINK_MS.toFloat()
                    val shut = phase in LifeConst.BLINK_FROM..LifeConst.BLINK_TO
                    if (shut != blinking) blinking = shut
                }
            }
        }
    }
}

/**
 * The idle breath of player.css `.fbody`: the friend swells to 1.015 x 1.03 from its feet and back, every 3.4 s, once
 * [FriendLife.RunIdle] runs. [id] is for later, when friends differ; they all breathe alike now.
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.friendLife(
    id: String,
    life: FriendLife,
): Modifier {
    val box = ArtGeometry.FRIEND_VIEW_BOX
    val origin = TransformOrigin(0.5f, -box[1] / box[3])
    return graphicsLayer {
        val p = life.breath()
        scaleX = 1f + LifeConst.BREATH_X * p
        scaleY = 1f + LifeConst.BREATH_Y * p
        transformOrigin = origin
    }
}

private fun monotonicClock(): () -> Long {
    val start = TimeSource.Monotonic.markNow()
    return { start.elapsedNow().inWholeMilliseconds }
}
