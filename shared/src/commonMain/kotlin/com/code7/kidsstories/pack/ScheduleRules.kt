package com.code7.kidsstories.pack

/** Most stories one check can unlock after a long gap or a forward clock change (`docs/PACK_FORMAT.md` section 5). */
object ScheduleLimits {
    const val MAX_GAIN = 30
}

/**
 * What the device remembers for the daily schedule: how many stories are unlocked (by position in the index), the
 * local calendar day (days since 1970-01-01) of the last check that was counted, and the days counted after the last
 * story. A port of `tools/pack_schedule.py`; `ScheduleRulesTest` is the case table of `tests/test_pack_schedule.py`.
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
): ScheduleState {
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
            val room = maxOf(total - state.unlocked, 0)
            val taken = minOf(gain, room)
            val unlocked = minOf(state.unlocked + taken, total)
            // Days past the last story are not banked for stories added later; they only move the repeat along.
            val replay = if (state.unlocked + taken >= total) state.replay + (gain - taken) else 0
            ScheduleState(unlocked, today, replay)
        }
    }
}

/**
 * Position (0-based) of today's story: the newest unlocked one; after the last story a repeat, one different story
 * a day, walking the shelf again from the start. Null with nothing unlocked.
 */
fun todaysPosition(
    state: ScheduleState,
    total: Int,
): Int? {
    if (total <= 0 || state.unlocked <= 0) return null
    val unlocked = minOf(state.unlocked, total)
    return if (unlocked < total || state.replay == 0) unlocked - 1 else (state.replay - 1) % total
}

/** Position of the story the child will get next: the next one to unlock, or the next repeat after the last. */
fun tomorrowsPosition(
    state: ScheduleState,
    total: Int,
): Int? {
    if (total <= 0 || state.unlocked <= 0) return null
    val unlocked = minOf(state.unlocked, total)
    return if (unlocked < total) unlocked else state.replay % total
}
