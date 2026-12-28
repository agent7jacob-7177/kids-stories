package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef

internal object MomentConst {
    /** How long the auto help lets the finger travel before it taps (the finger itself is the hints' job). */
    const val AUTO_FINGER_MS = 900L
}

/** player.js `HELPS.tap`: tap the friend or prop and it reacts. */
class TapMoment(
    override val spec: HelpSpec.Tap,
    private val env: HelpEnv,
) : HelpMoment {
    private val ref = env.refOf(spec.target)

    @Composable
    override fun Overlay(scope: HelpScope) = Unit

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean {
        if (target != ref) return false
        doIt(scope)
        return true
    }

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(ref)

    override fun accessibleTargets(refs: SceneRefs): Set<TargetRef> = setOf(ref)

    override suspend fun auto(scope: HelpScope) {
        scope.fingerTap(env.fx.centerOf(scope.refs, ref))
        doIt(scope)
    }

    private fun doIt(scope: HelpScope) {
        env.touch(scope.refs, scope.sounds, ref)
        scope.complete(HelpResult.Done)
    }
}
