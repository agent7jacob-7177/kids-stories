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
) {
    /** Nothing of the friend is drawn below this line, the base of its hiding prop. */
    val clipY: Float? get() =
        behind?.let { p ->
            ArtGeometry.PROPS
                .getValue(p.kind)
                .peek
                ?.let { p.y - it.floor }
        }
}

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
        props += PlacedProp(thing.kind, index, place.x, place.y - geo.h * GivenConst.STAYS_LIFT, place.zone)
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
internal val HIDE_KINDS =
    setOf("bush", "log", "leaf-pile", "snow-pile", "driftwood-pile", "quilt-bed", "boots")

/**
 * A friend's body box in stage units: [ArtGeometry.FRIEND_BOX_W] by [ArtGeometry.FRIEND_BOX_H] times its scale, feet at
 * the bottom-centre.
 */
internal data class FriendBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val area: Float get() = (right - left) * (bottom - top)

    /** The most of one box that the other covers: 0 for clear, 1 for one fully under the other. */
    fun overlap(other: FriendBox): Float {
        val w = minOf(right, other.right) - maxOf(left, other.left)
        val h = minOf(bottom, other.bottom) - maxOf(top, other.top)
        if (w <= 0f || h <= 0f) return 0f
        return maxOf(w * h / area, w * h / other.area)
    }

    companion object {
        fun of(f: PlacedFriend): FriendBox = at(f.x, f.y, f.scale)

        fun at(
            x: Float,
            y: Float,
            scale: Float,
        ): FriendBox {
            val halfW = ArtGeometry.FRIEND_BOX_W * scale / 2f
            return FriendBox(x - halfW, y - ArtGeometry.FRIEND_BOX_H * scale, x + halfW, y)
        }
    }
}

/** Where a found friend lands (task 2328). */
private object FoundConst {
    /** How much of another friend it may cover; the test allows up to about 25%. */
    const val MAX_OVERLAP = 0.1f

    /** The farthest it may land from where it hid, in stage units. */
    const val MAX_REACH = 400f

    /** How far apart the candidate places on the feet line are. */
    const val STEP = 10f
}

/**
 * player.js `reveal`: a revealed friend steps to the free spot nearest its hiding place (not water, tree, hilltop,
 * rock or bed).
 * Task 2328: when every such spot is taken, too far off, or would cover a friend already on the page, it lands on
 * the feet line at the nearest x that is clear of them, so it still comes out close to its hiding prop.
 * Returns the spot name (or "ground") and its place.
 */
private fun revealedSpot(
    geo: SettingGeo,
    hideX: Float,
    taken: Set<String>,
    others: List<FriendBox>,
    scale: Float,
): Pair<String, Pt> {
    fun worst(at: Pt) = others.maxOfOrNull { FriendBox.at(at.x, at.y, scale).overlap(it) } ?: 0f
    val named =
        geo.spots.keys
            .filter { it !in taken && it !in setOf("water", "tree", "hilltop", "rock", "bed") }
            .filter { kotlin.math.abs(geo.spots.getValue(it).x - hideX) <= FoundConst.MAX_REACH }
            .sortedBy { kotlin.math.abs(geo.spots.getValue(it).x - hideX) }
            .firstOrNull { worst(geo.spots.getValue(it)) <= FoundConst.MAX_OVERLAP }
    if (named != null) return named to geo.spots.getValue(named)
    val line = geo.spots.getValue("middle").y
    val margin = ArtGeometry.FRIEND_BOX_W * scale / 2f
    val xs =
        generateSequence(margin) { it + FoundConst.STEP }
            .takeWhile { it <= ArtGeometry.STAGE_W - margin }
            .map { Pt(it, line) }
            .sortedBy { kotlin.math.abs(it.x - hideX) }
            .toList()
    val clear = xs.firstOrNull { worst(it) <= FoundConst.MAX_OVERLAP } ?: xs.minBy { worst(it) }
    return "ground" to clear
}

/** The body boxes of the friends that stand on named spots (the story put them there). */
private fun standingBoxes(
    scene: Scene,
    geo: SettingGeo,
): MutableList<FriendBox> =
    scene.friends
        .filter { it.spot != "hidden" }
        .mapNotNullTo(ArrayList()) { f ->
            geo.spots[f.spot]?.let { at ->
                val tree = if (f.spot == "tree") ArtGeometry.IN_TREE_SCALE else 1f
                FriendBox.at(at.x, at.y, ArtGeometry.FRIENDS.getValue(f.who).scale * tree)
            }
        }

/** art.js `peekAt`: the feet of a friend hiding behind [prop], its eyes [PeekMotion.SINK] under the prop's edge. */
private fun peekPlace(
    prop: PlacedProp?,
    who: String,
    mirror: Boolean,
    fallback: Pt,
): Pt {
    val peek = prop?.let { ArtGeometry.PROPS.getValue(it.kind).peek }
    if (prop == null || peek == null) return Pt(fallback.x, fallback.y + PeekMotion.DROP)
    val friend = ArtGeometry.FRIENDS.getValue(who)
    val k = friend.scale * ArtGeometry.FRIEND_BOX_W / ArtGeometry.FRIEND_VIEW_BOX[2]
    val eyeX = (if (mirror) -friend.eye.x else friend.eye.x) * k
    return Pt(prop.x + peek.dx - eyeX, prop.y - peek.edge - friend.eye.y * k + PeekMotion.SINK)
}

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
    val boxes = standingBoxes(scene, geo)
    for (f in scene.friends) {
        val faces = requireNotNull(ArtGeometry.FRIENDS[f.who]) { "Unknown friend: ${f.who}" }.faces

        fun mirrorAt(x: Float) =
            (faces == "left" && x < SceneConstants.FACE_SPLIT_LEFT) ||
                (faces == "right" && x > SceneConstants.FACE_SPLIT_RIGHT)
        val peekAt = peekPlace(hideProp, f.who, mirrorAt(hideAt.x), hideAt)
        if (f.spot == "hidden" && f.who !in revealed) {
            val hiding = PlacedFriend(f.who, f.pose, "hidden", peekAt.x, peekAt.y, mirrorAt(hideAt.x))
            peeking += PeekingFriend(hiding, hideProp)
        } else {
            val revealedNow = f.spot == "hidden"
            val (spot, at) =
                if (revealedNow) {
                    val scale = ArtGeometry.FRIENDS.getValue(f.who).scale
                    revealedSpot(geo, hideAt.x, friendSpots, boxes, scale).also { (_, pt) ->
                        boxes += FriendBox.at(pt.x, pt.y, scale)
                    }
                } else {
                    f.spot to (geo.spots[f.spot] ?: geo.spots.getValue("middle"))
                }
            friends += PlacedFriend(f.who, f.pose, spot, at.x, at.y, mirrorAt(at.x), if (revealedNow) peekAt else null)
        }
    }
    return friends to peeking
}
