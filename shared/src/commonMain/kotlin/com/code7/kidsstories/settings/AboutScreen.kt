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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sounds

/**
 * The About screen, visible only after passing the grown-up gate.
 *
 * It shows the app version, credits and licences, the privacy policy summary,
 * the support address, and AI-use wording. No hyperlinks, no web views,
 * no network calls — everything is plain text.
 */
@Suppress("LongMethod", "MaxLineLength", "UnusedParameter", "MayBeConst")
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    sounds: Sounds = NoSounds,
) {
    val fredoka = fredokaFontFamily()
    val ink = Color(0xFF3B2F2F)
    val orange = Color(0xFFE8590C)

    Box(Modifier.fillMaxSize().background(Color(0xFFFFF6E6))) {
        BackButton(sounds, onBack, Modifier.padding(12.dp))

        Column(
            Modifier
                .align(Alignment.Center)
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("About", fontFamily = fredoka, fontWeight = FontWeight.Bold, fontSize = 44.sp, color = orange)

            // Version
            AboutSection(fredoka, ink, orange, "Version") {
                Text("Giggle Hollow 1.0.0", fontFamily = fredoka, fontSize = 22.sp, color = ink)
            }

            // Credits & Licences
            AboutSection(fredoka, ink, orange, "Credits and Licences") {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Andika font — SIL Open Font License 1.1",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                        Text(
                            "Fredoka font — SIL Open Font License 1.1",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                        Text(
                            "Narration voice (Qwen3-TTS VoiceDesign) — Apache License 2.0",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                        Text(
                            "Kotlin, AndroidX, Compose Multiplatform, Okio — Apache License 2.0",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                        Text(
                            "iOS: Skiko (Apache-2.0) and Skia (BSD-3-Clause)",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                        Text(
                            "datastore-preferences-external-protobuf — BSD-3-Clause",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                        Text(
                            "Art, stories, kit/kit.json — Made for this project with AI help, then reviewed and edited.",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                        Text(
                            "Full licence texts are in docs/licenses/RIGHTS.md in the source repository.",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                    }
                }
            }

            // Privacy Policy
            AboutSection(fredoka, ink, orange, "Privacy") {
                SelectionContainer {
                    Text(
                        aboutPrivacyText,
                        fontFamily = fredoka,
                        fontSize = 20.sp,
                        color = ink,
                    )
                }
            }

            // Support
            AboutSection(fredoka, ink, orange, "Support") {
                Text(
                    "support@gigglehollow.com",
                    fontFamily = fredoka,
                    fontSize = 22.sp,
                    color = ink,
                    fontWeight = FontWeight.Medium,
                )
            }

            // AI wording (STORE_COMPLIANCE section 4)
            AboutSection(fredoka, ink, orange, "About AI") {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            aboutStoriesText,
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                        Text(
                            "Voice: The narrator's voice is computer-made. It is not a recording of a real person.",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                        Text(
                            "Art: TODO — art source decision pending task #1348.",
                            fontFamily = fredoka,
                            fontSize = 20.sp,
                            color = ink,
                        )
                    }
                }
            }
        }
    }
}

@Suppress("MayBeConst")
private val aboutPrivacyText =
    "Giggle Hollow collects no personal data. Your child's name is stored only on this device. " +
        "Nothing about your child leaves this device: no accounts, no ads, no tracking, no analytics. " +
        "The app has no network calls unless a grown-up enables story-pack downloads from GitHub Pages, " +
        "which sends only an IP address and request headers to a public file host. " +
        "The narrator's voice is computer-made (Qwen3-TTS, Apache-2.0) and not a recording of a real person."

@Suppress("MayBeConst")
private val aboutStoriesText =
    "Stories: The stories are written with the help of AI and are read and checked by people " +
        "before they appear in the app. The app itself has no chatbot and makes nothing up while a " +
        "child is using it."

@Suppress("UnusedParameter")
@Composable
private fun AboutSection(
    font: androidx.compose.ui.text.font.FontFamily,
    ink: Color,
    orange: Color,
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontFamily = font, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = orange)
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
