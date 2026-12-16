@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.delay

/** player.js `HELPS.find`: tap the hiding prop (or the hidden friend) and the friend pops out. */
class FindMoment(
    override val spec: HelpSpec.Find,
    private val env: HelpEnv,
) : HelpMoment {
    private val targetRef = TargetRef.Friend(spec.target)
    private val hideRef = env.refOf(spec.hideIn)
    private var completed by mutableStateOf(false)
    private var friendRevealed by mutableStateOf(false)

    @Composable
    override fun Overlay(scope: HelpScope) {
        // Poke the hiding prop: a small wiggle animation
        if (!friendRevealed) {
            LaunchedEffect(Unit) {
                env.fx.move(spec.hideIn, "wiggle")
                delay(700L)
            }
        }
    }

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean {
        if (completed) return false
        val isTarget = target == hideRef || target == targetRef
        if (isTarget) {
            doIt(scope)
        }
        return isTarget
    }

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(hideRef)

    override suspend fun auto(scope: HelpScope) {
        delay(MomentConst.AUTO_FINGER_MS)
        doIt(scope)
    }

    private fun doIt(scope: HelpScope) {
        if (completed) return
        completed = true

        // Poke the hiding prop (sound + sparkles)
        env.poke(scope.refs, scope.sounds, spec.hideIn, strong = true)

        // Reveal the friend at the nearest free spot
        scope.reveal(spec.target)
        friendRevealed = true

        // Friend's voice + jump animation
        scope.sounds.play(Sfx.BOING)
        env.fx.move(spec.target, "jump")

        // "Peekaboo!" bubble over the friend
        val bubbleAt = env.fx.topOf(scope.refs, targetRef)
        if (bubbleAt != null) {
            env.fx.bubble(bubbleAt, "Peekaboo!", big = true)
        }

        scope.complete(HelpResult.Done)
    }
}
