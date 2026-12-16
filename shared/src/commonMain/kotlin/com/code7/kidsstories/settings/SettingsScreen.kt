@file:Suppress("MagicNumber")

package com.code7.kidsstories.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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

/**
 * Settings for grown-ups. Stub from task 1337: it shows the two settings and a back button; task 1340 makes them
 * editable and persistent.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
) {
    val fredoka = fredokaFontFamily()
    Box(Modifier.fillMaxSize().background(Color(0xFFFFF6E6))) {
        BackButton(NoSounds, onBack, Modifier.padding(12.dp))
        Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "Grown-ups",
                fontFamily = fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = 52.sp,
                color = Color(0xFFE8590C),
            )
            Text(
                "Child's name: ${settings.childName}",
                fontFamily = fredoka,
                fontSize = 28.sp,
                color = Color(0xFF3B2F2F),
            )
            Text(
                "Sound: ${if (settings.soundOn) "on" else "off"}",
                fontFamily = fredoka,
                fontSize = 28.sp,
                color = Color(0xFF3B2F2F),
            )
        }
    }
}
