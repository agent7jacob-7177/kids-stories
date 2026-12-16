@file:Suppress("MagicNumber")

package com.code7.kidsstories.end

import androidx.compose.foundation.background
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
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.sound.Sounds

/**
 * The Animal Friends book. Stub from task 1337: a title, the names of the friends [met] and a back button; task 1338
 * draws the friends and plays their sound when tapped.
 */
@Composable
fun FriendsBook(
    kit: Kit,
    met: Set<String>,
    sounds: Sounds,
    onBack: () -> Unit,
) {
    val fredoka = fredokaFontFamily()
    Box(Modifier.fillMaxSize().background(Color(0xFFFFF6E6))) {
        BackButton(sounds, onBack, Modifier.padding(12.dp))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Animal Friends",
                fontFamily = fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = 52.sp,
                color = Color(0xFFE8590C),
            )
            val names =
                kit.friends
                    .filterKeys { it in met }
                    .values
                    .joinToString(", ") { it.name }
            Text(names.ifEmpty { "No friends yet" }, fontFamily = fredoka, fontSize = 28.sp, color = Color(0xFF3B2F2F))
        }
    }
}
