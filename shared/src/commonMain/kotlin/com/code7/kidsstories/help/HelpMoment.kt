package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef

/** One page's interactive help (player.js `HELPS.<type>`). The host creates it when the page is shown. */
interface HelpMoment {
    val spec: HelpSpec

    /** Its own drawings and gestures on the stage (count numbers, drag item, swatches, cards). Fills the stage. */
    @Composable
    fun Overlay(scope: HelpScope)

    /** A tap on the scene. True = consumed, so it does not reach `onUnconsumedTap`. */
    fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean

    /** Where the hint finger points, in order. */
    fun hintTargets(scope: HelpScope): List<TargetRef>

    /** Does the moment by itself after the timeout. */
    suspend fun auto(scope: HelpScope)

    /**
     * Props the scene must not draw right now because the moment draws them itself (the drag item while it is
     * carried, and once it is given away). The scene still lays them out, so their bounds stay known. Read in
     * composition, so a moment backs it with snapshot state. Added by the task 1332 review; default: none.
     */
    val hiddenProps: Set<TargetRef.Prop> get() = emptySet()
}

/**
 * What a moment may use. [complete] ends the moment (the engine's `helpDone`). [reveal] is an addition to the
 * contract (default does nothing): it draws a hidden friend, for the find moment.
 */
class HelpScope(
    val refs: SceneRefs,
    val sounds: Sounds,
    val narrator: Narrator,
    val complete: (HelpResult) -> Unit,
    val reveal: (friendId: String) -> Unit = {},
)

/** player.js `beginHelp`: the hint after 5.5 s, the "Let's do it together!" help after 16 s. */
data class HelpTimings(
    val hintMs: Long = 5_500,
    val autoMs: Long = 16_000,
)
