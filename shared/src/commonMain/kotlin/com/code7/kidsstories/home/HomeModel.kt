package com.code7.kidsstories.home

import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.pack.ScheduleView
import com.code7.kidsstories.progress.ProgressStore

/** The kit and every story on the device, in index order. */
class Library(
    val kit: Kit,
    val stories: List<Story>,
) {
    /**
     * Only family stories may say the child's name (docs/PACK_FORMAT.md), so without one the app has no use for it
     * and Settings does not ask (task 1984).
     */
    val usesChildName: Boolean get() = stories.any { it.pack == "family" }

    companion object {
        /**
         * The library with the family-only friends (Matt and Misha, whose art stays in the app) left out of the kit
         * unless one of the [stories] uses them (task 1984). The Animal Friends book, its silhouettes and every
         * other list of friends read this kit, so they stay hidden until a family pack that uses them is installed,
         * and hide again when it is removed. Pack checks use the full kit, not this one.
         */
        fun of(
            kit: Kit,
            stories: List<Story>,
        ): Library {
            val used = stories.flatMap { it.cast }.toSet()
            val shown = kit.friends.filter { (id, friend) -> "public" in friend.packs || id in used }
            return Library(kit.copy(friends = shown), stories)
        }
    }
}

/** Tells the app which day it is, as days since 1970-01-01, so tests and goldens can fix it. */
fun interface DayClock {
    fun epochDay(): Long

    companion object {
        private const val SECONDS_PER_DAY = 86_400L

        /** The real clock, in the tablet's local days: today's story changes at local midnight, not at UTC midnight
         * (which is 7 pm in New York, right before a bedtime story). */
        val System: DayClock =
            DayClock {
                localEpochDay(
                    kotlin.time.Clock.System
                        .now()
                        .epochSeconds,
                    localUtcOffsetSeconds(),
                )
            }

        /** Days since 1970-01-01 in a zone [offsetSeconds] from UTC; floor division, so times before 1970 work too. */
        fun localEpochDay(
            epochSeconds: Long,
            offsetSeconds: Long,
        ): Long = (epochSeconds + offsetSeconds).floorDiv(SECONDS_PER_DAY)

        fun fixed(epochDay: Long): DayClock = DayClock { epochDay }
    }
}

/** The friend whose silhouette waits for tomorrow: the first of the prototype's list who is not in [today]'s cast. */
fun tomorrowFriend(today: Story): String = TOMORROW_FRIENDS.firstOrNull { it !in today.cast } ?: "pip"

private val TOMORROW_FRIENDS = listOf("luna", "hazel", "olive", "pip", "bo", "fern", "tully")

/** What Home shows: the gift, the earlier stories on the shelf, and the friend behind tomorrow's silhouette. */
class HomePlan(
    val today: Story,
    val shelf: List<Story>,
    val tomorrow: String,
)

/**
 * Home from the schedule (`docs/PACK_FORMAT.md` section 5). [stories] are the ones on the device. Today's story is
 * the scheduled one; when it is not installed, the newest unlocked one that is. The shelf holds the other unlocked
 * stories, newest first (task 1960), then stories the child has read before the schedule existed ([read], an upgrade
 * from Build 3) and bundled stories the index does not list (these keep their given order, at the end).
 * Tomorrow's silhouette is the real next story's teaser friend (its `teaser_friend`, else a friend from its cast).
 * Null when there are no stories.
 */
fun planHome(
    view: ScheduleView,
    stories: List<Story>,
    read: Set<String>,
    knownFriends: Set<String> = TOMORROW_FRIENDS.toSet(),
): HomePlan? {
    if (stories.isEmpty()) return null
    val byId = stories.associateBy { it.id }
    val unlocked = view.state.unlocked
    val today =
        view.todayPosition?.let { byId[view.ids[it]] }
            ?: view.ids
                .take(unlocked)
                .asReversed()
                .firstNotNullOfOrNull { byId[it] }
            // A family story is never the gift in place of a scheduled one (task 1974).
            ?: stories.firstOrNull { it.pack != "family" }
            ?: stories.first()
    val position = view.ids.withIndex().associate { it.value to it.index }
    val shelf =
        stories
            .filter { it.id != today.id }
            .filter { s -> position[s.id].let { it == null || it < unlocked } || s.id in read }
            .sortedByDescending { position[it.id] ?: -1 }
    return HomePlan(today, shelf, tomorrowsFriend(view, byId, today, knownFriends))
}

/** The silhouette for tomorrow: the next story's `teaser_friend`, else a friend from its cast, else the prototype's. */
private fun tomorrowsFriend(
    view: ScheduleView,
    byId: Map<String, Story>,
    today: Story,
    knownFriends: Set<String>,
): String {
    val nextId = view.tomorrowPosition?.let { view.ids[it] }
    val cast = nextId?.let { byId[it] }?.cast.orEmpty()
    return nextId?.let { view.teasers[it] }?.takeIf { it in knownFriends }
        ?: cast.firstOrNull { it !in today.cast && it in knownFriends }
        ?: cast.firstOrNull { it in knownFriends }
        ?: tomorrowFriend(today)
}

/** The ids of stories the child has finished at least once. */
suspend fun storiesRead(
    stories: List<Story>,
    progress: ProgressStore,
): Set<String> = stories.filter { progress.pathsFound(it.id).isNotEmpty() }.map { it.id }.toSet()
