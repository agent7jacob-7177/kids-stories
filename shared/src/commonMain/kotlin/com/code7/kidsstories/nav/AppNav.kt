package com.code7.kidsstories.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** The screens inside "Voices and drawings". */
enum class VoicesPage {
    HUB,
    NAME,
    DRAWING,

    /** Recording one drawing's own sound; the item is its file. */
    DRAWING_SOUND,

    /** Choosing the story to read. */
    STORIES,

    /** Recording one story's pages; the item is its id. */
    PAGES,

    /** The friends and their sounds. */
    SOUNDS,

    /** Recording one friend's sound; the item is its id. */
    SOUND,
    STORED,
}

/** Where the app is. Each is one full screen. */
sealed interface Destination {
    data object Home : Destination

    data class Story(
        val id: String,
    ) : Destination

    /** [colors]: page id to the colour picked there. Not saved when the system closes the app. */
    data class End(
        val id: String,
        val path: String,
        val colors: Map<String, String> = emptyMap(),
    ) : Destination

    data object FriendsBook : Destination

    data object Settings : Destination

    data object About : Destination

    /** "Voices and drawings" (task 1977), reached from the settings. */
    data class Voices(
        val page: VoicesPage = VoicesPage.HUB,
        /** The story or friend [page] is about. */
        val item: String? = null,
    ) : Destination

    /** One licence text, by the file's name in `files/licenses/` without ".txt". */
    data class Licence(
        val file: String,
    ) : Destination
}

/**
 * State-based navigation, no library: one current [Destination]. Every screen goes back to Home, except the grown-ups'
 * three: a licence goes back to About, About to Settings, Settings to Home. That chain is fixed, so there is no stack
 * to keep.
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
        colors: Map<String, String> = emptyMap(),
    ) {
        current = Destination.End(id, path, colors)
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

    fun openLicence(file: String) {
        current = Destination.Licence(file)
    }

    fun openVoices(
        page: VoicesPage = VoicesPage.HUB,
        item: String? = null,
    ) {
        current = Destination.Voices(page, item)
    }

    fun home() {
        current = Destination.Home
    }

    /** One step back (see the class comment). Returns false, and does nothing, when already on Home. */
    fun back(): Boolean {
        when (current) {
            Destination.Home -> return false
            is Destination.Licence -> current = Destination.About
            Destination.About -> current = Destination.Settings
            is Destination.Voices -> current = voicesParent((current as Destination.Voices).page)
            else -> home()
        }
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
                is Destination.Voices -> "voices$SEP${d.page.name}$SEP${d.item.orEmpty()}"
                is Destination.Licence -> "licence$SEP${d.file}"
            }

        @Suppress("CyclomaticComplexMethod")
        internal fun decode(s: String): Destination {
            val parts = s.split(SEP)
            return when (parts[0]) {
                "story" -> {
                    parts.getOrNull(1)?.let { Destination.Story(it) } ?: Destination.Home
                }

                "end" -> {
                    parts.getOrNull(1)?.let { Destination.End(it, parts.getOrElse(2) { "" }) } ?: Destination.Home
                }

                "friends" -> {
                    Destination.FriendsBook
                }

                "settings" -> {
                    Destination.Settings
                }

                "about" -> {
                    Destination.About
                }

                "voices" -> {
                    decodeVoices(parts.getOrNull(1), parts.getOrNull(2))
                }

                "licence" -> {
                    parts.getOrNull(1)?.let { Destination.Licence(it) } ?: Destination.About
                }

                else -> {
                    Destination.Home
                }
            }
        }
    }
}

/** The app's navigation state, kept across rotation and recomposition. */
@Composable
fun rememberAppNav(): AppNav = rememberSaveable(saver = AppNav.Saver) { AppNav() }

private fun voicesParent(page: VoicesPage): Destination =
    when (page) {
        VoicesPage.HUB -> Destination.Settings
        VoicesPage.DRAWING_SOUND -> Destination.Voices(VoicesPage.STORED)
        VoicesPage.PAGES -> Destination.Voices(VoicesPage.STORIES)
        VoicesPage.SOUND -> Destination.Voices(VoicesPage.SOUNDS)
        else -> Destination.Voices()
    }

private fun decodeVoices(
    page: String?,
    item: String?,
): Destination =
    Destination.Voices(
        VoicesPage.entries.firstOrNull { it.name == page } ?: VoicesPage.HUB,
        item?.takeIf { it.isNotEmpty() },
    )
