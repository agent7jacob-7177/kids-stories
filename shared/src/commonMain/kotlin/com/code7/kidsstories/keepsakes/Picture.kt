@file:Suppress("MagicNumber")

package com.code7.kidsstories.keepsakes

import kotlin.math.roundToInt

/** A picture in memory: [argb] has [width] x [height] pixels, row by row, colours not multiplied by their alpha. */
class Picture(
    val width: Int,
    val height: Int,
    val argb: IntArray,
) {
    init {
        require(width > 0 && height > 0 && argb.size == width * height) { "$width x $height, ${argb.size} pixels" }
    }

    fun crop(
        left: Int,
        top: Int,
        newWidth: Int,
        newHeight: Int,
    ): Picture {
        val out = IntArray(newWidth * newHeight)
        for (y in 0 until newHeight) {
            val from = (top + y) * width + left
            argb.copyInto(out, y * newWidth, from, from + newWidth)
        }
        return Picture(newWidth, newHeight, out)
    }

    /** This picture with its longer side at most [longest]: each new pixel is the mean of the ones it covers. */
    fun shrunkTo(longest: Int): Picture {
        val factor = longest.toDouble() / maxOf(width, height)
        if (factor >= 1.0) return this
        val w = maxOf(1, (width * factor).roundToInt())
        val h = maxOf(1, (height * factor).roundToInt())
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val y0 = y * height / h
            val y1 = maxOf(y0 + 1, (y + 1) * height / h)
            for (x in 0 until w) {
                val x0 = x * width / w
                out[y * w + x] = mean(x0, y0, maxOf(x0 + 1, (x + 1) * width / w), y1)
            }
        }
        return Picture(w, h, out)
    }

    private fun mean(
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
    ): Int {
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        for (y in y0 until y1) {
            for (x in x0 until x1) {
                val p = argb[y * width + x]
                a += p ushr 24
                r += p shr 16 and 255
                g += p shr 8 and 255
                b += p and 255
            }
        }
        val n = (x1 - x0) * (y1 - y0)
        return (a / n shl 24) or (r / n shl 16) or (g / n shl 8) or (b / n)
    }
}

/**
 * The part of a camera picture that was inside the paper frame on screen. The live picture fills a view of
 * [viewWidth] x [viewHeight] and is cut at the sides or at the top and bottom; the frame of [frameWidth] x
 * [frameHeight] is in the middle of it. What was outside the frame is dropped at once.
 */
internal fun Picture.insideFrame(
    viewWidth: Int,
    viewHeight: Int,
    frameWidth: Int,
    frameHeight: Int,
): Picture {
    if (viewWidth <= 0 || viewHeight <= 0) return this
    val scale = minOf(width.toDouble() / viewWidth, height.toDouble() / viewHeight)
    val w = (frameWidth * scale).roundToInt().coerceIn(1, width)
    val h = (frameHeight * scale).roundToInt().coerceIn(1, height)
    return crop((width - w) / 2, (height - h) / 2, w, h)
}
