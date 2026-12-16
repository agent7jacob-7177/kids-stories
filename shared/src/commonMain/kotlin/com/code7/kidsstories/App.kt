package com.code7.kidsstories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.end.FriendsBook
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.home.DayClock
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.home.Library
import com.code7.kidsstories.home.shelf
import com.code7.kidsstories.home.storiesRead
import com.code7.kidsstories.home.todayStory
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.narration.platformNarrator
import com.code7.kidsstories.nav.AppNav
import com.code7.kidsstories.nav.Destination
import com.code7.kidsstories.nav.SystemBack
import com.code7.kidsstories.nav.rememberAppNav
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.progress.ProgressStore
import com.code7.kidsstories.settings.AppSettings
import com.code7.kidsstories.settings.SettingsScreen
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.sound.platformSounds

/** Warm paper background of every screen. */
internal val PaperColor = Color(0xFFFFF5DF)

/**
 * Everything the screens share, made once. The narrator and the sounds are made on first use, not here: the platform
 * voice and the sound player need the Android context, which screenshot tests do not have (task 1329 had the same
 * issue). Tests pass their own pieces.
 */
class AppContainer(
    val repository: ContentRepository = ContentRepository(),
    // Task 1340 swaps in the persistent settings (DataStore) here: `val settings: AppSettings = ...`.
    val settings: AppSettings = AppSettings(),
    // Task 1340 swaps in the persistent progress store (DataStore) here.
    val progress: ProgressStore = InMemoryProgressStore(),
    val clock: DayClock = DayClock.System,
    // Task 1362 swaps in the ClipNarrator here (pre-rendered clips with word timings).
    narratorFactory: () -> Narrator = ::platformNarrator,
    soundsFactory: () -> Sounds = ::platformSounds,
) {
    val narrator: Narrator by lazy(narratorFactory)
    val sounds: Sounds by lazy(soundsFactory)

    companion object {
        /** The app's one container: it lives as long as the process, so progress survives a rotation. */
        val shared: AppContainer by lazy { AppContainer() }
    }
}

/** The whole app: navigation over [container]'s screens. */
@Composable
fun App(container: AppContainer = AppContainer.shared) {
    val nav = rememberAppNav()
    SystemBack(nav)
    val library by produceState<Library?>(null, container) {
        val kit = container.repository.kit()
        value = Library(kit, container.repository.storyIds().map { container.repository.story(it) })
    }
    val loaded = library
    if (loaded == null) {
        Box(Modifier.fillMaxSize().background(PaperColor))
        return
    }
    when (val here = nav.current) {
        Destination.Home -> {
            HomeRoute(container, loaded, nav)
        }

        is Destination.Story -> {
            StoryRoute(container, loaded, nav, here)
        }

        is Destination.End -> {
            EndRoute(container, loaded, nav, here)
        }

        Destination.FriendsBook -> {
            val met by produceState(emptySet<String>()) { value = container.progress.friendsMet() }
            FriendsBook(loaded.kit, met, container.sounds, onBack = nav::home)
        }

        Destination.Settings -> {
            SettingsScreen(container.settings, onBack = nav::home)
        }
    }
}

@Composable
private fun HomeRoute(
    container: AppContainer,
    library: Library,
    nav: AppNav,
) {
    val read by produceState(emptySet<String>()) { value = storiesRead(library.stories, container.progress) }
    val today = todayStory(library.stories, container.clock.epochDay()) ?: return
    HomeScreen(
        kit = library.kit,
        today = today,
        shelf = shelf(library.stories, read),
        childName = container.settings.childName,
        sounds = container.sounds,
        onOpenStory = nav::openStory,
        onFriendsBook = nav::openFriendsBook,
        onSettings = nav::openSettings,
    )
}

@Composable
private fun StoryRoute(
    container: AppContainer,
    library: Library,
    nav: AppNav,
    here: Destination.Story,
) {
    // Leaving mid-story (system back) must silence the voice.
    DisposableEffect(here.id) { onDispose { container.narrator.stop() } }
    val story = library.stories.firstOrNull { it.id == here.id }
    if (story == null) {
        nav.home()
        return
    }
    StoryScreen(
        story = story,
        kit = library.kit,
        narrator = container.narrator,
        sounds = container.sounds,
        progress = container.progress,
        childName = container.settings.childName,
        onEnd = { path -> nav.storyEnded(story.id, path) },
    )
}

@Composable
private fun EndRoute(
    container: AppContainer,
    library: Library,
    nav: AppNav,
    here: Destination.End,
) {
    val story: Story = library.stories.firstOrNull { it.id == here.id } ?: return nav.home()
    // StoryScreen has already recorded this path, so the store includes it.
    val found by produceState(setOf(here.path), here) { value = container.progress.pathsFound(here.id) + here.path }
    EndScreen(
        story = story,
        path = here.path,
        pathsFound = found,
        allPaths = allPaths(story),
        onReadAgain = nav::readAgain,
        onHome = nav::home,
        sounds = container.sounds,
        childName = container.settings.childName,
        bedtime = story.mode == StoryMode.BEDTIME,
        kit = library.kit,
    )
}
