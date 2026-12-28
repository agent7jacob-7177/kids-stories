@file:Suppress("MagicNumber")

package com.code7.kidsstories.keepsakes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.content.KitFriend
import com.code7.kidsstories.help.friendVoice
import com.code7.kidsstories.settings.Ink
import com.code7.kidsstories.settings.Orange
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.math.roundToInt

private val Meadow = Color(0xFFBFE3C0)

/** The cut-out on squares, with the slider and the eraser (mockup 16). */
@Composable
internal fun CutOutPage(
    studio: DrawingStudio,
    sounds: Sounds,
    low: Boolean,
    onBack: () -> Unit,
    onAgain: () -> Unit,
) {
    val picture = studio.cutOut ?: return
    val scope = rememberCoroutineScope()
    var erasing by remember { mutableStateOf(false) }
    var empty by remember { mutableStateOf(false) }
    val height = if (low) 64 else 96
    PictureBeside(
        title = if (erasing) "Rub out" else "Cut out",
        sounds,
        low,
        onBack,
        picture = { EraserBoard(picture, studio.strokes, it, if (erasing) studio::erase else null) },
    ) {
        if (erasing) {
            Words("Rub over what does not belong to the drawing.", if (low) 20 else 24)
            Press("Undo", "undo", Modifier.fillMaxWidth(), minHeight = height, onClick = studio::undo)
            Press("Done", "eraser-done", Modifier.fillMaxWidth(), Green, height) { erasing = false }
            return@PictureBeside
        }
        val working = studio.stage == DrawingStage.WORKING
        Words(
            if (working) "Cutting it out…" else "Is all of it there? Slide to keep more or less.",
            if (low) 20 else 24,
        )
        KeepSlider(studio.keep) { scope.launch { studio.keepMoreOrLess(it) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val text = if (low) 22 else 28
            val half = Modifier.weight(1f)
            Press("Take again", "again", half, minHeight = height, textSize = text, padding = 8, onClick = onAgain)
            Press("Eraser", "eraser", half, minHeight = height, textSize = text, padding = 8) {
                empty = false
                erasing = true
            }
        }
        if (empty) Words("Everything is rubbed out. Press Eraser, then Undo.", 20, Red)
        Press("Keep it", "keep-it", Modifier.fillMaxWidth(), Green, height) {
            if (!working) empty = !studio.accept()
        }
    }
}

@Composable
private fun KeepSlider(
    keep: Int,
    onKeep: (Int) -> Unit,
) {
    var at by remember(keep) { mutableFloatStateOf(keep.toFloat()) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Words("Less", 20, Soft)
        Slider(
            value = at,
            onValueChange = { at = it },
            onValueChangeFinished = { onKeep(at.roundToInt()) },
            valueRange = DrawingCutOut.LEAST.toFloat()..DrawingCutOut.MOST.toFloat(),
            colors =
                SliderDefaults.colors(
                    thumbColor = Orange,
                    activeTrackColor = Orange,
                    inactiveTrackColor = Color(0xFFF6D9C3),
                ),
            steps = DrawingCutOut.MOST - DrawingCutOut.LEAST - 1,
            modifier =
                Modifier
                    .weight(
                        1f,
                    ).testTag("keep-slider")
                    .semantics { contentDescription = "Keep more or less" },
        )
        Words("More", 20, Soft)
    }
}

/** Grey and white squares: what shows them is cut away. */
private fun DrawScope.squares() {
    val side = 24.dp.toPx()
    drawRect(Color.White)
    for (row in 0..(size.height / side).toInt()) {
        for (column in (row % 2)..(size.width / side).toInt() step 2) {
            drawRect(Color(0xFFDDDDDD), Offset(column * side, row * side), Size(side, side))
        }
    }
}

/** Where the part [box] of a picture lies on a board of this size. */
private class Fit(
    private val box: IntArray,
    board: Size,
) {
    val scale = minOf(board.width * 0.92f / box[2], board.height * 0.92f / box[3])
    private val left = (board.width - box[2] * scale) / 2
    private val top = (board.height - box[3] * scale) / 2

    fun toPicture(at: Offset) = Offset((at.x - left) / scale + box[0], (at.y - top) / scale + box[1])

    fun toBoard(
        x: Float,
        y: Float,
    ) = Offset((x - box[0]) * scale + left, (y - box[1]) * scale + top)
}

/**
 * The cut-out with the rubbed-out [strokes] already gone. With [onStroke] a finger rubs. Only the screen changes
 * here; the pixels are cleared once, by [DrawingStudio.accept].
 */
@Composable
private fun EraserBoard(
    picture: Picture,
    strokes: List<EraserStroke>,
    modifier: Modifier,
    onStroke: ((EraserStroke) -> Unit)?,
) {
    val image = remember(picture) { picture.toImageBitmap() }
    val box = remember(picture) { picture.bounds() ?: intArrayOf(0, 0, picture.width, picture.height) }
    var current by remember { mutableStateOf<EraserStroke?>(null) }
    val rubbing =
        if (onStroke == null) {
            Modifier
        } else {
            Modifier.pointerInput(picture, onStroke) {
                awaitEachGesture {
                    val fit = Fit(box, Size(size.width.toFloat(), size.height.toFloat()))
                    val radius = 18.dp.toPx() / fit.scale
                    val first = awaitFirstDown()
                    var points = fit.toPicture(first.position).let { listOf(it.x, it.y) }
                    current = EraserStroke(points, radius)
                    drag(first.id) { change ->
                        change.consume()
                        fit.toPicture(change.position).let { points = points + it.x + it.y }
                        current = EraserStroke(points, radius)
                    }
                    onStroke(EraserStroke(points, radius))
                    current = null
                }
            }
        }
    Box(
        modifier
            .clipToBounds()
            .border(4.dp, if (onStroke == null) Color.Transparent else Orange, RoundedCornerShape(8.dp))
            .testTag("cut-out")
            .semantics { contentDescription = "The cut-out drawing" }
            .then(rubbing),
    ) {
        Canvas(Modifier.fillMaxSize()) { squares() }
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            val fit = Fit(box, size)
            val at = fit.toBoard(0f, 0f)
            drawImage(
                image,
                dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()),
                dstSize = IntSize((image.width * fit.scale).roundToInt(), (image.height * fit.scale).roundToInt()),
            )
            (strokes + listOfNotNull(current)).forEach { rubOut(it, fit) }
        }
    }
}

private fun DrawScope.rubOut(
    stroke: EraserStroke,
    fit: Fit,
) {
    val p = stroke.points
    for (k in 0 until p.size / 2) {
        val before = maxOf(0, k - 1)
        val from = fit.toBoard(p[before * 2], p[before * 2 + 1])
        val to = fit.toBoard(p[k * 2], p[k * 2 + 1])
        val radius = stroke.radius * fit.scale
        drawCircle(Color.Black, radius, to, blendMode = BlendMode.Clear)
        drawLine(Color.Black, from, to, radius * 2, StrokeCap.Round, blendMode = BlendMode.Clear)
    }
}

/** The name, one of the app's own animal sounds, and Save (mockup 17). */
@Composable
internal fun NameDrawingPage(
    studio: DrawingStudio,
    friends: Map<String, KitFriend>,
    sounds: Sounds,
    low: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onRecord: (String) -> Unit,
) {
    val drawing = studio.drawing ?: return
    val image = remember(drawing) { drawing.toImageBitmap() }
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf(friends.keys.firstOrNull()) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val height = if (low) 64 else 96
    PictureBeside(
        "Your new friend",
        sounds,
        low,
        onBack,
        picture = {
            Image(image, "The drawing", it.background(Meadow, RoundedCornerShape(28.dp)).padding(16.dp))
        },
    ) {
        LabelField(label, height) { label = drawingLabel(it) }
        if (friends.isNotEmpty()) Words("Its sound", if (low) 20 else 24, bold = true)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("sound-row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            friends.forEach { (id, friend) ->
                Press(friend.sound, "sound-$id", color = if (id == voice) Orange else Color.White, minHeight = height) {
                    voice = id
                    sounds.play(friendVoice(id))
                }
            }
        }
        if (failed) Words("Could not save it. Is the device full?", 20, Red)

        fun save(then: () -> Unit) {
            if (saving) return
            saving = true
            scope.launch {
                val saved = studio.save(label, voice)
                saving = false
                failed = !saved
                if (saved) then()
            }
        }
        Press(if (saving) "One moment…" else "Save", "save", Modifier.fillMaxWidth(), Green, height) { save(onSaved) }
        // The recording is stored under the drawing's id, so the drawing is saved first.
        Press("● Save and record its own sound", "record-own", Modifier.fillMaxWidth(), minHeight = height) {
            save { studio.savedFile?.let(onRecord) }
        }
    }
}

@Composable
private fun LabelField(
    label: String,
    height: Int,
    onLabel: (String) -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height.dp)
            .background(Color.White, RoundedCornerShape(28.dp))
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (label.isEmpty()) Words("Give it a name ✎", 28, Soft)
        BasicTextField(
            value = label,
            onValueChange = onLabel,
            singleLine = true,
            textStyle =
                TextStyle(
                    fontFamily = fredokaFontFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    color = Ink,
                ),
            cursorBrush = SolidColor(Orange),
            modifier = Modifier.fillMaxWidth().testTag("drawing-label"),
        )
    }
}

/** One stored drawing, large. */
@Composable
internal fun DrawingView(
    store: KeepsakeStore,
    item: Keepsake,
    sounds: Sounds,
    onClose: () -> Unit,
    onRecord: (() -> Unit)? = null,
) {
    val image =
        remember(item) { store.read(item.file)?.let { runCatching { it.decodeToImageBitmap() }.getOrNull() } }
    if (image == null) {
        Page(item.label, sounds, onClose) { Words("The file is missing or damaged", 24, Red) }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // As large as fits under the title, so that all of it is seen without scrolling.
        val recordHeight = if (maxHeight < 500.dp) 64 else 96
        val height =
            (
                maxHeight -
                    if (onRecord ==
                        null
                    ) {
                        108.dp
                    } else {
                        108.dp + recordHeight.dp + 16.dp
                    }
            ).coerceAtLeast(120.dp)
        Page(item.label, sounds, onClose) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(height)
                    .background(Meadow, RoundedCornerShape(28.dp))
                    .testTag("drawing-view"),
                Alignment.Center,
            ) {
                Image(image, item.label, Modifier.fillMaxSize().padding(16.dp))
            }
            if (onRecord != null) {
                Press(
                    "● Record its own sound",
                    "record-own",
                    Modifier.fillMaxWidth(),
                    minHeight = recordHeight,
                    onClick = onRecord,
                )
            }
        }
    }
}
