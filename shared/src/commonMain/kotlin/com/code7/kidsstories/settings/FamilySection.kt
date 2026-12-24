@file:Suppress("MagicNumber")

package com.code7.kidsstories.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.pack.FamilyImportResult
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.launch

/**
 * "Add a story pack" (task 1974): a family pack from a file. Behind the gate like the rest of settings. A file that was
 * opened or AirDropped into the app waits here for a yes; only this screen imports it.
 */
@Suppress("LongMethod")
@Composable
internal fun FamilySection(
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
    val messageView = remember { BringIntoViewRequester() }
    LaunchedEffect(family, revision) { info = family.info() }
    // The result sits low on the page: scroll it into view whenever it changes (task 2285).
    LaunchedEffect(message, info) { if (message != null) messageView.bringIntoView() }

    fun add(path: String) {
        busy = true
        message = "Checking the pack…"
        scope.launch {
            message =
                when (val r = family.importFile(path)) {
                    is FamilyImportResult.Added -> "Added ${r.name}: ${storyCount(r.stories)}."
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
                "Story pack: ${it.name}\n${storyCount(it.stories)}, ${formatBytes(it.bytes)}",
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
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .bringIntoViewRequester(messageView)
                        .testTag("family-message"),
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

private fun storyCount(n: Int): String = if (n == 1) "1 story" else "$n stories"

@Suppress("TopLevelPropertyNaming")
private const val FILE_UNREADABLE = "Could not read that file. Nothing was changed."
