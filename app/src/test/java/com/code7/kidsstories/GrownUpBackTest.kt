package com.code7.kidsstories

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.code7.kidsstories.settings.AboutScreen
import com.code7.kidsstories.settings.AppSettings
import com.code7.kidsstories.settings.LicenceScreen
import com.code7.kidsstories.settings.SettingsScreen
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
    fun about() = backWorks { AboutScreen(onBack = it, onLicence = {}, version = "1.0.0") }

    @Test
    fun licence() = backWorks { LicenceScreen("Apache-2.0", onBack = it) }
}
