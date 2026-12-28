package com.code7.kidsstories.help

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object HostConst {
    /** The extra line the auto timer says first (player.js `beginHelp`). */
    const val LETS_DO_IT_TOGETHER = "Let's do it together!"
    const val END_PAUSE_MS = 900L
}

/** What the prompt banner shows: [PROMPT] has the hand icon, [AFTER] a sparkle on yellow. */
enum class BannerMode { PROMPT, AFTER }

data class BannerState(
    val text: String,
    val mode: BannerMode,
)

/**
 * Runs one page's help moment (player.js `beginHelp`, `done` and `afterHelp`). Make one per page.
 *
 * [start] shows the prompt banner, says the prompt and starts the hint and auto timers; taps are accepted from the
 * moment the host exists, even before [start] and while the narrator is speaking, so a quick child is never ignored.
 * When the moment completes, [helpDone] goes to the engine, then [afterText] gives the `after` line (fill-ins
 * applied, so it is read once the engine has seen the result), which is shown and said, and then [nextUnlocked]
 * becomes true. On choose pages the pick moves straight on and nothing is shown.
 *
 * All time comes from [coroutines] (`delay`), so tests run it on virtual time.
 */
@Suppress("LongParameterList")
class HelpHost(
    val moment: HelpMoment,
    private val coroutines: CoroutineScope,
    refs: SceneRefs,
    private val sounds: Sounds,
    private val narrator: Narrator,
    private val timings: HelpTimings,
    private val helpDone: (HelpResult) -> Unit,
    private val afterText: () -> String?,
    private val isEnd: Boolean,
    val hints: Hints = Hints(),
    reveal: (String) -> Unit = {},
    private val onEndReached: () -> Unit = {},
    /** The story's voice rate (below 1f in bedtime stories), passed to every line the host says. */
    private val rate: Float = 1f,
) {
    val scope = HelpScope(refs, sounds, narrator, ::complete, reveal, hints.finger)

    /** The banner now, or null when it is hidden. */
    var banner: BannerState? by mutableStateOf(null)
        private set

    /** True once the `after` line has been said: the card's next arrow shows. */
    var nextUnlocked by mutableStateOf(false)
        private set

    /** True from completion on. */
    var done by mutableStateOf(false)
        private set

    private var started = false
    private val jobs = mutableListOf<Job>()

    /** Shows and says the prompt, and starts the timers. Does nothing if the moment is already done. */
    fun start(prompt: String) {
        if (started || done) return
        started = true
        banner = BannerState(prompt, BannerMode.PROMPT)
        jobs += coroutines.launch { narrator.say(prompt, rate) }
        jobs +=
            coroutines.launch {
                delay(timings.hintMs)
                if (!done) hints.show(moment, scope, coroutines)
            }
        jobs +=
            coroutines.launch {
                delay(timings.autoMs)
                if (done) return@launch
                banner = BannerState(HostConst.LETS_DO_IT_TOGETHER, BannerMode.PROMPT)
                narrator.say(HostConst.LETS_DO_IT_TOGETHER, rate)
                if (!done) moment.auto(scope)
            }
    }

    /** A tap on the scene. True when the moment used it. */
    fun onSceneTap(target: TargetRef?): Boolean = !done && moment.onTap(target, scope)

    /** Ends the moment. Later calls are ignored. */
    fun complete(result: HelpResult) {
        if (done) return
        done = true
        hints.clear()
        jobs.forEach { it.cancel() }
        jobs.clear()
        // A choose page's pick moves straight on (nothing to show or say), but not while a recorded page still plays.
        if (result is HelpResult.Chosen && narrator.readingPage) {
            jobs +=
                coroutines.launch {
                    narrator.awaitPage()
                    helpDone(result)
                }
            return
        }
        helpDone(result)
        if (result !is HelpResult.Chosen) showAfter(afterText())
    }

    private fun showAfter(after: String?) {
        if (after != null) banner = BannerState(after, BannerMode.AFTER)
        jobs +=
            coroutines.launch {
                if (after != null) narrator.say(after, rate)
                finishAfter()
            }
    }

    private suspend fun finishAfter() {
        narrator.awaitPage()
        nextUnlocked = true
        if (isEnd) {
            delay(HostConst.END_PAUSE_MS)
            onEndReached()
        }
    }

    /** Page change: stops the timers and the voice. */
    fun cancel() {
        jobs.forEach { it.cancel() }
        jobs.clear()
        hints.clear()
        narrator.stop()
    }
}
