package com.code7.kidsstories.keepsakes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class DrawingStage {
    /** The camera is off and nothing was taken. */
    READY,
    CAMERA,
    WORKING,
    CUT,
    NAME,

    /** A picture was taken, but there was no drawing in it. */
    NOTHING_FOUND,

    /** The camera did not open or gave no picture. */
    FAILED,
}

/** [typed] on one line, without what a name does not need, and not too long. */
internal fun drawingLabel(typed: String): String =
    typed
        .filter { it.isLetterOrDigit() || it in " -'’.,!?" }
        .replace(Regex(" +"), " ")
        .trimStart()
        .take(DrawingStudio.LABEL_LENGTH)

/**
 * One drawing from the camera to Save. The photo and the cut-out are only here, in memory: nothing is written before
 * [save], and then only the cut-out (F6). [discard] forgets everything.
 */
class DrawingStudio(
    private val keepsakes: Keepsakes,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
    private val newId: () -> String = { Random.nextLong().toULong().toString(ID_BASE) },
) {
    var stage by mutableStateOf(DrawingStage.READY)
        private set

    /** The cut-out as large as the photo, before the eraser. */
    var cutOut by mutableStateOf<Picture?>(null)
        private set

    /** How much was asked to keep, from [DrawingCutOut.LEAST] to [DrawingCutOut.MOST]. */
    var keep by mutableIntStateOf(0)
        private set
    var strokes by mutableStateOf(emptyList<EraserStroke>())
        private set

    /** The finished drawing, when it is being named. */
    var drawing by mutableStateOf<Picture?>(null)
        private set

    private var photo: Picture? = null

    /** The file of the drawing saved last. */
    var savedFile: String? = null
        private set

    // Leaving while the cut-out is being made must win.
    private var generation = 0

    val holdsPicture get() = photo != null || cutOut != null || drawing != null

    fun openCamera() {
        discard()
        stage = DrawingStage.CAMERA
    }

    fun cameraFailed() {
        discard()
        stage = DrawingStage.FAILED
    }

    /** [picture] is what the camera saw inside the frame. The camera is off from here on. */
    suspend fun taken(picture: Picture?) {
        if (stage != DrawingStage.CAMERA) return
        if (picture == null) return cameraFailed()
        photo = picture
        cut(0)
        if (cutOut == null && stage == DrawingStage.WORKING) {
            discard()
            stage = DrawingStage.NOTHING_FOUND
        }
    }

    /** Cuts the same photo again and keeps more or less of it. What was rubbed out stays out. */
    suspend fun keepMoreOrLess(amount: Int) {
        if (stage != DrawingStage.CUT || amount == keep) return
        cut(amount)
        if (stage == DrawingStage.WORKING) stage = DrawingStage.CUT
    }

    private suspend fun cut(amount: Int) {
        val source = photo ?: return
        val mine = generation
        stage = DrawingStage.WORKING
        val result = withContext(worker) { DrawingCutOut.cut(source, amount) }
        if (mine != generation || result == null) return
        cutOut = result
        keep = amount
        stage = DrawingStage.CUT
    }

    fun erase(stroke: EraserStroke) {
        if (stage == DrawingStage.CUT) strokes = strokes + stroke
    }

    fun undo() {
        strokes = strokes.dropLast(1)
    }

    /** Goes on to the name and forgets the photo. False when everything was rubbed out. */
    fun accept(): Boolean {
        val done = cutOut?.erased(strokes)?.trimmed() ?: return false
        drawing = done
        photo = null
        cutOut = null
        strokes = emptyList()
        stage = DrawingStage.NAME
        return true
    }

    /** Stores the drawing as [label] with the sound of the friend [voice]. */
    @Suppress("ReturnCount")
    suspend fun save(
        label: String,
        voice: String?,
    ): Boolean {
        val picture = drawing ?: return false
        val mine = generation
        val png = withContext(worker) { picture.toPng() } ?: return false
        if (mine != generation) return false
        val name = drawingLabel(label).trim().ifEmpty { "My drawing" }
        val file = KeepsakeStore.drawingFile(newId())
        val item = Keepsake(KeepsakeKind.DRAWING, file, name, keepsakes.clock.epochDay(), voice = voice)
        return keepsakes.store.save(item, png).also {
            if (it) {
                savedFile = file
                discard()
            }
        }
    }

    /** Turns the camera off and drops the photo and the cut-out. */
    fun discard() {
        generation++
        photo = null
        cutOut = null
        drawing = null
        strokes = emptyList()
        keep = 0
        stage = DrawingStage.READY
    }

    companion object {
        /** The longest name of a drawing. */
        const val LABEL_LENGTH = 24
        private const val ID_BASE = 16
    }
}
