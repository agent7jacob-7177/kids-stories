@file:Suppress("MagicNumber", "TooManyFunctions", "MatchingDeclarationName")

package com.code7.kidsstories.keepsakes

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.content.KitFriend
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.nav.PlatformBackHandler
import com.code7.kidsstories.nav.VoicesPage
import com.code7.kidsstories.settings.Ink
import com.code7.kidsstories.settings.Orange
import com.code7.kidsstories.settings.formatBytes
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

internal object Limits {
    /** The longest a name may be (V5). */
    const val NAME_MS = 5_000
}

internal val Paper = Color(0xFFFFF6E6)
internal val Red = Color(0xFFD62828)
internal val Green = Color(0xFF2B8A3E)
internal val Soft = Color(0xFF6B5B5B)

/**
 * The grown-ups' "Voices and drawings" screens (docs/PERSONAL_TOUCHES.md). Only reached from the settings, which are
 * behind the gate (C1). Without consent every page is the consent page, except the list, so that what is stored can
 * always be deleted.
 */
@Composable
fun VoicesScreen(
    keepsakes: Keepsakes,
    page: VoicesPage,
    onPage: (VoicesPage) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onHome: () -> Unit,
    sounds: Sounds,
    mic: MicAccess = rememberMicAccess(),
    friends: Map<String, KitFriend> = emptyMap(),
    camera: DrawingCamera = rememberDrawingCamera(),
) {
    var consented by remember { mutableStateOf(keepsakes.store.consented()) }
    DisposableEffect(Unit) { onDispose { keepsakes.stopPlaying() } }
    // Leaving the app or locking the screen closes the grown-up area (V4).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onHome() }
    Box(Modifier.fillMaxSize().background(Paper).windowInsetsPadding(WindowInsets.safeDrawing)) {
        when {
            page == VoicesPage.STORED -> {
                StoredPage(keepsakes, sounds, onBack, onTurnedOff = onClose)
            }

            !consented -> {
                ConsentPage(
                    hasItems = keepsakes.store.items().isNotEmpty(),
                    sounds = sounds,
                    onNo = onClose,
                    onYes = { consented = keepsakes.store.agree(keepsakes.clock.epochDay()) },
                    onStored = { onPage(VoicesPage.STORED) },
                )
            }

            page == VoicesPage.NAME -> {
                NamePage(keepsakes, mic, sounds, onBack, onHome)
            }

            page == VoicesPage.DRAWING -> {
                DrawingPage(keepsakes, camera, friends, sounds, onBack, onHome)
            }

            else -> {
                HubPage(keepsakes, sounds, onBack, onPage)
            }
        }
    }
}

@Composable
internal fun Words(
    text: String,
    size: Int = 24,
    color: Color = Ink,
    bold: Boolean = false,
    modifier: Modifier = Modifier,
) = Text(
    text,
    modifier = modifier,
    fontFamily = fredokaFontFamily(),
    fontSize = size.sp,
    color = color,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
)

@Composable
internal fun Press(
    label: String,
    tag: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    minHeight: Int = 96,
    textSize: Int = 28,
    padding: Int = 24,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .heightIn(min = minHeight.dp)
            .testTag(tag)
            .background(color, RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = padding.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontFamily = fredokaFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = textSize.sp,
            textAlign = TextAlign.Center,
            color = if (color == Color.White) Ink else Color.White,
        )
    }
}

/** A title beside the back arrow, then a centred, scrolling column. */
@Composable
internal fun Page(
    title: String,
    sounds: Sounds,
    onBack: (() -> Unit)?,
    footer: @Composable () -> Unit = {},
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(if (compact) 52.dp else 80.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) BackButton(sounds, onBack)
            Words(title, 36, Orange, bold = true, modifier = Modifier.padding(start = 12.dp))
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(if (compact) 4.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
        }
        Box(Modifier.fillMaxWidth(), Alignment.Center) { footer() }
    }
}

@Composable
private fun ConsentPage(
    hasItems: Boolean,
    sounds: Sounds,
    onNo: () -> Unit,
    onYes: () -> Unit,
    onStored: () -> Unit,
) {
    // A phone held sideways is low: everything said here must show without scrolling.
    BoxWithConstraints {
        val low = maxHeight < 500.dp
        val size = if (low) 17 else 24
        val height = if (low) 64 else 96
        val answers = @Composable {
            Row(Modifier.widthIn(max = 760.dp).padding(if (low) 6.dp else 12.dp), Arrangement.spacedBy(16.dp)) {
                Press("Not now", "consent-no", Modifier.weight(1f), minHeight = height, onClick = onNo)
                Press("Yes, turn it on", "consent-yes", Modifier.weight(1f), Green, height, onClick = onYes)
            }
        }
        Page("Before you turn this on", sounds, null, footer = answers, compact = low) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(28.dp))
                    .padding(if (low) 12.dp else 20.dp),
                verticalArrangement = Arrangement.spacedBy(if (low) 4.dp else 10.dp),
            ) {
                Words(
                    "What it does. You can record your child’s name, and take a picture of a drawing. The drawing is " +
                        "cut out and the photo is not kept.",
                    size,
                )
                Words(
                    "When it listens or looks. Only after you press Record or Take a picture. A sign shows the " +
                        "whole time.",
                    size,
                )
                Words(
                    "Where it stays. Only on this device. Never uploaded, and left out of backups, so it won’t " +
                        "move to a new device.",
                    size,
                )
                Words("Deleting. One at a time or all at once, here.", size)
            }
            if (hasItems) Press("What is stored", "consent-stored", Modifier.fillMaxWidth(), onClick = onStored)
        }
    }
}

@Composable
private fun HubPage(
    keepsakes: Keepsakes,
    sounds: Sounds,
    onBack: () -> Unit,
    onPage: (VoicesPage) -> Unit,
) {
    val total = remember { keepsakes.store.items().sumOf { it.item.bytes } }
    Page("Voices and drawings", sounds, onBack) {
        Press("Say the name", "hub-name", Modifier.fillMaxWidth()) { onPage(VoicesPage.NAME) }
        Press("Take a picture of a drawing", "hub-drawing", Modifier.fillMaxWidth()) { onPage(VoicesPage.DRAWING) }
        Press("What is stored · ${formatBytes(total)}", "hub-stored", Modifier.fillMaxWidth()) {
            onPage(VoicesPage.STORED)
        }
    }
}

private fun clock(ms: Int): String = "${ms / 60_000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"

/** The large red sign shown the whole time the microphone is open (V1). */
@Composable
private fun RecordingBar(recorder: TakeRecorder) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(88.dp)
            .background(Red)
            .padding(horizontal = 24.dp)
            .testTag("recording-bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        val pulse = if (recorder.elapsedMs / 500 % 2 == 0) 1f else 0.35f
        Box(Modifier.size(28.dp).graphicsLayer { alpha = pulse }.background(Color.White, CircleShape))
        Words("Recording", 32, Color.White, bold = true)
        Words("${clock(recorder.elapsedMs)} / ${clock(recorder.limitMs)}", 28, Color.White)
        Row(Modifier.height(56.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
            // Speech is far below full scale, so the meter is stretched.
            val loud = (recorder.level * 5f).coerceIn(0f, 1f)
            listOf(0.4f, 0.7f, 1f, 0.6f, 0.9f, 0.5f).forEach {
                Box(Modifier.width(8.dp).height((6 + 50 * it * loud).dp).background(Color.White))
            }
        }
    }
}

@Suppress("LongMethod")
@Composable
private fun NamePage(
    keepsakes: Keepsakes,
    mic: MicAccess,
    sounds: Sounds,
    onBack: () -> Unit,
    onHome: () -> Unit,
) {
    val recorder = remember { TakeRecorder(keepsakes, Limits.NAME_MS) }
    val scope = rememberCoroutineScope()
    val stop: () -> Unit = { scope.launch { recorder.stop() } }
    var off by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { recorder.discard() } }
    // Also for a call or a system panel over the app: an open microphone never stays behind it (V4).
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        if (recorder.state == TakeState.RECORDING) {
            recorder.discard()
            onHome()
        }
    }
    val recording = recorder.state == TakeState.RECORDING
    // Back while the microphone is open drops the take and closes the grown-up area (V4).
    if (recording) {
        PlatformBackHandler {
            recorder.discard()
            onHome()
        }
    }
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

    if (off) {
        MicOffPage(sounds, onBack) {
            off = false
            mic.openSettings()
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        NameHeader(recorder, sounds, onBack)
        Row(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(Art.friend("bo", Pose.HAPPY)), null, Modifier.weight(0.8f).fillMaxHeight(0.8f))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NameControls(
                    recorder,
                    saveFailed,
                    onRecord = ::record,
                    onStop = stop,
                    onSave = {
                        if (recorder.save(KeepsakeKind.NAME, KeepsakeStore.NAME_FILE, "The name")) {
                            onBack()
                        } else {
                            saveFailed = true
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun MicOffPage(
    sounds: Sounds,
    onBack: () -> Unit,
    onSettings: () -> Unit,
) {
    Page("The microphone is off", sounds, onBack) {
        Words("To record, allow the microphone for Giggle Hollow in your device’s Settings. Stories work as before.")
        Press("Open Settings", "open-settings", Modifier.fillMaxWidth(), Green, onClick = onSettings)
        Press("Not now", "mic-not-now", Modifier.fillMaxWidth(), onClick = onBack)
    }
}

/** The title and back arrow, replaced by the red sign while the microphone is open. */
@Composable
private fun NameHeader(
    recorder: TakeRecorder,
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
        val title = if (recorder.state == TakeState.REVIEW) "Listen first" else "Say the name"
        Words(title, 36, Orange, bold = true, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun NameControls(
    recorder: TakeRecorder,
    saveFailed: Boolean,
    onRecord: () -> Unit,
    onStop: () -> Unit,
    onSave: () -> Unit,
) {
    val wide = Modifier.fillMaxWidth()
    when (recorder.state) {
        TakeState.RECORDING -> {
            Words("Say the name now.", 30)
            Press("■ Stop", "stop", wide, Red, onClick = onStop)
        }

        TakeState.WORKING -> {
            Words("One moment…", 30)
        }

        TakeState.REVIEW -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Press("▶ Play", "listen", Modifier.weight(1f)) { recorder.listen() }
                Press("Record again", "again", Modifier.weight(1f), onClick = onRecord)
            }
            Press("Save", "save", wide, Green, onClick = onSave)
            if (saveFailed) Words("Could not save it. Is the device full?", 20, Red)
            Words("Plays when the home screen opens and after a story.", 18, Soft)
        }

        else -> {
            if (recorder.state == TakeState.NOTHING_HEARD) Words("We did not hear anything. Try again.", 24, Red)
            if (recorder.state == TakeState.FAILED) Words("The recording did not work. Try again.", 24, Red)
            Words("Say your child’s name the way you say it at home. Up to 5 seconds.", 20)
            Words("The microphone is off until you press Record.", 18, Soft)
            Press("● Record", "record", wide, Red, onClick = onRecord)
        }
    }
}

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "28 Dec" for an epoch day (the usual days-to-civil-date arithmetic). */
internal fun shortDate(epochDay: Long): String {
    val z = epochDay + 719_468
    val doe = z.mod(146_097L)
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val day = doy - (153 * mp + 2) / 5 + 1
    val month = if (mp < 10) mp + 3 else mp - 9
    return "$day ${MONTHS[(month - 1).toInt()]}"
}

@Suppress("ReturnCount")
private fun details(stored: StoredKeepsake): String {
    val item = stored.item
    if (stored.broken) return "The file is missing or damaged"
    if (item.kind == KeepsakeKind.DRAWING) return drawingDetails(item)
    val date = item.day?.let { "Recorded ${shortDate(it)} · " }.orEmpty()
    return "$date${item.seconds} s · ${formatBytes(item.bytes)}"
}

/** What a confirmation is about: one item, everything, or turning it all off. */
private sealed interface Ask {
    data class One(
        val item: Keepsake,
    ) : Ask

    data object All : Ask

    data object Off : Ask
}

@Composable
private fun StoredRow(
    stored: StoredKeepsake,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(28.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Words(stored.item.label, 28, bold = true)
            Words(details(stored), 20, if (stored.broken) Red else Soft)
        }
        val (open, tag) = if (stored.item.kind == KeepsakeKind.DRAWING) "View" to "view" else "▶ Play" to "play"
        if (!stored.broken) Press(open, "$tag-${stored.item.file}", color = Green, onClick = onOpen)
        Press("Delete", "delete-${stored.item.file}", color = Red, onClick = onDelete)
    }
}

@Suppress("CyclomaticComplexMethod")
@Composable
private fun StoredPage(
    keepsakes: Keepsakes,
    sounds: Sounds,
    onBack: () -> Unit,
    onTurnedOff: () -> Unit,
) {
    var revision by remember { mutableIntStateOf(0) }
    val items = remember(revision) { keepsakes.store.items() }
    var ask by remember { mutableStateOf<Ask?>(null) }
    var failed by remember { mutableStateOf(false) }
    var viewed by remember { mutableStateOf<Keepsake?>(null) }
    viewed?.let { return DrawingView(keepsakes.store, it, sounds) { viewed = null } }
    Page("What is stored", sounds, onBack) {
        if (items.isEmpty()) {
            Words("Nothing yet. What you record or draw shows up here.")
        } else {
            Words("${formatBytes(items.sumOf { it.item.bytes })} in all", 22, Soft)
        }
        if (failed) Words("Could not delete it. Try again.", 22, Red)
        items.forEach { stored ->
            StoredRow(
                stored,
                onOpen = {
                    val item = stored.item
                    if (item.kind == KeepsakeKind.DRAWING) viewed = item else keepsakes.play(item.file)
                },
                onDelete = { ask = Ask.One(stored.item) },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (items.isNotEmpty()) Press("Delete everything", "delete-all", Modifier.weight(1f)) { ask = Ask.All }
            if (items.isNotEmpty() || keepsakes.store.consented()) {
                Press("Turn off and delete everything", "turn-off", Modifier.weight(1f)) { ask = Ask.Off }
            }
        }
    }
    val asked = ask ?: return
    Confirm(asked, items.size, onKeep = { ask = null }) {
        keepsakes.stopPlaying()
        val ok =
            when (asked) {
                is Ask.One -> keepsakes.store.delete(asked.item.file)
                Ask.All -> keepsakes.store.deleteAll()
                Ask.Off -> keepsakes.store.turnOff()
            }
        ask = null
        failed = !ok
        revision++
        if (ok && asked == Ask.Off) onTurnedOff()
    }
}

@Composable
private fun Confirm(
    ask: Ask,
    count: Int,
    onKeep: () -> Unit,
    onDo: () -> Unit,
) {
    val gone = "There is no copy anywhere, so this can’t be undone."
    val (title, text, yes) =
        when (ask) {
            is Ask.One -> {
                Triple("Delete “${ask.item.label}”?", "It is removed from this device. $gone", "Delete")
            }

            Ask.All -> {
                val what = if (count == 1) "1 item is" else "$count items are"
                Triple("Delete everything?", "$what removed. $gone", "Delete all")
            }

            Ask.Off -> {
                Triple(
                    "Turn off and delete?",
                    "Everything is removed and voices and drawings are switched off. This can’t be undone. You can " +
                        "also remove the microphone and camera permission in your device’s Settings.",
                    "Turn off",
                )
            }
        }
    // The scrim takes the taps meant for the list behind it.
    Box(
        Modifier.fillMaxSize().background(Color(0x99000000)).clickable(onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .padding(16.dp)
                .background(Paper, RoundedCornerShape(28.dp))
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .testTag("confirm"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Words(title, 30, bold = true)
            Words(text, 22)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Press(if (ask is Ask.One) "Keep it" else "Keep them", "keep", Modifier.weight(1f), onClick = onKeep)
                Press(yes, "confirm-yes", Modifier.weight(1f), Red, onClick = onDo)
            }
        }
    }
}
