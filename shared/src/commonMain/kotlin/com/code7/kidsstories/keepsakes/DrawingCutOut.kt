// Plain passes over all pixels, which are quicker to follow in one piece.
@file:Suppress("MagicNumber", "NestedBlockDepth", "CyclomaticComplexMethod", "TooManyFunctions")

package com.code7.kidsstories.keepsakes

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Cuts a drawing out of a photo of a sheet of paper, on the device and in our own code (docs/PERSONAL_TOUCHES.md F7).
 *
 * 1. The sheet is found in a coarse grid: cells of one colour that change only slowly from one to the next, so that a
 *    shadow or a lamp is part of the sheet and the table is not.
 * 2. The light on the paper is filled in under the drawing, and every pixel is compared with it. What is darker or
 *    has another colour is crayon.
 * 3. Small gaps are closed, and everything that the lines enclose belongs to the drawing, white areas too.
 *
 * All sizes are for a picture of [LONGEST] pixels and are scaled for a smaller one.
 */
internal object DrawingCutOut {
    const val LONGEST = 1024
    private const val SMALLEST = 64

    /** How much to keep, from [LEAST] to [MOST]; 0 is the first try. */
    const val LEAST = -2
    const val MOST = 2

    /** The drawing on a clear background, in its place in the photo, or null when no drawing was found. */
    fun cut(
        photo: Picture,
        keep: Int = 0,
    ): Picture? {
        val small = photo.shrunkTo(LONGEST)
        if (min(small.width, small.height) < SMALLEST) return null
        val paper = findPaper(small, all = keep >= MOST)
        val shape = findShape(small, paper, Amount.of(keep), max(small.width, small.height) / LONGEST.toFloat())
        return shape?.let { render(small, paper, it) }
    }
}

/** What one step of "keep more or less" means. */
private class Amount(
    /** How much a pixel must differ from the paper, as a factor. */
    val difference: Float,
    /** The gaps in an outline that are closed, as half their width. */
    val gaps: List<Float>,
    /** Whether to look for an edge of the sheet that is hard to tell from the table. */
    val table: Boolean = true,
) {
    companion object {
        fun of(keep: Int) =
            when {
                keep <= -2 -> Amount(2.2f, listOf(4f))
                keep == -1 -> Amount(1.5f, listOf(7f, 14f))
                keep == 0 -> Amount(1f, listOf(9f, 18f, 30f))
                keep == 1 -> Amount(0.75f, listOf(12f, 24f, 40f))
                else -> Amount(0.55f, listOf(16f, 32f, 60f), table = false)
            }
    }
}

/** The sheet, and the colour the paper has in each cell. */
internal class PaperSheet(
    val cells: Cells,
    /** Red, green and blue of the paper per cell, 0 to 255, also under the drawing. */
    val light: FloatArray,
    /** The pixels on the sheet. */
    val sheet: Mask,
    /** For each pixel how much it differs from the paper: 0 is paper, 1 is black. */
    val difference: FloatArray,
    /** The noise of the camera: how much a pixel of plain paper differs from the paper's colour. */
    val noise: Float,
)

/** The colours of the photo in a coarse grid of [columns] x [rows]. */
internal class Cells(
    val columns: Int,
    val rows: Int,
    val color: FloatArray,
    /** The brightest that is in the cell: between crayon strokes that is the paper. */
    val brightest: FloatArray,
) {
    val count = columns * rows

    /** The logarithm of the brightness, and how red and how blue it is: a shadow changes only the first. */
    val tone = toneOf(color)

    /** True where some of the paper, which would be [light] there, shows between the strokes. */
    fun showsPaper(light: FloatArray): BooleanArray {
        val seen = toneOf(brightest)
        val paper = toneOf(light)
        return BooleanArray(count) { abs(seen[it * 3] - paper[it * 3]) < Grid.PAPER_LIGHT && sameHue(seen, paper, it) }
    }

    /** True where the cell is all of one colour, which is that of the paper, in a shadow or not. */
    fun isPaper(light: FloatArray): BooleanArray {
        val paper = toneOf(light)
        return BooleanArray(count) { k ->
            abs(tone[k * 3] - paper[k * 3]) < Grid.PAPER_SHADOW &&
                sameHue(tone, paper, k) &&
                (0..2).all { brightest[k * 3 + it] < color[k * 3 + it] * 1.08f }
        }
    }

    private fun sameHue(
        a: FloatArray,
        b: FloatArray,
        cell: Int,
    ) = abs(a[cell * 3 + 1] - b[cell * 3 + 1]) < Grid.PAPER_HUE &&
        abs(a[cell * 3 + 2] - b[cell * 3 + 2]) < Grid.PAPER_HUE

    private fun toneOf(rgb: FloatArray): FloatArray {
        val out = FloatArray(rgb.size)
        for (i in 0 until count) {
            val r = ln(rgb[i * 3] + 4f)
            val g = ln(rgb[i * 3 + 1] + 4f)
            val b = ln(rgb[i * 3 + 2] + 4f)
            out[i * 3] = (r + 2 * g + b) / 4
            out[i * 3 + 1] = r - g
            out[i * 3 + 2] = b - g
        }
        return out
    }

    fun hueStep(
        a: Int,
        b: Int,
    ) = max(abs(tone[a * 3 + 1] - tone[b * 3 + 1]), abs(tone[a * 3 + 2] - tone[b * 3 + 2]))

    fun lightStep(
        a: Int,
        b: Int,
    ) = abs(tone[a * 3] - tone[b * 3])
}

private object Grid {
    const val CELL = 8
    const val HUE_STEP = 0.045f
    const val HUE_RANGE = 0.2f
    const val LIGHT_STEP = 0.11f
    const val PAPER_LIGHT = 0.12f
    const val PAPER_SHADOW = 0.6f
    const val PAPER_HUE = 0.06f
}

private fun readCells(photo: Picture): Cells {
    val columns = photo.width / Grid.CELL
    val rows = photo.height / Grid.CELL
    val color = FloatArray(columns * rows * 3)
    val brightest = FloatArray(columns * rows * 3)
    val values = Array(3) { IntArray(Grid.CELL * Grid.CELL) }
    for (cy in 0 until rows) {
        for (cx in 0 until columns) {
            var n = 0
            for (y in cy * Grid.CELL until (cy + 1) * Grid.CELL) {
                for (x in cx * Grid.CELL until (cx + 1) * Grid.CELL) {
                    val p = photo.argb[y * photo.width + x]
                    values[0][n] = p shr 16 and 255
                    values[1][n] = p shr 8 and 255
                    values[2][n++] = p and 255
                }
            }
            for (c in 0..2) {
                // A little above the middle: a line through the cell does not count.
                values[c].sort()
                var sum = 0
                for (k in 32 until 48) sum += values[c][k]
                color[(cy * columns + cx) * 3 + c] = sum / 16f
                brightest[(cy * columns + cx) * 3 + c] = (values[c][56] + values[c][58] + values[c][60]) / 3f
            }
        }
    }
    return Cells(columns, rows, color, brightest)
}

/** The largest and most central area of cells that change only slowly from one to the next. */
private fun growSheet(cells: Cells): Mask {
    val group = IntArray(cells.count) { -1 }
    val queue = IntArray(cells.count)
    var best = -1
    var bestScore = 0f
    for (start in 0 until cells.count) {
        if (group[start] >= 0) continue
        var head = 0
        var tail = 1
        queue[0] = start
        group[start] = start
        var score = 0f
        while (head < tail) {
            val i = queue[head++]
            val x = i % cells.columns
            val y = i / cells.columns
            val dx = abs(2f * x / cells.columns - 1)
            val dy = abs(2f * y / cells.rows - 1)
            // Paper is brighter than most tables and lies in the middle.
            score += (1.2f - max(dx, dy)) * min(1f, cells.color[i * 3 + 1] / 160f + 0.3f)

            fun visit(n: Int) {
                if (group[n] >= 0) return
                val slowly = cells.lightStep(i, n) <= Grid.LIGHT_STEP && cells.hueStep(i, n) <= Grid.HUE_STEP
                if (slowly && cells.hueStep(start, n) <= Grid.HUE_RANGE) {
                    group[n] = start
                    queue[tail++] = n
                }
            }
            if (x > 0) visit(i - 1)
            if (x < cells.columns - 1) visit(i + 1)
            if (y > 0) visit(i - cells.columns)
            if (y < cells.rows - 1) visit(i + cells.columns)
        }
        if (score > bestScore) {
            bestScore = score
            best = start
        }
    }
    return Mask(cells.columns, cells.rows, BooleanArray(cells.count) { group[it] == best })
}

/** With [all] the sheet fills the whole photo. */
internal fun findPaper(
    photo: Picture,
    all: Boolean = false,
): PaperSheet {
    val cells = readCells(photo)
    val plain = growSheet(cells)
    // Without the arms that leak onto the table, then without the dents a drawing at the edge makes.
    val everything = Mask(cells.columns, cells.rows, BooleanArray(cells.count) { true })
    val body =
        listOf(5f, 1f).firstNotNullOfOrNull { arm ->
            plain
                .filled()
                .shrunk(arm)
                .grown(arm)
                .takeIf { it.count() > cells.count / 6 }
        } ?: plain
    val first = body.hull()
    var known = plain.and(first)
    var light = fillLight(cells, known)
    // A drawing from edge to edge cuts the sheet in pieces, and grass may cover one side: paper still shows there.
    val large = { mask: Mask ->
        mask
            .and(first.not())
            .shrunk(1f)
            .grown(1f)
            .parts { _, size -> size > cells.count / 40 }
    }
    val pieces = large(Mask(cells.columns, cells.rows, cells.isPaper(light)))
    if (pieces.count() > 0) {
        known = known.or(pieces.shrunk(1f))
        light = fillLight(cells, known)
    }
    val shows = large(Mask(cells.columns, cells.rows, cells.showsPaper(light)).grown(1.4f))
    val found = first.or(pieces).or(shows).hull()
    val sheet = if (all || found.count() < cells.count / 6) everything else found
    val inner = sheet.shrunk(1f)
    val pixels =
        Mask(photo.width, photo.height).also { mask ->
            for (y in 0 until cells.rows * Grid.CELL) {
                for (x in 0 until cells.columns * Grid.CELL) {
                    mask.on[y * photo.width + x] = inner.on[y / Grid.CELL * cells.columns + x / Grid.CELL]
                }
            }
        }
    val difference = differences(photo, cells, light, pixels)
    return PaperSheet(cells, light, pixels, difference, noiseOf(difference, photo.width, cells, known))
}

/** Where the paper is hidden by the drawing, its colour is filled in smoothly from around it. */
private fun fillLight(
    cells: Cells,
    known: Mask,
): FloatArray {
    val light = cells.color.copyOf()
    val distance = known.distance()
    val order = (0 until cells.count).filter { distance[it] > 0 }.sortedBy { distance[it] }
    val ready = known.on.copyOf()
    val w = cells.columns
    for (i in order) {
        val x = i % w
        val y = i / w
        val sum = FloatArray(3)
        var n = 0
        for (ny in max(0, y - 1)..min(cells.rows - 1, y + 1)) {
            for (nx in max(0, x - 1)..min(w - 1, x + 1)) {
                val k = ny * w + nx
                if (!ready[k]) continue
                for (c in 0..2) sum[c] += light[k * 3 + c]
                n++
            }
        }
        if (n > 0) for (c in 0..2) light[i * 3 + c] = sum[c] / n
        ready[i] = true
    }
    // Rounds of smoothing over the filled cells only.
    repeat(40) {
        for (i in order) {
            val x = i % w
            val y = i / w
            if (x !in 1..w - 2 || y !in 1..cells.rows - 2) continue
            for (c in 0..2) {
                light[i * 3 + c] = (
                    light[(i - 1) * 3 + c] + light[(i + 1) * 3 + c] +
                        light[(i - w) * 3 + c] + light[(i + w) * 3 + c]
                ) / 4
            }
        }
    }
    return light
}

/** Reads the paper's colour between the cells, row by row. */
private class LightRow(
    private val cells: Cells,
    private val light: FloatArray,
    private val width: Int,
) {
    val rgb = FloatArray(width * 3)

    fun load(y: Int) {
        val fy = ((y + 0.5f) / Grid.CELL - 0.5f).coerceIn(0f, cells.rows - 1f)
        val y0 = fy.toInt()
        val y1 = min(cells.rows - 1, y0 + 1)
        val ty = fy - y0
        for (x in 0 until width) {
            val fx = ((x + 0.5f) / Grid.CELL - 0.5f).coerceIn(0f, cells.columns - 1f)
            val x0 = fx.toInt()
            val x1 = min(cells.columns - 1, x0 + 1)
            val tx = fx - x0
            for (c in 0..2) {
                val top =
                    light[(y0 * cells.columns + x0) * 3 + c] * (1 - tx) +
                        light[(y0 * cells.columns + x1) * 3 + c] * tx
                val low =
                    light[(y1 * cells.columns + x0) * 3 + c] * (1 - tx) +
                        light[(y1 * cells.columns + x1) * 3 + c] * tx
                rgb[x * 3 + c] = max(1f, top * (1 - ty) + low * ty)
            }
        }
    }
}

/** For each pixel how much it differs from the paper: 0 is paper, 1 is black. */
private fun differences(
    photo: Picture,
    cells: Cells,
    light: FloatArray,
    sheet: Mask,
): FloatArray {
    val w = photo.width
    val ratio = FloatArray(photo.argb.size * 3)
    val row = LightRow(cells, light, w)
    for (y in 0 until photo.height) {
        row.load(y)
        for (x in 0 until w) {
            val p = photo.argb[y * w + x]
            val i = (y * w + x) * 3
            ratio[i] = (p shr 16 and 255) / row.rgb[x * 3]
            ratio[i + 1] = (p shr 8 and 255) / row.rgb[x * 3 + 1]
            ratio[i + 2] = (p and 255) / row.rgb[x * 3 + 2]
        }
    }
    val out = FloatArray(photo.argb.size)
    for (y in 1 until photo.height - 1) {
        for (x in 1 until w - 1) {
            val i = y * w + x
            if (!sheet.on[i]) continue
            var r = 0f
            var g = 0f
            var b = 0f
            for (ny in y - 1..y + 1) {
                for (n in ny * w + x - 1..ny * w + x + 1) {
                    r += ratio[n * 3]
                    g += ratio[n * 3 + 1]
                    b += ratio[n * 3 + 2]
                }
            }
            r /= 9
            g /= 9
            b /= 9
            val dark = abs(1 - (r + 2 * g + b) / 4)
            val hue = max(max(r, g), b) - min(min(r, g), b)
            // A shadow is only darker, so a difference in colour counts more.
            out[i] = max(dark, hue * 1.2f)
        }
    }
    return out
}

/** Nine in ten pixels of plain paper differ less than this. */
private fun noiseOf(
    found: FloatArray,
    width: Int,
    cells: Cells,
    known: Mask,
): Float {
    val calm = known.shrunk(1f)
    val histogram = IntArray(1000)
    var n = 0
    for (y in 0 until cells.rows * Grid.CELL step 2) {
        for (x in 0 until cells.columns * Grid.CELL step 2) {
            if (!calm.on[y / Grid.CELL * cells.columns + x / Grid.CELL]) continue
            histogram[min(999, (found[y * width + x] * 1000).toInt())]++
            n++
        }
    }
    var sum = 0
    for (k in histogram.indices) {
        sum += histogram[k]
        if (sum >= n * 0.9) return k / 1000f
    }
    return 0f
}

private fun findShape(
    photo: Picture,
    paper: PaperSheet,
    amount: Amount,
    scale: Float,
): Mask? {
    val found = paper.difference
    val weak = max(0.055f, paper.noise * 1.7f) * amount.difference
    val strong = max(0.11f, paper.noise * 2.8f) * amount.difference
    val smallest = max(6f, 40 * scale * scale)
    val border = paper.sheet.not().distance()
    val rim = 3 * Grid.CELL * Mask.STEP
    val marks =
        Mask(photo.width, photo.height, BooleanArray(found.size) { found[it] > weak }).parts { pixels, size ->
            var sure = 0
            var inside = false
            for (k in 0 until size) {
                if (found[pixels[k]] > strong) sure++
                if (border[pixels[k]] > rim) inside = true
            }
            // What stays along the edge of the sheet is the edge.
            inside && size >= smallest && sure >= smallest / 4
        }
    val lines = if (amount.table) withoutTable(paper, Grid.CELL, marks) else marks
    // A corner of the table that still shows is a small thing at the very edge.
    val few = lines.count() * 0.03f
    val ink =
        lines.parts { pixels, size ->
            size > few ||
                (0 until size).none { border[pixels[it]] <= Grid.CELL * Mask.STEP / 2 }
        }
    if (ink.count() == 0) return null
    var shape = closed(ink, amount.gaps.first() * scale)
    for (gap in amount.gaps.drop(1)) shape = shape.or(enclosed(ink, gap * scale))
    return shape.filled()
}

/** [ink] with its small gaps closed and everything inside it filled. */
private fun closed(
    ink: Mask,
    gap: Float,
): Mask =
    ink
        .grown(gap)
        .outside()
        .grown(gap)
        .not()
        .or(ink)

/** The larger areas that [ink] would enclose if gaps up to twice [gap] were closed, without the closing itself. */
private fun enclosed(
    ink: Mask,
    gap: Float,
): Mask {
    val thick = ink.grown(gap)
    val outside = thick.outside()
    val area = gap * gap * 4
    val holes = thick.or(outside).not().parts { _, size -> size > area }
    return holes.grown(gap + 1).and(outside.grown(gap).not())
}

/** The pixels of [shape] with a thin white edge, as if lit evenly, on a clear background. */
private fun render(
    photo: Picture,
    paper: PaperSheet,
    shape: Mask,
): Picture {
    val w = photo.width
    val scale = max(w, photo.height) / DrawingCutOut.LONGEST.toFloat()
    val edge = 3.5f * max(scale, 0.5f)
    val distance = shape.distance()
    val out = IntArray(photo.argb.size)
    val row = LightRow(paper.cells, paper.light, w)
    val white = whiteOf(paper)
    for (y in 0 until photo.height) {
        row.load(y)
        for (x in 0 until w) {
            val i = y * w + x
            val alpha = (edge + 1 - distance[i] / Mask.STEP.toFloat()).coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            val p = photo.argb[i]
            val onPaper = paper.sheet.on[i]

            fun even(
                value: Int,
                c: Int,
            ) = if (onPaper) (value * white[c] / row.rgb[x * 3 + c]).toInt().coerceIn(0, 255) else white[c].toInt()
            out[i] = ((alpha * 255).toInt() shl 24) or
                (even(p shr 16 and 255, 0) shl 16) or
                (even(p shr 8 and 255, 1) shl 8) or
                even(p and 255, 2)
        }
    }
    return Picture(w, photo.height, out)
}

/**
 * The colour plain paper gets: white, also under a yellow lamp. Paper with a clear colour of its own that a lamp does
 * not give (pink, blue, green) keeps it.
 */
private fun whiteOf(paper: PaperSheet): FloatArray {
    val sum = FloatArray(3)
    for (i in 0 until paper.cells.count) for (c in 0..2) sum[c] += paper.light[i * 3 + c]
    val (r, g, b) = sum
    val most = max(max(r, g), b)
    val colored = min(min(r, g), b) < most * 0.86f
    val lamp = r >= g && g >= b && r - g < (g - b) * 1.2f
    return if (colored && !lamp) FloatArray(3) { sum[it] / most * 250f } else floatArrayOf(253f, 253f, 253f)
}
