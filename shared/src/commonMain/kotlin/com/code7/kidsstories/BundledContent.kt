package com.code7.kidsstories

import com.code7.kidsstories.resources.Res
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The part of a story file the placeholder screen needs. Phase 2 replaces this with the full model. */
@Serializable
data class StorySummary(
    val id: String,
    val title: String,
)

/** Reads the stories and the kit bundled from `stories/samples/edited/` and `kit/` (see :shared's build file). */
object BundledContent {
    val storyIds: List<String> = listOf("goodnight-bo", "pips-big-paddle", "the-snowy-surprise")

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun loadStory(id: String): StorySummary =
        json.decodeFromString(StorySummary.serializer(), Res.readBytes("files/stories/$id.json").decodeToString())

    suspend fun loadKitBytes(): ByteArray = Res.readBytes("files/kit.json")
}
