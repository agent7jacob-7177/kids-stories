@file:Suppress("MagicNumber")

package com.code7.kidsstories.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.home.bounceTap
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.pack.FamilyImportResult
import com.code7.kidsstories.pack.rememberPackFilePicker
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.launch

internal val Ink = Color(0xFF3B2F2F)
internal val Orange = Color(0xFFE8590C)

/**
 * Settings for grown-ups: the child's name (letters, spaces, hyphens and apostrophes, at most 20; empty means
 * "friend"), the sound switch, story downloads (on or off, Wi-Fi only, storage used, check now, remove downloaded
 * stories after a confirm; only when [downloads] is given), the way to About, and a note on what the app sends.
 * Every change is saved at once. Every
 * control is at least 96 dp tall, bounces and plays POP through [sounds] (a switch that turns sound off is silent).
 *
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    sounds: Sounds = NoSounds,
    onAbout: () -> Unit = {},
    downloads: StoryDownloads? = null,
    family: FamilyPacks? = null,
    /** The system file picker; a test passes a stand-in. */
    rememberPicker: @Composable (String, (String?) -> Unit) -> () -> Unit = { target, done ->
        rememberPackFilePicker(target, done)
    },
) {
    val fredoka = fredokaFontFamily()
    Box(Modifier.fillMaxSize().background(Color(0xFFFFF6E6))) {
        Column(
            Modifier.align(Alignment.Center).width(640.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Grown-ups", fontFamily = fredoka, fontWeight = FontWeight.Bold, fontSize = 52.sp, color = Orange)
            NameField(settings, sounds)
            SoundSwitch(settings, sounds)
            if (downloads != null) DownloadsSection(settings, downloads, sounds)
            if (family != null) FamilySection(family, sounds, rememberPicker)

            // About button
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .testTag("about-button")
                    .bounceTap(sounds, "About") { onAbout() }
                    .background(Color.White, RoundedCornerShape(28.dp))
                    .padding(horizontal = 28.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    "About",
                    fontFamily = fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    color = Ink,
                )
            }

            Text(
                privacyNote(settings.downloadsOn),
                fontFamily = fredoka,
                fontSize = 22.sp,
                color = Color(0xFF6B5B5B),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).testTag("privacy-note"),
            )
        }
        // Last, so it stays above the scrolling column when a narrow window makes them overlap.
        BackButton(sounds, onBack, Modifier.padding(12.dp))
    }
}

@Composable
private fun NameField(
    settings: AppSettings,
    sounds: Sounds,
) {
    val fredoka = fredokaFontFamily()
    // What is typed, which may end in a space; what is saved is the cleaned name.
    var typed by remember { mutableStateOf(settings.childName) }
    val bounce = remember { Animatable(1f) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (focused) {
            sounds.play(Sfx.POP)
            bounce.animateTo(1.06f, tween(90))
            bounce.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Child's name", fontFamily = fredoka, fontSize = 24.sp, color = Ink, fontWeight = FontWeight.Bold)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .graphicsLayer {
                    scaleX = bounce.value
                    scaleY = bounce.value
                }.background(Color.White, RoundedCornerShape(28.dp))
                .border(4.dp, if (focused) Orange else Color(0xFFE6D5B8), RoundedCornerShape(28.dp))
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = typed,
                onValueChange = {
                    typed = typedChildName(it)
                    settings.childName = typed
                },
                singleLine = true,
                textStyle =
                    TextStyle(
                        fontFamily = fredoka,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        color = Ink,
                    ),
                cursorBrush = SolidColor(Orange),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("name-field")
                        .onFocusChanged { focused = it.isFocused },
            )
        }
    }
}

@Composable
private fun SoundSwitch(
    settings: AppSettings,
    sounds: Sounds,
) = SwitchRow("Sound", settings.soundOn, "sound-switch", sounds) {
    settings.soundOn = !settings.soundOn
    sounds.play(Sfx.POP)
}

/** A white row with a label and an on/off switch, at least 96 dp tall; the pop is played by [onToggle]. */
@Composable
private fun SwitchRow(
    label: String,
    on: Boolean,
    tag: String,
    sounds: Sounds,
    dim: Boolean = false,
    onToggle: () -> Unit,
) {
    val fredoka = fredokaFontFamily()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .testTag(tag)
            // Play the pop after the change, so turning sound on is heard and turning it off is silent.
            .bounceTap(sounds, label, sound = null, onClick = onToggle)
            .semantics { stateDescription = if (on) "on" else "off" }
            .graphicsLayer { alpha = if (dim) 0.55f else 1f }
            .background(Color.White, RoundedCornerShape(28.dp))
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontFamily = fredoka, fontWeight = FontWeight.Bold, fontSize = 36.sp, color = Ink)
        Box(
            Modifier
                .size(width = 120.dp, height = 64.dp)
                .background(if (on) Color(0xFF6BCB77) else Color(0xFFC9C2B4), RoundedCornerShape(50))
                .padding(6.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(52.dp).background(Color.White, CircleShape))
        }
    }
}

/** The note under the controls. True to what the app does: it fetches stories and sends nothing about the child. */
internal fun privacyNote(downloadsOn: Boolean): String =
    if (downloadsOn) {
        "The app fetches new stories from a public web page and sends nothing about your child: no name, no play, " +
            "no account. Like any web page, it can see the device's internet address. No ads, no tracking."
    } else {
        "Downloads are off, so the app is not using the internet at all. Your child's name and play stay on this " +
            "device. No accounts, no ads, no tracking."
    }

/** What the grown-up reads about removing stories; the two cases differ in whether they may come back. */
internal fun removeWarning(downloadsOn: Boolean): String =
    "This deletes the stories that were downloaded. The stories that came with the app, your child's name and " +
        "which stories they have read stay. " +
        if (downloadsOn) {
            "Deleted stories can download again in about a day. To keep them gone, switch downloads off first."
        } else {
            "Downloads are off, so they will not come back unless you switch downloads on."
        }

private fun CheckOutcome.message(): String =
    when (this) {
        CheckOutcome.NEW_STORIES -> "New stories were added."
        CheckOutcome.UP_TO_DATE -> "No new stories right now."
        CheckOutcome.OFF -> "Downloads are off."
        CheckOutcome.WAITING_FOR_WIFI -> "Waiting for Wi-Fi."
        CheckOutcome.BUSY -> "Already checking."
        CheckOutcome.FAILED -> "Could not reach the stories. Nothing changed."
    }

@Suppress("LongMethod")
@Composable
private fun DownloadsSection(
    settings: AppSettings,
    downloads: StoryDownloads,
    sounds: Sounds,
) {
    val fredoka = fredokaFontFamily()
    val scope = rememberCoroutineScope()
    var used by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(downloads) { used = downloads.usedBytes() }
    val on = settings.downloadsOn
    Column(verticalArrangement = Arrangement.spacedBy(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SwitchRow("Download stories", on, "downloads-switch", sounds) {
            settings.downloadsOn = !settings.downloadsOn
            message = null
            sounds.play(Sfx.POP)
        }
        SwitchRow("Wi-Fi only", settings.wifiOnly, "wifi-switch", sounds, dim = !on) {
            settings.wifiOnly = !settings.wifiOnly
            sounds.play(Sfx.POP)
        }
        Text(
            used?.let { "Downloaded stories use ${formatBytes(it)}." } ?: "Counting stories…",
            fontFamily = fredoka,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            color = Ink,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).testTag("storage-used"),
        )
        ActionRow("Check for new stories", "check-now", sounds, enabled = on && !busy) {
            busy = true
            message = "Checking…"
            scope.launch {
                message = downloads.checkNow().message()
                used = downloads.usedBytes()
                busy = false
            }
        }
        message?.let {
            Text(
                it,
                fontFamily = fredoka,
                fontSize = 24.sp,
                color = Ink,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).testTag("download-message"),
            )
        }
        ActionRow("Remove downloaded stories", "remove-downloads", sounds, enabled = !busy) { confirming = true }
        if (confirming) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .testTag("remove-confirm")
                    .background(Color(0xFFFFE3D3), RoundedCornerShape(28.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "Remove all downloaded stories?",
                    fontFamily = fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    color = Ink,
                )
                Text(removeWarning(on), fontFamily = fredoka, fontSize = 24.sp, color = Ink)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.weight(1f)) {
                        ActionRow("Remove", "remove-yes", sounds, enabled = !busy) {
                            busy = true
                            scope.launch {
                                val ok = downloads.removeDownloaded()
                                message = if (ok) "Downloaded stories removed." else "Could not remove them."
                                used = downloads.usedBytes()
                                confirming = false
                                busy = false
                            }
                        }
                    }
                    Box(Modifier.weight(1f)) { ActionRow("Keep them", "remove-no", sounds) { confirming = false } }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    label: String,
    tag: String,
    sounds: Sounds,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val fredoka = fredokaFontFamily()
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .testTag(tag)
            .bounceTap(sounds, label) { if (enabled) onClick() }
            .semantics { if (!enabled) disabled() }
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .background(Color.White, RoundedCornerShape(28.dp))
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(label, fontFamily = fredoka, fontWeight = FontWeight.Bold, fontSize = 32.sp, color = Ink)
    }
}

/**
 * "Add a story pack" (task 1974): a family pack from a file. Behind the gate like the rest of settings. A file that was
 * opened or AirDropped into the app waits here for a yes; only this screen imports it.
 */
@Suppress("LongMethod")
@Composable
private fun FamilySection(
    family: FamilyPacks,
    sounds: Sounds,
    rememberPicker: @Composable (String, (String?) -> Unit) -> () -> Unit,
) {
    val fredoka = fredokaFontFamily()
    val scope = rememberCoroutineScope()
    val revision by family.revision.collectAsState()
    val pending by family.pending.collectAsState()
    var info by remember { mutableStateOf<FamilyPackInfo?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(family, revision) { info = family.info() }

    fun add(path: String) {
        busy = true
        message = "Checking the pack…"
        scope.launch {
            message =
                when (val r = family.importFile(path)) {
                    is FamilyImportResult.Added -> "Added ${r.name}: ${r.stories} stories."
                    is FamilyImportResult.Refused -> "Could not add this pack: ${r.reason}. Nothing was changed."
                }
            busy = false
        }
    }
    val pick =
        rememberPicker(family.incomingPath) { path ->
            if (path ==
                null
            ) {
                message = FILE_UNREADABLE
            } else {
                add(path)
            }
        }
    Column(verticalArrangement = Arrangement.spacedBy(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        pending?.let { waiting ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .testTag("family-pending")
                    .background(Color(0xFFE3F4E8), RoundedCornerShape(28.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "A story pack was opened in this app. Add it?",
                    fontFamily = fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    color = Ink,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.weight(1f)) {
                        ActionRow("Add it", "family-pending-add", sounds, enabled = !busy) { add(waiting) }
                    }
                    Box(Modifier.weight(1f)) {
                        ActionRow("Not now", "family-pending-no", sounds, enabled = !busy) { family.discardPending() }
                    }
                }
            }
        }
        ActionRow("Add a story pack", "family-add", sounds, enabled = !busy) { pick() }
        Text(
            "Choose a story pack file (.ghpack). It is checked first, kept on this device only and never uploaded.",
            fontFamily = fredoka,
            fontSize = 22.sp,
            color = Color(0xFF6B5B5B),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).testTag("family-note"),
        )
        info?.let {
            Text(
                "Story pack: ${it.name}\n${it.stories} ${if (it.stories == 1) "story" else "stories"}, ${formatBytes(
                    it.bytes,
                )}",
                fontFamily = fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = Ink,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).testTag("family-info"),
            )
            ActionRow("Remove this story pack", "family-remove", sounds, enabled = !busy) { confirming = true }
        }
        message?.let {
            Text(
                it,
                fontFamily = fredoka,
                fontSize = 24.sp,
                color = Ink,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).testTag("family-message"),
            )
        }
        if (confirming && info != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .testTag("family-remove-confirm")
                    .background(Color(0xFFFFE3D3), RoundedCornerShape(28.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "Remove this story pack?",
                    fontFamily = fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    color = Ink,
                )
                Text(
                    "Its stories are deleted from this device. The stories that came with the app and the downloaded " +
                        "stories stay. You can add the file again later.",
                    fontFamily = fredoka,
                    fontSize = 24.sp,
                    color = Ink,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.weight(1f)) {
                        ActionRow("Remove", "family-remove-yes", sounds, enabled = !busy) {
                            busy = true
                            scope.launch {
                                message = if (family.remove()) "Story pack removed." else "Could not remove it."
                                confirming = false
                                busy = false
                            }
                        }
                    }
                    Box(Modifier.weight(1f)) { ActionRow("Keep it", "family-remove-no", sounds) { confirming = false } }
                }
            }
        }
    }
}

@Suppress("TopLevelPropertyNaming")
private const val FILE_UNREADABLE = "Could not read that file. Nothing was changed."
