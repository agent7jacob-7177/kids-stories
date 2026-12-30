// The search looks at each cell of the photo along each line it tries.
@file:Suppress("MagicNumber", "NestedBlockDepth")

package com.code7.kidsstories.keepsakes

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan

private object Edges {
    /** The steepest edge of a sheet that is looked for, in degrees, and how far into the photo it may lie. */
    const val TILT = 14
    const val DEPTH = 0.3f

    /** The colour is compared this many cells from the line, on both sides. */
    const val NEAR = 1.6f
    const val FAR = 4f
}

/**
 * Finds the edges of the sheet that the coarse look missed, because the table is about as light as the paper. Along
 * such an edge the colour is different on its two sides, which is not so for a line that was drawn. [ink] is what was
 * taken for a drawing; the result is without the edge and without what lies on the table.
 */
internal fun withoutTable(
    paper: PaperSheet,
    cell: Int,
    ink: Mask,
): Mask {
    val cells = paper.cells
    val clear = max(0.03f, paper.noise * 1.2f)
    var left = ink
    for (side in Side.entries) {
        val edge = findEdge(cells, side, clear)
        if (edge != null && !edge.hidesDrawing(cells, cell, left)) {
            val inside = BooleanArray(ink.on.size) { edge.depth(it, cells, cell, ink) > 2f }
            left = left.and(Mask(ink.width, ink.height, inside))
        }
    }
    return left
}

internal enum class Side(
    val upright: Boolean,
    val far: Boolean,
) {
    LEFT(true, false),
    RIGHT(true, true),
    TOP(false, false),
    BOTTOM(false, true),
}

/** An edge that is [offset] cells from [side] in the middle and moves by [slope] per cell along it. */
private class Edge(
    val side: Side,
    val offset: Float,
    val slope: Float,
) {
    /** How many cells the pixel [i] of [mask] lies inside the edge; below 0 it is on the table. */
    fun depth(
        i: Int,
        cells: Cells,
        cell: Int,
        mask: Mask,
    ): Float {
        val x = (i % mask.width + 0.5f) / cell
        val y = (i / mask.width + 0.5f) / cell
        val along = if (side.upright) y - cells.rows / 2f else x - cells.columns / 2f
        val from =
            when (side) {
                Side.LEFT -> x
                Side.RIGHT -> cells.columns - x
                Side.TOP -> y
                Side.BOTTOM -> cells.rows - y
            }
        return from - offset - slope * along
    }

    /** True when more than a few lines would be lost with the table: then it is not the table. */
    fun hidesDrawing(
        cells: Cells,
        cell: Int,
        ink: Mask,
    ): Boolean {
        var area = 0
        var lost = 0
        for (i in ink.on.indices) {
            if (depth(i, cells, cell, ink) > -2.5f) continue
            area++
            if (ink.on[i]) lost++
        }
        return lost > area * 0.1f
    }
}

private fun findEdge(
    cells: Cells,
    side: Side,
    clear: Float,
): Edge? {
    val across = if (side.upright) cells.columns else cells.rows
    var best: Edge? = null
    var bestScore = 0f
    for (degrees in -Edges.TILT * 2..Edges.TILT * 2) {
        val slope = tan(degrees / 2f * PI.toFloat() / 180)
        // An edge that shows only in a corner of the photo has left it before the middle.
        var offset = -across * 0.12f
        while (offset < across * Edges.DEPTH) {
            val score = scoreOf(cells, side, offset, slope, clear)
            if (score > bestScore) {
                bestScore = score
                best = Edge(side, offset, slope)
            }
            offset += 0.5f
        }
    }
    return best
}

/** How much the two sides of a line differ, or 0 when they do not differ nearly everywhere along it. */
private fun scoreOf(
    cells: Cells,
    side: Side,
    offset: Float,
    slope: Float,
    clear: Float,
): Float {
    val length = if (side.upright) cells.rows else cells.columns
    var seen = 0
    // Samples that are clearly lighter, darker, or of another colour outside: noise is each of them in turn.
    val votes = IntArray(6)
    var sum = 0f
    var k = 2
    while (k < length - 2) {
        val at = offset + slope * (k - length / 2f)
        val a = cells.at(side, at + Edges.NEAR, k)
        val b = cells.at(side, at - Edges.NEAR, k)
        // Farther away too: on both sides of a thick line that was drawn there is the same paper.
        val farA = cells.at(side, at + Edges.FAR, k)
        val farB = cells.at(side, max(0f, at - Edges.FAR), k)
        if (a >= 0 && b >= 0 && farA >= 0) {
            seen++
            for (c in 0..2) {
                val part = if (c == 0) 1 else 3
                val step = (cells.tone[a * 3 + c] - cells.tone[b * 3 + c]) * part
                val farStep = (cells.tone[farA * 3 + c] - cells.tone[farB * 3 + c]) * part
                if (min(step, farStep) > clear) votes[c]++
                if (max(step, farStep) < -clear) votes[c + 3]++
            }
            sum += min(max(cells.lightStep(a, b), 3 * cells.hueStep(a, b)), 0.3f)
        }
        k += 2
        // Most lines are not an edge, and that shows early.
        if (seen >= 8 && votes.max() * 2 < seen) return 0f
    }
    return if (seen * 2 < length * 0.35f || votes.max() < seen * 0.84f) 0f else sum / seen
}

/** The cell that is [from] cells away from [side], at place [along] on it, or -1 outside the photo. */
private fun Cells.at(
    side: Side,
    from: Float,
    along: Int,
): Int {
    val across = if (side.upright) columns else rows
    if (from < 0 || from >= across) return -1
    val k = if (side.far) across - 1 - from.toInt() else from.toInt()
    return if (side.upright) along * columns + k else k * columns + along
}
