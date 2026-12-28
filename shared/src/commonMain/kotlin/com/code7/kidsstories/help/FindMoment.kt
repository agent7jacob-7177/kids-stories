@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.delay

private object FindConst {
    /**
     * player.js `reveal` shows the "Peekaboo!" bubble 300 ms after the friend steps out, over the spot it lands on.
     * The friend's bounds are read while it is still in the air, so the bubble waits for the 650 ms arc to end.
     */
    const val PEEKABOO_DELAY_MS = 650L

    /** Frames to wait for the revealed friend's bounds before giving up on the bubble (about a second). */
    const val BOUNDS_WAIT_FRAMES = 60
}

/** player.js `HELPS.find` and `reveal`: tap the hiding prop (or the hidden friend) and the friend pops out. */
class FindMoment(
    override val spec: HelpSpec.Find,
    private val env: HelpEnv,
) : HelpMoment {
    private val targetRef = TargetRef.Friend(spec.target)
    private val hideRef = env.refOf(spec.hideIn)
    private var completed by mutableStateOf(false)

    /**
     * The bubble goes over the friend's new spot. The scene draws the friend (and learns its bounds) only after
     * `scope.reveal`, so it is placed here once those bounds exist, not at the moment of the tap.
     */
    @Composable
    override fun Overlay(scope: HelpScope) {
        if (!completed) return
        LaunchedEffect(Unit) {
            delay(FindConst.PEEKABOO_DELAY_MS)
            var top = env.fx.topOf(scope.refs, targetRef)
            var frames = 0
            while (top == null && frames++ < FindConst.BOUNDS_WAIT_FRAMES) {
                withFrameMillis { }
                top = env.fx.topOf(scope.refs, targetRef)
            }
            top?.let { env.fx.bubble(it, "Peekaboo!", big = true) }
        }
    }

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean {
        if (completed) return false
        val isTarget = target == hideRef || target == targetRef
        if (isTarget) doIt(scope)
        return isTarget
    }

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(hideRef)

    override fun accessibleTargets(refs: SceneRefs): Set<TargetRef> = if (completed) emptySet() else setOf(hideRef)

    override suspend fun auto(scope: HelpScope) {
        scope.fingerTap(env.fx.centerOf(scope.refs, hideRef))
        doIt(scope)
    }

    private fun doIt(scope: HelpScope) {
        if (completed) return
        completed = true
        // player.js: `poke(hide, hide_in)` (the prop's sound, no sparkles), then `reveal`: the friend steps out to
        // the nearest free spot, jumps, and says its own voice.
        env.poke(scope.refs, scope.sounds, spec.hideIn, strong = false)
        scope.reveal(spec.target)
        env.fx.move(spec.target, "jump")
        scope.sounds.play(friendVoice(spec.target))
        scope.complete(HelpResult.Done)
    }
}
