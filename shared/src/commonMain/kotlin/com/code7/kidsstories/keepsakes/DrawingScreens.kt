@file:Suppress("MagicNumber", "TooManyFunctions")

package com.code7.kidsstories.keepsakes

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.content.KitFriend
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.nav.PlatformBackHandler
import com.code7.kidsstories.settings.Orange
import com.code7.kidsstories.settings.formatBytes
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

private object PaperFrame {
    /** The frame for the paper: this share of the live picture's height, and no wider than a sheet of paper. */
    const val FRAME_PART = 0.9f
    const val FRAME_SHAPE = 1.42f
}

/**
 * "Take a picture of a drawing" (docs/PERSONAL_TOUCHES.md, mockups 14 to 17): advice, the camera, the cut-out with an
 * eraser, the name and sound. While the camera is on or a picture is held, Back and leaving the app drop it and close
 * the grown-up area (V4).
 */
@Suppress("CyclomaticComplexMethod", "LongMethod")
@Composable
internal fun DrawingPage(
    keepsakes: Keepsakes,
    camera: DrawingCamera,
    friends: Map<String, KitFriend>,
    sounds: Sounds,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onRecord: (String) -> Unit = {},
) {
    val studio = remember { DrawingStudio(keepsakes) }
    val scope = rememberCoroutineScope()
    var off by remember { mutableStateOf(false) }
    var covered by remember { mutableStateOf(false) }
    val busy = studio.stage == DrawingStage.CAMERA || studio.holdsPicture
    val close = {
        studio.discard()
        onHome()
    }
    NoRecentsPicture()
    DisposableEffect(Unit) { onDispose { studio.discard() } }
    // Also for a call or a system panel over the app: the camera never stays on behind it. A cut-out is only covered
    // then, as the grown-up may come straight back; leaving the app drops it too (ON_STOP in VoicesScreen).
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        covered = true
        if (studio.stage == DrawingStage.CAMERA) close()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { covered = false }
    if (busy) PlatformBackHandler { close() }

    fun takePicture() {
        when {
            camera.granted() -> {
                studio.openCamera()
            }

            keepsakes.store.consent().cameraRefused -> {
                off = true
            }

            else -> {
                camera.request { yes ->
                    if (yes) {
                        studio.openCamera()
                    } else {
                        keepsakes.store.cameraRefused(true)
                        off = true
                    }
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < 500.dp
        when {
            off -> {
                CameraOffPage(sounds, low, onBack) {
                    off = false
                    camera.openSettings()
                }
            }

            studio.holdsPicture && covered -> {
                Box(Modifier.fillMaxSize().testTag("drawing-covered"))
            }

            studio.stage == DrawingStage.CAMERA -> {
                CameraPage(camera, low, close, studio::cameraFailed) { scope.launch { studio.taken(it) } }
            }

            studio.stage == DrawingStage.NAME -> {
                NameDrawingPage(studio, friends, sounds, low, close, onSaved = onBack, onRecord = onRecord)
            }

            studio.cutOut != null -> {
                CutOutPage(studio, sounds, low, close, onAgain = ::takePicture)
            }

            studio.stage == DrawingStage.WORKING -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) { Words("Cutting it out…", 30) }
            }

            else -> {
                AdvicePage(studio.stage, sounds, low, onBack, ::takePicture)
            }
        }
    }
}

@Composable
private fun AdvicePage(
    stage: DrawingStage,
    sounds: Sounds,
    low: Boolean,
    onBack: () -> Unit,
    onTake: () -> Unit,
) {
    val size = if (low) 20 else 24
    PictureBeside("A drawing", sounds, low, onBack, picture = { FriendPicture("olive", it) }) {
        if (stage == DrawingStage.NOTHING_FOUND) {
            Words(
                "We could not find a drawing in the picture. Try again with more light, and fill the frame.",
                size,
                Red,
            )
        }
        if (stage == DrawingStage.FAILED) Words("The camera did not work. Try again.", size, Red)
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(28.dp))
                .padding(if (low) 12.dp else 20.dp),
        ) {
            Words("Put the drawing flat on a plain table, in good light. Keep faces out of the picture.", size)
        }
        Words("The camera is off until you press the button. The photo itself is not kept.", if (low) 17 else 20, Soft)
        Press("Take a picture", "take-picture", Modifier.fillMaxWidth(), Green, if (low) 64 else 96, onClick = onTake)
    }
}

/** What to do when the camera was refused (C5). */
@Composable
private fun CameraOffPage(
    sounds: Sounds,
    low: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
) {
    val height = if (low) 64 else 96
    PictureBeside("The camera is off", sounds, low, onBack, picture = { FriendPicture("hazel", it) }) {
        Words(
            "To take a picture, allow the camera for Giggle Hollow in your device’s Settings. Stories work as before.",
            if (low) 20 else 24,
        )
        Press("Open Settings", "open-settings", Modifier.fillMaxWidth(), Green, height, onClick = onSettings)
        Press("Not now", "camera-not-now", Modifier.fillMaxWidth(), minHeight = height, onClick = onBack)
    }
}

@Composable
private fun FriendPicture(
    id: String,
    modifier: Modifier,
) = Image(painterResource(Art.friend(id, Pose.HAPPY)), null, modifier.padding(16.dp))

/** The live picture under the red sign (V2). On a low screen the buttons are beside it, so that it stays large. */
@Suppress("LongMethod")
@Composable
private fun CameraPage(
    camera: DrawingCamera,
    low: Boolean,
    onBack: () -> Unit,
    onFailed: () -> Unit,
    onPicture: (Picture?) -> Unit,
) {
    var shutter by remember { mutableStateOf<Shutter?>(null) }
    var taking by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf(IntSize.Zero) }
    var frame by remember { mutableStateOf(IntSize.Zero) }
    val take = {
        val ready = shutter
        if (ready != null && !taking) {
            taking = true
            ready.take { onPicture(it?.insideFrame(view.width, view.height, frame.width, frame.height)) }
        }
    }
    val live = @Composable { modifier: Modifier ->
        BoxWithConstraints(modifier.background(Color.Black).onSizeChanged { view = it }, Alignment.Center) {
            camera.Live(Modifier.fillMaxSize()) { if (it == null) onFailed() else shutter = it }
            val high = maxHeight * PaperFrame.FRAME_PART
            Box(
                Modifier
                    .size(minOf(maxWidth * PaperFrame.FRAME_PART, high * PaperFrame.FRAME_SHAPE), high)
                    .onSizeChanged { frame = it }
                    .border(4.dp, Color.White, RoundedCornerShape(12.dp)),
            )
        }
    }
    val label =
        if (taking) {
            "One moment…"
        } else if (low) {
            "◉ Take"
        } else {
            "◉ Take picture"
        }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (low) 52.dp else 88.dp)
                .background(Red)
                .padding(horizontal = 24.dp)
                .testTag("camera-bar"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(Modifier.size(28.dp).background(Color.White, CircleShape))
            Words("Camera is on", 32, Color.White, bold = true)
        }
        if (low) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                live(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(150.dp).fillMaxHeight().padding(8.dp), Arrangement.spacedBy(8.dp)) {
                    Press(label, "shutter", Modifier.weight(1f).fillMaxWidth(), Green, padding = 8, onClick = take)
                    Press("‹ Back", "camera-back", Modifier.fillMaxWidth(), onClick = onBack)
                }
            }
        } else {
            live(Modifier.weight(1f).fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(16.dp)) {
                Press("‹ Back", "camera-back", onClick = onBack)
                Press(label, "shutter", Modifier.weight(1f), Green, onClick = take)
            }
        }
    }
}

/** A title, then a picture on the left and [controls] beside it. */
@Composable
internal fun PictureBeside(
    title: String,
    sounds: Sounds,
    low: Boolean,
    onBack: () -> Unit,
    picture: @Composable (Modifier) -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(if (low) 52.dp else 80.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(sounds, onBack)
            Words(title, 36, Orange, bold = true, modifier = Modifier.padding(start = 12.dp))
        }
        Row(
            Modifier.weight(1f).fillMaxWidth().padding(if (low) 8.dp else 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            picture(Modifier.weight(1f).fillMaxHeight())
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(if (low) 6.dp else 12.dp, Alignment.CenterVertically),
                content = controls,
            )
        }
    }
}

/** The line under a drawing's name in the list of what is stored. */
internal fun drawingDetails(item: Keepsake): String {
    val date = item.day?.let { ", saved ${shortDate(it)}" }.orEmpty()
    return "Drawing$date · ${formatBytes(item.bytes)}"
}
