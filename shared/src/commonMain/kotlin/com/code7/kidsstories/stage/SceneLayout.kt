package com.code7.kidsstories.stage

import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.art.generated.Pt
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.content.Story

/**
 * A prop copy with its slot. [inEmit] props (zones sky and air) are drawn above the tint, like the prototype's emit
 * layer.
 */
internal data class PlacedProp(
    val kind: String,
    val index: Int,
    val x: Float,
    val y: Float,
    val zone: String,
) {
    val inEmit: Boolean get() = zone == "sky" || zone == "air"
}

internal data class PlacedFriend(
    val id: String,
    val pose: Pose,
    val spot: String,
    val x: Float,
    val y: Float,
    val mirror: Boolean,
) {
    val scale: Float
        get() = ArtGeometry.FRIENDS.getValue(id).scale * if (spot == "tree") ArtGeometry.IN_TREE_SCALE else 1f
}

internal class SceneLayout(
    val props: List<PlacedProp>,
    val friends: List<PlacedFriend>,
)

/** Port of player.js `renderScene`'s placement: prop slots (preferred, then zone, first free) and friend spots. */
internal fun layoutScene(scene: Scene): SceneLayout {
    val geo = requireNotNull(ArtGeometry.SETTINGS[scene.setting]) { "Unknown setting: ${scene.setting}" }
    val taken = HashSet<Pt>()
    val perKind = HashMap<String, Int>()
    val props = ArrayList<PlacedProp>()
    for (placement in scene.props) {
        val zone = requireNotNull(ArtGeometry.ZONE_OF[placement.kind]) { "Unknown prop: ${placement.kind}" }
        val inZone = geo.zones[zone].orEmpty().ifEmpty { geo.zones.getValue("ground") }
        val slots = geo.prefer[placement.kind].orEmpty() + inZone
        repeat(placement.count.coerceAtLeast(1)) { i ->
            val slot = slots.firstOrNull { it !in taken } ?: inZone[i % inZone.size]
            taken += slot
            val index = perKind.getOrElse(placement.kind) { 0 }
            perKind[placement.kind] = index + 1
            props += PlacedProp(placement.kind, index, slot.x, slot.y, zone)
        }
    }
    val friends =
        scene.friends.filter { it.spot != "hidden" }.map { f ->
            val at = geo.spots[f.spot] ?: geo.spots.getValue("middle")
            val faces = requireNotNull(ArtGeometry.FRIENDS[f.who]) { "Unknown friend: ${f.who}" }.faces
            val mirror =
                (faces == "left" && at.x < SceneConstants.FACE_SPLIT_LEFT) ||
                    (faces == "right" && at.x > SceneConstants.FACE_SPLIT_RIGHT)
            PlacedFriend(f.who, f.pose, f.spot, at.x, at.y, mirror)
        }
    return SceneLayout(props, friends)
}

/**
 * Which of the snowman's items it wears from the first page (player.js `snowmanStart`): the nose and the scarf
 * appear on the snowman at the start unless the story has the moment that gives them. Pass the result to
 * [SceneView]'s `snowmanItems`; the engine's memory adds the items the child gives later.
 */
fun snowmanStartItems(story: Story): Set<String> {
    val helps = story.pages.map { it.help }
    val noseLater = helps.any { it is HelpSpec.Drag && it.item == "carrot" && it.to == "snowman" }
    val scarfLater =
        helps.any {
            (it is HelpSpec.Drag && it.item == "scarf" && it.to == "snowman") ||
                (it is HelpSpec.Color && it.target == "scarf")
        }
    return buildSet {
        if (!noseLater) add("carrot")
        if (!scarfLater) add("scarf")
    }
}
