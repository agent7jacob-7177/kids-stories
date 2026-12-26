package com.code7.kidsstories.pack

/** Most stories one check can unlock after a long gap or a forward clock change (`docs/PACK_FORMAT.md` section 5). */
object ScheduleLimits {
    const val MAX_GAIN = 30
}

/**
 * What the device remembers for the daily schedule: how many stories are unlocked (by position in the index), the
 * local calendar day (days since 1970-01-01) of the last check that was counted, and the days counted after the last
 * story or on days skipped by `min_app_version`. A port of `tools/pack_schedule.py`; `ScheduleRulesTest` is the case
 * table of `tests/test_pack_schedule.py`.
 */
data class ScheduleState(
    val unlocked: Int = 0,
    val lastDay: Long? = null,
    val replay: Int = 0,
)

/** Runs at app start, on resume and whenever Home is shown. [today] is the device's local day. */
fun advance(
    state: ScheduleState,
    today: Long,
    total: Int,
): ScheduleState = advance(state, today, List(total.coerceAtLeast(0)) { true })

/**
 * Runs at app start, on resume and whenever Home is shown. [playable] says which positions in the index this app
 * version can play (`min_app_version` met and not withdrawn); unplayable positions still unlock in
 * [ScheduleState.unlocked] so a later app update reveals them without a reset, while [ScheduleState.replay] moves on
 * as after the last story.
 */
fun advance(
    state: ScheduleState,
    today: Long,
    playable: List<Boolean>,
): ScheduleState {
    val total = playable.size
    val last = state.lastDay
    return when {
        total <= 0 -> {
            state
        }

        last == null -> {
            ScheduleState(1, today, 0)
        }

        // Clock moved back: re-anchor, nothing is taken away and nothing is given.
        today < last -> {
            state.copy(unlocked = minOf(state.unlocked, total), lastDay = today)
        }

        else -> {
            val gain = minOf(today - last, ScheduleLimits.MAX_GAIN.toLong()).toInt()
            stepAdvance(state, today, playable, gain)
        }
    }
}

private fun stepAdvance(
    state: ScheduleState,
    today: Long,
    playable: List<Boolean>,
    gain: Int,
): ScheduleState {
    val total = playable.size
    var unlocked = minOf(state.unlocked, total)
    var replay = state.replay
    if (gain == 0) {
        if (unlocked in 1 until total && playable[unlocked - 1]) replay = 0
    } else {
        repeat(gain) {
            if (unlocked < total) {
                replay = if (playable[unlocked]) 0 else replay + 1
                unlocked++
            } else {
                replay++
            }
        }
    }
    return ScheduleState(unlocked, today, replay)
}

/**
 * Position (0-based) of today's story: the newest unlocked playable one; after the last playable story (or on a day
 * whose unlocked story this app skips) a repeat, one different playable story a day, walking the shelf again from the
 * start. Null with nothing unlocked or nothing playable unlocked.
 */
fun todaysPosition(
    state: ScheduleState,
    total: Int,
): Int? = todaysPosition(state, List(total.coerceAtLeast(0)) { true })

fun todaysPosition(
    state: ScheduleState,
    playable: List<Boolean>,
): Int? {
    val total = playable.size
    if (total <= 0 || state.unlocked <= 0) return null
    val unlocked = minOf(state.unlocked, total)
    val ready = (0 until unlocked).filter { playable[it] }
    return when {
        ready.isEmpty() -> null
        state.replay == 0 -> ready.last()
        else -> ready[(state.replay - 1) % ready.size]
    }
}

/**
 * Position of the story the child will get next: the next playable one to unlock, or the next repeat when the next
 * position is skipped or all stories are unlocked.
 */
fun tomorrowsPosition(
    state: ScheduleState,
    total: Int,
): Int? = tomorrowsPosition(state, List(total.coerceAtLeast(0)) { true })

fun tomorrowsPosition(
    state: ScheduleState,
    playable: List<Boolean>,
): Int? {
    val total = playable.size
    if (total <= 0 || state.unlocked <= 0) return null
    val unlocked = minOf(state.unlocked, total)
    val ready = (0 until unlocked).filter { playable[it] }
    return when {
        unlocked < total && playable[unlocked] -> unlocked
        ready.isEmpty() -> null
        else -> ready[state.replay % ready.size]
    }
}
