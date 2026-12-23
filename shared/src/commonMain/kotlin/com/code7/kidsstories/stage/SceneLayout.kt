package com.code7.kidsstories.stage

import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.art.generated.Pt
import com.code7.kidsstories.art.generated.SettingGeo
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.engine.GivenLook
import com.code7.kidsstories.engine.GivenState
import com.code7.kidsstories.engine.GivenThing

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
    /** Set on a revealed friend: where it hid, so the scene can animate its arc to ([x], [y]). */
    val arcFrom: Pt? = null,
    /** What the friend wears or holds (task 2190): [GivenLook.WORN], [GivenLook.OVER] and [GivenLook.HELD] things. */
    val worn: List<GivenThing> = emptyList(),
) {
    val scale: Float
        get() = ArtGeometry.FRIENDS.getValue(id).scale * if (spot == "tree") ArtGeometry.IN_TREE_SCALE else 1f
}

/** A hidden friend that is still hiding: drawn behind [behind] (null: after every prop), peeking over it. */
internal class PeekingFriend(
    val friend: PlacedFriend,
    val behind: PlacedProp?,
)

internal class SceneLayout(
    val props: List<PlacedProp>,
    val friends: List<PlacedFriend>,
    val peeking: List<PeekingFriend> = emptyList(),
)

/** Port of player.js `renderScene`'s placement: prop slots (preferred, then zone, first free) and friend spots. */
internal fun layoutScene(
    scene: Scene,
    revealed: Set<String> = emptySet(),
    given: GivenState = GivenState.None,
): SceneLayout {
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
    val friendSpots =
        scene.friends
            .filter { it.spot != "hidden" }
            .map { it.spot }
            .toSet()
    val (friends, peeking) = placeFriends(scene, geo, props, friendSpots, revealed)
    return applyGiven(SceneLayout(props, friends, peeking), given)
}

/** Things at a prop sit this far up its height: an acorn on the blanket's cloth, a lantern on the log. */
private const val STAYS_LIFT = 0.55f

/**
 * Task 2190: what was given leaves the ground (no more copies than [GivenState.limits]), shows on the friend that has
 * it, or stays at the prop it was dragged to. A thing whose friend or prop is not on this page is not drawn.
 */
private fun applyGiven(
    layout: SceneLayout,
    given: GivenState,
): SceneLayout {
    if (given.things.isEmpty() && given.limits.isEmpty()) return layout
    val props = layout.props.filter { p -> p.index < (given.limits[p.kind] ?: Int.MAX_VALUE) }.toMutableList()
    for (thing in given.things.filter { it.look == GivenLook.STAYS }) {
        val place = props.firstOrNull { it.kind == thing.holder } ?: continue
        val geo = ArtGeometry.PROPS.getValue(place.kind)
        val index = props.count { it.kind == thing.kind }
        props += PlacedProp(thing.kind, index, place.x, place.y - geo.h * STAYS_LIFT, place.zone)
    }

    fun dressed(f: PlacedFriend) = f.copy(worn = given.things.filter { it.holder == f.id && it.look.drawnOnFriend })
    return SceneLayout(
        props,
        layout.friends.map(::dressed),
        layout.peeking.map { PeekingFriend(dressed(it.friend), it.behind) },
    )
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

/** Props a friend can hide behind (`kit.json` `hide: true`). */
private val HIDE_KINDS = setOf("bush", "log", "leaf-pile", "snow-pile")

/** player.js `reveal`: a revealed friend steps to the free spot nearest its hiding place (not water, tree, hilltop). */
private fun revealedSpot(
    geo: SettingGeo,
    hideX: Float,
    taken: Set<String>,
): String =
    geo.spots.keys
        .filter { it !in taken && it !in setOf("water", "tree", "hilltop") }
        .minByOrNull { kotlin.math.abs(geo.spots.getValue(it).x - hideX) } ?: "middle"

/** Standing friends, revealed ones (with their arc) and the ones still hiding behind the first hide prop. */
private fun placeFriends(
    scene: Scene,
    geo: SettingGeo,
    props: List<PlacedProp>,
    friendSpots: Set<String>,
    revealed: Set<String>,
): Pair<List<PlacedFriend>, List<PeekingFriend>> {
    val hideProp = props.firstOrNull { it.kind in HIDE_KINDS }
    // player.js: a hiding friend stands 10 units right of its prop and 2 up.
    val hideBase = hideProp?.let { Pt(it.x, it.y) } ?: geo.spots.getValue("middle")
    val hideAt = Pt(hideBase.x + SceneConstants.HIDDEN_DX, hideBase.y - 2f)
    val peeking = ArrayList<PeekingFriend>()
    val friends = ArrayList<PlacedFriend>()
    for (f in scene.friends) {
        val faces = requireNotNull(ArtGeometry.FRIENDS[f.who]) { "Unknown friend: ${f.who}" }.faces

        fun mirrorAt(x: Float) =
            (faces == "left" && x < SceneConstants.FACE_SPLIT_LEFT) ||
                (faces == "right" && x > SceneConstants.FACE_SPLIT_RIGHT)
        if (f.spot == "hidden" && f.who !in revealed) {
            val hiding = PlacedFriend(f.who, f.pose, "hidden", hideAt.x, hideAt.y, mirrorAt(hideAt.x))
            peeking += PeekingFriend(hiding, hideProp)
        } else {
            val revealedNow = f.spot == "hidden"
            val spot = if (revealedNow) revealedSpot(geo, hideAt.x, friendSpots) else f.spot
            val at = geo.spots[spot] ?: geo.spots.getValue("middle")
            friends += PlacedFriend(f.who, f.pose, spot, at.x, at.y, mirrorAt(at.x), if (revealedNow) hideAt else null)
        }
    }
    return friends to peeking
}
