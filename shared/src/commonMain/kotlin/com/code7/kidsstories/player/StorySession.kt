package com.code7.kidsstories.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.engine.EngineState
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.engine.StoryEngine
import com.code7.kidsstories.friends.FriendLife
import com.code7.kidsstories.friends.LifeStage
import com.code7.kidsstories.help.HelpEnv
import com.code7.kidsstories.help.HelpFx
import com.code7.kidsstories.help.HelpHost
import com.code7.kidsstories.help.HelpRegistry
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.help.Hints
import com.code7.kidsstories.help.StageFinger
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.progress.ProgressStore
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object SessionConst {
    const val BEDTIME_RATE = 0.82f
    const val PAGE_TEXT_GAP_MS = 250L
}

/**
 * Everything [StoryScreen] does that is not drawing: it walks the [StoryEngine], reads each page aloud, starts the
 * page's help moment through a [HelpHost], routes taps, and records progress at the end. Time comes from
 * [coroutines], so tests run it on virtual time.
 */
@Suppress("LongParameterList")
internal class StorySession(
    private val story: Story,
    kit: Kit,
    childName: String?,
    private val narrator: Narrator,
    private val sounds: Sounds,
    private val progress: ProgressStore,
    private val timings: HelpTimings,
    private val coroutines: CoroutineScope,
    private val onUnconsumedTap: (TargetRef?) -> Unit,
    private val onEnd: (path: String) -> Unit,
    private val life: FriendLife? = null,
    /** Page id to the colour picked there; called just before [onEnd]. */
    private val onColors: (Map<String, String>) -> Unit = {},
) {
    val engine = StoryEngine(story, childName)
    val fx = HelpFx()

    /** The one finger on the stage: the hint taps and the auto help use it (task 1370). */
    private val finger = StageFinger()
    private val env = HelpEnv(kit, story.mode == StoryMode.BEDTIME, childName, fx)
    private val rate = if (story.mode == StoryMode.BEDTIME) SessionConst.BEDTIME_RATE else 1f
    private val met = mutableSetOf<String>()

    init {
        narrator.startStory(story.id)
        life?.let {
            it.bind(LifeStage({ refs }, fx, sounds, kit, coroutines))
            fx.life = it
        }
    }

    private var pageJob: Job? = null

    /** The page's own stage references; a new one for every page. */
    var refs by mutableStateOf(SceneRefs())
        private set

    /** Hidden friends the help moment has revealed on this page. */
    var revealed by mutableStateOf(emptySet<String>())
        private set

    /** True from the story's last page until the next [showPage]: the card slides away (player.js `#card.away`). */
    var ended by mutableStateOf(false)
        private set

    /** Index of the word being read on the card, -1 for none. */
    var highlight by mutableIntStateOf(-1)
        private set

    // Snapshot state, so the screen recomposes with the new page's host (banner, overlay, hints, next arrow) on
    // every page change. A plain lateinit var left the screen on an earlier page's host after the second change.
    private var currentHost by mutableStateOf<HelpHost?>(null)

    /** The help host of the page shown now. Set by [showPage]. */
    val host: HelpHost get() = checkNotNull(currentHost) { "showPage() first" }

    val state: EngineState get() = engine.state.value

    /** Call once, and again after every page change that the session did not make itself. */
    fun showPage() {
        currentHost?.cancel()
        pageJob?.cancel()
        life?.newPage()
        ended = false
        val page = engine.state.value
        refs = SceneRefs()
        revealed = emptySet()
        highlight = -1
        met +=
            page.page.scene.friends
                .filter { it.spot != "hidden" }
                .map { it.who }
        val moment = HelpRegistry.momentFor(page.page.help, env)
        val thisHost =
            HelpHost(
                moment = moment,
                coroutines = coroutines,
                refs = refs,
                sounds = sounds,
                narrator = narrator,
                timings = timings,
                helpDone = ::helpDone,
                afterText = { engine.state.value.after },
                isEnd = page.page.end,
                rate = rate,
                hints = Hints(finger),
                reveal = { id ->
                    revealed += id
                    met += id
                },
                onEndReached = ::finish,
            )
        currentHost = thisHost
        pageJob =
            coroutines.launch {
                narrator.say(page.text, rate) { highlight = it }
                delay(SessionConst.PAGE_TEXT_GAP_MS)
                thisHost.start(page.prompt)
            }
    }

    private fun helpDone(result: HelpResult) {
        engine.helpDone(result)
        if (result is HelpResult.Chosen) showPage()
    }

    /** A tap on the scene, from [SceneView][com.code7.kidsstories.stage.SceneView]. */
    fun onSceneTap(target: TargetRef?) {
        sounds.play(Sfx.POP)
        (target as? TargetRef.Friend)?.let { fx.squash(it.id) }
        if (!host.onSceneTap(target)) onUnconsumedTap(target)
    }

    /** A screen reader's double-tap on [target]: the same answer as a touch, but it also finishes a rub. */
    fun onAccessibleActivate(target: TargetRef) {
        sounds.play(Sfx.POP)
        (target as? TargetRef.Friend)?.let { fx.squash(it.id) }
        if (!host.onAccessibleActivate(target)) onUnconsumedTap(target)
    }

    fun next() {
        sounds.play(Sfx.POP)
        if (!host.nextUnlocked || !state.nextAvailable) return
        engine.next()
        showPage()
    }

    /** The speaker button: reads the page again. */
    fun speak() {
        sounds.play(Sfx.POP)
        coroutines.launch { narrator.say(state.text, rate) { highlight = it } }
    }

    /** A tap on word [index] of the card. */
    fun sayWord(index: Int) {
        sounds.play(Sfx.POP)
        coroutines.launch { narrator.sayWord(state.text, index, rate) }
    }

    fun stop() {
        currentHost?.cancel()
        pageJob?.cancel()
    }

    private fun finish() {
        val path = state.path
        ended = true
        coroutines.launch {
            progress.addPathFound(story.id, path)
            progress.addFriendsMet(met)
            onColors(engine.pickedColors())
            onEnd(path)
        }
    }
}
