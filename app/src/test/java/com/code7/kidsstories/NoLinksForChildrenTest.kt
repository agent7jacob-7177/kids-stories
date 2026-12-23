package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.end.FriendsBook
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.home.shelf
import com.code7.kidsstories.home.todayStory
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.settings.AboutScreen
import com.code7.kidsstories.sound.NoSounds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A child's path never reaches a link: the screens a child can open (Home, the player, the end screen, the friends
 * book) have no node for About, the privacy button, a licence or the support address. Those are in About, which only
 * Settings opens, and Settings only opens past the gate (see the gate tests).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class NoLinksForChildrenTest {
    @get:Rule
    val rule = createComposeRule()

    private val repository = ContentRepository()
    private val kit = runBlocking { repository.kit() }
    private val stories = runBlocking { repository.storyIds().map { repository.story(it) } }

    private object QuickNarrator : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = onWord(-1)

        override fun stop() = Unit
    }

    private val linkNode =
        SemanticsMatcher("a node for About, the privacy policy, a licence or support") { node ->
            val tag = node.config.getOrNull(SemanticsProperties.TestTag).orEmpty()
            val texts =
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .joinToString { it.text }
            tag.startsWith("licence") || tag == "privacy-button" || tag == "about-button" || tag == "about-screen" ||
                texts in setOf("About", "Privacy policy", "Licences", "Credits") || texts.contains("support@")
        }

    private fun assertNoLinks() {
        rule.waitForIdle()
        rule.onAllNodes(linkNode).assertCountEquals(0)
    }

    @Test
    fun homeHasNone() {
        rule.setContent {
            HomeScreen(
                kit = kit,
                today = checkNotNull(todayStory(stories, 20_002)),
                shelf = shelf(stories, emptySet()),
                childName = "Aditi",
                sounds = NoSounds,
                onOpenStory = {},
                onFriendsBook = {},
                onSettings = {},
                animate = false,
            )
        }
        assertNoLinks()
    }

    @Test
    fun theStoryPlayerHasNone() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = stories.first { it.id == "goodnight-bo" }.copy(start = "p1"),
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = NoSounds,
                    progress = InMemoryProgressStore(),
                    childName = "Aditi",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                    onEnd = {},
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        assertNoLinks()
    }

    @Test
    fun theEndScreenHasNone() {
        val story = stories.first { it.id == "pips-big-paddle" }
        val paths = allPaths(story)
        rule.setContent {
            EndScreen(
                story = story,
                path = paths.first(),
                pathsFound = setOf(paths.first()),
                allPaths = paths,
                onReadAgain = {},
                onHome = {},
                sounds = NoSounds,
                childName = "Aditi",
                kit = kit,
                animate = false,
            )
        }
        assertNoLinks()
    }

    @Test
    fun theFriendsBookHasNone() {
        rule.setContent { FriendsBook(kit = kit, met = setOf("pip", "bo"), sounds = NoSounds, onBack = {}) }
        assertNoLinks()
    }

    @Test
    fun aboutOpensThePolicyPageOnlyFromItsButton() {
        val opened = mutableListOf<String>()
        val handler =
            object : UriHandler {
                override fun openUri(uri: String) {
                    opened += uri
                }
            }
        rule.setContent {
            CompositionLocalProvider(LocalUriHandler provides handler) {
                AboutScreen(onBack = {}, onLicence = {}, sounds = NoSounds, version = "1.0.0")
            }
        }
        assertEquals(emptyList<String>(), opened)
        rule.onNodeWithTag("privacy-button").performScrollTo().performClick()
        assertEquals(listOf("https://agent7jacob.com/privacy/giggle-hollow/"), opened)
    }
}
