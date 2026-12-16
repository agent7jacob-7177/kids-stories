package com.code7.kidsstories.home

import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.progress.ProgressStore

/** The kit and every bundled story, in index order. */
class Library(
    val kit: Kit,
    val stories: List<Story>,
)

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

/**
 * Today's story, until daily stories arrive: the bundled story at index `epochDay % count`. Null with no stories.
 */
fun todayStory(
    stories: List<Story>,
    epochDay: Long,
): Story? = if (stories.isEmpty()) null else stories[(epochDay.mod(stories.size.toLong())).toInt()]

/** The friend whose silhouette waits for tomorrow: the first of the prototype's list who is not in [today]'s cast. */
fun tomorrowFriend(today: Story): String = TOMORROW_FRIENDS.firstOrNull { it !in today.cast } ?: "pip"

private val TOMORROW_FRIENDS = listOf("luna", "hazel", "olive", "pip", "bo", "fern", "tully")

/** The ids of stories the child has finished at least once. */
suspend fun storiesRead(
    stories: List<Story>,
    progress: ProgressStore,
): Set<String> = stories.filter { progress.pathsFound(it.id).isNotEmpty() }.map { it.id }.toSet()

/** The stories on the shelf: those read before, in library order. */
fun shelf(
    stories: List<Story>,
    read: Set<String>,
): List<Story> = stories.filter { it.id in read }
