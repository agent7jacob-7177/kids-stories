@file:Suppress("MagicNumber")

package com.code7.kidsstories.player

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.help.BannerMode
import com.code7.kidsstories.help.BannerState
import com.code7.kidsstories.text.hiddenFromReaders
import com.code7.kidsstories.text.largeText
import com.code7.kidsstories.text.textScale
import org.jetbrains.compose.resources.painterResource
import kotlin.math.ceil

private object BannerConst {
    /** The prototype's banner has `left: 50%`: a long line wraps once the pill is 590 units wide (half the stage). */
    const val BANNER_MAX_UNITS = 590f

    /** Icon 50 + gap 14 + left padding 14 + right padding 28. */
    const val BANNER_CHROME_UNITS = 106f

    const val TEXT_UNITS = 30f
    const val LINE_UNITS = 36f

    /**
     * With enlarged text the pill may be wider, and its text this high: from 22 units down, the pill then ends at
     * about 192, above the choice cards (their top is at 200), the highest thing a child must touch.
     */
    const val LARGE_MAX_UNITS = 1100f
    const val LARGE_TEXT_H_UNITS = 150f
}

private val BannerInk = Color(0xFF3B2F2F)

/**
 * The prototype's `#banner`: a pill 22 units from the top, centred, at most 780 units wide, with a round icon at the
 * left (the hand while asking, a sparkle on yellow for the `after` line). Hidden, it fades out and slides up. It
 * draws only and takes no touches, so the stage below stays tappable.
 */
@Suppress("LongMethod")
@Composable
fun PromptBanner(
    banner: BannerState?,
    bedtime: Boolean,
    scale: Float,
) {
    var last by remember { mutableStateOf(banner) }
    if (banner != null) last = banner
    val shown = last ?: return
    val visible by animateFloatAsState(
        if (banner != null) 1f else 0f,
        tween(if (banner != null) 350 else 300, easing = CubicBezierEasing(.3f, 1f, .5f, 1f)),
    )
    if (visible <= 0.01f) return
    val colors = bannerColors(shown.mode, bedtime)
    val u = scale.dp
    val large = LocalDensity.current.textScale((u * BannerConst.TEXT_UNITS).value) > 1f
    val maxUnits = if (large) BannerConst.LARGE_MAX_UNITS else BannerConst.BANNER_MAX_UNITS
    // Reduce motion: the banner only fades, at its place.
    val slide = if (LocalAnimateScene.current) 30f * (1f - visible) else 0f
    Box(
        Modifier
            .fillMaxSize()
            .semantics {
                isTraversalGroup = true
                traversalIndex = 0f
            },
    ) {
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = u * (22f - slide))
                .graphicsLayer { alpha = visible.coerceIn(0f, 1f) }
                .semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = shown.text
                }.widthIn(max = u * maxUnits)
                .drawBehind { drawBannerShadow(u.toPx(), bedtime) }
                .clip(CircleShape)
                .background(colors.fill)
                .padding(start = u * 14f, end = u * 28f, top = u * 10f, bottom = u * 10f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(u * 50f).clip(CircleShape).background(colors.icon), contentAlignment = Alignment.Center) {
                if (shown.mode == BannerMode.AFTER) {
                    Canvas(Modifier.size(u * 34f)) { drawStar(size.width) }
                } else {
                    Image(
                        painterResource(Art.hand),
                        null,
                        Modifier.size(u * 30f, u * 38f),
                        contentScale = ContentScale.Fit,
                    )
                }
            }
            Box(Modifier.size(u * 14f))
            BannerText(shown.text, colors.text, u, large)
        }
    }
}

/** The banner's words, balanced as the prototype's; with enlarged text they may use the wider pill. */
@Composable
private fun BannerText(
    text: String,
    color: Color,
    u: Dp,
    large: Boolean,
) {
    val maxUnits = if (large) BannerConst.LARGE_MAX_UNITS else BannerConst.BANNER_MAX_UNITS
    val density = LocalDensity.current
    val atDefault =
        TextStyle(
            fontFamily = fredokaFontFamily(),
            fontWeight = FontWeight.SemiBold,
            fontSize = with(density) { (u * BannerConst.TEXT_UNITS).toSp() },
            lineHeight = with(density) { (u * BannerConst.LINE_UNITS).toSp() },
            color = color,
            textAlign = TextAlign.Start,
        )
    val fit =
        largeText(
            listOf(text),
            atDefault,
            (u * BannerConst.TEXT_UNITS).value,
            maxWidth = u * (BannerConst.LARGE_MAX_UNITS - BannerConst.BANNER_CHROME_UNITS),
            maxHeight = u * BannerConst.LARGE_TEXT_H_UNITS,
            lineDp = (u * BannerConst.LINE_UNITS).value,
        )
    val style =
        if (fit.enlarged) atDefault.copy(fontSize = fit.fontSize, lineHeight = fit.lineHeight) else atDefault
    val measurer = rememberTextMeasurer()
    val textMaxPx =
        with(density) { (u * (maxUnits - BannerConst.BANNER_CHROME_UNITS)).roundToPx() }
    val width = remember(text, style, textMaxPx) { balancedWidth(measurer, text, style, textMaxPx) }
    // A wrapped line keeps the pill at full width, with the balanced text at the left (as `left: 50%` does).
    // Enlarged, the pill may be much wider than the prototype's, so it is only as wide as its words.
    val box = if (!large && width < textMaxPx) textMaxPx else width
    Box(Modifier.width(with(density) { box.toDp() })) {
        Text(text, Modifier.width(with(density) { width.toDp() }).hiddenFromReaders(), style = style)
    }
}

/** The prototype's `.btext{text-wrap:balance}`: the narrowest width that keeps the line count of the full width. */
private fun balancedWidth(
    measurer: TextMeasurer,
    text: String,
    style: TextStyle,
    maxPx: Int,
): Int {
    fun lines(w: Int) =
        measurer.measure(text, style, constraints = Constraints(maxWidth = w), softWrap = true).lineCount
    val full = measurer.measure(text, style, constraints = Constraints(maxWidth = maxPx))
    if (full.lineCount == 1) return ceil(full.size.width.toFloat()).toInt() + 1
    val want = full.lineCount
    var lo = 0
    var hi = maxPx
    while (hi - lo > 1) {
        val mid = (lo + hi) / 2
        if (lines(mid) <= want) hi = mid else lo = mid
    }
    return hi + 1
}

private class BannerColors(
    val fill: Color,
    val icon: Color,
    val text: Color,
)

private fun bannerColors(
    mode: BannerMode,
    bedtime: Boolean,
): BannerColors =
    when {
        bedtime && mode == BannerMode.AFTER -> BannerColors(Color(0xFF4A3F7E), Color(0xFF5B4E9A), Color(0xFFFFF3D2))
        bedtime -> BannerColors(Color(0xFF3A3468), Color(0xFF5B4E9A), Color(0xFFFFF3D2))
        mode == BannerMode.AFTER -> BannerColors(Color(0xFFFFF1B8), Color(0xFFFFD54A), BannerInk)
        else -> BannerColors(Color.White, Color(0xFFFFE7C2), BannerInk)
    }

/** `0 6px 0 rgba(0,0,0,.08), 0 12px 30px rgba(0,0,0,.18)`: a hard edge plus a few stacked layers for the soft one. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBannerShadow(
    unit: Float,
    bedtime: Boolean,
) {
    val r = size.height / 2
    drawRoundRect(
        Color.Black.copy(alpha = .08f),
        Offset(0f, 6f * unit),
        size,
        CornerRadius(r),
    )
    for (i in 0 until 6) {
        val grow = (i * 3f) * unit
        drawRoundRect(
            Color.Black.copy(alpha = if (bedtime) .04f else .026f),
            Offset(-grow, 12f * unit - grow),
            Size(size.width + 2 * grow, size.height + 2 * grow),
            CornerRadius(r + grow),
        )
    }
}

/** player.js `SPARK` on the `after` banner. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStar(side: Float) {
    val k = side / 26f
    val c = side / 2
    val path =
        Path().apply {
            moveTo(c, c - 13f * k)
            lineTo(c + 3f * k, c - 3f * k)
            lineTo(c + 13f * k, c)
            lineTo(c + 3f * k, c + 3f * k)
            lineTo(c, c + 13f * k)
            lineTo(c - 3f * k, c + 3f * k)
            lineTo(c - 13f * k, c)
            lineTo(c - 3f * k, c - 3f * k)
            close()
        }
    drawPath(path, Color(0xFFFFE45C))
    drawPath(
        path,
        Color.White,
        style =
            androidx.compose.ui.graphics.drawscope
                .Stroke(1.5f * k),
    )
}
