package com.code7.kidsstories.help

import com.code7.kidsstories.content.HelpSpec

/** Maps every [HelpSpec] type to its moment. Tasks 1330-1334 replace the stub files, not this one. */
object HelpRegistry {
    fun momentFor(
        spec: HelpSpec,
        env: HelpEnv,
    ): HelpMoment =
        when (spec) {
            is HelpSpec.Tap -> TapMoment(spec, env)
            is HelpSpec.Say -> SayMoment(spec, env)
            is HelpSpec.Rub -> RubMoment(spec, env)
            is HelpSpec.Find -> FindMoment(spec, env)
            is HelpSpec.Count -> CountMoment(spec, env)
            is HelpSpec.Drag -> DragMoment(spec, env)
            is HelpSpec.Color -> ColorMoment(spec, env)
            is HelpSpec.Choose -> ChooseMoment(spec, env)
        }
}
