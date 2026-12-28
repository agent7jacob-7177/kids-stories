@file:Suppress("MagicNumber")

package com.code7.kidsstories.text

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.floor

private object Scaling {
    /** The system's text size is followed up to this many times the default (iOS goes higher). */
    const val MAX = 2f
    const val STEP = 0.05f

    /** A line of enlarged text is this many times its size, where the label has no line height of its own. */
    const val LINE_EM = 1.25f
}

/**
 * How many times its default size the system asks a text to be that is [sizeDp] at 100 %: 1 to 2. Android 14
 * and later enlarge big text less than small text, so this depends on the size.
 */
fun Density.textScale(sizeDp: Float): Float = (sizeDp.sp.toDp().value / sizeDp).coerceIn(1f, Scaling.MAX)

/** [wanted], or the first step below it for which [fits] is true. Never under 1, the default size. */
private fun largestFitting(
    wanted: Float,
    fits: (Float) -> Boolean,
): Float {
    var factor = wanted
    while (factor > 1f && !fits(factor)) factor -= Scaling.STEP
    return factor.coerceAtLeast(1f)
}

/** Whether [text] in [style], wrapped at [widthPx], breaks no word and is at most [heightPx] high. */
private fun TextMeasurer.fits(
    text: String,
    style: TextStyle,
    widthPx: Int,
    heightPx: Int,
): Boolean {
    val result = measure(text, style, constraints = Constraints(maxWidth = widthPx))
    return result.size.height <= heightPx &&
        WORD.findAll(text).all {
            result.getLineForOffset(it.range.first) == result.getLineForOffset(it.range.last)
        }
}

private val WORD = Regex("\\S+")

/**
 * The size of a label that follows the system's text size. [factor] is 1 at the default size, where the label must be
 * drawn exactly as without this file, so callers use [fontSize] and [lineHeight] only when [enlarged].
 */
class LargeText(
    val factor: Float,
    val fontSize: TextUnit,
    val lineHeight: TextUnit,
) {
    val enlarged: Boolean get() = factor > 1f
}

/**
 * The one rule for every label on Home, the story screen and the end screen (docs/APP_ARCHITECTURE.md section 15):
 * [sizeDp] times the system's text scale (at most 2), then one step smaller until no word of any of [texts]
 * is split and each is at most [maxHeight] high within [maxWidth]. It is never smaller than [sizeDp]; a label that
 * does not fit even then needs more room. [lineDp] is the line height at 100 %, if the label sets one.
 *
 * Labels side by side share one size: pass them all in [texts] with a [fitsRow] that adds their widths.
 */
@Suppress("LongParameterList")
@Composable
fun largeText(
    texts: List<String>,
    style: TextStyle,
    sizeDp: Float,
    maxWidth: Dp,
    maxHeight: Dp,
    lineDp: Float? = null,
    fitsRow: ((widthsPx: List<Int>) -> Boolean)? = null,
): LargeText {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val merged = LocalTextStyle.current.merge(style)
    val wanted = density.textScale(sizeDp)

    // The line height goes in em: Android 14's text scaling would stretch one given in sp.
    val lineHeight = ((lineDp ?: (sizeDp * Scaling.LINE_EM)) / sizeDp).em

    fun sized(factor: Float) = with(density) { LargeText(factor, (sizeDp * factor).dp.toSp(), lineHeight) }
    return remember(texts, merged, sizeDp, lineDp, maxWidth, maxHeight, density.density, density.fontScale) {
        if (wanted <= 1f) return@remember sized(1f)
        val widthPx = with(density) { floor(maxWidth.toPx()).toInt() }.coerceAtLeast(0)
        val heightPx = with(density) { maxHeight.roundToPx() }
        sized(
            largestFitting(wanted) { factor ->
                val size = sized(factor)
                val at = merged.copy(fontSize = size.fontSize, lineHeight = size.lineHeight)
                texts.all { measurer.fits(it, at, widthPx, heightPx) } &&
                    fitsRow?.invoke(texts.map { measurer.measure(it, at).size.width }) != false
            },
        )
    }
}
