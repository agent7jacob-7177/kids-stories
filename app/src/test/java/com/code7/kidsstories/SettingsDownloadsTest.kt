package com.code7.kidsstories

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.code7.kidsstories.settings.AppSettings
import com.code7.kidsstories.settings.CheckOutcome
import com.code7.kidsstories.settings.SettingsScreen
import com.code7.kidsstories.settings.StoryDownloads
import com.code7.kidsstories.settings.formatBytes
import com.code7.kidsstories.sound.NoSounds
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The story-download part of the grown-ups' settings (task 1961), with a fake in place of the pack store. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h1500dp-land-mdpi")
class SettingsDownloadsTest {
    @get:Rule
    val rule = createComposeRule()

    private class FakeDownloads(
        var bytes: Long = 12_345_678,
        var outcome: CheckOutcome = CheckOutcome.UP_TO_DATE,
    ) : StoryDownloads {
        var checks = 0
        var removals = 0

        override suspend fun usedBytes() = bytes

        override suspend fun checkNow(): CheckOutcome = outcome.also { checks++ }

        override suspend fun removeDownloaded(): Boolean {
            removals++
            bytes = 0
            return true
        }
    }

    private val settings = AppSettings()
    private val fake = FakeDownloads()

    private fun show() {
        rule.setContent { SettingsScreen(settings, onBack = {}, sounds = NoSounds, downloads = fake) }
        rule.waitForIdle()
    }

    @Test
    fun goldenWithTheRemoveQuestionOpen() {
        show()
        rule.onNodeWithTag("remove-downloads").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/settings_downloads.png")
    }

    @Test
    fun downloadsAndWifiOnlyAreOnByDefaultAndSwitchOff() {
        show()
        assertTrue(settings.downloadsOn)
        assertTrue(settings.wifiOnly)
        rule.onNodeWithTag("downloads-switch").performClick()
        assertFalse(settings.downloadsOn)
        rule.onNodeWithTag("wifi-switch").performClick()
        assertFalse(settings.wifiOnly)
        rule.onNodeWithTag("downloads-switch").performClick()
        assertTrue(settings.downloadsOn)
    }

    @Test
    fun theStorageUsedIsShown() {
        show()
        rule.onNodeWithTag("storage-used").assertTextContains("12.3 MB", substring = true)
    }

    @Test
    fun formatsSizes() {
        assertEquals("0 KB", formatBytes(0))
        assertEquals("1 KB", formatBytes(10))
        assertEquals("850 KB", formatBytes(850_000))
        assertEquals("1.0 MB", formatBytes(1_000_000))
        assertEquals("12.3 MB", formatBytes(12_345_678))
    }

    @Test
    fun removingAsksFirstAndKeepingChangesNothing() {
        show()
        rule.onNodeWithTag("remove-downloads").performClick()
        rule.onNodeWithTag("remove-confirm").assertIsDisplayed()
        // It says what is kept and what happens next.
        rule.onNodeWithText("child's name", substring = true).assertIsDisplayed()
        rule.onNodeWithText("download again", substring = true).assertIsDisplayed()
        assertEquals(0, fake.removals)
        rule.onNodeWithTag("remove-no").performClick()
        rule.onNodeWithTag("remove-confirm").assertDoesNotExist()
        assertEquals(0, fake.removals)
        assertEquals("friend", settings.childName)
    }

    @Test
    fun confirmingRemovesOnceAndRefreshesTheStorage() {
        show()
        rule.onNodeWithTag("remove-downloads").performClick()
        rule.onNodeWithTag("remove-yes").performClick()
        rule.waitForIdle()
        assertEquals(1, fake.removals)
        rule.onNodeWithTag("remove-confirm").assertDoesNotExist()
        rule.onNodeWithTag("storage-used").assertTextContains("0 KB", substring = true)
        rule.onNodeWithTag("download-message").assertTextContains("removed", substring = true)
        // Only the downloads: the name and the switches stay.
        assertEquals("friend", settings.childName)
        assertTrue(settings.downloadsOn)
    }

    @Test
    fun theWarningSaysWhetherStoriesComeBack() {
        settings.downloadsOn = false
        show()
        rule.onNodeWithTag("remove-downloads").performClick()
        rule.onNodeWithText("will not come back", substring = true).assertIsDisplayed()
    }

    @Test
    fun checkNowWorksOnlyWhileDownloadsAreOn() {
        show()
        rule.onNodeWithTag("check-now").performClick()
        rule.waitForIdle()
        assertEquals(1, fake.checks)
        rule.onNodeWithTag("download-message").assertTextContains("No new stories", substring = true)
        rule.onNodeWithTag("downloads-switch").performClick()
        rule.onNodeWithTag("check-now").performClick()
        rule.waitForIdle()
        assertEquals(1, fake.checks)
    }

    @Test
    fun theNoteIsTrueForBothSettings() {
        show()
        rule.onNodeWithTag("privacy-note").performScrollTo()
        rule.onNodeWithTag("privacy-note").assertTextContains("sends nothing about your child", substring = true)
        rule.onNodeWithTag("downloads-switch").performClick()
        rule.onNodeWithTag("privacy-note").assertTextContains("not using the internet", substring = true)
    }
}
