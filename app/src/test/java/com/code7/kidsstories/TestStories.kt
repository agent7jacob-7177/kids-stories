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

    val snow: Story by lazy { fixture(SNOW_ID) }

    /** One invented story for each setting of kit 0.2 (task 1968): `tests/fixtures/stories/<setting>-fixture.json`. */
    val NEW_SETTING_IDS = listOf("cove", "burrow", "orchard", "meadow", "puddles").map { "$it-fixture" }

    fun fixture(id: String): Story =
        ContentJson.decodeFromString(Story.serializer(), File("../tests/fixtures/stories/$id.json").readText())

    /** The story with [id] from the bundled stories, or a test fixture. */
    suspend fun ContentRepository.storyOrFixture(id: String): Story =
        if (id.endsWith("-fixture")) fixture(id) else story(id)

    /** Every bundled story, then the snow fixture. */
    suspend fun ContentRepository.storiesWithFixture(): List<Story> = storyIds().map { story(it) } + snow
}
