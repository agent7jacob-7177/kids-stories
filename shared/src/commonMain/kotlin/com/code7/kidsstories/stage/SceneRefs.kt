package com.code7.kidsstories.stage

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates

/** What a tap landed on. A prop's [Prop.index] counts its copies of one kind in the scene, from 0. */
sealed interface TargetRef {
    data class Friend(
        val id: String,
    ) : TargetRef

    data class Prop(
        val kind: String,
        val index: Int,
    ) : TargetRef

    /** The sun by day or the moon at night: a tap shows its happy face (task 1335). */
    data object Celestial : TargetRef
}

/** A tappable thing for [pickTarget]: where it is drawn now, in stage units, and its draw order (higher is on top). */
internal data class HitCandidate(
    val ref: TargetRef,
    val bounds: Rect,
    val order: Int,
)

/**
 * The area that counts as touching [bounds]: the drawing grown by [margin] on every side, and at least [minSide]
 * across.
 */
internal fun hitArea(
    bounds: Rect,
    minSide: Float,
    margin: Float,
): Rect {
    val grown = bounds.inflate(margin)
    val w = maxOf(grown.width, minSide)
    val h = maxOf(grown.height, minSide)
    return Rect(Offset(grown.center.x - w / 2, grown.center.y - h / 2), Size(w, h))
}

/**
 * Of the targets whose hit area contains [point], the one whose centre is nearest; a tie goes to the one drawn on
 * top. Null when the point is on empty stage.
 */
internal fun pickTarget(
    candidates: List<HitCandidate>,
    point: Offset,
    minSide: Float,
    margin: Float,
): TargetRef? =
    candidates
        .filter { hitArea(it.bounds, minSide, margin).contains(point) }
        .minWithOrNull(
            compareBy<HitCandidate> {
                (it.bounds.center - point).getDistanceSquared()
            }.thenByDescending { it.order },
        )?.ref

/**
 * Where the scene's friends and props are, for hit-testing and for the help moments. Hand one to [SceneView]; it keeps
 * it up to date. All rectangles are in stage units (1180 x 820) and follow the drawing as it moves.
 */
class SceneRefs {
    private class Entry(
        val order: Int,
        var coordinates: LayoutCoordinates? = null,
        val fixed: Rect? = null,
    )

    private val entries = LinkedHashMap<TargetRef, Entry>()
    private var root: LayoutCoordinates? = null
    private var unitPx = 1f

    /** The smallest side of a hit area in stage units; [SceneView] sets it to 96 dp. */
    internal var minHitUnits = SceneConstants.HIT_MIN_DP

    /**
     * The props that glow now (a help moment's `glowProps`, set by the help host). [SceneView] reads it while it
     * composes, so what it returns must come from snapshot state.
     */
    var glowSource: () -> Set<TargetRef.Prop> = { emptySet() }

    /** The visible bounds of [ref] now, or null when it is not on the stage (for instance a hidden friend). */
    fun bounds(ref: TargetRef): Rect? {
        val entry = entries[ref]
        val box = entry?.coordinates?.takeIf { it.isAttached }
        val rootNow = root?.takeIf { it.isAttached }
        return if (entry == null || box == null || rootNow == null) {
            entry?.fixed
        } else {
            rootNow.localBoundingBoxOf(box, clipBounds = false).let {
                Rect(it.left / unitPx, it.top / unitPx, it.right / unitPx, it.bottom / unitPx)
            }
        }
    }

    /** Every target currently on the stage, back to front. */
    fun all(): List<TargetRef> = entries.entries.sortedBy { it.value.order }.map { it.key }

    /** The target a tap at [point] (stage units) lands on, or null for empty stage. */
    fun hitTest(point: Offset): TargetRef? =
        pickTarget(
            entries.keys.mapNotNull { ref -> bounds(ref)?.let { HitCandidate(ref, it, entries.getValue(ref).order) } },
            point,
            minHitUnits,
            SceneConstants.HIT_MARGIN,
        )

    internal fun attachRoot(
        coordinates: LayoutCoordinates,
        unitPx: Float,
    ) {
        root = coordinates
        this.unitPx = unitPx
    }

    internal fun attach(
        ref: TargetRef,
        order: Int,
        coordinates: LayoutCoordinates,
    ) {
        val entry = entries[ref]
        if (entry == null) entries[ref] = Entry(order, coordinates) else entry.coordinates = coordinates
    }

    internal fun detach(ref: TargetRef) {
        entries.remove(ref)
    }

    /** For tests: a target with fixed bounds. */
    internal fun put(
        ref: TargetRef,
        bounds: Rect,
        order: Int = entries.size,
    ) {
        entries[ref] = Entry(order, fixed = bounds)
    }
}
