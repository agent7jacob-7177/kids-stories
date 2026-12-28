// Plain passes over all pixels, which are quicker to follow in one piece.
@file:Suppress("MagicNumber", "NestedBlockDepth", "CyclomaticComplexMethod")

package com.code7.kidsstories.keepsakes

/** A black and white picture and the few operations the cut-out needs. Every one is a fixed number of passes. */
@Suppress("TooManyFunctions")
internal class Mask(
    val width: Int,
    val height: Int,
    val on: BooleanArray = BooleanArray(width * height),
) {
    /** How far each pixel is from the nearest pixel that is on, in steps of [STEP] per pixel. */
    fun distance(): IntArray {
        val far = Int.MAX_VALUE / 2
        val w = width
        val d = IntArray(on.size) { if (on[it]) 0 else far }
        for (y in 0 until height) {
            for (x in 0 until w) {
                val i = y * w + x
                var best = d[i]
                if (best == 0) continue
                if (x > 0) best = minOf(best, d[i - 1] + STEP)
                if (y > 0) {
                    best = minOf(best, d[i - w] + STEP)
                    if (x > 0) best = minOf(best, d[i - w - 1] + 4)
                    if (x < w - 1) best = minOf(best, d[i - w + 1] + 4)
                }
                d[i] = best
            }
        }
        for (y in height - 1 downTo 0) {
            for (x in w - 1 downTo 0) {
                val i = y * w + x
                var best = d[i]
                if (best == 0) continue
                if (x < w - 1) best = minOf(best, d[i + 1] + STEP)
                if (y < height - 1) {
                    best = minOf(best, d[i + w] + STEP)
                    if (x < w - 1) best = minOf(best, d[i + w + 1] + 4)
                    if (x > 0) best = minOf(best, d[i + w - 1] + 4)
                }
                d[i] = best
            }
        }
        return d
    }

    fun grown(radius: Float): Mask {
        val d = distance()
        val limit = (radius * STEP).toInt()
        return Mask(width, height, BooleanArray(on.size) { d[it] <= limit })
    }

    fun not() = Mask(width, height, BooleanArray(on.size) { !on[it] })

    fun and(other: Mask) = Mask(width, height, BooleanArray(on.size) { on[it] && other.on[it] })

    fun or(other: Mask) = Mask(width, height, BooleanArray(on.size) { on[it] || other.on[it] })

    fun shrunk(radius: Float) = not().grown(radius).not()

    fun count() = on.count { it }

    /** The pixels that are off and can be reached from the edge of the picture without crossing one that is on. */
    fun outside(): Mask {
        val out = BooleanArray(on.size)
        val queue = IntArray(on.size)
        var tail = 0

        fun visit(i: Int) {
            if (!on[i] && !out[i]) {
                out[i] = true
                queue[tail++] = i
            }
        }
        for (x in 0 until width) {
            visit(x)
            visit((height - 1) * width + x)
        }
        for (y in 0 until height) {
            visit(y * width)
            visit(y * width + width - 1)
        }
        var head = 0
        while (head < tail) {
            val i = queue[head++]
            val x = i % width
            if (x > 0) visit(i - 1)
            if (x < width - 1) visit(i + 1)
            if (i >= width) visit(i - width)
            if (i < on.size - width) visit(i + width)
        }
        return Mask(width, height, out)
    }

    /** The connected parts, corners included, for which [keep] is true. */
    fun parts(keep: (IntArray, Int) -> Boolean): Mask {
        val out = BooleanArray(on.size)
        val seen = BooleanArray(on.size)
        val queue = IntArray(on.size)
        for (start in on.indices) {
            if (!on[start] || seen[start]) continue
            val size = fill(start, seen, queue)
            if (keep(queue, size)) for (k in 0 until size) out[queue[k]] = true
        }
        return Mask(width, height, out)
    }

    /** Puts the part around [start] into the first places of [queue] and gives its size. */
    private fun fill(
        start: Int,
        seen: BooleanArray,
        queue: IntArray,
    ): Int {
        var head = 0
        var tail = 1
        queue[0] = start
        seen[start] = true
        while (head < tail) {
            val i = queue[head++]
            val x = i % width
            val y = i / width
            for (ny in maxOf(0, y - 1)..minOf(height - 1, y + 1)) {
                for (nx in maxOf(0, x - 1)..minOf(width - 1, x + 1)) {
                    val n = ny * width + nx
                    if (on[n] && !seen[n]) {
                        seen[n] = true
                        queue[tail++] = n
                    }
                }
            }
        }
        return tail
    }

    /** Everything that is on, and what it encloses. */
    fun filled() = outside().not()

    private fun hullCorners(): List<IntArray> {
        val points = mutableListOf<IntArray>()
        for (y in 0 until height) {
            val row = y * width
            val first = (0 until width).firstOrNull { on[row + it] } ?: continue
            points += intArrayOf(first, y)
            points += intArrayOf((width - 1 downTo 0).first { on[row + it] }, y)
        }
        if (points.isEmpty()) return points
        points.sortWith(compareBy({ it[0] }, { it[1] }))
        return halfHull(points) + halfHull(points.asReversed())
    }

    /** The smallest shape without dents around everything that is on: a sheet of paper has none. */
    fun hull(): Mask {
        val out = BooleanArray(on.size)
        val ring = hullCorners()
        for (y in 0 until height) {
            var left = Float.MAX_VALUE
            var right = -1f
            for (k in ring.indices) {
                val a = ring[k]
                val b = ring[(k + 1) % ring.size]
                if (y < minOf(a[1], b[1]) || y > maxOf(a[1], b[1])) continue
                val ends =
                    if (a[1] == b[1]) {
                        listOf(a[0].toFloat(), b[0].toFloat())
                    } else {
                        listOf(a[0] + (b[0] - a[0]) * (y - a[1]).toFloat() / (b[1] - a[1]))
                    }
                left = minOf(left, ends.min())
                right = maxOf(right, ends.max())
            }
            for (x in 0 until width) if (x >= left - 0.01f && x <= right + 0.01f) out[y * width + x] = true
        }
        return Mask(width, height, out)
    }

    private fun halfHull(points: List<IntArray>): List<IntArray> {
        val chain = mutableListOf<IntArray>()
        for (p in points) {
            while (chain.size >= 2 && turn(chain[chain.size - 2], chain.last(), p) <= 0) chain.removeAt(chain.size - 1)
            chain += p
        }
        return chain.dropLast(1).ifEmpty { chain }
    }

    private fun turn(
        a: IntArray,
        b: IntArray,
        c: IntArray,
    ): Long = (b[0] - a[0]).toLong() * (c[1] - a[1]) - (b[1] - a[1]).toLong() * (c[0] - a[0])

    companion object {
        /** One step sideways in [distance]; a diagonal step is 4 (the usual 3-4 approximation of a straight line). */
        const val STEP = 3
    }
}
