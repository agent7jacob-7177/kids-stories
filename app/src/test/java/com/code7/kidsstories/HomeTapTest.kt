package com.code7.kidsstories

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Taps on the home screen: the gift unwraps and then opens today's story; a book opens its story. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class HomeTapTest {
    @get:Rule
    val rule = createComposeRule()

    private val played = mutableListOf<Sfx>()
    private val opened = mutableListOf<String>()
    private var friends = 0

    private fun show() {
        val repository = ContentRepository()
        val kit = runBlocking { repository.kit() }
        val stories = runBlocking { repository.storyIds().map { repository.story(it) } }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            HomeScreen(
                kit = kit,
                today = stories.first { it.id == "pips-big-paddle" },
                shelf = listOf(stories.first { it.id == "goodnight-bo" }),
                childName = "Aditi",
                sounds =
                    object : Sounds {
                        override fun play(sfx: Sfx) {
                            played += sfx
                        }
                    },
                onOpenStory = { opened += it },
                onFriendsBook = { friends++ },
                onSettings = {},
                animate = false,
            )
        }
    }

    @Test
    fun giftUnwrapsThenOpensTodaysStoryOnce() {
        show()
        rule.onNodeWithTag("gift").performClick()
        rule.mainClock.advanceTimeBy(300)
        // A second tap while the lid opens still gets its pop and does not open anything twice.
        rule.onNodeWithTag("gift").performClick()
        assertEquals(emptyList<String>(), opened)
        rule.mainClock.advanceTimeBy(1_500)
        assertEquals(listOf("pips-big-paddle"), opened)
        assertEquals(listOf(Sfx.YAY, Sfx.POP), played)
    }

    @Test
    fun bookReadsThatStoryAgainWithAPop() {
        show()
        rule.onNodeWithTag("book-goodnight-bo").performClick()
        assertEquals(listOf("goodnight-bo"), opened)
        assertEquals(listOf(Sfx.POP), played)
    }

    @Test
    fun friendsButtonOpensTheBook() {
        show()
        rule.onNodeWithTag("friends-button").performClick()
        assertEquals(1, friends)
    }
}
