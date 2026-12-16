@file:Suppress("MagicNumber")

package com.code7.kidsstories.stage

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.random.Random

/**
 * How the scene is dressed. [PAPER] follows player.css `.look-paper`; other looks come later.
 *
 * The paper filter (art.js:337 `f-paper`) is a small edge wobble plus a drop shadow (dx 0, dy 5, blur 3.2, #3B2A1A at
 * .38). The wobble is not drawn. The shadow is drawn by stacking [shadowTaps] tinted copies of the drawing, which
 * needs no blur filter and so looks the same on Android and iOS.
 */
enum class Look(
    val paperColor: Color,
    val shadowColor: Color,
    val shadowTaps: List<Offset>,
    val shadowTapAlpha: Float,
    val grainAlpha: Float,
) {
    PAPER(
        paperColor = Color(0xFFF3E9D2),
        shadowColor = Color(0xFF3B2A1A),
        // Centre plus four diagonals 2.4 units out, all shifted 5 units down: a soft edge about the width of blur 3.2.
        shadowTaps =
            listOf(
                Offset(0f, 5f),
                Offset(2.4f, 2.6f),
                Offset(-2.4f, 2.6f),
                Offset(2.4f, 7.4f),
                Offset(-2.4f, 7.4f),
            ),
        // Five stacked copies must add up to the filter's .38: 1 - (1 - a)^5 = .38.
        shadowTapAlpha = 0.0905f,
        // player.css:47 `.look-paper #grain{opacity:.32}`
        grainAlpha = 0.32f,
    ),
}

internal object LookColors {
    /** art.js:184 and :226, the ground shadows under friends and props. */
    val GroundShadow = Color(0xFF2B1E10)

    /** player.css:46: the grain tile is this colour, with its alpha taken from the noise (.55 of it). */
    val Grain = Color(0xFF8C7352)
}

private object Grain {
    const val TILE = 256
    const val LEVELS = 8
    const val NOISE_ALPHA = 0.22f
    const val SEED = 7
}

/** One small noise tile, made once: player.css:46 draws `feTurbulence` into a 300 px tile that repeats. */
private val grainTile: ImageBitmap by lazy {
    val bitmap = ImageBitmap(Grain.TILE, Grain.TILE)
    val canvas = Canvas(bitmap)
    val rnd = Random(Grain.SEED)
    val buckets = Array(Grain.LEVELS) { ArrayList<Float>() }
    for (y in 0 until Grain.TILE) {
        for (x in 0 until Grain.TILE) {
            // Averaging three draws gives the soft, clumped spread of fractal noise rather than white static.
            val n = (rnd.nextFloat() + rnd.nextFloat() + rnd.nextFloat()) / 3f
            val level = (n * Grain.LEVELS).toInt().coerceIn(0, Grain.LEVELS - 1)
            buckets[level].add(x + 0.5f)
            buckets[level].add(y + 0.5f)
        }
    }
    buckets.forEachIndexed { level, points ->
        val paint =
            Paint().apply {
                style = PaintingStyle.Stroke
                strokeWidth = 1f
                color = LookColors.Grain.copy(alpha = Grain.NOISE_ALPHA * (level + 0.5f) / Grain.LEVELS)
            }
        canvas.drawRawPoints(PointMode.Points, points.toFloatArray(), paint)
    }
    bitmap
}

/**
 * The paper grain: the tile repeated over the whole box and multiplied in. Draw it last in a layer that is composited
 * offscreen, so that the blend lands on the scene and not on what is behind it.
 */
internal fun Modifier.paperGrain(look: Look): Modifier =
    drawWithCache {
        val brush = ShaderBrush(ImageShader(grainTile, TileMode.Repeated, TileMode.Repeated))
        val d = density
        onDrawWithContent {
            drawContent()
            // The tile is drawn at one pixel per dp, so the grain looks the same on every screen density.
            scale(d, d, pivot = Offset.Zero) {
                drawRect(brush, size = size / d, alpha = look.grainAlpha, blendMode = BlendMode.Multiply)
            }
        }
    }
