package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.TargetRef

/** Stub until task 1331: completes on a tap on any prop of the counted kind. */
class CountMoment(
    override val spec: HelpSpec.Count,
    env: HelpEnv,
) : HelpMoment {
    private val ref: TargetRef = env.refOf(spec.kind)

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

    private fun matches(target: TargetRef) = target is TargetRef.Prop && target.kind == spec.kind

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(ref)

    override suspend fun auto(scope: HelpScope) {
        scope.complete(HelpResult.Done)
    }
}
