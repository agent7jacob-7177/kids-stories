@file:Suppress("MagicNumber")

package com.code7.kidsstories.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.andikaFontFamily
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.resources.Res
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sounds

/** One licence text, [file] being a name from [licenceTexts], read from `files/licenses/<file>.txt` and scrollable. */
@Composable
fun LicenceScreen(
    file: String,
    onBack: () -> Unit,
    sounds: Sounds = NoSounds,
) {
    val title = licenceTexts.firstOrNull { it.file == file }?.title ?: file
    val text by produceState("") {
        value = runCatching { Res.readBytes("files/licenses/$file.txt").decodeToString() }.getOrDefault("")
    }
    Box(Modifier.fillMaxSize().background(Color(0xFFFFF6E6)).testTag("licence-screen")) {
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 720.dp)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                title,
                fontFamily = fredokaFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                color = Orange,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 72.dp).semantics { heading() },
            )
            Text(
                text,
                fontFamily = andikaFontFamily(),
                fontSize = 16.sp,
                color = Ink,
                modifier =
                    Modifier
                        .padding(top = 12.dp)
                        .weight(1f, fill = false)
                        .background(Color.White, RoundedCornerShape(16.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                        .testTag("licence-text"),
            )
        }
        // Last, so it stays above the scrolling column when a narrow window makes them overlap.
        BackButton(sounds, onBack, Modifier.padding(12.dp))
    }
}
