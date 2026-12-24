package com.code7.kidsstories

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.code7.kidsstories.pack.FamilyImportResult
import com.code7.kidsstories.settings.AppSettings
import com.code7.kidsstories.settings.FamilyPackInfo
import com.code7.kidsstories.settings.SettingsScreen
import com.code7.kidsstories.sound.NoSounds
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The add result is on screen without scrolling at a landscape tablet size (task 2285). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1024dp-h600dp-land-mdpi")
class SettingsFamilyMessageTest {
    @get:Rule
    val rule = createComposeRule()

    private var picked: ((String?) -> Unit)? = null

    private fun show(family: FakeFamily) {
        rule.setContent {
            SettingsScreen(
                AppSettings(),
                onBack = {},
                sounds = NoSounds,
                family = family,
                rememberPicker = { _, done ->
                    picked = done
                    {}
                },
            )
        }
        rule.waitForIdle()
    }

    @Test
    fun theAddedMessageIsInViewAfterAnAdd() {
        show(FakeFamily())
        rule.onNodeWithTag("family-add").performScrollTo()
        picked!!("/tmp/incoming/pack.ghpack")
        rule.waitForIdle()
        rule.onNodeWithTag("family-message").assertIsDisplayed().assertTextContains("Added", substring = true)
    }

    @Test
    fun theErrorMessageIsInViewAfterAFailedAdd() {
        show(FakeFamily(result = FamilyImportResult.Refused("a file does not match its checksum")))
        rule.onNodeWithTag("family-add").performScrollTo()
        picked!!("/tmp/incoming/pack.ghpack")
        rule.waitForIdle()
        rule
            .onNodeWithTag(
                "family-message",
            ).assertIsDisplayed()
            .assertTextContains("Nothing was changed", substring = true)
    }
}
