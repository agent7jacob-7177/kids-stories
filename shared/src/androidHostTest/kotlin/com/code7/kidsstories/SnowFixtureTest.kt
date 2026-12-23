package com.code7.kidsstories

import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Kotlin copy of the snow fixture must be the JSON file the app tests and the Python tests read. */
class SnowFixtureTest {
    @Test
    fun theKotlinCopyEqualsTheFixtureFile() {
        val file = File("../tests/fixtures/stories/snow-fixture.json")
        assertEquals(Json.parseToJsonElement(file.readText()), Json.parseToJsonElement(SnowFixture.JSON))
    }

    @Test
    fun noBundledStoryIsTheFixture() {
        val bundled = File("../stories/samples/edited").listFiles().orEmpty().map { it.nameWithoutExtension }
        assertEquals(false, SnowFixture.ID in bundled)
    }
}
