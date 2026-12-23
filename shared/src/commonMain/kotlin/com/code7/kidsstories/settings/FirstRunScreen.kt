@file:Suppress("MagicNumber")

package com.code7.kidsstories.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.home.bounceTap
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sounds

private object FirstRunConst {
    const val COMPACT_HEIGHT_DP = 480
}

/**
 * The first time the app opens (task 1984): a short screen for the grown-up with one field for the child's name, one
 * button to save it and one way to skip. It has no grown-up question, no link and nothing to read: the name stays on
 * this device. [onDone] gets the typed name; a skip gets an empty one, which means "friend". Taller than the screen
 * with the keyboard up? It scrolls, and on a short (phone) window the field and the buttons share one row.
 */
@Composable
fun FirstRunScreen(
    onDone: (String) -> Unit,
    sounds: Sounds = NoSounds,
) {
    val fredoka = fredokaFontFamily()
    var typed by remember { mutableStateOf("") }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFFFFF6E6)).imePadding()) {
        val compact = maxHeight < FirstRunConst.COMPACT_HEIGHT_DP.dp
        Column(
            Modifier
                .align(Alignment.Center)
                .widthIn(max = if (compact) 760.dp else 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "For a grown-up: what is your child's name?",
                fontFamily = fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 22.sp else 30.sp,
                color = Orange,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("first-run-title"),
            )
            if (!compact) {
                Text(
                    "The stories will use it. It stays on this device. You can change it later in Settings.",
                    fontFamily = fredoka,
                    fontSize = 20.sp,
                    color = Ink,
                    textAlign = TextAlign.Center,
                )
            }
            val save = { onDone(typed) }
            val skip = { onDone("") }
            if (compact) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NameBox(typed, { typed = it }, save, Modifier.weight(1f))
                    PillButton("Save", Orange, Color.White, sounds, save, Modifier.testTag("first-run-save"))
                    PillButton("Skip", Color.White, Ink, sounds, skip, Modifier.testTag("first-run-skip"))
                }
            } else {
                NameBox(typed, { typed = it }, save, Modifier.fillMaxWidth())
                PillButton("Save", Orange, Color.White, sounds, save, Modifier.fillMaxWidth().testTag("first-run-save"))
                PillButton("Skip", Color.White, Ink, sounds, skip, Modifier.fillMaxWidth().testTag("first-run-skip"))
            }
        }
    }
}

@Composable
private fun NameBox(
    value: String,
    onChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier,
) {
    val fredoka = fredokaFontFamily()
    var focused by remember { mutableStateOf(false) }
    // The whole box is the field, so a tap anywhere in it (64 dp high) opens the keyboard.
    BasicTextField(
        value = value,
        onValueChange = { onChange(typedChildName(it)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        textStyle = TextStyle(fontFamily = fredoka, fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Ink),
        cursorBrush = SolidColor(Orange),
        modifier =
            modifier
                .heightIn(min = 64.dp)
                .background(Color.White, RoundedCornerShape(24.dp))
                .border(4.dp, if (focused) Orange else Color(0xFFE6D5B8), RoundedCornerShape(24.dp))
                .padding(horizontal = 20.dp)
                .testTag("first-run-name")
                .onFocusChanged { focused = it.isFocused },
        decorationBox = { field ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text("Name", fontFamily = fredoka, fontSize = 28.sp, color = Color(0xFF6B5B5B))
                }
                field()
            }
        },
    )
}

@Composable
private fun PillButton(
    label: String,
    background: Color,
    textColor: Color,
    sounds: Sounds,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier
            .heightIn(min = 64.dp)
            .bounceTap(sounds, label, onClick = onClick)
            .background(background, RoundedCornerShape(50))
            .border(3.dp, Color(0xFFE6D5B8), RoundedCornerShape(50))
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = fredokaFontFamily(), fontWeight = FontWeight.Bold, fontSize = 26.sp, color = textColor)
    }
}
