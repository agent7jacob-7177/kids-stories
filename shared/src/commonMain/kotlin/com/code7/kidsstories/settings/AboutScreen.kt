@file:Suppress("MagicNumber")

package com.code7.kidsstories.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.home.bounceTap
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.platform.appVersionName
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sounds

/** Where the privacy policy lives (task 1986 publishes the page) and who answers questions. */
internal object AboutInfo {
    const val PRIVACY_URL = "https://agent7jacob.com/privacy/giggle-hollow/"
    const val SUPPORT_EMAIL = "support@agent7jacob.com"
    const val PRIVACY_SUMMARY =
        "Your child's name and play stay on this device. No accounts, no ads, no tracking. " +
            "New stories are downloaded from a public web page, which, like any download, " +
            "lets that page's host see the device's internet address. It sends nothing about your child, " +
            "and a grown-up can switch downloads off in Settings."
    const val STORIES_AI =
        "The stories are written with the help of AI and are read and checked by people before they appear " +
            "in the app. The app itself has no chatbot and makes nothing up while a child is using it."
    const val VOICE_AI = "The narrator's voice is computer-made. It is not a recording of a real person."
}

/** A licence text shipped as `files/licenses/<file>.txt`, with the name About shows for it. */
internal data class LicenceText(
    val file: String,
    val title: String,
)

internal val licenceTexts =
    listOf(
        LicenceText("Apache-2.0", "Apache License 2.0"),
        LicenceText("Andika-OFL", "SIL Open Font License 1.1 (Andika)"),
        LicenceText("Fredoka-OFL", "SIL Open Font License 1.1 (Fredoka)"),
        LicenceText("Protobuf-BSD-3-Clause", "BSD 3-Clause (protobuf)"),
        LicenceText("Skia-BSD-3-Clause", "BSD 3-Clause (Skia)"),
    )

/** The credits, one line per part, as in `docs/licenses/RIGHTS.md`. */
internal val creditLines =
    listOf(
        "Andika (story text font), SIL International. SIL Open Font License 1.1.",
        "Fredoka (title font), The Fredoka Project Authors. SIL Open Font License 1.1.",
        "Narration voice, made offline with the Qwen3-TTS models (VoiceDesign and Base). Apache License 2.0.",
        "Sound effects, synthesised for this app. Our own work.",
        "Kotlin, kotlinx, AndroidX, Compose Multiplatform, Okio, JSpecify, Guava listenablefuture. " +
            "Apache License 2.0.",
        "DataStore's protobuf (datastore-preferences-external-protobuf), Google. BSD 3-Clause.",
        "Skiko (JetBrains, Apache License 2.0) with Skia (Google, BSD 3-Clause), used on iPhone and iPad.",
    )

/**
 * About, reached from Settings and so only past the grown-up gate: the version, the credits with a page for each
 * licence text, a short privacy summary with a button to the full policy (opened by [LocalUriHandler]), the support
 * address as selectable text and the AI wording of `docs/STORE_COMPLIANCE.md` section 4 (stories and voice).
 * [version] is the real app version.
 */
@Suppress("LongMethod")
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onLicence: (file: String) -> Unit,
    sounds: Sounds = NoSounds,
    version: String = appVersionName(),
) {
    val fredoka = fredokaFontFamily()
    val uri = LocalUriHandler.current
    Box(Modifier.fillMaxSize().background(Color(0xFFFFF6E6)).testTag("about-screen")) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "About",
                modifier = Modifier.semantics { heading() },
                fontFamily = fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = 44.sp,
                color = Orange,
            )
            AboutSection("Version") { AboutText("Giggle Hollow $version", 22) }
            AboutSection("Credits") {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { creditLines.forEach { AboutText(it) } }
                }
            }
            AboutSection("Licences") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    licenceTexts.forEach { l ->
                        AboutButton(l.title, "licence-${l.file}", sounds) { onLicence(l.file) }
                    }
                }
            }
            AboutSection("Privacy") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AboutText(AboutInfo.PRIVACY_SUMMARY)
                    AboutButton("Privacy policy", "privacy-button", sounds) { uri.openUri(AboutInfo.PRIVACY_URL) }
                }
            }
            AboutSection("Support") {
                SelectionContainer { AboutText(AboutInfo.SUPPORT_EMAIL, 22) }
            }
            AboutSection("About AI") {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AboutText(AboutInfo.STORIES_AI)
                        AboutText(AboutInfo.VOICE_AI)
                    }
                }
            }
        }
        // Last, so it stays above the scrolling column when a narrow window makes them overlap.
        BackButton(sounds, onBack, Modifier.padding(12.dp))
    }
}

@Composable
private fun AboutText(
    text: String,
    size: Int = 20,
) {
    Text(text, fontFamily = fredokaFontFamily(), fontSize = size.sp, color = Ink)
}

@Composable
private fun AboutButton(
    label: String,
    tag: String,
    sounds: Sounds,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .testTag(tag)
            .bounceTap(sounds, label, onClick = onClick)
            .background(Color(0xFFFFE9C9), RoundedCornerShape(24.dp))
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            label,
            modifier = Modifier.clearAndSetSemantics {},
            fontFamily = fredokaFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = Ink,
        )
    }
}

@Composable
private fun AboutSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            fontFamily = fredokaFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            color = Orange,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(16.dp))
                .padding(16.dp),
        ) {
            content()
        }
    }
}
