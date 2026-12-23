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
) {
    /** Decodes `files/kit.json`. */
    suspend fun kit(): Kit = ContentJson.decodeFromString(Kit.serializer(), read("files/kit.json").decodeToString())

    /** The ids of the stories inside the app, sorted. */
    suspend fun bundledIds(): List<String> =
        ContentJson.decodeFromString(read("files/stories/index.json").decodeToString())

    /** The bundled ids, then the visible downloaded ids in schedule order. */
    suspend fun storyIds(): List<String> = bundledIds() + packs?.visibleIds(schedule.unlocked()).orEmpty()

    /** Decodes the story with the given [id]: bundled first, else an installed one. */
    suspend fun story(id: String): Story {
        val text = packs?.takeIf { id !in bundledIds() }?.readStoryText(id)
        return if (text != null) {
            ContentJson.decodeFromString(Story.serializer(), text)
        } else {
            ContentJson.decodeFromString(Story.serializer(), read("files/stories/$id.json").decodeToString())
        }
    }
}
