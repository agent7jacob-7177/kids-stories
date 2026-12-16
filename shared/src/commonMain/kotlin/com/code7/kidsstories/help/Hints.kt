package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.code7.kidsstories.stage.TargetRef

/**
 * The hint (player.js `hint()`): a glow on the targets and the finger pointing at them. Stub until task 1334: it keeps
 * track of whether the hint is up and draws nothing.
 */
class Hints {
    /** True from the hint timer until the moment is done. */
    var shown by mutableStateOf(false)
        private set

    /** The targets the hint points at, while [shown]. */
    var targets: List<TargetRef> by mutableStateOf(emptyList())
        private set

    fun show(
        moment: HelpMoment,
        scope: HelpScope,
    ) {
        targets = moment.hintTargets(scope)
        shown = true
    }

    fun clear() {
        shown = false
        targets = emptyList()
    }

    /** Draws the hint on the stage. Nothing yet. */
    @Suppress("UnusedParameter")
    @Composable
    fun Overlay(scope: HelpScope) = Unit
}
