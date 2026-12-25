package com.code7.kidsstories.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Fixed logical stage dimensions from `kit/kit.json`. */
@Serializable
data class KitStage(
    val width: Int,
    val height: Int,
)

/** A backdrop setting definition with allowed times of day and friend spots. */
@Serializable
data class KitSetting(
    val label: String,
    val times: List<String>,
    val spots: List<String>,
    val notes: String,
    /** The first app version that has this item; absent for the first kit (tools/build_pack.py reads it). */
    val since: String? = null,
)

/** A reusable prop definition from `kit/kit.json`. */
@Serializable
data class KitProp(
    val settings: List<String>,
    @SerialName("count_max")
    val countMax: Int = 1,
    val draggable: Boolean = false,
    val colorable: Boolean = false,
    val hide: Boolean = false,
    val times: List<String>? = null,
    val since: String? = null,
)

/** A character friend definition from `kit/kit.json`. */
@Serializable
data class KitFriend(
    val name: String,
    val animal: String,
    val sound: String,
    val can: List<String>,
    val packs: List<String>,
    val pronoun: String,
    val since: String? = null,
)

/** Root model for `kit/kit.json` defining settings, props, friends, colours, poses, and placeholders. */
@Suppress("LongParameterList")
@Serializable
data class Kit(
    val version: String,
    val stage: KitStage,
    val settings: Map<String, KitSetting>,
    val props: Map<String, KitProp>,
    val friends: Map<String, KitFriend>,
    val colors: List<String>,
    val poses: List<Pose>,
    @SerialName("help_types")
    val helpTypes: Map<String, String>,
    @SerialName("child_placeholder")
    val childPlaceholder: String,
    @SerialName("color_placeholder")
    val colorPlaceholder: String,
)

/**
 * The name to show for friend [id]. The bundled kit leaves the name of a family-only friend empty (task 1984), so the
 * name does not travel in the store build; then the id with a capital is shown (a family pack that uses the friend
 * is installed, or the friend would be hidden).
 */
fun KitFriend.displayName(id: String): String = name.ifEmpty { id.replaceFirstChar { it.uppercaseChar() } }
