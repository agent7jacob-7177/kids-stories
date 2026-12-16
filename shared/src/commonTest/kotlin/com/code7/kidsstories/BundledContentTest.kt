package com.code7.kidsstories

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BundledContentTest : PlatformTestBase() {
    @Test
    fun bundledStoriesLoadWithTheirIdsAndTitles() =
        runTest {
            val stories = BundledContent.storyIds.map { BundledContent.loadStory(it) }
            assertEquals(
                listOf(
                    StorySummary("goodnight-bo", "Goodnight, Bo"),
                    StorySummary("pips-big-paddle", "Pip and the Big Pond"),
                    StorySummary("the-snowy-surprise", "The Snowy Surprise"),
                ),
                stories,
            )
        }

    @Test
    fun kitIsBundled() =
        runTest {
            assertTrue(BundledContent.loadKitBytes().isNotEmpty())
        }
}
