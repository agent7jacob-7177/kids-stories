@file:Suppress("MagicNumber", "TooManyFunctions")

package com.code7.kidsstories.keepsakes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.help.friendVoice
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** True when the device asks for less motion. */
@Composable
internal expect fun rememberReducedMotion(): Boolean

private object Moves {
    /** The rest between two moves of a drawing that is left alone: it never moves without a pause. */
    const val REST_MS = 3_000L
    const val HOP_MS = 500
    const val WIGGLE_MS = 700
    const val PET_MS = 1_500L
    const val HOP_PART = 0.16f
    const val TILT = 7f
    const val VISIT_SIZE = 170f
    const val VISIT_FEET = 540f

    /** Where a visitor may stand, in stage units from the left. */
    val SPOTS = listOf(110f, 1070f, 330f, 850f, 590f)
}

/**
 * The drawings a child may see (task 1980): whole files only, and none without consent. Read when a screen opens, so a
 * deleted drawing is gone the next time.
 */
internal fun Keepsakes.drawingFriends(): List<Keepsake> {
    if (!store.consented()) return emptyList()
    return store
        .items()
        .filter { it.item.kind == KeepsakeKind.DRAWING && !it.broken }
        .map { it.item }
        .sortedBy { it.file }
}

/**
 * The drawing [item] with its longer side at most [px], decoded once for each size. Null when the file is missing or
 * cannot be read: the child then sees nothing (D6).
 */
internal fun Keepsakes.drawingImage(
    item: Keepsake,
    px: Int,
): ImageBitmap? {
    if (store.playable(item.file) == null) return null
    val key = "${item.file}|${item.bytes}|$px"
    return pictures[key]
        ?: store
            .read(item.file)
            ?.let { bytes -> runCatching { bytes.decodeToImageBitmap().atMost(px) }.getOrNull() }
            ?.also { pictures[key] = it }
}

private fun ImageBitmap.atMost(px: Int): ImageBitmap {
    val factor = px.toFloat() / maxOf(width, height)
    if (factor >= 1f) return this
    val small = ImageBitmap(maxOf(1, (width * factor).roundToInt()), maxOf(1, (height * factor).roundToInt()))
    androidx.compose.ui.graphics.Canvas(small).drawImageRect(
        this,
        IntOffset.Zero,
        IntSize(width, height),
        IntOffset.Zero,
        IntSize(small.width, small.height),
        androidx.compose.ui.graphics
            .Paint()
            .apply { filterQuality = androidx.compose.ui.graphics.FilterQuality.High },
    )
    return small
}

/** Its own recorded sound if there is one, else the sound of the friend chosen for it. */
internal fun Keepsakes.playDrawing(
    item: Keepsake,
    sounds: Sounds,
    soundOn: Boolean,
) {
    if (soundOn && playEffect(KeepsakeStore.soundFileOfDrawing(item.file)) > 0) return
    sounds.play(item.voice?.let(::friendVoice) ?: Sfx.POP)
}

/** The hop and the wiggle of one drawing, each from 0 to 1. Only [lively] ones are ever run. */
internal class FriendMotion(
    val lively: Boolean,
) {
    val hop = Animatable(0f)
    val wiggle = Animatable(0f)

    suspend fun hopOnce() {
        hop.snapTo(0f)
        hop.animateTo(1f, tween(Moves.HOP_MS, easing = FastOutSlowInEasing))
        hop.snapTo(0f)
    }

    suspend fun wiggleOnce() {
        wiggle.snapTo(0f)
        wiggle.animateTo(1f, tween(Moves.WIGGLE_MS, easing = LinearEasing))
        wiggle.snapTo(0f)
    }

    /** Moves by itself now and then, each time after a rest. */
    suspend fun idle() {
        while (true) {
            delay(Moves.REST_MS)
            unlessTouched { wiggleOnce() }
            delay(Moves.REST_MS)
            unlessTouched { hopOnce() }
        }
    }

    /** A tap or a pet takes over a running [move] by cancelling it; that must not end [idle] as well. */
    private suspend fun unlessTouched(move: suspend () -> Unit) {
        try {
            move()
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
        }
    }
}

/** The motion of the drawing [key]: still for goldens and when less motion is asked for, else with rests between. */
@Composable
private fun rememberMoves(key: String): FriendMotion {
    val lively = LocalAnimateScene.current && !rememberReducedMotion()
    val motion = remember(key, lively) { FriendMotion(lively) }
    if (lively) {
        LaunchedEffect(motion) { motion.idle() }
    }
    return motion
}

/**
 * A drawing as a friend. With [onTap] a tap makes it hop and a held press pets it (it wiggles, with hearts and a
 * purr); without, it takes no touches at all. Left alone it moves now and then, with a rest in between. It stays still
 * for goldens and when the device asks for less motion.
 */
@Composable
internal fun DrawingFriend(
    keepsakes: Keepsakes,
    item: Keepsake,
    modifier: Modifier = Modifier,
    sounds: Sounds? = null,
    onTap: (() -> Unit)? = null,
) {
    val moves = rememberMoves(item.file)
    var petted by remember(item.file) { mutableStateOf(0) }
    var loved by remember(item.file) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(petted) {
        if (petted > 0) {
            loved = true
            delay(Moves.PET_MS)
            loved = false
        }
    }
    val tap by rememberUpdatedState {
        onTap?.invoke()
        if (moves.lively) scope.launch { moves.hopOnce() }
        Unit
    }
    val pet by rememberUpdatedState {
        petted++
        sounds?.play(Sfx.PURR)
        if (moves.lively) scope.launch { moves.wiggleOnce() }
        Unit
    }
    val touch = if (onTap == null) Modifier else Modifier.friendTouch(item, { tap() }, { pet() })

    BoxWithConstraints(modifier.then(touch), Alignment.BottomCenter) {
        val px = with(LocalDensity.current) { maxOf(maxWidth, maxHeight).roundToPx() }
        val image = remember(item, px) { keepsakes.drawingImage(item, px) } ?: return@BoxWithConstraints
        Image(
            image,
            null,
            Modifier
                .fillMaxSize()
                .testTag("drawing-friend-${item.file}")
                .graphicsLayer {
                    translationY = -sin(moves.hop.value * PI).toFloat() * Moves.HOP_PART * size.height
                    rotationZ = sin(moves.wiggle.value * 4 * PI).toFloat() * Moves.TILT
                    transformOrigin = TransformOrigin(0.5f, 1f)
                },
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomCenter,
        )
        if (loved) Hearts(Modifier.fillMaxSize().testTag("drawing-hearts"))
    }
}

/** A tap and a held press, also for the device's screen reader. */
private fun Modifier.friendTouch(
    item: Keepsake,
    tap: () -> Unit,
    pet: () -> Unit,
): Modifier =
    pointerInput(item.file) { detectTapGestures(onTap = { tap() }, onLongPress = { pet() }) }
        .semantics {
            contentDescription = item.label
            onClick {
                tap()
                true
            }
            onLongClick {
                pet()
                true
            }
        }

@Composable
private fun Hearts(modifier: Modifier) {
    Canvas(modifier) {
        val unit = size.minDimension / 14f
        listOf(0.18f to 0.22f, 0.4f to 0.06f, 0.64f to 0.1f, 0.84f to 0.26f).forEach { (x, y) ->
            val cx = size.width * x
            val cy = size.height * y
            val heart =
                Path().apply {
                    moveTo(cx, cy + unit)
                    cubicTo(cx - unit * 2, cy - unit * 0.4f, cx - unit * 0.6f, cy - unit * 1.4f, cx, cy - unit * 0.4f)
                    cubicTo(cx + unit * 0.6f, cy - unit * 1.4f, cx + unit * 2, cy - unit * 0.4f, cx, cy + unit)
                    close()
                }
            drawPath(heart, Color(0xFFE63946))
        }
    }
}

/** The spot farthest from the friends at [taken], so that a visitor is seen beside them. */
internal fun visitSpot(taken: List<Float>): Float =
    Moves.SPOTS.maxBy { spot -> taken.minOfOrNull { abs(it - spot) } ?: Float.MAX_VALUE }

/**
 * The visitors of one story: on every second page one drawing stands in the background, in turn. Null when there is no
 * drawing to show. It is drawn behind the props and friends of the page and takes no touches.
 */
@Composable
fun rememberVisitor(keepsakes: Keepsakes?): (@Composable (Int, List<Float>, Dp) -> Unit)? {
    val drawings = remember(keepsakes) { keepsakes?.drawingFriends().orEmpty() }
    if (keepsakes == null || drawings.isEmpty()) return null
    return { page, taken, unit ->
        if (page % 2 == 1) {
            val size = unit * Moves.VISIT_SIZE
            Box(
                Modifier
                    .offset(unit * visitSpot(taken) - size / 2, unit * Moves.VISIT_FEET - size)
                    .size(size)
                    .testTag("visitor"),
            ) {
                DrawingFriend(keepsakes, drawings[page / 2 % drawings.size], Modifier.fillMaxSize())
            }
        }
    }
}
