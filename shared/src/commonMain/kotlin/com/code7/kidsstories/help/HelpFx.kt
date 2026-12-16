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
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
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

/** player.js `MOVES` and the rotation moves of `animMove`. Moves that need friend parts fall back to a hop. */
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
        LaunchedEffect(m.id) {
            val (duration, keys) = MOVES.getValue(m.name)
            val t = Animatable(0f)
            try {
                t.animateTo(
                    1f,
                    tween(duration.toInt(), easing = LinearEasing),
                ) { poses[m.friend] = sample(keys, value) }
            } finally {
                poses.remove(m.friend)
                moves.remove(m)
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
    val t = remember { Animatable(0f) }
    LaunchedEffect(item.id) {
        val ms = if (item.kind == FxKind.RIPPLE) 500 else 1400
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

/** player.css `@keyframes bubble`, text outlined in brown as the CSS text-shadow does. */
@Composable
private fun Bubble(
    item: FxItem,
    p: Float,
    unit: Dp,
) {
    val size = if (item.big) 62f else 40f
    val (rise, scale, alpha) =
        when {
            p < .25f -> Triple(-.6f + (-.5f) * (p / .25f), .3f + .8f * (p / .25f), p / .25f)
            p < .8f -> Triple(-1.1f + (-.4f) * ((p - .25f) / .55f), 1.1f - .1f * ((p - .25f) / .55f), 1f)
            else -> Triple(-1.5f + (-.25f) * ((p - .8f) / .2f), 1f - .05f * ((p - .8f) / .2f), 1f - (p - .8f) / .2f)
        }
    val font = fredokaFontFamily()
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { (unit * size).toSp() }
    Box(
        Modifier
            .offset(unit * item.x - unit * 300f, unit * (item.y + size * rise) - unit * size)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            },
    ) {
        val base =
            TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, fontSize = px, textAlign = TextAlign.Center)
        val width = unit * 600f
        Text(
            item.text,
            Modifier.width(width),
            style =
                base.copy(
                    color = BubbleBrown,
                    drawStyle =
                        Stroke(
                            width = size * 0.18f * unit.value,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round,
                        ),
                ),
            softWrap = false,
        )
        Text(item.text, Modifier.width(width), style = base.copy(color = BubbleYellow), softWrap = false)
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
        style =
            TextStyle(
                fontFamily = fredokaFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = px,
                color = Color.White,
            ),
    )
}
