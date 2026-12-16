package com.code7.kidsstories.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Tone and visual mode of a story. */
@Serializable
enum class StoryMode {
    @SerialName("day")
    DAY,

    @SerialName("bedtime")
    BEDTIME,
}

/** Expressive pose for a friend on a scene page. */
@Serializable
enum class Pose {
    @SerialName("happy")
    HAPPY,

    @SerialName("sleepy")
    SLEEPY,

    @SerialName("worried")
    WORRIED,
}

/** A complete bundled story following `docs/STORY_FORMAT.md`. */
@Suppress("LongParameterList")
@Serializable
data class Story(
    val format: String,
    val id: String,
    val title: String,
    val pack: String,
    val mode: StoryMode,
    val setting: String,
    val theme: String,
    val refrain: String,
    val cast: List<String>,
    val start: String,
    val pages: List<Page>,
)

/** A single story page with its scene, narration text, interactive help moment, and outgoing link. */
@Serializable
data class Page(
    val id: String,
    val scene: Scene,
    val text: String,
    val help: HelpSpec,
    val next: String? = null,
    val end: Boolean = false,
)

/** Stage backdrop, time of day, and placed friends/props for a page. */
@Serializable
data class Scene(
    val setting: String,
    val time: String,
    val friends: List<FriendPlacement> = emptyList(),
    val props: List<PropPlacement> = emptyList(),
)

/** A friend placed at a named setting spot (or `hidden`) in a given pose. */
@Serializable
data class FriendPlacement(
    val who: String,
    val spot: String,
    val pose: Pose,
)

/** A prop kind placed on the scene with an instance count. */
@Serializable
data class PropPlacement(
    val kind: String,
    val count: Int = 1,
)

/** One branch choice on a `choose` help moment. */
@Serializable
data class ChooseOption(
    val who: String,
    val label: String,
    val next: String,
)

/** Polymorphic specification of a page's interactive help moment, discriminated by `"type"`. */
@Serializable
sealed class HelpSpec {
    abstract val prompt: String
    abstract val after: String?

    @Serializable
    @SerialName("tap")
    data class Tap(
        val target: String,
        override val prompt: String,
        override val after: String? = null,
    ) : HelpSpec()

    @Serializable
    @SerialName("find")
    data class Find(
        val target: String,
        @SerialName("hide_in")
        val hideIn: String,
        override val prompt: String,
        override val after: String? = null,
    ) : HelpSpec()

    @Serializable
    @SerialName("count")
    data class Count(
        val kind: String,
        val n: Int,
        override val prompt: String,
        override val after: String? = null,
    ) : HelpSpec()

    @Serializable
    @SerialName("say")
    data class Say(
        val target: String,
        val line: String,
        override val prompt: String,
        override val after: String? = null,
    ) : HelpSpec()

    @Serializable
    @SerialName("rub")
    data class Rub(
        val target: String,
        override val prompt: String,
        override val after: String? = null,
    ) : HelpSpec()

    @Serializable
    @SerialName("drag")
    data class Drag(
        val item: String,
        val to: String,
        override val prompt: String,
        override val after: String? = null,
    ) : HelpSpec()

    @Serializable
    @SerialName("color")
    data class Color(
        val target: String,
        val options: List<String>,
        override val prompt: String,
        override val after: String? = null,
    ) : HelpSpec()

    @Serializable
    @SerialName("choose")
    data class Choose(
        val options: List<ChooseOption>,
        override val prompt: String,
        override val after: String? = null,
    ) : HelpSpec()
}
