package com.code7.kidsstories.nav

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppNavTest {
    @Test
    fun startsOnHome() = assertEquals(Destination.Home, AppNav().current)

    @Test
    fun homeToStoryThenEndThenHome() {
        val nav = AppNav()
        nav.openStory("pips-big-paddle")
        assertEquals(Destination.Story("pips-big-paddle"), nav.current)
        nav.storyEnded("pips-big-paddle", "01")
        assertEquals(Destination.End("pips-big-paddle", "01"), nav.current)
        nav.home()
        assertEquals(Destination.Home, nav.current)
    }

    @Test
    fun readAgainFromTheEndOpensTheSameStory() {
        val nav = AppNav()
        nav.storyEnded("goodnight-bo", "")
        nav.readAgain()
        assertEquals(Destination.Story("goodnight-bo"), nav.current)
    }

    @Test
    fun readAgainOutsideTheEndScreenDoesNothing() {
        val nav = AppNav()
        nav.readAgain()
        assertEquals(Destination.Home, nav.current)
    }

    @Test
    fun backGoesHomeFromEveryScreen() {
        val screens: List<(AppNav) -> Unit> =
            listOf(
                { it.openStory("a") },
                { it.storyEnded("a", "0") },
                { it.openFriendsBook() },
                { it.openSettings() },
            )
        for (go in screens) {
            val nav = AppNav()
            go(nav)
            assertTrue(nav.back())
            assertEquals(Destination.Home, nav.current)
        }
    }

    @Test
    fun backFromLicenceGoesToAboutThenSettingsThenHome() {
        val nav = AppNav()
        nav.openSettings()
        nav.openAbout()
        nav.openLicence("Apache-2.0")
        assertTrue(nav.back())
        assertEquals(Destination.About, nav.current)
        assertTrue(nav.back())
        assertEquals(Destination.Settings, nav.current)
        assertTrue(nav.back())
        assertEquals(Destination.Home, nav.current)
    }

    @Test
    fun backOnHomeDoesNothing() {
        val nav = AppNav()
        assertFalse(nav.back())
        assertEquals(Destination.Home, nav.current)
    }

    @Test
    fun everyDestinationSurvivesSaveAndRestore() {
        val all =
            listOf(
                Destination.Home,
                Destination.Story("pips-big-paddle"),
                Destination.End("pips-big-paddle", "012"),
                Destination.End("goodnight-bo", ""),
                Destination.FriendsBook,
                Destination.Settings,
                Destination.About,
                Destination.Licence("Apache-2.0"),
            )
        for (d in all) assertEquals(d, AppNav.decode(AppNav.encode(d)))
        assertEquals(Destination.Home, AppNav.decode("garbage"))
    }
}
