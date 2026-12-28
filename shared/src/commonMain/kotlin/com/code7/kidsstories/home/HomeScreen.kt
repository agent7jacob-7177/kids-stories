@file:Suppress("MagicNumber", "TooManyFunctions")

package com.code7.kidsstories.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.help.drawSparkle
import com.code7.kidsstories.settings.GrownUpGate
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.StageSizing
import com.code7.kidsstories.text.LargeText
import com.code7.kidsstories.text.hiddenFromReaders
import com.code7.kidsstories.text.largeText
import com.code7.kidsstories.text.textScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * `box-shadow: 0 [dy] [blur] rgba(0,0,0,.18)` as a few stacked rounded rectangles, each a little larger and fainter.
 * (The platform shadow is too faint at these sizes, and this looks the same on Android and iOS.)
 */
private fun Modifier.softShadow(
    u: Units,
    dy: Float,
    blur: Float,
    radius: Float,
): Modifier =
    drawBehind {
        val steps = HomeConst.SHADOW_STEPS
        for (i in steps downTo 1) {
            val grow = u.px(blur / 2f) * i / steps
            drawRoundRect(
                Color.Black.copy(alpha = HomeConst.SHADOW_ALPHA / steps),
                Offset(-grow, u.px(dy) - grow),
                Size(size.width + 2 * grow, size.height + 2 * grow),
                CornerRadius(u.px(radius) + grow),
            )
        }
    }

/** Sizes and positions of the prototype's `#home` (player.css:159-181), all in stage units of the 1180 x 820 stage. */
private object HomeConst {
    const val TITLE = "Giggle Hollow"
    const val TITLE_TOP = 44f
    const val TITLE_SIZE = 76f
    const val GIFT_X = 460f
    const val GIFT_Y = 177f
    const val GIFT_W = 260f
    const val GIFT_H = 250f
    const val GIFT_LABEL_Y = 435f
    const val OPEN_DELAY_MS = 900L
    const val GIFT_SEED = 1337
    const val SHADOW_STEPS = 5
    const val SHADOW_ALPHA = 0.2f
    const val SPARKS = 14
    const val SPARK_MS = 1300
    const val SPARK_CX = 590f
    const val SPARK_CY = 250f
    const val FRIENDS_X = 125f
    const val FRIENDS_Y = 207f
    const val TOMORROW_X = 880f
    const val TOMORROW_Y = 184f
    const val SHELF_BOTTOM = 746f
    const val BOOK_W = 170f
    const val BOOK_H = 220f
    const val BOOK_GAP = 34f
    const val SHELF_PAD = 88f
    const val FITS = 5
    const val ARROW = 100f
    const val PLANK_SIDE = 330f
    const val PLANK_H = 30f

    // With the system's text enlarged the labels and books get more room (stage units), see largeText.
    const val TITLE_W = 980f
    const val TITLE_H = 133f
    const val FRIENDS_LABEL_W = 260f
    const val FRIENDS_LABEL_H = 154f
    const val TOMORROW_LABEL_W = 300f
    const val TOMORROW_LABEL_H = 154f
    const val PILL_TEXT_W = 420f
    const val PILL_TEXT_H = 80f
    const val LARGE_SHELF_BOTTOM = 790f
    const val LARGE_BOOK_W = 280f
    const val LARGE_BOOK_H = 260f
    const val BOOK_PAD_START = 18f
    const val BOOK_PAD_END = 10f
    const val TAG_H = 100f
    const val TITLE_ON_BOOK_H = 110f
    val Ink = Color(0xFF3B2F2F)
    val Orange = Color(0xFFE8590C)
}

/** Scales stage units to the screen: [scale] dp per unit. */
private class Units(
    val k: Float,
    private val density: Density,
) {
    fun dp(v: Float): Dp = (v * k).dp

    /**
     * Text size for [v] stage units, but not under 12 dp: on a phone's small stage (k about 0.44) the smallest label
     * ("Animal Friends", 22 units) would be under 10 dp (task 1987). A tablet (k 0.7 and up) never reaches the floor.
     */
    fun sp(v: Float): TextUnit = with(density) { size(v).dp.toSp() }

    /** [sp] in dp: what [largeText] starts from. */
    fun size(v: Float): Float = maxOf(v * k, StageSizing.MIN_TEXT_DP)

    /** True when the system asks for larger text than the default; the layout then makes more room for it. */
    val large: Boolean = density.textScale(StageSizing.MIN_TEXT_DP) > 1f

    /** A line height for [v] stage units, with the floor that goes with [sp]'s. */
    fun spLine(v: Float): TextUnit = with(density) { line(v).dp.toSp() }

    fun line(v: Float): Float = maxOf(v * k, StageSizing.MIN_LINE_DP)

    /** Stage units to pixels, for drawing code. */
    fun px(v: Float): Float = v * k * density.density
}

/**
 * The home screen (prototype `#home`): the title, today's story as a gift to open, the Animal Friends book, the
 * silhouette of tomorrow's friend, and the shelf of [shelf] earlier stories (newest first; a row that scrolls sideways
 * with arrows and, from the sixth book, a moon button to the newest bedtime story). Tapping the gift opens the lid with
 * sparkles and then calls [onOpenStory] for [today]; tapping a book reads that story again. The small lock in the
 * corner is the way to the grown-ups' [onSettings].
 *
 * [animate] false freezes the title, the gift's wiggle and the lid so goldens do not depend on the clock.
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun HomeScreen(
    kit: Kit,
    today: Story,
    shelf: List<Story>,
    childName: String,
    sounds: Sounds,
    onOpenStory: (id: String) -> Unit,
    onFriendsBook: () -> Unit,
    onSettings: () -> Unit,
    animate: Boolean = true,
    tomorrow: String = tomorrowFriend(today),
) {
    val fredoka = fredokaFontFamily()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = minOf(maxWidth.value / ArtGeometry.STAGE_W, maxHeight.value / ArtGeometry.STAGE_H)
        val units = Units(scale, LocalDensity.current)
        val offsetY = (maxHeight.value - ArtGeometry.STAGE_H * scale) / 2
        val side = (maxWidth.value / scale - ArtGeometry.STAGE_W) / 2
        Backdrop(scale, offsetY)
        Box(
            Modifier
                .align(Alignment.Center)
                .size(units.dp(ArtGeometry.STAGE_W.toFloat()), units.dp(ArtGeometry.STAGE_H.toFloat())),
        ) {
            with(units) {
                Clouds()
                Title(fredoka, animate)
                FriendsButton(fredoka, sounds, onFriendsBook)
                Tomorrow(fredoka, tomorrow)
                Gift(fredoka, today, sounds, animate, onOpenStory)
                Shelf(fredoka, kit, shelf, childName, sounds, onOpenStory, side, animate)
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(12.dp)) { GrownUpGate(onSettings, sounds) }
    }
}

/** The sky and the two hills, across the whole screen; y follows the stage, x stretches to the screen's width. */
@Composable
private fun Backdrop(
    scale: Float,
    offsetYDp: Float,
) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(0f to Color(0xFF9ED8FF), 0.7f to Color(0xFFE9F7FF), 1f to Color(0xFFE9F7FF)))
        val top = offsetYDp * density
        val sx = size.width / ArtGeometry.STAGE_W
        val sy = scale * density
        withTransform({
            translate(0f, top)
            scale(sx, sy, Offset.Zero)
        }) {
            drawPath(hillPath(560f, 500f, 520f, 548f, 578f, 500f, 520f), Color(0xFFA9DB8E))
            drawPath(hillPath(640f, 600f, 620f, 640f, 660f, 610f, 630f), Color(0xFF8BD06F))
        }
    }
}

/**
 * One prototype hill (index.html `buildHome`): from the left edge at [y0], a curve through ([yMid] at the middle) to
 * the right edge at [yEnd], then down far below the stage's bottom. [a1] and [a2] are the first curve's control
 * heights, [b1] and [b2] the second's.
 */
@Suppress("LongParameterList")
private fun hillPath(
    y0: Float,
    a1: Float,
    a2: Float,
    yMid: Float,
    b1: Float,
    b2: Float,
    yEnd: Float,
): Path {
    val w = ArtGeometry.STAGE_W.toFloat()
    val first = y0 == 560f
    return Path().apply {
        moveTo(0f, y0)
        cubicTo(if (first) 200f else 220f, a1, if (first) 380f else 420f, a2, if (first) 560f else 620f, yMid)
        cubicTo(if (first) 760f else 820f, b1, if (first) 940f else 1000f, b2, w, yEnd)
        lineTo(w, 4000f)
        lineTo(0f, 4000f)
        close()
    }
}

@Composable
private fun Units.Clouds() {
    Cloud(150f, 130f, 0.8f)
    Cloud(980f, 120f, 0.7f)
    Cloud(400f, 210f, 0.45f)
}

/** Art.cloud is 160 x 100 with the prototype's cloud origin at (80, 60). */
@Composable
private fun Units.Cloud(
    x: Float,
    y: Float,
    s: Float,
) {
    Image(
        painterResource(Art.cloud),
        null,
        Modifier.offset(dp(x - 80f * s), dp(y - 60f * s)).size(dp(160f * s), dp(100f * s)),
    )
}

@Composable
private fun Units.Title(
    font: FontFamily,
    animate: Boolean,
) {
    val fit =
        largeText(
            listOf(HomeConst.TITLE),
            TextStyle(fontFamily = font, fontWeight = FontWeight.Bold),
            size(HomeConst.TITLE_SIZE),
            maxWidth = dp(HomeConst.TITLE_W),
            maxHeight = dp(HomeConst.TITLE_H),
        )
    Row(
        Modifier
            .fillMaxWidth()
            .offset(y = dp(HomeConst.TITLE_TOP))
            .clearAndSetSemantics {
                contentDescription = HomeConst.TITLE
                heading()
            },
        horizontalArrangement = Arrangement.Center,
    ) {
        val transition = if (animate) rememberInfiniteTransition(label = "title") else null
        HomeConst.TITLE.forEachIndexed { i, c ->
            // player.css `letter`: up 8 and tilt -3 degrees at the middle of a 3 s loop, each letter 0.15 s behind.
            val p =
                transition
                    ?.animateFloat(
                        0f,
                        1f,
                        infiniteRepeatable(
                            tween(1500),
                            RepeatMode.Reverse,
                            StartOffset(i * 150, StartOffsetType.FastForward),
                        ),
                        label = "letter$i",
                    )?.value ?: 0f
            Box(
                Modifier.graphicsLayer {
                    translationY = px(-8f) * p
                    rotationZ = -3f * p
                },
            ) {
                val base =
                    TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, fontSize = sp(HomeConst.TITLE_SIZE))
                        .enlargedBy(fit)
                val outline = Stroke(width = px(9f), join = StrokeJoin.Round)
                val orange = Color(0xFFE8590C)
                val drop = Shadow(Color(0x2E000000), Offset(0f, px(12f)), px(18f))
                Text(
                    c.toString(),
                    style = base.copy(color = orange, drawStyle = outline, shadow = drop),
                    modifier = Modifier.offset(y = dp(5f)),
                )
                Text(c.toString(), style = base.copy(color = orange, drawStyle = outline))
                Text(c.toString(), style = base.copy(color = Color.White))
            }
        }
    }
}

@Composable
private fun Units.FriendsButton(
    font: FontFamily,
    sounds: Sounds,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .offset(dp(HomeConst.FRIENDS_X), dp(HomeConst.FRIENDS_Y))
            .width(dp(170f))
            .testTag("friends-button")
            .bounceTap(sounds, "Animal Friends", onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(dp(170f), dp(150f))) {
            Canvas(Modifier.fillMaxSize()) {
                scale(size.width / 170f, Offset.Zero) {
                    val page =
                        Path().apply {
                            moveTo(10f, 30f)
                            quadraticTo(85f, 10f, 85f, 30f)
                            quadraticTo(85f, 10f, 160f, 30f)
                            lineTo(160f, 135f)
                            quadraticTo(85f, 115f, 85f, 135f)
                            quadraticTo(85f, 115f, 10f, 135f)
                            close()
                        }
                    drawPath(page, Color(0xFFFFD54A), style = Fill)
                    drawPath(page, Color(0xFFE8A317), style = Stroke(5f, join = StrokeJoin.Miter))
                    drawLine(Color(0xFFE8A317), Offset(85f, 30f), Offset(85f, 135f), 4f)
                }
            }
            MiniFriend("bo", 48f, 120f, 0.34f)
            MiniFriend("luna", 122f, 120f, 0.32f)
        }
        val fit =
            largeText(
                listOf("Animal Friends"),
                TextStyle(fontFamily = font, fontWeight = FontWeight.Bold),
                size(22f),
                maxWidth = dp(HomeConst.FRIENDS_LABEL_W),
                maxHeight = dp(HomeConst.FRIENDS_LABEL_H),
            )
        Text(
            "Animal Friends",
            Modifier
                .padding(top = dp(9f))
                .then(if (fit.enlarged) Modifier.requiredWidth(dp(HomeConst.FRIENDS_LABEL_W)) else Modifier)
                .hiddenFromReaders(),
            fontFamily = font,
            fontWeight = FontWeight.Bold,
            fontSize = if (fit.enlarged) fit.fontSize else sp(22f),
            lineHeight = if (fit.enlarged) fit.lineHeight else TextUnit.Unspecified,
            textAlign = if (fit.enlarged) TextAlign.Center else null,
            color = HomeConst.Ink,
        )
    }
}

/** This style at [fit]'s size; as it is while the system asks for no larger text. */
@Composable
private fun TextStyle.enlargedBy(fit: LargeText): TextStyle =
    if (fit.enlarged) {
        LocalTextStyle.current.merge(this).copy(fontSize = fit.fontSize, lineHeight = fit.lineHeight)
    } else {
        this
    }

/** A friend drawn with its feet at ([x], [y]) inside the 170 x 150 book, at [s] times the drawing's own size. */
@Composable
private fun Units.MiniFriend(
    id: String,
    x: Float,
    y: Float,
    s: Float,
) {
    val box = ArtGeometry.FRIEND_VIEW_BOX
    Image(
        painterResource(Art.friend(id, Pose.HAPPY)),
        null,
        Modifier.offset(dp(x + box[0] * s), dp(y + box[1] * s)).size(dp(box[2] * s), dp(box[3] * s)),
    )
}

/** Tomorrow's friend as a dark shape with a question mark. Not a button. */
@Composable
private fun Units.Tomorrow(
    font: FontFamily,
    friend: String,
) {
    Box(
        Modifier
            .offset(
                dp(HomeConst.TOMORROW_X),
                dp(HomeConst.TOMORROW_Y),
            ).size(dp(170f), dp(176f))
            .testTag("tomorrow"),
    ) {
        Image(
            painterResource(Art.friend(friend, Pose.HAPPY)),
            null,
            Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(Color.Black.copy(alpha = 0.55f), BlendMode.SrcIn),
        )
        Text(
            "?",
            Modifier.align(Alignment.TopCenter).offset(y = dp(176f * 0.64f - 38f)).hiddenFromReaders(),
            style =
                TextStyle(
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = sp(64f),
                    color = Color.White,
                    shadow = Shadow(Color(0x40000000), Offset(0f, px(3f)), 0f),
                ),
        )
    }
    val words = "Who's coming\ntomorrow?"
    val fit =
        largeText(
            listOf(words),
            TextStyle(fontFamily = font, fontWeight = FontWeight.Bold),
            size(22f),
            maxWidth = dp(HomeConst.TOMORROW_LABEL_W),
            maxHeight = dp(HomeConst.TOMORROW_LABEL_H),
            lineDp = line(26f),
        )
    val width = if (fit.enlarged) HomeConst.TOMORROW_LABEL_W else 220f
    Text(
        words,
        Modifier
            .offset(dp(HomeConst.TOMORROW_X + 85f - width / 2), dp(HomeConst.TOMORROW_Y + 182f))
            .width(dp(width)),
        fontFamily = font,
        fontWeight = FontWeight.Bold,
        fontSize = if (fit.enlarged) fit.fontSize else sp(22f),
        color = HomeConst.Ink,
        textAlign = TextAlign.Center,
        lineHeight = if (fit.enlarged) fit.lineHeight else spLine(26f),
    )
}

private class Spark(
    val x: Float,
    val y: Float,
    val dx: Float,
)

@Suppress("LongMethod")
@Composable
private fun Units.Gift(
    font: FontFamily,
    today: Story,
    sounds: Sounds,
    animate: Boolean,
    onOpenStory: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val lid by animateFloatAsState(
        if (open) 1f else 0f,
        if (animate) tween(500, easing = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)) else tween(0),
    )
    val sparkle = remember { Animatable(0f) }
    val sparks =
        remember {
            val r = Random(HomeConst.GIFT_SEED)
            List(HomeConst.SPARKS) {
                Spark(
                    HomeConst.SPARK_CX + (r.nextFloat() - 0.5f) * 240f,
                    HomeConst.SPARK_CY + (r.nextFloat() - 0.5f) * 120f,
                    (r.nextFloat() - 0.5f) * 120f,
                )
            }
        }
    val coroutines = rememberCoroutineScope()
    val opener = rememberUpdatedState(onOpenStory)
    val wiggle = if (animate) rememberInfiniteTransition(label = "wiggle") else null
    val tilt =
        wiggle
            ?.animateFloat(
                0f,
                0f,
                infiniteRepeatable(
                    keyframes {
                        durationMillis = 2600
                        0f at 0
                        0f at 1820
                        -5f at 1976
                        5f at 2132
                        -3f at 2288
                        2f at 2444
                        0f at 2600
                    },
                ),
                label = "tilt",
            )?.value ?: 0f
    Column(
        Modifier
            .offset(dp(HomeConst.GIFT_X), dp(HomeConst.GIFT_Y))
            .width(dp(HomeConst.GIFT_W))
            .testTag("gift")
            .bounceTap(sounds, "Today's story", sound = null) {
                // A second tap while the lid is opening only bounces and pops; it never blocks and never opens twice.
                if (open) {
                    sounds.play(Sfx.POP)
                } else {
                    open = true
                    sounds.play(Sfx.YAY)
                    if (animate) {
                        coroutines.launch {
                            sparkle.snapTo(0f)
                            sparkle.animateTo(1f, tween(HomeConst.SPARK_MS, easing = LinearOutSlowInEasing))
                        }
                    }
                    coroutines.launch {
                        delay(HomeConst.OPEN_DELAY_MS)
                        opener.value(today.id)
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            Modifier
                .size(dp(HomeConst.GIFT_W), dp(HomeConst.GIFT_H))
                .graphicsLayer {
                    rotationZ = tilt
                    transformOrigin = TransformOrigin(0.5f, 0.9f)
                },
        ) { drawGift(lid) }
    }
    Label("Today's story", font, HomeConst.GIFT_LABEL_Y)
    if (sparkle.value > 0f) {
        sparks.forEach { s ->
            Canvas(
                Modifier
                    .offset(dp(s.x - 13f), dp(s.y - 13f))
                    .size(dp(26f))
                    .graphicsLayer {
                        val p = sparkle.value
                        alpha = if (p < 0.2f) p / 0.2f else 1f - (p - 0.2f) / 0.8f
                        translationX = px(s.dx) * p
                        translationY = px(-110f) * p
                        scaleX = 0.5f + 0.6f * p
                        scaleY = 0.5f + 0.6f * p
                    },
            ) { drawSparkle(size.width / 2) }
        }
    }
}

/** The orange pill under the gift. */
@Composable
private fun Units.Label(
    text: String,
    font: FontFamily,
    y: Float,
) {
    val fit =
        largeText(
            listOf(text),
            TextStyle(fontFamily = font, fontWeight = FontWeight.Bold),
            size(30f),
            maxWidth = dp(HomeConst.PILL_TEXT_W),
            maxHeight = dp(HomeConst.PILL_TEXT_H),
        )
    Box(Modifier.offset(dp(HomeConst.SPARK_CX - 130f), dp(y)).width(dp(260f)), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                // The pill may be wider than its 260 units when the text is drawn larger on a phone (task 1987).
                .wrapContentWidth(Alignment.CenterHorizontally, unbounded = true)
                .drawBehind {
                    val r = CornerRadius(size.height)
                    drawRoundRect(Color(0xFFD45A2A), Offset(0f, px(5f)), size, r)
                }.background(Color(0xFFFF7A45), RoundedCornerShape(50))
                .padding(horizontal = dp(22f), vertical = dp(6f)),
        ) {
            Text(
                text,
                Modifier.hiddenFromReaders(),
                style =
                    TextStyle(
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = sp(30f),
                        color = Color.White,
                        shadow = Shadow(Color(0x40000000), Offset(0f, px(3f)), 0f),
                    ).enlargedBy(fit),
            )
        }
    }
}

/** The prototype's gift (`buildHome`), drawn in its 260 x 250 view box (-130 -230); [lid] is 0 shut, 1 thrown open. */
private fun DrawScope.drawGift(lid: Float) {
    val body = Color(0xFFFF6B6B)
    val ribbon = Color(0xFFFFD54A)
    scale(size.width / HomeConst.GIFT_W, Offset.Zero) {
        translate(130f, 230f) {
            drawRoundRect(body, Offset(-90f, -120f), Size(180f, 130f), CornerRadius(14f))
            drawRect(ribbon, Offset(-18f, -120f), Size(36f, 130f))
            // CSS `translate(40px,-150px) rotate(25deg)` about the drawing's origin.
            translate(40f * lid, -150f * lid) {
                rotate(25f * lid, Offset.Zero) {
                    drawRoundRect(Color(0xFFFF8787), Offset(-104f, -150f), Size(208f, 40f), CornerRadius(12f))
                    drawRect(ribbon, Offset(-18f, -150f), Size(36f, 40f))
                    val bow =
                        Path().apply {
                            moveTo(0f, -150f)
                            cubicTo(-40f, -200f, -86f, -176f, -52f, -150f)
                            close()
                            moveTo(0f, -150f)
                            cubicTo(40f, -200f, 86f, -176f, 52f, -150f)
                            close()
                        }
                    drawPath(bow, ribbon)
                    drawCircle(Color(0xFFF4B400), 12f, Offset(0f, -152f))
                }
            }
        }
    }
}

@Composable
private fun Units.Shelf(
    font: FontFamily,
    kit: Kit,
    stories: List<Story>,
    childName: String,
    sounds: Sounds,
    onOpenStory: (String) -> Unit,
    side: Float,
    animate: Boolean,
) {
    // [side]: units between the stage and the screen's edge. The row and a long plank run to the real edge, so a book
    // that continues off screen is cut by the screen and not in mid-air.
    val books = stories.size * (bookWidth + HomeConst.BOOK_GAP) + HomeConst.BOOK_GAP
    val screenW = ArtGeometry.STAGE_W + 2 * side
    val plankW = books.coerceIn(ArtGeometry.STAGE_W - 2 * HomeConst.PLANK_SIDE, screenW)
    Box(
        Modifier
            .offset(dp((ArtGeometry.STAGE_W - plankW) / 2), dp(shelfBottom))
            .requiredSize(dp(plankW), dp(HomeConst.PLANK_H))
            .softShadow(this@Shelf, dy = 10f, blur = 20f, radius = 8f)
            .clip(RoundedCornerShape(dp(8f)))
            .background(Color(0xFFB9814B))
            .drawBehind { drawRect(Color(0xFF9A6838), Offset(0f, size.height - px(8f)), Size(size.width, px(8f))) },
    )
    val list = rememberLazyListState()
    val coroutines = rememberCoroutineScope()
    val bedtimeAt = stories.indexOfFirst { it.mode == StoryMode.BEDTIME }
    // Reduce motion: the arrows put the shelf at its new place at once. Dragging it with the finger stays.
    val show: suspend (Int) -> Unit = { if (animate) list.animateScrollToItem(it) else list.scrollToItem(it) }
    val canBack by remember { derivedStateOf { list.canScrollBackward } }
    val canForward by remember { derivedStateOf { list.canScrollForward } }
    val many = stories.size > HomeConst.FITS
    // How far an arrow moves: the books on one screen, fewer when they are wider.
    val page =
        if (large) (screenW / (bookWidth + HomeConst.BOOK_GAP)).toInt().coerceAtLeast(1) else HomeConst.FITS
    // Only the covers on screen are composed; a swipe or the arrows move along the row, newest first.
    LazyRow(
        Modifier
            .offset(dp(-side), dp(shelfBottom - bookHeight))
            .wrapContentWidth(Alignment.Start, unbounded = true)
            .requiredWidth(dp(screenW))
            .testTag("shelf"),
        state = list,
        contentPadding = PaddingValues(horizontal = dp(HomeConst.SHELF_PAD + side)),
        horizontalArrangement = Arrangement.spacedBy(dp(HomeConst.BOOK_GAP), Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        items(stories, key = { it.id }) { Book(it, font, kit, childName, sounds, onOpenStory) }
    }
    val arrowY = shelfBottom - bookHeight / 2 - HomeConst.ARROW / 2
    if (canBack) {
        ShelfButton("shelf-back", 8f - side, arrowY, sounds, "Earlier stories", ShelfIcon.LEFT) {
            coroutines.launch {
                show((list.firstVisibleItemIndex - page).coerceAtLeast(0))
            }
        }
    }
    if (canForward) {
        val x = ArtGeometry.STAGE_W + side - 8f - HomeConst.ARROW
        ShelfButton("shelf-forward", x, arrowY, sounds, "More stories", ShelfIcon.RIGHT) {
            coroutines.launch {
                show((list.firstVisibleItemIndex + page).coerceAtMost(stories.lastIndex))
            }
        }
    }
    if (many && bedtimeAt >= 0) {
        val moonY = shelfBottom - bookHeight - HomeConst.ARROW - 20f
        ShelfButton("shelf-bedtime", 8f - side, moonY, sounds, "Bedtime stories", ShelfIcon.MOON) {
            coroutines.launch { show(bedtimeAt) }
        }
    }
}

// Books grow with the system's text: wider (the shelf scrolls) and taller (the plank moves down).
private val Units.bookWidth: Float get() = if (large) HomeConst.LARGE_BOOK_W else HomeConst.BOOK_W
private val Units.bookHeight: Float get() = if (large) HomeConst.LARGE_BOOK_H else HomeConst.BOOK_H
private val Units.shelfBottom: Float get() = if (large) HomeConst.LARGE_SHELF_BOTTOM else HomeConst.SHELF_BOTTOM

private enum class ShelfIcon { LEFT, RIGHT, MOON }

/** A round button of [HomeConst.ARROW] units (about 96 dp on the tablet) with a picture and no words. */
@Composable
private fun Units.ShelfButton(
    tag: String,
    x: Float,
    y: Float,
    sounds: Sounds,
    label: String,
    icon: ShelfIcon,
    onClick: () -> Unit,
) {
    val moon = icon == ShelfIcon.MOON
    Box(
        Modifier
            .offset(dp(x), dp(y))
            .size(maxOf(dp(HomeConst.ARROW), StageSizing.minTouchDp(k).dp))
            .testTag(tag)
            .bounceTap(sounds, label, onClick = onClick)
            .drawBehind {
                drawCircle(if (moon) Color(0xFF6A5ACD) else Color(0xFFFF7A45))
                drawCircle(Color.White, size.minDimension / 2, style = Stroke(px(5f)))
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize(0.5f)) {
            val w = size.width
            val h = size.height
            when (icon) {
                ShelfIcon.LEFT, ShelfIcon.RIGHT -> {
                    val d = if (icon == ShelfIcon.RIGHT) 1f else -1f
                    val path =
                        Path().apply {
                            moveTo(w / 2 - d * w * 0.25f, h * 0.1f)
                            lineTo(w / 2 + d * w * 0.3f, h / 2)
                            lineTo(w / 2 - d * w * 0.25f, h * 0.9f)
                        }
                    val pen = Stroke(w * 0.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawPath(path, Color.White, style = pen)
                }

                ShelfIcon.MOON -> {
                    val moonPath =
                        Path().apply {
                            addOval(
                                androidx.compose.ui.geometry
                                    .Rect(0f, 0f, w, h),
                            )
                        }
                    val bite =
                        Path().apply {
                            addOval(
                                androidx.compose.ui.geometry
                                    .Rect(w * 0.3f, -h * 0.1f, w * 1.15f, h * 0.8f),
                            )
                        }
                    val crescent = Path()
                    crescent.op(moonPath, bite, androidx.compose.ui.graphics.PathOperation.Difference)
                    drawPath(crescent, Color(0xFFFFE9A0))
                }
            }
        }
    }
}

@Suppress("LongParameterList", "LongMethod")
@Composable
private fun Units.Book(
    story: Story,
    font: FontFamily,
    kit: Kit,
    childName: String,
    sounds: Sounds,
    onOpenStory: (String) -> Unit,
) {
    val family = story.pack == "family"
    val bedtime = story.mode == StoryMode.BEDTIME
    val color =
        when {
            family -> Color(0xFF2A9D8F)
            bedtime -> Color(0xFF6A5ACD)
            else -> Color(0xFF4D96FF)
        }
    val shape = RoundedCornerShape(dp(10f), dp(18f), dp(18f), dp(10f))
    val title = story.title.replace(kit.childPlaceholder, childName)
    val titleWidth = bookWidth - HomeConst.BOOK_PAD_START - HomeConst.BOOK_PAD_END
    val titleFit =
        largeText(
            listOf(title),
            TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            size(21f),
            maxWidth = dp(titleWidth),
            maxHeight = dp(HomeConst.TITLE_ON_BOOK_H),
            lineDp = line(23f),
        )
    val tag = bookTag(story)
    val tagFit =
        largeText(
            listOfNotNull(tag),
            TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold),
            size(15f),
            maxWidth = dp(titleWidth - 24f),
            maxHeight = dp(HomeConst.TAG_H),
        )
    val bookDescription = if (tag != null) "$title, $tag" else title
    Box(
        Modifier
            .size(dp(bookWidth), dp(bookHeight))
            .testTag("book-${story.id}")
            .bounceTap(sounds, bookDescription) { onOpenStory(story.id) },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .softShadow(this@Book, dy = 8f, blur = 14f, radius = 14f)
                .clip(shape)
                .background(color)
                .drawBehind { drawRect(Color(0x1F000000), Offset.Zero, Size(px(10f), size.height)) }
                .padding(
                    start = dp(HomeConst.BOOK_PAD_START),
                    top = dp(10f),
                    end = dp(HomeConst.BOOK_PAD_END),
                    bottom = dp(14f),
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Enlarged, the tag is a line of its own on the book and the picture takes what the words leave.
            if (large && tag != null) BookTag(tag, family, font, tagFit, Modifier)
            Image(
                painterResource(Art.portrait(story.cast.first())),
                null,
                if (large) Modifier.weight(1f).fillMaxHeight() else Modifier.size(dp(130f)),
                contentScale = ContentScale.Fit,
            )
            Text(
                title,
                modifier = Modifier.hiddenFromReaders(),
                style =
                    TextStyle(
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (titleFit.enlarged) titleFit.fontSize else sp(21f),
                        lineHeight = if (titleFit.enlarged) titleFit.lineHeight else spLine(23f),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        shadow = Shadow(Color(0x33000000), Offset(0f, px(2f)), 0f),
                    ),
            )
        }
        if (!large && tag != null) {
            BookTag(tag, family, font, tagFit, Modifier.align(Alignment.TopEnd).offset(dp(10f), dp(-14f)).rotate(6f))
        }
    }
}

/** What the tag on [story]'s book says, or null without one. */
private fun bookTag(story: Story): String? =
    when {
        story.pack == "family" -> "Family"
        story.mode == StoryMode.BEDTIME -> "Bedtime"
        else -> null
    }

/** The "Family" or "Bedtime" tag of a book. */
@Composable
private fun Units.BookTag(
    text: String,
    family: Boolean,
    font: FontFamily,
    fit: LargeText,
    modifier: Modifier,
) {
    Text(
        text,
        modifier
            .background(if (family) Color(0xFFE63946) else Color(0xFFFFB703), RoundedCornerShape(50))
            .padding(horizontal = dp(12f), vertical = dp(3f))
            .hiddenFromReaders(),
        fontFamily = font,
        fontWeight = FontWeight.SemiBold,
        fontSize = if (fit.enlarged) fit.fontSize else sp(15f),
        lineHeight = if (fit.enlarged) fit.lineHeight else TextUnit.Unspecified,
        color = if (family) Color.White else HomeConst.Ink,
    )
}
