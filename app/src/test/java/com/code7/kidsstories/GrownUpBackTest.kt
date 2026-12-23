package com.code7.kidsstories

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.code7.kidsstories.settings.AboutScreen
import com.code7.kidsstories.settings.AppSettings
import com.code7.kidsstories.settings.CheckOutcome
import com.code7.kidsstories.settings.FamilyPackInfo
import com.code7.kidsstories.settings.LicenceScreen
import com.code7.kidsstories.settings.SettingsScreen
import com.code7.kidsstories.settings.StoryDownloads
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** In a narrow window the scrolling column covers the corner; a real touch on Back must still reach the button. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w600dp-h900dp-port-mdpi")
class GrownUpBackTest {
    @get:Rule
    val rule = createComposeRule()

    private fun backWorks(screen: @Composable (onBack: () -> Unit) -> Unit) {
        var backs = 0
        rule.setContent { screen { backs++ } }
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()
        assertEquals(1, backs)
    }

    @Test
    fun settings() = backWorks { SettingsScreen(AppSettings(), onBack = it) }

    @Test
    fun settingsWithDownloads() =
        backWorks {
            SettingsScreen(AppSettings(), onBack = it, downloads = NoDownloads)
        }

    @Test
    fun settingsWithTheRemoveQuestionOpen() {
        var backs = 0
        rule.setContent { SettingsScreen(AppSettings(), onBack = { backs++ }, downloads = NoDownloads) }
        rule.onNodeWithTag("remove-downloads").performScrollTo().performClick()
        rule.onNodeWithTag("remove-confirm").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun settingsWithTheFamilyPackAndItsRemoveQuestionOpen() {
        var backs = 0
        val family = FakeFamily(FamilyPackInfo("Family Test Pack", 1, 5_000))
        rule.setContent {
            SettingsScreen(AppSettings(), onBack = { backs++ }, family = family, rememberPicker = { _, _ -> {} })
        }
        rule.onNodeWithTag("family-remove").performScrollTo().performClick()
        rule.onNodeWithTag("family-remove-confirm").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    private object NoDownloads : StoryDownloads {
        override suspend fun usedBytes() = 0L

        override suspend fun checkNow() = CheckOutcome.UP_TO_DATE

        override suspend fun removeDownloaded() = true
    }

    @Test
    fun about() = backWorks { AboutScreen(onBack = it, onLicence = {}, version = "1.0.0") }

    @Test
    fun licence() = backWorks { LicenceScreen("Apache-2.0", onBack = it) }
}
