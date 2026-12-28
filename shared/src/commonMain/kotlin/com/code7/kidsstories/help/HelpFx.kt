@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import com.code7.kidsstories.text.hiddenFromReaders
import com.code7.kidsstories.text.largeText
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** One keyframe of a friend's move: shift in stage units, scale, rotation in degrees, at [at] (0..1) of the move. */
private class Key(
    val dx: Float,
    val dy: Float,
    val sx: Float,
    val sy: Float,
    val rot: Float,
    val at: Float,
)

/**
 * player.js `MOVES` and `animMove`. Moves that need friend parts (flap, headspin, howl, wag) are whole-friend
 * stand-ins.
 */
private val MOVES: Map<String, Pair<Long, List<Key>>> =
    mapOf(
        "hop" to
            (
                700L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, 0f, 1.1f, .88f, 0f, .15f),
                        Key(0f, -70f, .93f, 1.08f, 0f, .45f),
                        Key(0f, 0f, 1.08f, .92f, 0f, .8f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        "bighop" to
            (
                700L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, 0f, 1.15f, .85f, 0f, .15f),
                        Key(0f, -120f, .9f, 1.12f, 0f, .45f),
                        Key(0f, 0f, 1.12f, .88f, 0f, .8f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        "hop2" to
            (
                700L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, -55f, .95f, 1.06f, 0f, .22f),
                        Key(0f, 0f, 1.06f, .94f, 0f, .42f),
                        Key(0f, -45f, .95f, 1.06f, 0f, .66f),
                        Key(0f, 0f, 1.05f, .95f, 0f, .86f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        "jump" to
            (
                700L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, 0f, 1.1f, .9f, 0f, .15f),
                        Key(0f, -90f, .95f, 1.06f, 0f, .45f),
                        Key(0f, 0f, 1.06f, .94f, 0f, .8f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        "bob" to
            (
                700L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, -16f, 1f, 1f, 0f, .25f),
                        Key(0f, 0f, 1f, 1f, 0f, .5f),
                        Key(0f, -12f, 1f, 1f, 0f, .75f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        "wiggle" to
            (
                700L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, 0f, 1f, 1f, -9f, .2f),
                        Key(0f, 0f, 1f, 1f, 9f, .4f),
                        Key(0f, 0f, 1f, 1f, -7f, .6f),
                        Key(0f, 0f, 1f, 1f, 5f, .8f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        "waddle" to
            (
                700L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, 0f, 1f, 1f, -9f, .2f),
                        Key(0f, 0f, 1f, 1f, 9f, .4f),
                        Key(0f, 0f, 1f, 1f, -7f, .6f),
                        Key(0f, 0f, 1f, 1f, 5f, .8f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        // Whole-friend stand-ins for the moves that need friend parts (task 1335): the art is one drawing per pose,
        // so the wings, head and tail cannot move on their own.
        // `flap` (wings 3 x 230 ms, with a hop): the body hops while it widens and narrows like beating wings.
        "flap" to
            (
                700L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, -20f, 1.14f, .95f, 0f, .16f),
                        Key(0f, -42f, .9f, 1.05f, 0f, .32f),
                        Key(0f, -50f, 1.14f, .95f, 0f, .48f),
                        Key(0f, -30f, .9f, 1.05f, 0f, .64f),
                        Key(0f, 0f, 1.06f, .94f, 0f, .84f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        // `headspin` (head turns 360 degrees over 900 ms, and the wings flap): the whole friend turns about its
        // upright axis once, as a coin does, with a hop.
        "headspin" to
            (
                900L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, -30f, 0f, 1.05f, 0f, .25f),
                        Key(0f, -45f, -1f, 1.08f, 0f, .5f),
                        Key(0f, -30f, 0f, 1.05f, 0f, .75f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        // `howl` (head tips back 16 degrees for a second): the friend leans back and holds it.
        "howl" to
            (
                1100L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, -6f, 1f, 1.04f, -9f, .25f),
                        Key(0f, -6f, 1f, 1.04f, -9f, .8f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        // `wag` (tail swings 4 times, body rises 10): small quick sways with a little rise.
        "wag" to
            (
                500L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, -10f, 1f, 1f, 5f, .2f),
                        Key(0f, -5f, 1f, 1f, -5f, .4f),
                        Key(0f, -10f, 1f, 1f, 4f, .6f),
                        Key(0f, -3f, 1f, 1f, -3f, .8f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
        "roll" to
            (
                800L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, -40f, 1f, 1f, -180f, .5f),
                        Key(0f, 0f, 1f, 1f, -360f, 1f),
                    )
            ),
        // The touch bounce every tap gets (player.js `poke`).
        "squash" to
            (
                520L to
                    listOf(
                        Key(0f, 0f, 1f, 1f, 0f, 0f),
                        Key(0f, 0f, 1.15f, .88f, -6f, .33f),
                        Key(0f, 0f, .95f, 1.08f, 5f, .66f),
                        Key(0f, 0f, 1f, 1f, 0f, 1f),
                    )
            ),
    )

private fun sample(
    keys: List<Key>,
    t: Float,
): Key {
    val i = keys.indexOfLast { it.at <= t }.coerceIn(0, keys.size - 2)
    val a = keys[i]
    val b = keys[i + 1]
    val f = ((t - a.at) / (b.at - a.at)).coerceIn(0f, 1f)

    fun mix(
        x: Float,
        y: Float,
    ) = x + (y - x) * f
    return Key(mix(a.dx, b.dx), mix(a.dy, b.dy), mix(a.sx, b.sx), mix(a.sy, b.sy), mix(a.rot, b.rot), t)
}

private enum class FxKind { BUBBLE, SPARK, HEART, ZZ, RIPPLE }

private class FxItem(
    val id: Long,
    val kind: FxKind,
    val x: Float,
    val y: Float,
    val text: String = "",
    val big: Boolean = false,
    val dx: Float = 0f,
    val delayMs: Int = 0,
)

private class MoveReq(
    val id: Long,
    val friend: String,
    val name: String,
)

/**
 * The little drawings the help moments share (player.js `fx`): speech bubbles, sparkles, hearts, sleepy z's, the tap
 * ripple, and a friend's hop. Moments call the functions; [Draw] shows them on the stage. All positions are in stage
 * units. One instance serves a whole story screen, and the screen puts [friendModifier] on every friend.
 */
@Suppress("TooManyFunctions")
class HelpFx {
    private var nextId = 0L
    private val items = mutableStateListOf<FxItem>()
    private val moves = mutableStateListOf<MoveReq>()
    private val poses = mutableStateMapOf<String, Key>()
    private var unitPx = 1f

    /**
     * The friends' own life (task 1335), set by the story screen. The pose calls below do nothing without it, so a
     * bare [HelpFx] in a test works as before.
     */
    var life: com.code7.kidsstories.friends.FriendLife? = null

    /** A pose for [friend] for [ms] (player.js `setPose(el, pose, true)`), or for the rest of the page when null. */
    fun pose(
        friend: String,
        pose: com.code7.kidsstories.content.Pose,
        ms: Long? = null,
    ) {
        life?.pose(friend, pose, ms)
    }

    /** The happy closed-eyes face for [ms] (player.js `.bliss`). */
    fun bliss(
        friend: String,
        ms: Long,
    ) {
        life?.bliss(friend, ms)
    }

    /** The rub on [friend] is done: the happy face, and at bedtime the sleepy pose with z's after it. */
    fun rubbed(
        friend: String,
        bedtime: Boolean,
    ) {
        life?.rubbed(friend, bedtime)
    }

    /** The names of the moves playing now, for tests. */
    internal fun moveNames(): List<String> = moves.map { it.name }

    /** Forget everything drawn and moving, for tests (there is no [Draw] to finish them). */
    internal fun clearForTest() {
        items.clear()
        moves.clear()
    }

    /** What the names of the drawings on the stage now are, for tests: `HEART`, `ZZ`, ... and `bubble:<text>`. */
    internal fun shown(): List<String> =
        items.map {
            if (it.kind ==
                FxKind.BUBBLE
            ) {
                "BUBBLE:${it.text}"
            } else {
                it.kind.name
            }
        }

    private fun add(item: (Long) -> FxItem) {
        items += item(nextId++)
    }

    /** The point above [ref]: its centre, 30 units below its top (player.js `topOf`). */
    fun topOf(
        refs: SceneRefs,
        ref: TargetRef,
    ): Offset? = refs.bounds(ref)?.let { Offset(it.center.x, it.top + 30f) }

    fun centerOf(
        refs: SceneRefs,
        ref: TargetRef,
    ): Offset? = refs.bounds(ref)?.center

    fun bubble(
        at: Offset,
        text: String,
        big: Boolean,
    ) = add { FxItem(it, FxKind.BUBBLE, at.x, at.y, text, big) }

    fun sparkles(
        at: Offset,
        n: Int,
    ) {
        repeat(n) { i ->
            val a = i * 2.4f
            add { FxItem(it, FxKind.SPARK, at.x + cos(a) * 28f, at.y + sin(a) * 24f, dx = cos(a) * 30f) }
        }
    }

    fun hearts(
        at: Offset,
        n: Int,
    ) {
        repeat(n) { i ->
            add {
                FxItem(
                    it,
                    FxKind.HEART,
                    at.x - 40f + i * 26f,
                    at.y + 10f - (i % 2) * 14f,
                    dx = (i - n / 2f) * 14f,
                    delayMs = i * 120,
                )
            }
        }
    }

    fun zzz(at: Offset) {
        listOf("z", "Z", "Z").forEachIndexed { i, z ->
            add { FxItem(it, FxKind.ZZ, at.x + 20f + i * 18f, at.y + 10f - i * 12f, z, big = i > 0, delayMs = i * 250) }
        }
    }

    /** The soft ripple a tap gives where it landed. */
    fun ripple(at: Offset) = add { FxItem(it, FxKind.RIPPLE, at.x, at.y) }

    /** Plays the named move (`hop`, `bighop`, ...) on the friend. An unknown name is a hop. */
    fun move(
        friend: String,
        name: String,
    ) {
        // A new move takes over from one still running on the same friend, so two never fight over its pose.
        moves.removeAll { it.friend == friend }
        moves += MoveReq(nextId++, friend, if (name in MOVES) name else "hop")
    }

    /** The bounce a touched friend gives. */
    fun squash(friend: String) = move(friend, "squash")

    /** Put this on every friend: it applies the moves. Does nothing while a friend is still. */
    fun friendModifier(id: String): Modifier =
        Modifier.graphicsLayer {
            val k = poses[id]
            if (k != null) {
                translationX = k.dx * unitPx
                translationY = k.dy * unitPx
                scaleX = k.sx
                scaleY = k.sy
                rotationZ = k.rot
            }
        }

    /** Draws everything on the stage. Take it as large as the stage; it takes no touches. */
    @Composable
    fun Draw() {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val unit = maxWidth / com.code7.kidsstories.art.generated.ArtGeometry.STAGE_W
            unitPx = constraints.maxWidth.toFloat() / com.code7.kidsstories.art.generated.ArtGeometry.STAGE_W
            moves.toList().forEach { m -> key(m.id) { MoveRunner(m) } }
            items.toList().forEach { item -> key(item.id) { FxView(item, unit) { items.remove(item) } } }
        }
    }

    @Composable
    private fun MoveRunner(m: MoveReq) {
        val animate = LocalAnimateScene.current
        LaunchedEffect(m.id, animate) {
            if (!animate) {
                // Reduce motion: no pose is written, the move is simply over.
                moves.remove(m)
                poses.remove(m.friend)
                return@LaunchedEffect
            }
            val (duration, keys) = MOVES.getValue(m.name)
            val t = Animatable(0f)
            try {
                t.animateTo(
                    1f,
                    tween(duration.toInt(), easing = LinearEasing),
                ) { poses[m.friend] = sample(keys, value) }
            } finally {
                moves.remove(m)
                if (moves.none { it.friend == m.friend }) poses.remove(m.friend)
            }
        }
    }
}

private val BubbleBrown = Color(0xFF5A2D1D)
private val BubbleYellow = Color(0xFFFFD54A)

@Composable
private fun FxView(
    item: FxItem,
    unit: Dp,
    onDone: () -> Unit,
) {
    if (!LocalAnimateScene.current) {
        StillFxView(item, unit, onDone)
        return
    }
    val t = remember { Animatable(0f) }
    LaunchedEffect(item.id) {
        val ms = if (item.kind == FxKind.RIPPLE) FxTiming.RIPPLE_MS else FxTiming.ITEM_MS
        t.animateTo(1f, tween(ms, delayMillis = item.delayMs, easing = LinearEasing))
        onDone()
    }
    val p = t.value
    if (p == 0f && item.delayMs > 0) return
    when (item.kind) {
        FxKind.BUBBLE -> {
            Bubble(item, p, unit)
        }

        FxKind.SPARK -> {
            Floating(item, p, unit) { Sparkle(unit) }
        }

        FxKind.HEART -> {
            Floating(item, p, unit) { Heart(unit) }
        }

        FxKind.ZZ -> {
            Floating(item, p, unit) { ZText(item, unit) }
        }

        FxKind.RIPPLE -> {
            Canvas(Modifier.fillMaxSize()) {
                val r = (20f + 70f * p) * unit.toPx()
                drawCircle(
                    Color.White.copy(alpha = 0.7f * (1f - p)),
                    r,
                    Offset(item.x * unit.toPx(), item.y * unit.toPx()),
                    style = Stroke(6f * unit.toPx() * (1f - p) + 1f),
                )
            }
        }
    }
}

private object FxTiming {
    const val RIPPLE_MS = 500
    const val ITEM_MS = 1400

    /** Where in `@keyframes bubble` a bubble is read: popped in, not yet faded. A still bubble stands there. */
    const val BUBBLE_READ = .25f
}

/**
 * Reduce motion: a bubble carries text, so it stands still for as long as it would have shown; sparks, hearts, z's
 * and the ripple are not shown. Timed with `delay`, not an animation: with the system's animator scale at 0 an
 * animation ends on its first frame.
 */
@Composable
private fun StillFxView(
    item: FxItem,
    unit: Dp,
    onDone: () -> Unit,
) {
    val bubble = item.kind == FxKind.BUBBLE
    LaunchedEffect(item.id) {
        if (bubble) delay((item.delayMs + FxTiming.ITEM_MS).toLong())
        onDone()
    }
    if (bubble) Bubble(item, FxTiming.BUBBLE_READ, unit, scaled = false)
}

/** player.css `@keyframes bubble`, text outlined in brown as the CSS text-shadow does. */
@Composable
private fun Bubble(
    item: FxItem,
    p: Float,
    unit: Dp,
    scaled: Boolean = true,
) {
    val size = if (item.big) 62f else 40f
    val density = androidx.compose.ui.platform.LocalDensity.current
    val (rise, scale, alpha) =
        when {
            p < .25f -> Triple(-.6f + (-.5f) * (p / .25f), .3f + .8f * (p / .25f), p / .25f)
            p < .8f -> Triple(-1.1f + (-.4f) * ((p - .25f) / .55f), 1.1f - .1f * ((p - .25f) / .55f), 1f)
            else -> Triple(-1.5f + (-.25f) * ((p - .8f) / .2f), 1f - .05f * ((p - .8f) / .2f), 1f - (p - .8f) / .2f)
        }
    val font = fredokaFontFamily()
    // Enlarged, the words stay inside the stage: a bubble is centred on its x.
    val room = (2f * minOf(item.x, ArtGeometry.STAGE_W - item.x)).coerceIn(0f, 600f)
    val fit =
        largeText(
            listOf(item.text),
            TextStyle(fontFamily = font, fontWeight = FontWeight.Bold),
            (unit * size).value,
            maxWidth = unit * room,
            // One line, as at the default size.
            maxHeight = unit * size * 2f * 1.5f,
            fitsRow = { widths -> with(density) { widths.first() <= (unit * room).toPx() } },
        )
    val grown = size * fit.factor
    val px = if (fit.enlarged) fit.fontSize else with(density) { (unit * size).toSp() }
    val line = if (fit.enlarged) fit.lineHeight else TextUnit.Unspecified
    Box(
        Modifier
            .offset(unit * item.x - unit * 300f, unit * (item.y + grown * rise) - unit * grown)
            .graphicsLayer {
                this.alpha = alpha
                if (scaled) {
                    scaleX = scale
                    scaleY = scale
                }
            },
    ) {
        val base =
            LocalTextStyle.current.merge(
                TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, fontSize = px, textAlign = TextAlign.Center),
            )
        val width = unit * 600f
        val style = if (fit.enlarged) base.copy(lineHeight = line) else base
        Text(
            item.text,
            // The outline under the words, not a second set of words.
            Modifier.width(width).hiddenFromReaders(),
            style =
                style.copy(
                    color = BubbleBrown,
                    drawStyle =
                        Stroke(
                            width = grown * 0.18f * unit.value,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round,
                        ),
                ),
            softWrap = false,
        )
        Text(item.text, Modifier.width(width), style = style.copy(color = BubbleYellow), softWrap = false)
    }
}

@Composable
private fun Floating(
    item: FxItem,
    p: Float,
    unit: Dp,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .offset(unit * (item.x + item.dx * p), unit * (item.y - 70f * p))
            .graphicsLayer { alpha = (1f - p * p).coerceIn(0f, 1f) },
    ) { content() }
}

@Composable
private fun Sparkle(unit: Dp) {
    Canvas(Modifier.sizeAt(unit * 26f)) { drawSparkle(size.width / 2) }
}

private fun Modifier.sizeAt(size: Dp): Modifier = this.then(Modifier.width(size)).then(Modifier.height(size))

/** The four-point star of player.js `SPARK`, centred on the drawing's middle. */
internal fun DrawScope.drawSparkle(r: Float) {
    val c = Offset(r, r)
    val k = r / 13f
    val path =
        Path().apply {
            moveTo(c.x, c.y - 13f * k)
            lineTo(c.x + 3f * k, c.y - 3f * k)
            lineTo(c.x + 13f * k, c.y)
            lineTo(c.x + 3f * k, c.y + 3f * k)
            lineTo(c.x, c.y + 13f * k)
            lineTo(c.x - 3f * k, c.y + 3f * k)
            lineTo(c.x - 13f * k, c.y)
            lineTo(c.x - 3f * k, c.y - 3f * k)
            close()
        }
    drawPath(path, Color(0xFFFFE45C), style = Fill)
    drawPath(path, Color.White, style = Stroke(1.5f * k))
}

@Composable
private fun Heart(unit: Dp) {
    Canvas(Modifier.width(unit * 34f).height(unit * 32f)) {
        val k = size.width / 32f
        val path =
            Path().apply {
                moveTo(16f * k, 29f * k)
                cubicTo(4f * k, 20f * k, 0f, 13f * k, 0f, 8f * k)
                cubicTo(0f, 3f * k, 4f * k, 0f, 8.5f * k, 0f)
                cubicTo(12f * k, 0f, 14.5f * k, 2f * k, 16f * k, 5f * k)
                cubicTo(17.5f * k, 2f * k, 20f * k, 0f, 23.5f * k, 0f)
                cubicTo(28f * k, 0f, 32f * k, 3f * k, 32f * k, 8f * k)
                cubicTo(32f * k, 13f * k, 28f * k, 20f * k, 16f * k, 29f * k)
                close()
            }
        drawPath(path, Color(0xFFFF5C8A))
        drawPath(path, Color.White, style = Stroke(2.5f * k))
    }
}

@Composable
private fun ZText(
    item: FxItem,
    unit: Dp,
) {
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { (unit * if (item.big) 40f else 30f).toSp() }
    Text(
        item.text,
        modifier = Modifier.hiddenFromReaders(),
        style =
            TextStyle(
                fontFamily = fredokaFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = px,
                color = Color.White,
            ),
    )
}
