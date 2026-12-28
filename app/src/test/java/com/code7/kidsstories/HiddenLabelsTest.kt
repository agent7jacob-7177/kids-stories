package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.content.ChooseOption
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.FriendPlacement
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Page
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.PropPlacement
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.end.FriendsBook
import com.code7.kidsstories.help.HelpFx
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.settings.GrownUpGate
import com.code7.kidsstories.sound.NoSounds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Words a screen reader must hear once or not at all (task 3032). iOS showed each of these a second time in the
 * tree: every text here has to go through `hiddenFromReaders()`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HiddenLabelsTest {
    @get:Rule
    val rule = createComposeRule()

    private val kit: Kit = runBlocking { ContentRepository().kit() }

    private object QuickNarrator : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = onWord(-1)

        override fun stop() = Unit
    }

    private val hidden = SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility)

    /** How many text nodes saying [text] a screen reader is still given. */
    private fun read(text: String): Int =
        rule.onAllNodes(hasText(text) and !hidden, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun advance(ms: Long = 600) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun activate(description: String) {
        rule.onNodeWithContentDescription(description).performSemanticsAction(SemanticsActions.OnClick)
        advance()
    }

    private fun countThenChoose(): Story {
        val pip = listOf(FriendPlacement("pip", "left", Pose.HAPPY))
        return Story(
            format = "1.0",
            id = "labels",
            title = "Labels",
            pack = "public",
            mode = StoryMode.DAY,
            setting = "pond",
            theme = "kindness",
            refrain = "Yay!",
            cast = listOf("pip", "bo"),
            start = "count",
            pages =
                listOf(
                    Page(
                        id = "count",
                        scene = Scene("pond", "day", friends = pip, props = listOf(PropPlacement("lily-pad", 2))),
                        text = "Count.",
                        help = HelpSpec.Count(kind = "lily-pad", n = 2, prompt = "Count it!"),
                        next = "choose",
                    ),
                    Page(
                        id = "choose",
                        scene = Scene("pond", "day", friends = pip),
                        text = "Choose.",
                        help =
                            HelpSpec.Choose(
                                options = listOf(ChooseOption("bo", "Bo the bunny", "count")),
                                prompt = "Who next?",
                            ),
                    ),
                ),
        )
    }

    @Test
    fun storyBannerCountBadgeAndChoiceCardsAreNotRepeated() {
        val story = countThenChoose()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story,
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = NoSounds,
                    progress = InMemoryProgressStore(),
                    childName = "Zoe",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                    onEnd = {},
                )
            }
        }
        advance()

        // The banner is one node with the words as its name.
        rule.onNode(hasContentDescription("Count it!")).assertExists()
        assertEquals(0, read("Count it!"))

        activate("Lily pad 1")
        // The badge waits for the pad's drawn place, then pops in.
        advance()
        rule.onNode(hasText("1"), useUnmergedTree = true).assertExists()
        assertEquals(0, read("1"))
        activate("Lily pad 2")
        activate("Next page")

        assertEquals(0, read("Bo the bunny"))
    }

    @Test
    fun gateButtonsAreNamedOnce() {
        rule.mainClock.autoAdvance = false
        rule.setContent { GrownUpGate(onOpen = {}, sounds = NoSounds) }
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        advance(3_100)
        rule.onNodeWithTag("grown-up-gate").performTouchInput { up() }
        rule.waitForIdle()

        assertEquals(0, read("Cancel"))
        assertEquals(0, read("Check"))
    }

    @Test
    fun friendsBookNamesAreNotRepeated() {
        rule.setContent { FriendsBook(kit = kit, met = setOf("pip"), sounds = NoSounds, onBack = {}) }
        rule.waitForIdle()

        assertEquals(0, read("Pip"))
    }

    @Test
    fun endScreenPathDotsAreNotRead() {
        val story = runBlocking { with(TestStories) { ContentRepository().storiesWithFixture() } }.first()
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                EndScreen(
                    story = story,
                    path = "0",
                    pathsFound = setOf("0"),
                    allPaths = listOf("0", "1"),
                    onReadAgain = {},
                    onHome = {},
                    sounds = NoSounds,
                    kit = kit,
                    animate = false,
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag("end-dot-0").assert(hidden)
        rule.onNodeWithTag("end-dot-1").assert(hidden)
    }

    @Test
    fun speechBubbleIsReadOnceAndSleepyZsNotAtAll() {
        val fx = HelpFx()
        val at =
            androidx.compose.ui.geometry
                .Offset(400f, 300f)
        fx.bubble(at, "Cheep!", big = false)
        fx.zzz(at)
        rule.mainClock.autoAdvance = false
        rule.setContent { fx.Draw() }
        advance(700)
        rule.onNode(hasText("z"), useUnmergedTree = true).assertExists()

        assertEquals(1, read("Cheep!"))
        assertEquals(0, read("z"))
        assertEquals(0, read("Z"))
    }
}
