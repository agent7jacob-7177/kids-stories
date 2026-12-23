package com.code7.kidsstories.content

import com.code7.kidsstories.pack.PackSchedule
import com.code7.kidsstories.pack.PackStore
import com.code7.kidsstories.resources.Res

/**
 * Loads and decodes the bundled kit, story index, and individual stories from Compose resources, and the stories
 * downloaded into [packs] (task 1958). Bundled and downloaded stories decode the same way and come out as the same
 * [Story]. A downloaded story is listed only when it is fully installed and its position is below the schedule's
 * unlocked count; bundled stories are always listed.
 */
class ContentRepository(
    private val read: suspend (path: String) -> ByteArray = { Res.readBytes(it) },
    private val packs: PackStore? = null,
    private val schedule: PackSchedule = PackSchedule.Interim,
    /** The family pack's own store (task 1974); its stories have no schedule position. */
    private val family: PackStore? = null,
) {
    /** Decodes `files/kit.json`. */
    suspend fun kit(): Kit = ContentJson.decodeFromString(Kit.serializer(), read("files/kit.json").decodeToString())

    /** The ids of the stories inside the app, sorted. */
    suspend fun bundledIds(): List<String> =
        ContentJson.decodeFromString(read("files/stories/index.json").decodeToString())

    /**
     * The stories by schedule position: the applied index, or with none the bundled stories by id (section 5). A
     * bundled story the index does not list (the family story, until task 1974) has no position here.
     */
    suspend fun scheduleIds(): List<String> = packs?.appliedIndex()?.stories?.map { it.id } ?: bundledIds().sorted()

    /** `teaser_friend` of each story of the applied index, for tomorrow's silhouette. */
    suspend fun scheduleTeasers(): Map<String, String> =
        packs
            ?.appliedIndex()
            ?.stories
            ?.filter { it.teaserFriend.isNotEmpty() }
            ?.associate { it.id to it.teaserFriend }
            .orEmpty()

    /** The bundled ids, then the visible downloaded ids in schedule order. */
    suspend fun storyIds(): List<String> {
        val own = bundledIds() + packs?.visibleIds(schedule.unlocked()).orEmpty()
        return own + familyIds(own.toSet())
    }

    /**
     * The family pack's stories. An id that a bundled or public story also has is hidden: the public one wins
     * (`docs/PACK_FORMAT.md` section 12.2).
     */
    private suspend fun familyIds(shown: Set<String>): List<String> {
        val reserved = shown + reservedIds()
        return family?.installedIds().orEmpty().filter { it !in reserved }
    }

    /** Every id a family story may not use: bundled, in the applied public index, or an installed public story. */
    suspend fun reservedIds(): Set<String> =
        bundledIds().toSet() +
            packs
                ?.appliedIndex()
                ?.stories
                ?.map { it.id }
                .orEmpty() +
            packs
                ?.installed()
                ?.stories
                ?.map { it.id }
                .orEmpty()

    /** Decodes the story with the given [id]: bundled first, else an installed one. */
    suspend fun story(id: String): Story {
        val text =
            packs?.takeIf { id !in bundledIds() }?.readStoryText(id)
                ?: family?.takeIf { id !in reservedIds() }?.readStoryText(id)
        return if (text != null) {
            ContentJson.decodeFromString(Story.serializer(), text)
        } else {
            ContentJson.decodeFromString(Story.serializer(), read("files/stories/$id.json").decodeToString())
        }
    }
}
