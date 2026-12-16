package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.delay

/** player.js `HELPS.say`: tap the friend and it says [HelpSpec.Say.line] in a big bubble, with its sound. */
class SayMoment(
    override val spec: HelpSpec.Say,
    private val env: HelpEnv,
) : HelpMoment {
    private val ref = TargetRef.Friend(spec.target)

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

    override suspend fun auto(scope: HelpScope) {
        delay(MomentConst.AUTO_FINGER_MS)
        doIt(scope)
    }

    private fun doIt(scope: HelpScope) {
        env.react(scope.refs, scope.sounds, spec.target, word = spec.line)
        scope.complete(HelpResult.Done)
    }
}
