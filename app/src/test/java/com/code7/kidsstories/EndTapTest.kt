package com.code7.kidsstories

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.end.FriendsBook
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.home.Library
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class EndTapTest {
    @get:Rule
    val rule = createComposeRule()

    private val kit: Kit
    private val stories: Map<String, Story>

    init {
        val repository = ContentRepository()
        kit = runBlocking { repository.kit() }
        stories = runBlocking { with(TestStories) { repository.storiesWithFixture() }.associateBy { it.id } }
    }

    private fun recordingSounds(out: MutableList<Sfx>): Sounds =
        object : Sounds {
            override fun play(sfx: Sfx) {
                out += sfx
            }
        }

    @Test
    fun dayEndTitleDotsAndSounds() {
        val played = mutableListOf<Sfx>()
        var readAgainCount = 0
        var homeCount = 0
        val story = stories.getValue("pips-big-paddle")
        val paths = allPaths(story)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            EndScreen(
                story = story,
                path = paths[1],
                pathsFound = setOf(paths[0], paths[1]),
                allPaths = paths,
                onReadAgain = { readAgainCount++ },
                onHome = { homeCount++ },
                sounds = recordingSounds(played),
                childName = "Zoe",
                kit = kit,
                animate = false,
            )
        }
        rule.waitForIdle()

        rule.onNodeWithText("The End").assertIsDisplayed()
        rule.onNodeWithText("You found 2 of 4 ways this story can go").assertIsDisplayed()
        rule.onNodeWithTag("end-dot-0").assertContentDescriptionEquals("Path found")
        rule.onNodeWithTag("end-dot-1").assertContentDescriptionEquals("Path found")
        rule.onNodeWithTag("end-dot-2").assertContentDescriptionEquals("Path not found")
        rule.onNodeWithTag("end-dot-3").assertContentDescriptionEquals("Path not found")

        assertEquals(listOf(Sfx.YAY), played)

        rule.onNodeWithTag("end-btn-read-again").performClick()
        rule.onNodeWithTag("end-btn-home").performClick()
        assertEquals(1, readAgainCount)
        assertEquals(1, homeCount)
        assertEquals(listOf(Sfx.YAY, Sfx.POP, Sfx.POP), played)
    }

    @Test
    fun bedtimeEndShowsSleepyFirstFriendAndDimsAfterThreeAndHalfSeconds() {
        val story = stories.getValue("goodnight-bo")
        val paths = allPaths(story)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            EndScreen(
                story = story,
                path = paths.first(),
                pathsFound = setOf(paths.first()),
                allPaths = paths,
                onReadAgain = {},
                onHome = {},
                bedtime = true,
                kit = kit,
                animate = true,
            )
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()

        rule.onNodeWithText("Good night, Bo!").assertIsDisplayed()
        rule.onNodeWithTag("end-friend-bo-sleepy").assertIsDisplayed()
        rule.onNodeWithTag("end-friend-olive-happy").assertIsDisplayed()
        rule.onNodeWithTag("end-friend-hazel-happy").assertIsDisplayed()
        rule.onNodeWithTag("end-backdrop").assertExists()
        rule.onNodeWithTag("end-backdrop-sleep").assertDoesNotExist()

        rule.mainClock.advanceTimeBy(3_000)
        rule.waitForIdle()
        rule.onNodeWithTag("end-backdrop-sleep").assertExists()
    }

    /** Reduce motion: nothing hops, but the screen still goes dark for sleep. */
    @Test
    fun bedtimeEndStillDimsWithReduceMotion() {
        val story = stories.getValue("goodnight-bo")
        val paths = allPaths(story)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            EndScreen(
                story = story,
                path = paths.first(),
                pathsFound = setOf(paths.first()),
                allPaths = paths,
                onReadAgain = {},
                onHome = {},
                bedtime = true,
                kit = kit,
                animate = false,
            )
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        rule.onNodeWithTag("end-backdrop-sleep").assertDoesNotExist()

        rule.mainClock.advanceTimeBy(3_000)
        rule.waitForIdle()
        rule.onNodeWithTag("end-backdrop-sleep").assertExists()
    }

    @Test
    fun familyEndIncludesChildName() {
        val story = stories.getValue(TestStories.SNOW_ID)
        val paths = allPaths(story)
        rule.setContent {
            EndScreen(
                story = story,
                path = paths.first(),
                pathsFound = setOf(paths.first()),
                allPaths = paths,
                onReadAgain = {},
                onHome = {},
                childName = "Zoe",
                kit = kit,
                animate = false,
            )
        }
        rule.onNodeWithText("The End · Merry Christmas, Zoe!").assertIsDisplayed()
    }

    @Test
    fun friendsBookOrderFamilyTagsMetVsUnmetAndTapSounds() {
        val played = mutableListOf<Sfx>()
        var backed = 0
        rule.setContent {
            FriendsBook(
                kit = kit,
                met = setOf("pip", "bo", "luna", "matt"),
                sounds = recordingSounds(played),
                onBack = { backed++ },
            )
        }
        rule.waitForIdle()

        rule.onNodeWithText("Animal Friends").assertIsDisplayed()
        rule.onNodeWithText("New friends\ncoming soon").assertExists()

        // Met friends show their names; unmet friends hide their names.
        rule.onNodeWithText("Pip").assertIsDisplayed()
        rule.onNodeWithText("Bo").assertIsDisplayed()
        rule.onNodeWithText("Luna").assertIsDisplayed()
        rule.onNodeWithText("Matt").assertExists()
        rule.onNodeWithText("Fern").assertDoesNotExist()
        rule.onNodeWithText("Tully").assertDoesNotExist()
        rule.onNodeWithText("Olive").assertDoesNotExist()
        rule.onNodeWithText("Hazel").assertDoesNotExist()
        rule.onNodeWithText("Misha").assertDoesNotExist()

        // Family tag appears only on non-public friends (matt, misha).
        rule.onNodeWithTag("family-tag-matt", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("family-tag-misha", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("family-tag-pip", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("family-tag-luna", useUnmergedTree = true).assertDoesNotExist()

        // 5-column kit order: first row left-to-right, second row below it; "more" comes after the last friend.
        val pipBounds = rule.onNodeWithTag("friend-cell-pip").getUnclippedBoundsInRoot()
        val fernBounds = rule.onNodeWithTag("friend-cell-fern").getUnclippedBoundsInRoot()
        val boBounds = rule.onNodeWithTag("friend-cell-bo").getUnclippedBoundsInRoot()
        val hazelBounds = rule.onNodeWithTag("friend-cell-hazel").getUnclippedBoundsInRoot()
        val mishaBounds = rule.onNodeWithTag("friend-cell-misha").getUnclippedBoundsInRoot()
        val moreBounds = rule.onNodeWithTag("friend-cell-more").getUnclippedBoundsInRoot()
        assertTrue(pipBounds.left < fernBounds.left && fernBounds.left < boBounds.left)
        assertEquals(pipBounds.top, boBounds.top)
        assertTrue(hazelBounds.top > pipBounds.top)
        assertTrue(mishaBounds.left < moreBounds.left)
        assertEquals(mishaBounds.top, moreBounds.top)

        // Tap sounds: met friend plays voice, unmet/more cells stay silent, back plays POP.
        rule.onNodeWithTag("friend-cell-pip").performClick()
        rule.onNodeWithTag("friend-cell-fern").performClick()
        rule.onNodeWithTag("friend-cell-matt").performScrollTo().performClick()
        rule.onNodeWithTag("friend-cell-more").performScrollTo().performClick()
        rule.onNodeWithTag("friends-back").performClick()
        assertEquals(1, backed)
        assertEquals(listOf(Sfx.VOICE_PIP, Sfx.VOICE_MATT, Sfx.POP), played)
    }

    @Test
    fun friendsBookWithoutAFamilyPackHasNoFamilyPlaces() {
        // The kit the app gives the book (task 1984): Matt and Misha are left out unless a family pack uses them.
        val shown = Library.of(kit, stories.values.filter { it.pack != "family" }).kit
        rule.setContent {
            FriendsBook(
                kit = shown,
                met = setOf("pip"),
                sounds = recordingSounds(mutableListOf()),
                onBack = {},
            )
        }
        rule.waitForIdle()
        rule.onNodeWithTag("friend-cell-matt").assertDoesNotExist()
        rule.onNodeWithTag("friend-cell-misha").assertDoesNotExist()
        rule.onNodeWithText("Family", useUnmergedTree = true).assertDoesNotExist()
        // Nineteen friends and the "more" cell: four full rows, the last one reached by scrolling.
        rule.onNodeWithTag("friend-cell-luna").assertIsDisplayed()
        rule.onNodeWithTag("friend-cell-willow").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("friend-cell-more").assertIsDisplayed()
    }

    @Test
    fun friendsBookWithAFamilyPackShowsOnlyTheFriendsItUses() {
        val family = TestStories.snow.copy(id = "family-one", cast = listOf("matt", "luna"))
        val shown = Library.of(kit, stories.values.filter { it.pack != "family" } + family).kit
        rule.setContent {
            FriendsBook(kit = shown, met = setOf("matt"), sounds = recordingSounds(mutableListOf()), onBack = {})
        }
        rule.waitForIdle()
        rule.onNodeWithTag("friend-cell-matt").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Matt").assertIsDisplayed()
        rule.onNodeWithTag("friend-cell-misha").assertDoesNotExist()
    }
}
