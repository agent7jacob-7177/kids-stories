package com.code7.kidsstories.engine

import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Page
import com.code7.kidsstories.content.Story

/** Food that a friend eats when the child drags it over (the drag moment shrinks it away). */
internal val FOOD_ITEMS = setOf("apple", "cookie", "acorn", "carrot")

/** How a thing looks once it has been given (docs/STORY_FORMAT.md, "Given things"). */
enum class GivenLook {
    /** On the friend's neck, in front of the body and behind the chin. */
    WORN,

    /** Over the friend: lying across its feet. */
    OVER,

    /** In front of the friend, as if held. */
    HELD,

    /** At a prop: the thing the child dragged to it (an acorn on the blanket). [GivenThing.holder] is the prop kind. */
    STAYS,

    /** Not drawn: eaten, or on the snowman (which has its own memory). The ground copy is still gone. */
    GONE,
    ;

    /** Drawn on or with the friend itself. */
    val drawnOnFriend: Boolean get() = this == WORN || this == OVER || this == HELD
}

/** [kind] was given to [holder] (a friend id, or a prop kind for [GivenLook.STAYS]); [color] is a kit colour or null. */
data class GivenThing(
    val kind: String,
    val holder: String,
    val look: GivenLook,
    val color: String? = null,
)

/**
 * What has been given by the time a page is shown. [things] are the drawn and the gone ones; [limits] says how many
 * copies of a kind may still lie on the ground on this page (what was given has left the pile).
 */
data class GivenState(
    val things: List<GivenThing> = emptyList(),
    val limits: Map<String, Int> = emptyMap(),
) {
    fun heldBy(friend: String): List<GivenThing> = things.filter { it.holder == friend && it.look != GivenLook.STAYS }

    companion object {
        val None = GivenState()
    }
}

/** A page the child has finished on the way here, with the colour they picked on it (if it had a colour moment). */
data class TrailStep(
    val pageId: String,
    val color: String? = null,
)

/**
 * The one rule for given things (task 2190): from the path the child took (pages finished, with the colours picked)
 * to who has what. Pure: no drawing, no engine. The scene draws it, the engine hands it over, the tests walk it.
 *
 * - A drag of an item to a friend gives it: scarf is worn, blanket lies over the feet, food is eaten (gone), anything
 *   else is held. Dragged to a prop (not the snowman) the item stays at that prop. Carrot and scarf to the snowman are
 *   the snowman's own (see `snowmanStartItems`); here they only leave the ground.
 * - A colour moment on the scarf gives it to the friend named in the prompt as "<Name>'s scarf" (a friend on that
 *   page); with no such friend the scarf stays where it is. Other colour picks only recolour the thing in place.
 * - A given thing takes the colour picked before it was given, or else the first pick after.
 * - The page that is shown now never has a given thing of a kind its own help moment is about: that thing stays where
 *   the moment needs it (on the ground), so the child can still tap, rub, colour, count or drag it.
 */
object GivenRules {
    fun stateFor(
        story: Story,
        trail: List<TrailStep>,
        current: Page,
    ): GivenState {
        val byId = story.pages.associateBy { it.id }
        val things = ArrayList<GivenThing>()
        val limits = HashMap<String, Int>()
        val picked = HashMap<String, String>()
        val names = friendNames(story)

        fun give(
            page: Page,
            thing: GivenThing,
        ) {
            val onGround =
                page.scene.props
                    .filter { it.kind == thing.kind }
                    .sumOf { it.count.coerceAtLeast(1) }
            limits[thing.kind] = (minOf(limits[thing.kind] ?: onGround, onGround) - 1).coerceAtLeast(0)
            things.removeAll { it.kind == thing.kind && it.holder == thing.holder }
            things += thing.copy(color = picked[thing.kind])
        }
        for (step in trail) {
            val page = byId[step.pageId] ?: continue
            when (val help = page.help) {
                is HelpSpec.Drag -> {
                    give(page, dragged(page, help))
                }

                is HelpSpec.Color -> {
                    val color = step.color?.takeIf { it in help.options } ?: continue
                    picked[help.target] = color
                    for (i in things.indices) {
                        if (things[i].kind == help.target &&
                            things[i].color == null
                        ) {
                            things[i] = things[i].copy(color = color)
                        }
                    }
                    if (help.target == "scarf") {
                        val who = scarfRecipient(page, help, names)
                        if (who != null) give(page, GivenThing("scarf", who, GivenLook.WORN))
                    }
                }

                else -> {}
            }
        }
        val needed = needsOnGround(current.help)
        return GivenState(
            things = things.filter { it.kind !in needed },
            limits = limits.filterKeys { it !in needed },
        )
    }

    /**
     * The pages walked from the start to [path]'s end page (`"01"`: the choice index on each choose page), without
     * colours: the end screen only knows the path, so a scarf given by a colour pick is not shown there.
     */
    fun trailForPath(
        story: Story,
        path: String,
    ): List<TrailStep> {
        val byId = story.pages.associateBy { it.id }
        val trail = ArrayList<TrailStep>()
        var current = byId[story.start]
        var choice = 0
        while (current != null && trail.size <= story.pages.size) {
            val page = current
            if (page.end) break
            trail += TrailStep(page.id)
            val help = page.help
            current =
                if (help is HelpSpec.Choose) {
                    val index = path.getOrNull(choice++)?.digitToIntOrNull()
                    index?.let { help.options.getOrNull(it)?.next }?.let { byId[it] }
                } else {
                    page.next?.let { byId[it] }
                }
        }
        return trail
    }

    private fun dragged(
        page: Page,
        help: HelpSpec.Drag,
    ): GivenThing {
        val toFriend = page.scene.friends.any { it.who == help.to }
        val look =
            when {
                help.to == "snowman" && help.item in setOf("carrot", "scarf") -> GivenLook.GONE
                !toFriend -> GivenLook.STAYS
                help.item in FOOD_ITEMS -> GivenLook.GONE
                help.item == "scarf" -> GivenLook.WORN
                help.item == "blanket" -> GivenLook.OVER
                else -> GivenLook.HELD
            }
        return GivenThing(help.item, help.to, look)
    }

    /** The friend (on this page) whose possessive and the scarf are in the prompt: "What color should Fern's scarf be?" */
    private fun scarfRecipient(
        page: Page,
        help: HelpSpec.Color,
        names: Map<String, String>,
    ): String? =
        page.scene.friends
            .map { it.who }
            .distinct()
            .firstOrNull { who ->
                val name = names[who] ?: return@firstOrNull false
                Regex(
                    """\b${Regex.escape(name)}['’]s ${help.target}\b""",
                    RegexOption.IGNORE_CASE,
                ).containsMatchIn(help.prompt)
            }

    /** The kinds the help moment is about: they stay on the ground (or wherever the page puts them) on that page. */
    private fun needsOnGround(help: HelpSpec): Set<String> =
        when (help) {
            is HelpSpec.Tap -> setOf(help.target)
            is HelpSpec.Rub -> setOf(help.target)
            is HelpSpec.Say -> setOf(help.target)
            is HelpSpec.Find -> setOf(help.target)
            is HelpSpec.Count -> setOf(help.kind)
            is HelpSpec.Drag -> setOf(help.item)
            is HelpSpec.Color -> setOf(help.target)
            is HelpSpec.Choose -> emptySet()
        }

    /** Friend ids are the lower-case names (kit friends: Bo, Fern, Hazel, Luna, Olive, Pip, Tully, Matt, Misha). */
    private fun friendNames(story: Story): Map<String, String> =
        story.pages
            .flatMap { p -> p.scene.friends.map { it.who } }
            .distinct()
            .associateWith { id -> id.replaceFirstChar { it.uppercase() } }
}
