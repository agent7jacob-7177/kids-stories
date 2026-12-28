@file:Suppress("MagicNumber", "MatchingDeclarationName", "TooManyFunctions")

package com.code7.kidsstories.keepsakes

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.nav.PlatformBackHandler
import com.code7.kidsstories.settings.Orange
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/** What a recording screen may do with the microphone, and where its take stands. */
internal class Take(
    val recorder: TakeRecorder,
    val saveFailed: Boolean,
    val record: () -> Unit,
    val stop: () -> Unit,
    /** Stores the take as this item, then runs [done]; a failure is shown. */
    val save: (KeepsakeKind, file: String, label: String, done: () -> Unit) -> Unit,
)

/**
 * What every recording screen shares: the recorder, the permission, the red sign, the stop at the limit, and the end of
 * the microphone on Back or when the app leaves (V4). A new [takeKey] drops the unsaved take and starts afresh.
 */
@Composable
internal fun TakeStudio(
    keepsakes: Keepsakes,
    mic: MicAccess,
    sounds: Sounds,
    limitMs: Int,
    takeKey: Any,
    title: (TakeState) -> String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    content: @Composable ColumnScope.(Take) -> Unit,
) {
    var off by remember { mutableStateOf(false) }
    if (off) {
        MicOffPage(sounds, onBack) {
            off = false
            mic.openSettings()
        }
        return
    }
    key(takeKey) {
        val recorder = remember { TakeRecorder(keepsakes, limitMs) }
        val scope = rememberCoroutineScope()
        val stop: () -> Unit = { scope.launch { recorder.stop() } }
        var saveFailed by remember { mutableStateOf(false) }
        DisposableEffect(Unit) { onDispose { recorder.discard() } }
        val leave = {
            recorder.discard()
            onHome()
        }
        // Also for a call or a system panel over the app: an open microphone never stays behind it (V4).
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (recorder.state == TakeState.RECORDING) leave() }
        val recording = recorder.state == TakeState.RECORDING
        // Back while the microphone is open drops the take and closes the grown-up area (V4).
        if (recording) PlatformBackHandler { leave() }
        LaunchedEffect(recording) {
            while (recording) {
                delay(50)
                if (recorder.poll()) stop()
            }
        }

        fun record() {
            saveFailed = false
            when {
                mic.granted() -> {
                    recorder.start()
                }

                keepsakes.store.consent().micRefused -> {
                    off = true
                }

                else -> {
                    mic.request { yes ->
                        if (!yes) {
                            keepsakes.store.micRefused(true)
                            off = true
                        }
                    }
                }
            }
        }

        val take =
            Take(recorder, saveFailed, ::record, stop) { kind, file, label, done ->
                if (recorder.save(kind, file, label)) done() else saveFailed = true
            }
        Column(Modifier.fillMaxSize()) {
            TakeHeader(recorder, title(recorder.state), sounds, onBack)
            content(take)
        }
    }
}

/** The title and back arrow, replaced by the red sign while the microphone is open. */
@Composable
private fun TakeHeader(
    recorder: TakeRecorder,
    title: String,
    sounds: Sounds,
    onBack: () -> Unit,
) {
    if (recorder.state == TakeState.RECORDING) {
        RecordingBar(recorder)
        return
    }
    Row(
        Modifier.fillMaxWidth().height(80.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(sounds, onBack)
        Words(title, 36, Orange, bold = true, modifier = Modifier.padding(start = 12.dp))
    }
}

/** A friend on the left, the controls on the right. */
@Composable
internal fun ColumnScope.FriendBeside(
    friend: String,
    controls: @Composable ColumnScope.() -> Unit,
) = Beside(
    picture = { Image(painterResource(Art.friend(friend, Pose.HAPPY)), null, it.fillMaxHeight(0.8f)) },
    controls = controls,
)

/** A picture on the left, the controls on the right. */
@Composable
internal fun ColumnScope.Beside(
    picture: @Composable (Modifier) -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
) {
    Row(
        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        picture(Modifier.weight(0.8f))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = controls,
        )
    }
}

/** Record, Stop, then Play, Record again and Save: the controls of one short take. */
@Composable
internal fun TakeControls(
    take: Take,
    speakNow: String,
    ask: String,
    saved: String,
    onSave: () -> Unit,
) {
    val wide = Modifier.fillMaxWidth()
    val state = take.recorder.state
    when (state) {
        TakeState.RECORDING -> {
            Words(speakNow, 30)
            Press("■ Stop", "stop", wide, Red, onClick = take.stop)
        }

        TakeState.WORKING -> {
            Words("One moment…", 30)
        }

        TakeState.REVIEW -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Press("▶ Play", "listen", Modifier.weight(1f)) { take.recorder.listen() }
                Press("Record again", "again", Modifier.weight(1f), onClick = take.record)
            }
            Press("Save", "save", wide, Green, onClick = onSave)
            if (take.saveFailed) Words("Could not save it. Is the device full?", 20, Red)
            Words(saved, 18, Soft)
        }

        else -> {
            TakeProblem(state)
            Words(ask, 20)
            Words("The microphone is off until you press Record.", 18, Soft)
            Press("● Record", "record", wide, Red, onClick = take.record)
        }
    }
}

@Composable
internal fun TakeProblem(state: TakeState) {
    if (state == TakeState.NOTHING_HEARD) Words("We did not hear anything. Try again.", 24, Red)
    if (state == TakeState.FAILED) Words("The recording did not work. Try again.", 24, Red)
}
