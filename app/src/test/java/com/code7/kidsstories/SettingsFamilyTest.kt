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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "Add a story pack" in the grown-ups' settings (task 1974), with a fake family store and a fake picker. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h1500dp-land-mdpi")
class SettingsFamilyTest {
    @get:Rule
    val rule = createComposeRule()

    private var picked: ((String?) -> Unit)? = null
    private var pickerOpened = 0

    private fun show(family: FakeFamily) {
        rule.setContent {
            SettingsScreen(
                AppSettings(),
                onBack = {},
                sounds = NoSounds,
                family = family,
                rememberPicker = { _, done ->
                    picked = done
                    { pickerOpened++ }
                },
            )
        }
        rule.waitForIdle()
    }

    @Test
    fun nothingShowsWithoutAFamilyStore() {
        rule.setContent { SettingsScreen(AppSettings(), onBack = {}, sounds = NoSounds, showName = false) }
        rule.onNodeWithTag("name-field").assertDoesNotExist()
        rule.onAllNodesWithTag("family-add").assertCountEquals(0)
    }

    @Test
    fun theButtonOpensThePickerAndAPickedFileIsAdded() {
        val family = FakeFamily()
        show(family)
        rule.onNodeWithTag("family-add").performScrollTo().performClick()
        assertEquals(1, pickerOpened)
        picked!!("/tmp/incoming/pack.ghpack")
        rule.waitForIdle()
        assertEquals(listOf("/tmp/incoming/pack.ghpack"), family.imported)
        rule
            .onNodeWithTag(
                "family-message",
            ).performScrollTo()
            .assertTextContains("Added Family Test Pack", substring = true)
        rule.onNodeWithTag("family-info").performScrollTo().assertTextContains("2 stories", substring = true)
    }

    @Test
    fun aRefusedFileSaysNothingChanged() {
        val family = FakeFamily(result = FamilyImportResult.Refused("a file does not match its checksum"))
        show(family)
        picked!!("/tmp/incoming/pack.ghpack")
        rule.waitForIdle()
        rule
            .onNodeWithTag(
                "family-message",
            ).performScrollTo()
            .assertTextContains("Nothing was changed", substring = true)
        assertEquals(null, family.installed)
    }

    @Test
    fun theInstalledPackShowsItsNameCountAndSizeAndRemovesAfterAConfirm() {
        val family = FakeFamily(FamilyPackInfo("Family Test Pack", 1, 5_000))
        show(family)
        rule.onNodeWithTag("family-info").performScrollTo().assertTextContains("Family Test Pack", substring = true)
        rule.onNodeWithTag("family-info").assertTextContains("1 story, 5 KB", substring = true)
        rule.onNodeWithTag("family-remove").performScrollTo().performClick()
        rule.onNodeWithTag("family-remove-no").performScrollTo().performClick()
        assertEquals(0, family.removals)
        rule.onNodeWithTag("family-remove").performScrollTo().performClick()
        rule.onNodeWithTag("family-remove-yes").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(1, family.removals)
    }

    @Test
    fun anOpenedFileWaitsForAYesInSettings() {
        val family = FakeFamily()
        show(family)
        family.offer("/tmp/incoming/pack.ghpack")
        rule.waitForIdle()
        rule.onNodeWithTag("family-pending").performScrollTo().assertIsDisplayed()
        assertEquals(emptyList<String>(), family.imported)
        rule.onNodeWithTag("family-pending-no").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(emptyList<String>(), family.imported)
        family.offer("/tmp/incoming/pack.ghpack")
        rule.waitForIdle()
        rule.onNodeWithTag("family-pending-add").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(listOf("/tmp/incoming/pack.ghpack"), family.imported)
    }
}
