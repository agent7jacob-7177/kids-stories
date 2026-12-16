package com.code7.kidsstories.stage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * A press that is held (player.js `onDown`): after [holdMs] without having moved more than [slop] in total, [onHold]
 * runs once. The release of a held press is not a tap: [release] says so. Positions are in stage units. Time comes
 * from [scope], so tests run it on virtual time.
 */
class HoldDetector(
    private val scope: CoroutineScope,
    private val holdMs: Long = HOLD_MS,
    private val slop: Float = HOLD_SLOP,
    private val onHold: () -> Unit,
) {
    private var job: Job? = null
    private var last = 0f to 0f
    private var travelled = 0f
    private var held = false

    fun press(
        x: Float,
        y: Float,
    ) {
        job?.cancel()
        last = x to y
        travelled = 0f
        held = false
        job =
            scope.launch {
                delay(holdMs)
                if (travelled < slop) {
                    held = true
                    onHold()
                }
            }
    }

    fun move(
        x: Float,
        y: Float,
    ) {
        travelled += hypot(x - last.first, y - last.second)
        last = x to y
        if (travelled >= slop) job?.cancel()
    }

    /** The press ended or was cancelled. True when it had become a hold, so the release must not count as a tap. */
    fun release(): Boolean {
        job?.cancel()
        return held
    }

    companion object {
        const val HOLD_MS = 520L
        const val HOLD_SLOP = 14f
    }
}
