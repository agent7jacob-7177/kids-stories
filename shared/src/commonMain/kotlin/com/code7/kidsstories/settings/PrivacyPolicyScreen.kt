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
 * The privacy policy screen, visible only after passing the grown-up gate.
 *
 * No web links, no network calls — the policy is shown inline as plain text.
 */
@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    sounds: Sounds = NoSounds,
) {
    val fredoka = fredokaFontFamily()
    val ink = Color(0xFF3B2F2F)
    val orange = Color(0xFFE8590C)
    val policyText = buildPolicyText()

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFFFF6E6)),
    ) {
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
            Text(
                "Privacy Policy",
                fontFamily = fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = 44.sp,
                color = orange,
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                SelectionContainer {
                    Text(policyText, fontFamily = fredoka, fontSize = 20.sp, color = ink)
                }
            }
        }
    }
}

private fun buildPolicyText(): String =
    "Giggle Hollow — Privacy Policy\n" +
        "Last updated: 2026-12-22\n" +
        "\n" +
        "Giggle Hollow is a children's story app for tablets. " +
        "We believe that children's privacy matters.\n" +
        "\n" +
        "What we collect\n" +
        "We do not collect any personal information from or about your child. " +
        "The app stores your child's name only on the device, and it is never " +
        "sent anywhere. We do not use analytics, advertising, crash reporting, " +
        "or any third-party SDKs.\n" +
        "\n" +
        "What the app does\n" +
        "The app reads and displays pre-written stories on the device. " +
        "If a grown-up enables story-pack downloads, the app fetches story " +
        "files from GitHub Pages using plain HTTPS requests. These requests " +
        "carry no identifiers, cookies, or personal data. The only information " +
        "that GitHub can see is an IP address and the time of the request, " +
        "as with any public web page.\n" +
        "\n" +
        "Data storage\n" +
        "All data stays on the device. There are no accounts, no cloud sync, " +
        "and no data shared with any third party.\n" +
        "\n" +
        "COPPA and children's privacy laws\n" +
        "Because Giggle Hollow collects no personal information, it does not " +
        "trigger most requirements under the Children's Online Privacy " +
        "Protection Act (COPPA). The app is designed for children ages 4–6 " +
        "and contains no advertising, social features, or user-generated content.\n" +
        "\n" +
        "Contact\n" +
        "If you have questions about this policy, contact us at " +
        "support@gigglehollow.com."
