@file:Suppress("MagicNumber")

package com.code7.kidsstories.keepsakes

import kotlin.math.max
import kotlin.math.min

/** One rub with the eraser, in pixels of the cut-out: [points] are x and y in turn. */
class EraserStroke(
    val points: List<Float>,
    val radius: Float,
)

/** This picture without what [strokes] went over. */
internal fun Picture.erased(strokes: List<EraserStroke>): Picture {
    if (strokes.isEmpty()) return this
    val out = argb.copyOf()
    for (stroke in strokes) {
        for (k in 0 until stroke.points.size / 2) {
            rub(out, stroke, k)
        }
    }
    return Picture(width, height, out)
}

/** Clears every pixel that [stroke] went over on its way to point [k]. */
private fun Picture.rub(
    out: IntArray,
    stroke: EraserStroke,
    k: Int,
) {
    val before = max(0, k - 1)
    val x0 = stroke.points[before * 2]
    val y0 = stroke.points[before * 2 + 1]
    val x1 = stroke.points[k * 2]
    val y1 = stroke.points[k * 2 + 1]
    val radius = stroke.radius
    val dx = x1 - x0
    val dy = y1 - y0
    val length = dx * dx + dy * dy
    for (y in max(0, (min(y0, y1) - radius).toInt())..min(height - 1, (max(y0, y1) + radius).toInt())) {
        for (x in max(0, (min(x0, x1) - radius).toInt())..min(width - 1, (max(x0, x1) + radius).toInt())) {
            val px = x + 0.5f - x0
            val py = y + 0.5f - y0
            val t = if (length > 0f) ((px * dx + py * dy) / length).coerceIn(0f, 1f) else 0f
            val ax = px - t * dx
            val ay = py - t * dy
            if (ax * ax + ay * ay <= radius * radius) out[y * width + x] = 0
        }
    }
}

/** The smallest box around everything that can be seen, as left, top, width and height, or null when nothing can. */
internal fun Picture.bounds(): IntArray? {
    var left = width
    var right = -1
    var top = height
    var bottom = -1
    for (y in 0 until height) {
        for (x in 0 until width) {
            if (argb[y * width + x] ushr 24 < 32) continue
            left = min(left, x)
            right = max(right, x)
            top = min(top, y)
            bottom = y
        }
    }
    return if (right < 0) null else intArrayOf(left, top, right - left + 1, bottom - top + 1)
}

/** This picture cut to what can be seen of it, or null when nothing can. */
internal fun Picture.trimmed(): Picture? = bounds()?.let { crop(it[0], it[1], it[2], it[3]) }
