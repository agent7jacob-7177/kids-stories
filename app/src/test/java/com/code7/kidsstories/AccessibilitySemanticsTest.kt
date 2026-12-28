package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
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
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.settings.AboutScreen
import com.code7.kidsstories.settings.AppSettings
import com.code7.kidsstories.settings.GrownUpGate
import com.code7.kidsstories.settings.SettingsScreen
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Accessibility semantics checks across Home, Story (all help types), End, FriendsBook, and Grown-Up screens
 * (task 2810).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccessibilitySemanticsTest {
    @get:Rule
    val rule = createComposeRule()

    private val kit: Kit
    private val stories: List<Story>

    init {
        val repository = ContentRepository()
        kit = runBlocking { repository.kit() }
        stories = runBlocking { with(TestStories) { repository.storiesWithFixture() } }
    }

    private object QuickNarrator : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = onWord(-1)

        override fun stop() = Unit
    }

    private fun advance(ms: Long = 600) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun isHeading() = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    /** How many nodes a screen reader can stop at that say [text]. */
    private fun spoken(text: String): Int =
        rule
            .onAllNodes(hasText(text) and !SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
            .fetchSemanticsNodes()
            .count { SemanticsProperties.ContentDescription !in it.config }

    private fun hasOnClick() = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.OnClick)

    @Test
    fun home_hasHeadingsButtonRolesAndNoDecorativeQuestionMarkOrDuplicateLabel() {
        val today = stories.first { it.id == "pips-big-paddle" }
        val bedtime = stories.first { it.id == "goodnight-bo" }
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                HomeScreen(
                    kit = kit,
                    today = today,
                    shelf = listOf(bedtime),
                    childName = "Zoe",
                    sounds = NoSounds,
                    onOpenStory = {},
                    onFriendsBook = {},
                    onSettings = {},
                    animate = false,
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithContentDescription("Giggle Hollow").assert(isHeading())
        rule.onNodeWithContentDescription("Animal Friends").assert(hasRole(Role.Button)).assert(hasOnClick())
        // Gift button has "Today's story" and the decorative orange pill below does not duplicate it.
        assertEquals(1, rule.onAllNodesWithContentDescription("Today's story").fetchSemanticsNodes().size)
        assertEquals(0, spoken("Today's story"))
        rule.onNodeWithContentDescription("Today's story").assert(hasRole(Role.Button)).assert(hasOnClick())
        // Tomorrow's "?" is hidden from accessibility; only the label is read.
        assertEquals(0, spoken("?"))
        rule.onNodeWithText("Who's coming\ntomorrow?").assertIsDisplayed()
        // Shelf book carries its mode in its accessible description without duplicate child text.
        rule.onNodeWithContentDescription("${bedtime.title}, Bedtime").assert(hasRole(Role.Button)).assert(hasOnClick())
    }

    @Suppress("LongMethod")
    @Test
    fun story_tapFindCountSayRubDragColorChoose_areCompletableViaSemanticsAndHideDecorativeProps() {
        val pipHappy = listOf(FriendPlacement("pip", "left", Pose.HAPPY))
        val story =
            Story(
                format = "1.0",
                id = "a11y-walk",
                title = "A11y Walk",
                pack = "public",
                mode = StoryMode.DAY,
                setting = "pond",
                theme = "kindness",
                refrain = "Yay!",
                cast = listOf("pip", "bo"),
                start = "tap",
                pages =
                    listOf(
                        Page(
                            id = "tap",
                            scene =
                                Scene(
                                    setting = "pond",
                                    time = "day",
                                    friends = pipHappy,
                                    props = listOf(PropPlacement("lantern", 1), PropPlacement("stone", 1)),
                                ),
                            text = "Tap the lantern.",
                            help = HelpSpec.Tap(target = "lantern", prompt = "Tap the lantern!"),
                            next = "find",
                        ),
                        Page(
                            id = "find",
                            scene =
                                Scene(
                                    setting = "pond",
                                    time = "day",
                                    friends =
                                        pipHappy + FriendPlacement("bo", "hidden", Pose.HAPPY),
                                    props = listOf(PropPlacement("log", 1), PropPlacement("apple", 1)),
                                ),
                            text = "Find Bo.",
                            help = HelpSpec.Find(target = "bo", hideIn = "log", prompt = "Tap the log!"),
                            next = "count",
                        ),
                        Page(
                            id = "count",
                            scene =
                                Scene(
                                    setting = "pond",
                                    time = "day",
                                    friends = pipHappy,
                                    props = listOf(PropPlacement("lily-pad", 2)),
                                ),
                            text = "Count lily pads.",
                            help = HelpSpec.Count(kind = "lily-pad", n = 2, prompt = "Tap both lily pads!"),
                            next = "say",
                        ),
                        Page(
                            id = "say",
                            scene = Scene(setting = "pond", time = "day", friends = pipHappy),
                            text = "Say hello.",
                            help = HelpSpec.Say(target = "pip", line = "Cheep!", prompt = "Tap Pip!"),
                            next = "rub",
                        ),
                        Page(
                            id = "rub",
                            scene = Scene(setting = "pond", time = "day", friends = pipHappy),
                            text = "Pet Pip.",
                            help = HelpSpec.Rub(target = "pip", prompt = "Rub Pip!"),
                            next = "drag",
                        ),
                        Page(
                            id = "drag",
                            scene =
                                Scene(
                                    setting = "pond",
                                    time = "day",
                                    friends = pipHappy,
                                    props = listOf(PropPlacement("apple", 1)),
                                ),
                            text = "Feed Pip.",
                            help = HelpSpec.Drag(item = "apple", to = "pip", prompt = "Give the apple to Pip!"),
                            next = "color",
                        ),
                        Page(
                            id = "color",
                            scene =
                                Scene(
                                    setting = "pond",
                                    time = "day",
                                    friends = pipHappy,
                                    props = listOf(PropPlacement("flower", 1)),
                                ),
                            text = "Pick a colour.",
                            help =
                                HelpSpec.Color(
                                    target = "flower",
                                    options = listOf("red", "blue"),
                                    prompt = "Pick a colour!",
                                ),
                            next = "choose",
                        ),
                        Page(
                            id = "choose",
                            scene = Scene(setting = "pond", time = "day", friends = pipHappy),
                            text = "Choose a friend.",
                            help =
                                HelpSpec.Choose(
                                    options =
                                        listOf(
                                            com.code7.kidsstories.content.ChooseOption(
                                                who = "bo",
                                                label = "Bo the bunny",
                                                next = "end",
                                            ),
                                        ),
                                    prompt = "Who next?",
                                ),
                        ),
                        Page(
                            id = "end",
                            scene = Scene(setting = "pond", time = "day", friends = pipHappy),
                            text = "The end.",
                            help = HelpSpec.Tap(target = "pip", prompt = "Tap Pip!"),
                            end = true,
                        ),
                    ),
            )
        var endedPath: String? = null
        val unconsumed = mutableListOf<TargetRef?>()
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
                    onUnconsumedTap = { unconsumed += it },
                    onEnd = { endedPath = it },
                )
            }
        }
        advance()

        // Tap page: lantern is interactive, decorative stone is not in accessibility tree.
        assertEquals(0, rule.onAllNodesWithContentDescription("Stone").fetchSemanticsNodes().size)
        rule
            .onNodeWithContentDescription(
                "Lantern",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance()
        rule
            .onNodeWithContentDescription(
                "Next page",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance()

        // Find page: log is interactive, decorative apple is not, and the friend who hides is not given away.
        assertEquals(0, rule.onAllNodesWithContentDescription("Bo").fetchSemanticsNodes().size)
        assertEquals(0, rule.onAllNodesWithContentDescription("Apple").fetchSemanticsNodes().size)
        rule
            .onNodeWithContentDescription(
                "Log",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance(1_000)
        rule.onNodeWithContentDescription("Next page").performSemanticsAction(SemanticsActions.OnClick)
        advance()

        // Count page: both lily pads are numbered and expose counted state.
        rule
            .onNodeWithContentDescription(
                "Lily pad 1",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance(600)
        rule.onNodeWithText("1").assertIsDisplayed()
        rule
            .onNodeWithContentDescription("Lily pad 1")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "counted 1"))
        rule
            .onNodeWithContentDescription(
                "Lily pad 2",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance()
        rule.onNodeWithContentDescription("Next page").performSemanticsAction(SemanticsActions.OnClick)
        advance()

        // Say page
        rule
            .onNodeWithContentDescription(
                "Pip",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance()
        // The moment is over: Pip answers as to a touch and does not say the line again.
        rule.runOnIdle { unconsumed.clear() }
        rule.onNodeWithContentDescription("Pip").performSemanticsAction(SemanticsActions.OnClick)
        advance()
        rule.runOnIdle { assertEquals(listOf<TargetRef?>(TargetRef.Friend("pip")), unconsumed) }
        rule.onNodeWithContentDescription("Next page").performSemanticsAction(SemanticsActions.OnClick)
        advance()

        // Rub page: accessible click completes rub without needing a multi-swing drag.
        rule
            .onNodeWithContentDescription(
                "Pip",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance()
        rule.onNodeWithContentDescription("Next page").performSemanticsAction(SemanticsActions.OnClick)
        advance()

        // Drag page: accessible click on the drag handle completes the drag.
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule
            .onNodeWithContentDescription(
                "Give apple to Pip",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance()
        rule.onNodeWithContentDescription("Next page").performSemanticsAction(SemanticsActions.OnClick)
        advance()

        // Color page
        rule
            .onNodeWithContentDescription(
                "blue",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance()
        rule.onNodeWithContentDescription("Next page").performSemanticsAction(SemanticsActions.OnClick)
        advance()

        // Choose page
        rule
            .onNodeWithContentDescription(
                "Bo the bunny",
            ).assert(hasRole(Role.Button))
            .performSemanticsAction(SemanticsActions.OnClick)
        advance(1_500)

        // End page
        rule.onNodeWithText("The end.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pip").performSemanticsAction(SemanticsActions.OnClick)
        advance(2_000)
        rule.runOnIdle { assertEquals("0", endedPath) }
    }

    @Test
    fun endScreen_and_friendsBook_haveCleanSemantics() {
        val story = stories.first { it.id == "pips-big-paddle" }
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

        rule.onNodeWithTag("end-title").assert(isHeading())
        rule.onNodeWithContentDescription("Read again").assert(hasRole(Role.Button)).assert(hasOnClick())
        rule.onNodeWithContentDescription("Home").assert(hasRole(Role.Button)).assert(hasOnClick())
        assertEquals(0, spoken("?"))
    }

    @Test
    fun friendsBook_hidesBackArrowGlyphAndQuestionMark() {
        rule.setContent {
            FriendsBook(
                kit = kit,
                met = setOf("pip"),
                sounds = NoSounds,
                onBack = {},
            )
        }
        rule.waitForIdle()

        rule.onNodeWithText("Animal Friends").assert(isHeading())
        rule.onNodeWithContentDescription("Back").assert(hasRole(Role.Button)).assert(hasOnClick())
        assertEquals(0, rule.onAllNodesWithText("←").fetchSemanticsNodes().size)
        assertEquals(0, spoken("?"))
        rule.onNodeWithContentDescription("Pip").assert(hasRole(Role.Button))
    }

    @Test
    fun grownUpArea_hasHeadingsAndInputDescriptions() {
        val settings = AppSettings(childName = "Zoe", soundOn = true)
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                SettingsScreen(
                    settings = settings,
                    onBack = {},
                    sounds = NoSounds,
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Grown-ups").assert(isHeading())
        rule.onNodeWithContentDescription("Back").assert(hasRole(Role.Button))
        rule.onNodeWithContentDescription("Child's name").assertExists()
        rule.onNodeWithContentDescription("Sound").assert(hasRole(Role.Button))
        rule.onNodeWithContentDescription("About").assert(hasRole(Role.Button))
    }

    @Test
    fun aboutScreen_hasHeadings() {
        rule.setContent {
            AboutScreen(onBack = {}, onLicence = {}, sounds = NoSounds, version = "1.0.1")
        }
        rule.waitForIdle()

        rule.onNodeWithText("About").assert(isHeading())
        rule.onNodeWithText("Version").assert(isHeading())
        rule.onNodeWithText("Privacy").assert(isHeading())
        rule.onNodeWithContentDescription("Back").assert(hasRole(Role.Button))
    }

    @Test
    fun grownUpGate_dialogHasHeadingAndAnswerDescription() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            GrownUpGate(onOpen = {}, sounds = NoSounds)
        }
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(3_100)
        rule.waitForIdle()
        rule.onNodeWithTag("grown-up-gate").performTouchInput { up() }
        rule.waitForIdle()

        rule.onNodeWithContentDescription("Answer").assertExists()
        rule.onNodeWithContentDescription("Cancel").assert(hasRole(Role.Button))
        rule.onNodeWithContentDescription("Check").assert(hasRole(Role.Button))
    }
}
