package com.code7.kidsstories.content

import com.code7.kidsstories.resources.Res

/** Loads and decodes the bundled kit, story index, and individual stories from Compose resources. */
class ContentRepository(
    private val read: suspend (path: String) -> ByteArray = { Res.readBytes(it) },
) {
    /** Decodes `files/kit.json`. */
    suspend fun kit(): Kit = ContentJson.decodeFromString(Kit.serializer(), read("files/kit.json").decodeToString())

    /** Decodes the sorted list of bundled story IDs from `files/stories/index.json`. */
    suspend fun storyIds(): List<String> =
        ContentJson.decodeFromString(read("files/stories/index.json").decodeToString())

    /** Decodes the story with the given [id] from `files/stories/<id>.json`. */
    suspend fun story(id: String): Story =
        ContentJson.decodeFromString(Story.serializer(), read("files/stories/$id.json").decodeToString())
}
