package com.code7.kidsstories.engine

import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Page
import com.code7.kidsstories.content.Story
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What a finished help moment hands back to the engine. */
sealed interface HelpResult {
    data object Done : HelpResult

    data class ColorPicked(
        val color: String,
    ) : HelpResult

    data class Chosen(
        val index: Int,
    ) : HelpResult
}

/** Everything the screen needs for the current page. [pageNumber] counts pages shown, starting at 1. */
@Suppress("LongParameterList")
data class EngineState(
    val page: Page,
    val pageNumber: Int,
    val text: String,
    val prompt: String,
    val after: String?,
    val helpDone: Boolean,
    val nextAvailable: Boolean,
    val ended: Boolean,
    val memory: StoryMemory,
    val path: String,
    /** What the path so far has given to friends and places (task 2190); empty at the start and after a restart. */
    val given: GivenState = GivenState.None,
)

/**
 * Walks a [Story] page by page. Behaviour follows the prototype's player.js: a help moment finishes
 * ([helpDone]), then [next] moves on; a choose page's pick ([choose]) moves straight to the chosen page.
 */
class StoryEngine(
    private val story: Story,
    private val childName: String?,
) {
    private val pagesById = story.pages.associateBy { it.id }
    private var page: Page = pageOf(story.start)
    private var pageNumber = 1
    private var helpFinished = false
    private var ended = false
    private var path = ""
    private var memory = StoryMemory()
    private var lastColor: String? = null
    private val trail = mutableListOf<TrailStep>()
    private var pickedHere: String? = null

    private val mutableState = MutableStateFlow(snapshot())
    val state: StateFlow<EngineState> = mutableState.asStateFlow()

    /** The current page's help moment is finished. Calls after the first on the same page are ignored. */
    fun helpDone(result: HelpResult = HelpResult.Done) {
        if (helpFinished) return
        val help = page.help
        if (help is HelpSpec.Choose) {
            // The pick is the help moment on a choose page.
            (result as? HelpResult.Chosen)?.let { choose(it.index) }
            return
        }
        helpFinished = true
        when {
            help is HelpSpec.Color && result is HelpResult.ColorPicked && result.color in help.options -> {
                memory = memory.copy(colors = memory.colors + (help.target to result.color))
                lastColor = result.color
                pickedHere = result.color
            }

            help is HelpSpec.Drag -> {
                memory =
                    memory.copy(
                        attached = memory.attached + (help.to to memory.attached[help.to].orEmpty() + help.item),
                    )
            }

            help is HelpSpec.Tap && help.target == "lantern" -> {
                memory = memory.copy(lanternDim = !memory.lanternDim)
            }
        }
        if (page.end) ended = true
        publish()
    }

    /** Moves to the next page. Ignored until [helpDone] has been called for this page. */
    fun next() {
        val target = page.next
        if (!helpFinished || page.end || target == null) return
        goTo(target)
    }

    /** Picks option [optionIndex] on a choose page. Ignored on other pages and for an index out of range. */
    fun choose(optionIndex: Int) {
        val help = page.help as? HelpSpec.Choose ?: return
        val option = help.options.getOrNull(optionIndex) ?: return
        path += optionIndex
        goTo(option.next)
    }

    /** Back to the start page with nothing remembered. */
    fun restart() {
        memory = StoryMemory()
        lastColor = null
        trail.clear()
        pickedHere = null
        path = ""
        ended = false
        pageNumber = 0
        goTo(story.start, record = false)
    }

    /** The colours picked on the way here, by page id: the end screen needs them to dress the friends the same way. */
    fun pickedColors(): Map<String, String> = trail.mapNotNull { step -> step.color?.let { step.pageId to it } }.toMap()

    private fun goTo(
        id: String,
        record: Boolean = true,
    ) {
        if (record) trail += TrailStep(page.id, pickedHere.takeIf { page.help is HelpSpec.Color })
        pickedHere = null
        page = pageOf(id)
        pageNumber++
        helpFinished = false
        publish()
    }

    private fun pageOf(id: String): Page = pagesById[id] ?: error("Story ${story.id} has no page '$id'")

    private fun publish() {
        mutableState.value = snapshot()
    }

    private fun fill(template: String) = fillIns(template, childName, lastColor)

    private fun snapshot() =
        EngineState(
            page = page,
            pageNumber = pageNumber,
            text = fill(page.text),
            prompt = fill(page.help.prompt),
            after = page.help.after?.let(::fill),
            helpDone = helpFinished,
            nextAvailable = helpFinished && !page.end && page.next != null,
            ended = ended,
            memory = memory,
            path = path,
            given = GivenRules.stateFor(story, trail, page, pickedHere),
        )
}
