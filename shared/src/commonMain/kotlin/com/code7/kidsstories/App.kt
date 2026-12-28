package com.code7.kidsstories

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.end.FriendsBook
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.friends.FriendLife
import com.code7.kidsstories.friends.friendLife
import com.code7.kidsstories.home.DayClock
import com.code7.kidsstories.home.HomePlan
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.home.Library
import com.code7.kidsstories.home.planHome
import com.code7.kidsstories.home.storiesRead
import com.code7.kidsstories.keepsakes.FamilyNarrator
import com.code7.kidsstories.keepsakes.Keepsakes
import com.code7.kidsstories.keepsakes.OwnSounds
import com.code7.kidsstories.keepsakes.VoicesScreen
import com.code7.kidsstories.keepsakes.WhoReads
import com.code7.kidsstories.keepsakes.rememberVisitor
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.narration.platformNarrator
import com.code7.kidsstories.nav.AppNav
import com.code7.kidsstories.nav.Destination
import com.code7.kidsstories.nav.SystemBack
import com.code7.kidsstories.nav.VoicesPage
import com.code7.kidsstories.nav.rememberAppNav
import com.code7.kidsstories.pack.DailySchedule
import com.code7.kidsstories.pack.MemoryScheduleStorage
import com.code7.kidsstories.pack.PackStore
import com.code7.kidsstories.pack.PackUpdater
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.progress.ProgressStore
import com.code7.kidsstories.settings.AboutScreen
import com.code7.kidsstories.settings.AppSettings
import com.code7.kidsstories.settings.FamilyPacks
import com.code7.kidsstories.settings.LicenceScreen
import com.code7.kidsstories.settings.PackDownloads
import com.code7.kidsstories.settings.SettingsNarrator
import com.code7.kidsstories.settings.SettingsScreen
import com.code7.kidsstories.settings.SettingsSounds
import com.code7.kidsstories.settings.StoryDownloads
import com.code7.kidsstories.settings.persistentContainer
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.sound.platformSounds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

private object NameDelay {
    const val HOME_MS = 400L
    const val END_MS = 1_200L
}

/** Warm paper background of every screen. */
internal val PaperColor = Color(0xFFFFF5DF)

/**
 * Everything the screens share, made once. The narrator and the sounds are made on first use, not here: the platform
 * voice and the sound player need the Android context, which screenshot tests do not have (task 1329 had the same
 * issue). Tests pass their own pieces.
 */
class AppContainer(
    val repository: ContentRepository = ContentRepository(),
    // The real app passes DataStore-backed settings and progress (`persistentContainer()`, task 1340).
    val settings: AppSettings = AppSettings(),
    val progress: ProgressStore = InMemoryProgressStore(),
    val clock: DayClock = DayClock.System,
    /** The downloaded stories and their updater (task 1958); null in tests and previews: bundled stories only. */
    val packs: PackStore? = null,
    val packUpdater: PackUpdater? = null,
    /** What the settings screen shows and does about downloads; null when there are none (tests, previews). */
    val downloads: StoryDownloads? = packs?.let { s -> packUpdater?.let { PackDownloads(s, it) } },
    /** The family pack added from a file (task 1974); null in tests and previews. */
    val family: FamilyPacks? = null,
    /** The grown-up's own recordings (task 1977); null in most tests and previews. */
    val keepsakes: Keepsakes? = null,
    /** The daily schedule (task 1959); the real app shares it with [packUpdater] and [repository]. */
    val schedule: DailySchedule =
        DailySchedule(
            MemoryScheduleStorage(),
            clock,
            { repository.scheduleIds() },
            playable = { repository.schedulePlayable() },
        ),
    narratorFactory: () -> Narrator = ::platformNarrator,
    soundsFactory: () -> Sounds = ::platformSounds,
) {
    // Both check the sound setting on every use (task 1340): off means no effects and a silent word highlight.
    val narrator: Narrator by lazy { SettingsNarrator(settings, lazy(narratorFactory)) }
    val sounds: Sounds by lazy {
        SettingsSounds(settings, lazy { keepsakes?.let { OwnSounds(soundsFactory(), it) } ?: soundsFactory() })
    }

    companion object {
        /** The app's one container: it lives as long as the process, so progress survives a rotation. */
        val shared: AppContainer by lazy { persistentContainer() }
    }
}

/** The whole app: navigation over [container]'s screens. */
@Suppress("LongMethod")
@Composable
fun App(container: AppContainer = AppContainer.shared) {
    val nav = rememberAppNav()
    SystemBack(nav)
    // Check for new stories at app start and when the app comes back to the front (at most once a day, see
    // PackUpdater). It runs in the app's own scope, so a rotation does not cancel a download.
    // Coming back also counts the day again (the schedule runs on resume), so a new day's story is loaded.
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        resumes++
        container.packUpdater?.launchCheck()
    }
    val packRevision by (container.packs?.revision ?: MutableStateFlow(0)).collectAsState()
    val familyRevision by (container.family?.revision ?: MutableStateFlow(0)).collectAsState()
    val library by produceState<Library?>(null, container, packRevision, familyRevision, resumes) {
        val kit = container.repository.kit()
        value = Library.of(kit, container.repository.storyIds().map { container.repository.story(it) })
    }
    // The saved settings are read before anything shows, so Home never flashes the defaults.
    val settingsLoaded by produceState(false, container) {
        container.settings.load()
        value = true
    }
    val loaded = library
    if (loaded == null || !settingsLoaded) {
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
            FriendsBook(
                loaded.kit,
                met,
                container.sounds,
                onBack = nav::home,
                keepsakes = container.keepsakes,
                soundOn = { container.settings.soundOn },
            )
        }

        Destination.Settings -> {
            SettingsScreen(
                container.settings,
                onBack = nav::home,
                sounds = container.sounds,
                onAbout = nav::openAbout,
                downloads = container.downloads,
                family = container.family,
                onVoices = container.keepsakes?.let { { nav.openVoices() } },
                showName = loaded.usesChildName,
            )
        }

        is Destination.Voices -> {
            VoicesRoute(container, loaded, nav, here)
        }

        Destination.About -> {
            AboutScreen(
                onBack = { nav.back() },
                onLicence = nav::openLicence,
                sounds = container.sounds,
            )
        }

        is Destination.Licence -> {
            LicenceScreen(here.file, onBack = { nav.back() }, sounds = container.sounds)
        }
    }
}

@Composable
private fun VoicesRoute(
    container: AppContainer,
    library: Library,
    nav: AppNav,
    here: Destination.Voices,
) {
    val keepsakes = container.keepsakes ?: return nav.home()
    VoicesScreen(
        keepsakes,
        page = here.page,
        item = here.item,
        stories = library.stories,
        friends = library.kit.friends,
        narrator = container.narrator,
        childName = container.settings.childName,
        onPage = nav::openVoices,
        onBack = { nav.back() },
        onClose = nav::openSettings,
        onHome = nav::home,
        sounds = container.sounds,
    )
}

@Composable
private fun HomeRoute(
    container: AppContainer,
    library: Library,
    nav: AppNav,
) {
    // Counts the day again each time Home is shown (this leaves the composition while a story plays).
    val plan by produceState<HomePlan?>(null, library) {
        val read = storiesRead(library.stories, container.progress)
        value = planHome(container.schedule.view(), library.stories, read, library.kit.friends.keys)
    }
    val shown = plan
    if (shown == null) {
        Box(Modifier.fillMaxSize().background(PaperColor))
        return
    }
    PlayName(container, NameDelay.HOME_MS)
    HomeScreen(
        kit = library.kit,
        today = shown.today,
        shelf = shown.shelf,
        tomorrow = shown.tomorrow,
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
    val story = library.stories.firstOrNull { it.id == here.id }
    if (story == null) {
        nav.home()
        return
    }
    // The friends' own life (task 1335): tap, repeat, hold to pet, idle. One per story screen.
    val life = remember(story.id) { FriendLife() }
    var colors by remember(story.id) { mutableStateOf(emptyMap<String, String>()) }
    // With a recording of this story the child picks who reads, each time it is opened.
    val keepsakes = container.keepsakes
    val recorded =
        remember(story.id) { keepsakes != null && keepsakes.hasRecordedPage(story.id, story.pages.map { it.id }) }
    var familyReads by rememberSaveable(story.id) { mutableStateOf(if (recorded) null else false) }
    val family = familyReads
    if (family == null) {
        WhoReads(container.sounds, onPick = { familyReads = it }, onBack = nav::home)
        return
    }
    val narrator =
        remember(story.id, family) {
            if (family && keepsakes != null) {
                FamilyNarrator(container.narrator, keepsakes, story.id) { container.settings.soundOn }
            } else {
                container.narrator
            }
        }
    // Leaving mid-story (system back) must silence the voice.
    DisposableEffect(narrator) { onDispose { narrator.stop() } }
    // A recording does not go on playing behind another app.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (narrator.readingPage) narrator.stop() }
    StoryScreen(
        story = story,
        kit = library.kit,
        narrator = narrator,
        sounds = container.sounds,
        progress = container.progress,
        childName = container.settings.childName,
        friendModifier = { id -> Modifier.friendLife(id, life) },
        onUnconsumedTap = life::onTap,
        onEnd = { path -> nav.storyEnded(story.id, path, colors) },
        life = life,
        onColors = { colors = it },
        visitor = rememberVisitor(keepsakes),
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
    // The same friend as on Home, from the schedule; the card waits until it is known.
    val tomorrow by produceState<String?>(null, library) {
        value = planHome(container.schedule.view(), library.stories, emptySet(), library.kit.friends.keys)?.tomorrow
    }
    PlayName(container, NameDelay.END_MS)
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
        tomorrow = tomorrow,
        colors = here.colors,
    )
}

// The name comes after the screen's own first sound (the end screen's cheer).

/** Plays the recorded name, if there is one, while this screen shows and sound is on. */
@Composable
private fun PlayName(
    container: AppContainer,
    delayMs: Long,
) {
    val keepsakes = container.keepsakes ?: return
    LaunchedEffect(Unit) {
        delay(delayMs)
        if (container.settings.soundOn) keepsakes.playName()
    }
    DisposableEffect(Unit) { onDispose { keepsakes.stopPlaying() } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { keepsakes.stopPlaying() }
}
