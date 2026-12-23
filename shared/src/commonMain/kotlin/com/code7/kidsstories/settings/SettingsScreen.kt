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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds

private val Ink = Color(0xFF3B2F2F)
private val Orange = Color(0xFFE8590C)

/**
 * Settings for grown-ups: the child's name (letters, spaces, hyphens and apostrophes, at most 20; empty means
 * "friend"), the sound switch, and a note that nothing leaves the device. Every change is saved at once. Every
 * control is at least 96 dp tall, bounces and plays POP through [sounds] (a switch that turns sound off is silent).
 *
 * Also provides buttons to open the About screen and the Privacy Policy, both behind the gate.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    sounds: Sounds = NoSounds,
    onAbout: () -> Unit = {},
    onPrivacyPolicy: () -> Unit = {},
) {
    val fredoka = fredokaFontFamily()
    Box(Modifier.fillMaxSize().background(Color(0xFFFFF6E6))) {
        BackButton(sounds, onBack, Modifier.padding(12.dp))
        Column(
            Modifier.align(Alignment.Center).width(640.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Grown-ups", fontFamily = fredoka, fontWeight = FontWeight.Bold, fontSize = 52.sp, color = Orange)
            NameField(settings, sounds)
            SoundSwitch(settings, sounds)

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

            // Privacy Policy button
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .testTag("privacy-button")
                    .bounceTap(sounds, "Privacy Policy") { onPrivacyPolicy() }
                    .background(Color.White, RoundedCornerShape(28.dp))
                    .padding(horizontal = 28.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    "Privacy Policy",
                    fontFamily = fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = 36.sp,
                    color = Ink,
                )
            }

            Text(
                "Everything stays on this device. Nothing is sent anywhere: no accounts, no ads, no tracking.",
                fontFamily = fredoka,
                fontSize = 22.sp,
                color = Color(0xFF6B5B5B),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            )
        }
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
) {
    val fredoka = fredokaFontFamily()
    val on = settings.soundOn
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .testTag("sound-switch")
            // Play the pop after the change, so turning sound on is heard and turning it off is silent.
            .bounceTap(sounds, "Sound", sound = null) {
                settings.soundOn = !settings.soundOn
                sounds.play(Sfx.POP)
            }.semantics { stateDescription = if (on) "on" else "off" }
            .background(Color.White, RoundedCornerShape(28.dp))
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Sound", fontFamily = fredoka, fontWeight = FontWeight.Bold, fontSize = 36.sp, color = Ink)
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
