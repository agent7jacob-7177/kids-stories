package com.code7.kidsstories.pack

import com.code7.kidsstories.home.DayClock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Where the schedule state is kept between runs. */
interface ScheduleStorage {
    suspend fun load(): ScheduleState

    suspend fun save(state: ScheduleState)
}

/** Keeps the state in memory only: tests, previews and a container with no saved settings. */
class MemoryScheduleStorage(
    private var state: ScheduleState = ScheduleState(),
) : ScheduleStorage {
    override suspend fun load(): ScheduleState = state

    override suspend fun save(state: ScheduleState) {
        this.state = state
    }
}

/**
 * The schedule as of this moment: the stories by position, their teaser friends, playable flags, and the counted
 * state.
 */
class ScheduleView(
    val ids: List<String>,
    val teasers: Map<String, String>,
    val state: ScheduleState,
    val playable: List<Boolean> = List(ids.size) { true },
) {
    val todayPosition: Int? get() = todaysPosition(state, playable)
    val tomorrowPosition: Int? get() = tomorrowsPosition(state, playable)
}

/**
 * The one schedule object (`docs/PACK_FORMAT.md` section 5). Every call to [view] counts the local day first, so the
 * rule runs at app start, on resume and whenever Home is shown. [sequence] is the stories by position (the applied
 * index, or the bundled stories by id); [teasers] maps an id to its `teaser_friend`; [playable] says which positions
 * this app version can play (`min_app_version` met and not withdrawn).
 */
class DailySchedule(
    private val storage: ScheduleStorage,
    private val clock: DayClock,
    private val sequence: suspend () -> List<String>,
    private val teasers: suspend () -> Map<String, String> = { emptyMap() },
    private val playable: (suspend () -> List<Boolean>?)? = null,
) : PackSchedule {
    private val lock = Mutex()

    suspend fun view(): ScheduleView =
        lock.withLock {
            val ids = sequence()
            val canPlay = playable?.invoke()?.takeIf { it.size == ids.size } ?: List(ids.size) { true }
            val before = storage.load()
            val after = advance(before, clock.epochDay(), canPlay)
            if (after != before) storage.save(after)
            ScheduleView(ids, teasers(), after, canPlay)
        }

    override suspend fun unlocked(): Int = view().state.unlocked
}
