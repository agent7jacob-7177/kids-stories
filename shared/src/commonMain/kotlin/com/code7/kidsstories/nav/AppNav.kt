package com.code7.kidsstories.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Where the app is. Each is one full screen. */
sealed interface Destination {
    data object Home : Destination

    data class Story(
        val id: String,
    ) : Destination

    data class End(
        val id: String,
        val path: String,
    ) : Destination

    data object FriendsBook : Destination

    data object Settings : Destination

    data object About : Destination

    data object PrivacyPolicy : Destination
}

/**
 * State-based navigation, no library: one current [Destination]. Every screen but Home goes back to Home, so there
 * is no stack to keep.
 */
class AppNav(
    initial: Destination = Destination.Home,
) {
    var current: Destination by mutableStateOf(initial)
        private set

    fun openStory(id: String) {
        current = Destination.Story(id)
    }

    /** The story [id] reached an end page by way of [path]. */
    fun storyEnded(
        id: String,
        path: String,
    ) {
        current = Destination.End(id, path)
    }

    /** From the end screen: the same story again. */
    fun readAgain() {
        (current as? Destination.End)?.let { current = Destination.Story(it.id) }
    }

    fun openFriendsBook() {
        current = Destination.FriendsBook
    }

    fun openSettings() {
        current = Destination.Settings
    }

    fun openAbout() {
        current = Destination.About
    }

    fun openPrivacyPolicy() {
        current = Destination.PrivacyPolicy
    }

    fun home() {
        current = Destination.Home
    }

    /** The system back button: Home from anywhere. Returns false, and does nothing, when already on Home. */
    fun back(): Boolean {
        if (current == Destination.Home) return false
        home()
        return true
    }

    companion object {
        private const val SEP = "|"

        /** Saves the destination as text, so it survives rotation and the process being recreated. */
        val Saver: Saver<AppNav, String> =
            Saver(
                save = { encode(it.current) },
                restore = { AppNav(decode(it)) },
            )

        internal fun encode(d: Destination): String =
            when (d) {
                Destination.Home -> "home"
                is Destination.Story -> "story$SEP${d.id}"
                is Destination.End -> "end$SEP${d.id}$SEP${d.path}"
                Destination.FriendsBook -> "friends"
                Destination.Settings -> "settings"
                Destination.About -> "about"
                Destination.PrivacyPolicy -> "privacy"
            }

        internal fun decode(s: String): Destination {
            val parts = s.split(SEP)
            return when (parts[0]) {
                "story" -> parts.getOrNull(1)?.let { Destination.Story(it) } ?: Destination.Home
                "end" -> parts.getOrNull(1)?.let { Destination.End(it, parts.getOrElse(2) { "" }) } ?: Destination.Home
                "friends" -> Destination.FriendsBook
                "settings" -> Destination.Settings
                "about" -> Destination.About
                "privacy" -> Destination.PrivacyPolicy
                else -> Destination.Home
            }
        }
    }
}

/** The app's navigation state, kept across rotation and recomposition. */
@Composable
fun rememberAppNav(): AppNav = rememberSaveable(saver = AppNav.Saver) { AppNav() }
