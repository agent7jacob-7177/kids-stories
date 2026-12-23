package com.code7.kidsstories.art

import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.resources.Res
import com.code7.kidsstories.resources.allDrawableResources
import com.code7.kidsstories.resources.cloud
import com.code7.kidsstories.resources.hand
import com.code7.kidsstories.resources.moon
import com.code7.kidsstories.resources.sun
import org.jetbrains.compose.resources.DrawableResource

/** The two setting backdrops: FAR is behind MID; both are 1180 x 820 stage units. */
enum class SettingLayer { FAR, MID }

/** The two rows of front grass: BACK is behind FRONT (task 1966). */
enum class GrassRow { BACK, FRONT }

/**
 * Lookup of the exported drawings (see docs/APP_ARCHITECTURE.md section 6). Resource names use underscores
 * (`lily-pad` is `prop_lily_pad`). Unknown ids throw [IllegalArgumentException] naming the id.
 *
 * Friends and props are drawn with their origin bottom-centre: see [ArtGeometry.FRIEND_VIEW_BOX] and
 * [ArtGeometry.PROP_PAD] for where that point sits in the drawing.
 */
@Suppress("TooManyFunctions")
object Art {
    fun friend(
        id: String,
        pose: Pose,
    ): DrawableResource {
        requireFriend(id)
        return named("friend_${key(id)}_${pose.name.lowercase()}")
    }

    /** The friend with its happy closed eyes, shown while it is petted (player.css `.friend.bliss`, task 1335). */
    fun friendBliss(id: String): DrawableResource {
        requireFriend(id)
        return named("friend_${key(id)}_bliss")
    }

    /** The friend caught mid-blink: open eyes squashed to a tenth of their height. Only happy and worried blink. */
    fun friendBlink(
        id: String,
        pose: Pose,
    ): DrawableResource {
        requireFriend(id)
        require(pose != Pose.SLEEPY) { "A sleepy friend's eyes are already closed" }
        return named("friend_${key(id)}_${pose.name.lowercase()}_blink")
    }

    /** The friend's portrait; friends without a portrait view box use their happy pose. */
    fun portrait(id: String): DrawableResource {
        val friend = requireFriend(id)
        return named(if (friend.portraitViewBox != null) "friend_${key(id)}_portrait" else "friend_${key(id)}_happy")
    }

    fun prop(
        kind: String,
        color: String? = null,
    ): DrawableResource {
        val prop = requireNotNull(ArtGeometry.PROPS[kind]) { "Unknown prop: $kind" }
        if (color == null || !prop.colorable) return named("prop_${key(kind)}")
        require(color in ArtGeometry.PAINT) { "Unknown colour: $color" }
        return named("prop_${key(kind)}_$color")
    }

    /** The backdrop layer, or null when the setting has no such [time] (the kit lists the times per setting). */
    fun settingLayer(
        setting: String,
        time: String,
        layer: SettingLayer,
    ): DrawableResource? {
        val geo = requireNotNull(ArtGeometry.SETTINGS[setting]) { "Unknown setting: $setting" }
        if (time !in geo.sky) return null
        return named("setting_${key(setting)}_${time}_${layer.name.lowercase()}")
    }

    /**
     * The front grass of a setting, one row per drawing, both 1180 x 70 stage units, the strip from
     * stage y 750 to the bottom edge (task 1966). BACK is the smaller, lighter row.
     */
    fun grass(
        setting: String,
        row: GrassRow,
    ): DrawableResource {
        require(setting in ArtGeometry.SETTINGS) { "Unknown setting: $setting" }
        return named("grass_${key(setting)}_${row.name.lowercase()}")
    }

    /**
     * The snowman's carrot nose and scarf, which player.css shows only once the story gives them. Both are drawn in the
     * snowman's own box, so lay them over [prop]("snowman") at the same position. Not in the contract's list.
     */
    val snowmanNose: DrawableResource get() = named("prop_snowman_nose")

    fun snowmanScarf(color: String? = null): DrawableResource {
        require(color == null || color in ArtGeometry.PAINT) { "Unknown colour: $color" }
        return named(if (color == null) "prop_snowman_scarf" else "prop_snowman_scarf_$color")
    }

    /** The dimmed lantern glass (after the tap help on goodnight-bo p5). Not in the contract's list. */
    val lanternDim: DrawableResource get() = named("prop_lantern_dim")

    /** The firefly without its glow halo, and the glow halo alone, so the scene can pulse the glow as two layers. */
    val fireflyBody: DrawableResource get() = named("prop_firefly_body")
    val fireflyGlow: DrawableResource get() = named("prop_firefly_glow")

    val sun: DrawableResource get() = Res.drawable.sun
    val moon: DrawableResource get() = Res.drawable.moon

    /** The sun with its happy face, for a tap on it (`.celestial.bliss`, task 1335). */
    val sunBliss: DrawableResource get() = named("sun_bliss")

    /** The sun split in two so the rays can turn: the rays alone, and the disc and face without them. */
    val sunRays: DrawableResource get() = named("sun_rays")

    fun sunDisc(bliss: Boolean = false): DrawableResource = named(if (bliss) "sun_disc_bliss" else "sun_disc")

    val cloud: DrawableResource get() = Res.drawable.cloud
    val hand: DrawableResource get() = Res.drawable.hand

    private fun key(id: String) = id.replace('-', '_')

    private fun requireFriend(id: String) = requireNotNull(ArtGeometry.FRIENDS[id]) { "Unknown friend: $id" }

    private fun named(name: String): DrawableResource =
        requireNotNull(Res.allDrawableResources[name]) { "No drawable named $name" }
}
