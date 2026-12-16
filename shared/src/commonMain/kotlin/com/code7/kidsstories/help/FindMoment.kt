package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.TargetRef

/** Stub until task 1330: completes on a tap on the hiding prop. */
class FindMoment(
    override val spec: HelpSpec.Find,
    env: HelpEnv,
) : HelpMoment {
    private val ref: TargetRef = env.refOf(spec.hideIn)

    @Composable
    override fun Overlay(scope: HelpScope) = Unit

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean {
        if (target?.let(::matches) != true) return false
        // Task 1330 adds the sound, the move and the "Peekaboo!" bubble.
        scope.reveal(spec.target)
        scope.complete(HelpResult.Done)
        return true
    }

    private fun matches(target: TargetRef) = target == ref || target == TargetRef.Friend(spec.target)

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(ref)

    override suspend fun auto(scope: HelpScope) {
        // Task 1330 adds the sound, the move and the "Peekaboo!" bubble.
        scope.reveal(spec.target)
        scope.complete(HelpResult.Done)
    }
}
