package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.TargetRef

/** Stub until task 1333: completes on a tap on the target (it picks the first colour). */
class ColorMoment(
    override val spec: HelpSpec.Color,
    env: HelpEnv,
) : HelpMoment {
    private val ref: TargetRef = env.refOf(spec.target)

    @Composable
    override fun Overlay(scope: HelpScope) = Unit

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean {
        if (target?.let(::matches) != true) return false
        scope.complete(HelpResult.ColorPicked(spec.options.first()))
        return true
    }

    private fun matches(target: TargetRef) = target == ref

    override fun hintTargets(scope: HelpScope): List<TargetRef> = listOf(ref)

    override suspend fun auto(scope: HelpScope) {
        scope.complete(HelpResult.ColorPicked(spec.options.first()))
    }
}
