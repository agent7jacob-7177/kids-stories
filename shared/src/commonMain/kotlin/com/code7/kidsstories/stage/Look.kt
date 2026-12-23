@file:Suppress("MagicNumber")

package com.code7.kidsstories.stage

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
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

/**
 * How far a drawing sits from the page, as the approved scenes (`docs/design/style/render_kit.py`) shadow them: a
 * nearer drawing throws a longer, darker shadow. [dy] is the drop in stage units (negative: the shadow falls upwards,
 * for the grass along the bottom edge), [blur] the width of the soft edge, [alpha] the strength of the whole shadow.
 */
enum class ShadowDepth(
    val dy: Float,
    val blur: Float,
    val alpha: Float,
) {
    FAR(3f, 2.2f, 0.28f),
    MID(7f, 4.5f, 0.38f),
    PROP(5f, 2.6f, 0.42f),
    FRIEND(9f, 4f, 0.45f),
    GRASS_BACK(-2f, 2.2f, 0.28f),
    GRASS_FRONT(-3f, 3.4f, 0.40f),
}

/** The five tinted copies that stand in for a blurred drop shadow, and the alpha of each. */
internal class ShadowTaps(
    val offsets: List<Offset>,
    val alpha: Float,
)

private object ShadowSpec {
    const val SPREAD = 0.75f
    const val COPIES = 5
}

private val shadowTapsByDepth: Map<ShadowDepth, ShadowTaps> by lazy {
    ShadowDepth.entries.associateWith { d ->
        val s = d.blur * ShadowSpec.SPREAD
        ShadowTaps(
            listOf(
                Offset(0f, d.dy),
                Offset(s, d.dy - s),
                Offset(-s, d.dy - s),
                Offset(s, d.dy + s),
                Offset(-s, d.dy + s),
            ),
            // Five stacked copies must add up to the depth's alpha: 1 - (1 - a)^5 = alpha.
            1f - (1f - d.alpha).pow(1f / ShadowSpec.COPIES),
        )
    }
}

internal fun ShadowDepth.taps(): ShadowTaps = shadowTapsByDepth.getValue(this)

/**
 * The warm light and the soft edge shade of the approved scenes (render_kit.py `.light`): a warm glow high on the
 * right and a faint brown vignette. Both are smooth, so they are drawn once into one small picture that is stretched
 * over the finished scene: one plain draw per frame, no gradients and no blur filter.
 */
internal fun Modifier.sceneLight(): Modifier =
    drawBehind {
        drawImage(lightPicture, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
    }

private val lightPicture: ImageBitmap by lazy {
    val bitmap = ImageBitmap(LightSpec.PICTURE_W, LightSpec.PICTURE_H)
    val area = Size(LightSpec.PICTURE_W.toFloat(), LightSpec.PICTURE_H.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), area) { drawLight() }
    bitmap
}

private fun DrawScope.drawLight() {
    drawEllipseGradient(
        Offset(size.width * LightSpec.X, size.height * LightSpec.Y),
        Brush.radialGradient(
            0f to LookColors.LightWarm,
            LightSpec.WARM_STOP to LookColors.LightWarm.copy(alpha = 0f),
            1f to LookColors.LightWarm.copy(alpha = 0f),
            center = Offset.Zero,
            radius = 1f,
        ),
    )
    drawEllipseGradient(
        Offset(size.width * 0.5f, size.height * LightSpec.VIGNETTE_Y),
        Brush.radialGradient(
            0f to LookColors.Vignette.copy(alpha = 0f),
            LightSpec.VIGNETTE_START to LookColors.Vignette.copy(alpha = 0f),
            1f to LookColors.Vignette,
            center = Offset.Zero,
            radius = 1f,
        ),
        LightSpec.VIGNETTE_REACH,
    )
}

private object LightSpec {
    const val PICTURE_W = 295
    const val PICTURE_H = 205
    const val X = 0.84f
    const val Y = 0.24f
    const val WARM_STOP = 0.5f
    const val VIGNETTE_Y = 0.55f
    const val VIGNETTE_START = 0.65f / 1.25f
    const val VIGNETTE_REACH = 1.25f
}

/** CSS `radial-gradient(ellipse ...)`: farthest-corner, so the radii are root 2 times the farthest side. */
private fun DrawScope.drawEllipseGradient(
    centre: Offset,
    brush: Brush,
    reach: Float = 1f,
) {
    val rx = sqrt(2f) * max(centre.x, size.width - centre.x) * reach
    val ry = sqrt(2f) * max(centre.y, size.height - centre.y) * reach
    withTransform({
        translate(centre.x, centre.y)
        scale(rx, ry, pivot = Offset.Zero)
    }) {
        drawRect(brush, Offset(-centre.x / rx, -centre.y / ry), Size(size.width / rx, size.height / ry))
    }
}

internal object LookColors {
    /** render_kit.py `.light`: rgba(255,236,170,.30) and rgba(60,40,20,.10). */
    val LightWarm = Color(0x4DFFECAA)
    val Vignette = Color(0x1A3C2814)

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
