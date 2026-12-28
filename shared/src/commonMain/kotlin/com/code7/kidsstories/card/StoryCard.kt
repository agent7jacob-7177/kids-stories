@file:Suppress("MagicNumber", "LongMethod", "LongParameterList")

package com.code7.kidsstories.card

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import com.code7.kidsstories.narration.wordIndexAt
import com.code7.kidsstories.narration.wordRanges
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.stage.StageSizing
import com.code7.kidsstories.text.textScale
import kotlinx.coroutines.launch
import kotlin.math.pow

internal object CardMetrics {
    const val STAGE_W = 1180f

    /** The story text is never set smaller than this, however small the stage (task 1987). */
    const val MIN_TEXT_DP = 16f
    const val ANDIKA_ASCENT_EM = 2500f / 2048f
    const val ANDIKA_DESCENT_EM = 800f / 2048f
    const val TEXT_DP_UNITS = 33f
    const val LINE_EM = 1.36f

    /**
     * With enlarged text the card grows no higher than this many stage units above the stage's bottom edge (and
     * scrolls from there). Its top then is at 663 of 820, under every drawing a help moment needs touched: the lowest
     * ones end at 663 (friends) and 658 (the flower that is carried to Pip).
     */
    const val MAX_HEIGHT_UNITS = 143f

    /** Room round scrolled text for the word highlight, which reaches outside the line, in em of the text. */
    const val PILL_ROOM_EM = 0.14f
}

/** The card's colours: player.css `.look-paper #card` and `.bedtime #card`. */
internal class CardColors(
    val paper: Color,
    val edge: Color?,
    val text: Color,
    val highlight: Color,
    val speak: Color,
    val speakEdge: Color,
)

private val DayColors =
    CardColors(
        paper = Color(0xFFFFF5DF),
        edge = Color(0xFFE7D3AE),
        text = Color(0xFF2F2A28),
        highlight = Color(0xFFFFE08A),
        speak = Color(0xFFE6F2FF),
        speakEdge = Color(0xFFC6DDF5),
    )

private val BedtimeColors =
    CardColors(
        paper = Color(0xFF2E2A52),
        edge = null,
        text = Color(0xFFFFF3D2),
        highlight = Color(0xFF5B4E9A),
        speak = Color(0xFF463F78),
        speakEdge = Color(0xFF2B2650),
    )

private val NextOrange = Color(0xFFFF9F43)
private val NextEdge = Color(0xFFD9782A)
private val SpeakerBlue = Color(0xFF4D96FF)

// Andika's content area (hhea ascent 2500 and descent 800 of 2048): what an inline background covers in CSS.

/**
 * The prototype's `#card`: 1132 x min 128 stage units, 24 from the sides and 14 from the bottom of the 1180 x 820
 * stage, so put it in the stage's box and it sizes itself from the box's width. [highlightedWord] is the index of the
 * word being read (-1 for none) and shows as the prototype's yellow pill. [onWordTap] gets the index of any word
 * tapped, counted as in `text.split(Regex("\\s+"))` without blanks. Taps are never blocked by animation, and each one
 * bounces what was touched; the sound that goes with it is the caller's.
 */
@Composable
fun StoryCard(
    text: String,
    highlightedWord: Int,
    nextVisible: Boolean,
    bedtime: Boolean = false,
    onNext: () -> Unit,
    onSpeak: () -> Unit,
    onWordTap: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = if (bedtime) BedtimeColors else DayColors
    BoxWithConstraints(modifier.fillMaxSize()) {
        val unit = maxWidth.value / CardMetrics.STAGE_W
        val su = { v: Float -> (v * unit).dp }
        // Buttons are drawn 72 stage units wide but their touch slot is at least 96 dp (56 dp on a stage under about
        // 590 dp wide, so on a phone the card is no taller than on a tablet and does not cover the scene's bottom).
        // The extra size is taken out of the padding and gap beside the button, so the text keeps the prototype's
        // width. On a stage under about 1011 dp wide (a phone, split screen, a larger display size) the padding and
        // gap are used up: they stop at 0, and the text gives up the rest. A negative padding throws, which crashed
        // every story page (task 1387).
        val slot = max(su(72f), StageSizing.minTouchDp(unit).dp)
        val extra = slot - su(72f)
        val side = (su(20f) - extra / 2).coerceAtLeast(0.dp)
        val gap = (su(18f) - extra / 2).coerceAtLeast(0.dp)
        val vertical = (su(16f) - extra / 2).coerceAtLeast(0.dp)
        val textDp = maxOf(CardMetrics.TEXT_DP_UNITS * unit, CardMetrics.MIN_TEXT_DP)
        val large = LocalDensity.current.textScale(textDp) > 1f
        val maxCard = if (large) su(CardMetrics.MAX_HEIGHT_UNITS) else Dp.Unspecified
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = su(24f), end = su(24f), bottom = su(14f))
                .fillMaxWidth()
                .heightIn(min = su(128f), max = maxCard)
                .drawBehind { drawCardBackground(colors, unit) }
                .padding(start = side, end = side, top = vertical, bottom = vertical),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            CardButton(
                slot = slot,
                size = su(72f),
                visible = true,
                description = "Read this page again",
                face = colors.speak,
                edge = colors.speakEdge,
                edgeDrop = 5f * unit,
                onClick = onSpeak,
            ) { SpeakerIcon(su(38f)) }
            if (large) {
                LargeCardText(text, highlightedWord, colors, unit, textDp, onWordTap, Modifier.weight(1f))
            } else {
                CardText(text, highlightedWord, colors, unit, onWordTap, textDp, Modifier.weight(1f))
            }
            CardButton(
                slot = slot,
                size = su(72f),
                visible = nextVisible,
                description = "Next page",
                face = NextOrange,
                edge = NextEdge,
                edgeDrop = 6f * unit,
                nudge = true,
                tag = CardTags.NEXT_PAGE_SLOT,
                onClick = onNext,
            ) { ArrowIcon(su(40f)) }
        }
    }
}

/**
 * Paper card: `0 3px 0 #E7D3AE, 0 12px 26px rgba(80,50,20,.3)`, radius 14.
 * Bedtime: `0 8px 0 .25 black, 0 16px 34px .35`.
 */
private fun DrawScope.drawCardBackground(
    colors: CardColors,
    unit: Float,
) {
    val radius = 14f * unit
    val bedtime = colors.edge == null
    if (bedtime) {
        softShadow(Color(0x59000000), dy = 16f * unit, blur = 34f * unit, radius = radius)
        hardShadow(Color(0x40000000), dy = 8f * unit, radius = radius)
    } else {
        softShadow(Color(0x4D503214), dy = 12f * unit, blur = 26f * unit, radius = radius)
        hardShadow(colors.edge, dy = 3f * unit, radius = radius)
    }
    drawRoundRect(colors.paper, size = size, cornerRadius = CornerRadius(radius))
}

private fun DrawScope.hardShadow(
    color: Color,
    dy: Float,
    radius: Float,
) {
    drawRoundRect(color, topLeft = Offset(0f, dy), size = size, cornerRadius = CornerRadius(radius))
}

/**
 * A blurred shadow without a blur filter, so it looks the same on both platforms: nested layers from half the blur
 * radius inside the shape to half outside it, whose faint alphas add up to a smooth fall-off.
 */
private fun DrawScope.softShadow(
    color: Color,
    dy: Float,
    blur: Float,
    radius: Float,
    steps: Int = 12,
) {
    // Stacking `steps` layers of alpha a gives 1 - (1 - a)^steps, which must equal the shadow's alpha.
    val layerAlpha = 1f - (1f - color.alpha).pow(1f / steps)
    for (i in 1..steps) {
        val grow = blur * (i / steps.toFloat() - 0.5f)
        drawRoundRect(
            color.copy(alpha = layerAlpha),
            topLeft = Offset(-grow, dy - grow),
            size = Size(size.width + 2 * grow, size.height + 2 * grow),
            cornerRadius = CornerRadius((radius + grow).coerceAtLeast(0f)),
        )
    }
}

@Composable
internal fun CardText(
    text: String,
    highlightedWord: Int,
    colors: CardColors,
    unit: Float,
    onWordTap: (Int) -> Unit,
    textDp: Float,
    modifier: Modifier,
    lineHeight: TextUnit = TextUnit.Unspecified,
    onLayout: (TextLayoutResult) -> Unit = {},
) {
    val density = LocalDensity.current
    val fontSize = with(density) { textDp.dp.toSp() }
    val line =
        lineHeight.takeIf { it != TextUnit.Unspecified }
            ?: with(density) { (textDp * CardMetrics.LINE_EM).dp.toSp() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val ranges = remember(text) { wordRanges(text) }
    val bounce = remember { Animatable(0f) }
    var tapped by remember { mutableStateOf(-1) }
    val scope = rememberCoroutineScope()
    val animate = LocalAnimateScene.current
    val style =
        TextStyle(
            fontFamily = andikaFontFamily(),
            fontWeight = FontWeight.Normal,
            fontSize = fontSize,
            lineHeight = line,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            lineBreak = LineBreak.Paragraph,
            color = colors.text,
        )
    BasicText(
        text = text,
        style = style,
        onTextLayout = {
            layout = it
            onLayout(it)
        },
        modifier =
            modifier
                .drawBehind {
                    val result = layout ?: return@drawBehind
                    if (highlightedWord in ranges.indices) {
                        drawWordPill(result, ranges[highlightedWord], colors.highlight, fontSize.toPx(), unit, 1f)
                    }
                    if (tapped in ranges.indices && bounce.value > 0f) {
                        val pop = if (animate) 1f + 0.12f * bounce.value else 1f
                        val alpha = if (tapped == highlightedWord) 1f else 0.75f * bounce.value
                        drawWordPill(
                            result,
                            ranges[tapped],
                            colors.highlight.copy(alpha = alpha),
                            fontSize.toPx(),
                            unit,
                            pop,
                        )
                    }
                }.pointerInput(text) {
                    detectTapGestures { position ->
                        val result = layout ?: return@detectTapGestures
                        val index = wordIndexAt(text, result.getOffsetForPosition(position))
                        if (index >= 0) {
                            tapped = index
                            scope.launch {
                                bounce.snapTo(1f)
                                bounce.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
                            }
                            onWordTap(index)
                        }
                    }
                },
    )
}

/**
 * `#card .w.on{border-radius:9px; background; box-shadow:0 0 0 3px same}`: the word's inline box (Andika's ascent and
 * descent, which is taller than the line) grown by 3 on every side, with radius 9 + 3.
 */
private fun DrawScope.drawWordPill(
    layout: TextLayoutResult,
    range: IntRange,
    color: Color,
    fontPx: Float,
    unit: Float,
    popScale: Float,
) {
    val line = layout.getLineForOffset(range.first)
    val left = layout.getBoundingBox(range.first).left
    val right = layout.getBoundingBox(range.last).right
    val baseline = layout.getLineBaseline(line)
    val top = baseline - CardMetrics.ANDIKA_ASCENT_EM * fontPx
    val bottom = baseline + CardMetrics.ANDIKA_DESCENT_EM * fontPx
    val spread = 3f * unit
    val rect =
        Offset(left - spread, top - spread) to Size(right - left + 2 * spread, bottom - top + 2 * spread)
    withTransform({
        scale(
            popScale,
            popScale,
            pivot =
                Offset(
                    rect.first.x + rect.second.width / 2,
                    rect.first.y + rect.second.height / 2,
                ),
        )
    }) {
        drawRoundRect(color, rect.first, rect.second, CornerRadius(12f * unit))
    }
}

/** Test tags on the card. */
object CardTags {
    /** The next-page arrow's touch slot; present whether or not the arrow shows (layout tests). */
    const val NEXT_PAGE_SLOT = "next-page-slot"
}

/** A round 72-unit button in a touch [slot] of at least 96 dp. Does nothing, and is not hit, while not [visible]. */
@Composable
private fun CardButton(
    slot: Dp,
    size: Dp,
    visible: Boolean,
    description: String,
    face: Color,
    edge: Color,
    edgeDrop: Float,
    nudge: Boolean = false,
    tag: String? = null,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(1f) }
    val pop = remember { Animatable(if (visible) 1f else 0f) }
    val animate = LocalAnimateScene.current
    LaunchedEffect(visible, animate) {
        val target = if (visible) 1f else 0f
        if (animate) {
            // transition: transform .35s cubic-bezier(.3,1.6,.5,1)
            pop.animateTo(target, tween(350, easing = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)))
        } else {
            pop.snapTo(target)
        }
    }
    val nudgePhase = remember { Animatable(0f) }
    if (nudge) {
        LaunchedEffect(visible, animate) {
            nudgePhase.snapTo(0f)
            if (visible && animate) {
                // animation: nudge 1.5s ease-in-out .5s infinite: scale 1 -> 1.06 and 6 px right, and back.
                kotlinx.coroutines.delay(500)
                nudgePhase.animateTo(
                    0f,
                    infiniteRepeatable(
                        keyframes {
                            durationMillis = 1500
                            0f at 0
                            1f at 750 using FastOutSlowInEasing
                            0f at 1500 using FastOutSlowInEasing
                        },
                        RepeatMode.Restart,
                    ),
                )
            }
        }
    }
    val clickable =
        if (visible) {
            Modifier.pointerInput(onClick, animate) {
                detectTapGestures(
                    onPress = {
                        if (!animate) return@detectTapGestures
                        scope.launch { press.animateTo(0.88f, tween(70)) }
                        tryAwaitRelease()
                        scope.launch {
                            press.animateTo(
                                1f,
                                spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                            )
                        }
                    },
                    onTap = { onClick() },
                )
            }
        } else {
            Modifier
        }
    Box(
        Modifier
            .size(slot)
            .then(clickable)
            .then(
                if (visible) {
                    Modifier.semantics {
                        contentDescription = description
                        role = Role.Button
                        onClick(label = description) {
                            onClick()
                            true
                        }
                        if (tag != null) testTag = tag
                    }
                } else {
                    // Hidden: nothing for TalkBack to announce or press. Only the optional test tag stays, so layout
                    // tests can still check where the slot sits (a node with just a tag is not focusable).
                    Modifier.clearAndSetSemantics { if (tag != null) testTag = tag }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    val p = nudgePhase.value
                    val s = pop.value * press.value * (1f + 0.06f * p)
                    scaleX = s
                    scaleY = s
                    translationX = 6f * (this.size.width / 72f) * p * pop.value
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = this.size.minDimension / 2
                drawCircle(edge, r, center = Offset(this.size.width / 2, this.size.height / 2 + edgeDrop))
                drawCircle(face, r)
            }
            icon()
        }
    }
}

/** The prototype's speaker: viewBox 40, drawn at 38. */
@Composable
private fun SpeakerIcon(size: Dp) {
    Canvas(Modifier.size(size)) {
        val k = this.size.width / 40f
        val body =
            Path().apply {
                moveTo(6f * k, 15f * k)
                lineTo(13f * k, 15f * k)
                lineTo(22f * k, 7f * k)
                lineTo(22f * k, 33f * k)
                lineTo(13f * k, 25f * k)
                lineTo(6f * k, 25f * k)
                close()
            }
        drawPath(body, SpeakerBlue)
        val waves =
            Path().apply {
                moveTo(27f * k, 13f * k)
                quadraticTo(32f * k, 20f * k, 27f * k, 27f * k)
                moveTo(31f * k, 9f * k)
                quadraticTo(39f * k, 20f * k, 31f * k, 31f * k)
            }
        drawPath(waves, SpeakerBlue, style = Stroke(3.5f * k, cap = StrokeCap.Round))
    }
}

/** The prototype's next arrow: viewBox 40, drawn at 40, white stroke 6 with round caps and joins. */
@Composable
private fun ArrowIcon(size: Dp) {
    Canvas(Modifier.size(size)) {
        val k = this.size.width / 40f
        val arrow =
            Path().apply {
                moveTo(8f * k, 20f * k)
                lineTo(30f * k, 20f * k)
                moveTo(20f * k, 9f * k)
                lineTo(31f * k, 20f * k)
                lineTo(20f * k, 31f * k)
            }
        drawPath(arrow, Color.White, style = Stroke(6f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
