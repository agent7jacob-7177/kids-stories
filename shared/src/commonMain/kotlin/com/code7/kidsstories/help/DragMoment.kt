package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.TargetRef

/** Stub until task 1332: completes on a tap on the item. */
class DragMoment(
    override val spec: HelpSpec.Drag,
    env: HelpEnv,
) : HelpMoment {
    private val ref: TargetRef = env.refOf(spec.item)

    @Composable
    override fun Overlay(scope: HelpScope) = Unit

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean {
        if (target?.let(::matches) != true) return false
        scope.complete(HelpResult.Done)
        return true
    }

    private fun matches(target: TargetRef) = target == ref

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(ref)

    override suspend fun auto(scope: HelpScope) {
        scope.complete(HelpResult.Done)
    }
}
