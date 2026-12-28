@file:Suppress("MagicNumber")

package com.code7.kidsstories.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.home.bounceTap
import com.code7.kidsstories.sound.Sounds

/** The round white back arrow of the prototype's `.hbtn.back`, with a 96 dp touch area. */
@Composable
internal fun BackButton(
    sounds: Sounds,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.size(96.dp).bounceTap(sounds, "Back", onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(58.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                "←",
                fontSize = 34.sp,
                color = Color(0xFFE8590C),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

/** The prototype's `.bigbtn`: a wide rounded button in blue (default) or orange. */
@Composable
internal fun BigButton(
    label: String,
    sounds: Sounds,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF4D96FF),
) {
    Box(
        modifier
            .bounceTap(sounds, label, onClick = onClick)
            .background(color, RoundedCornerShape(50))
            .padding(horizontal = 36.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontFamily = fredokaFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            color = Color.White,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
