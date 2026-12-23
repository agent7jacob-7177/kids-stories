package com.code7.kidsstories

import com.code7.kidsstories.content.ContentJson
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Story
import java.io.File

/**
 * The invented snowy-hill story the tests use (task 1984): the app bundles two stories and neither has the snowy hill.
 * It is read from `tests/fixtures/stories/snow-fixture.json` and is never bundled.
 */
object TestStories {
    const val SNOW_ID = "snow-fixture"

    val snow: Story by lazy {
        val file = File("../tests/fixtures/stories/snow-fixture.json")
        ContentJson.decodeFromString(Story.serializer(), file.readText())
    }

    /** The story with [id] from the bundled stories, or the snow fixture. */
    suspend fun ContentRepository.storyOrFixture(id: String): Story = if (id == SNOW_ID) snow else story(id)

    /** Every bundled story, then the snow fixture. */
    suspend fun ContentRepository.storiesWithFixture(): List<Story> = storyIds().map { story(it) } + snow
}
