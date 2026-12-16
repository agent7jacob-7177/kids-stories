@file:Suppress("MagicNumber")

package com.code7.kidsstories.end

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.nav.BigButton
import com.code7.kidsstories.sound.NoSounds

/**
 * The end of a story: "The End", how many ways it can go the child has found, read again and home. Stub from task
 * 1337 (no friends row, dots or tomorrow card); task 1338 fills it.
 *
 * [path] is the way this reading went, [pathsFound] every way found so far (it includes [path]) and [allPaths] every
 * way the story can go, as in `engine/Paths.kt`.
 */
@Suppress("LongParameterList")
@Composable
fun EndScreen(
    story: Story,
    path: String,
    pathsFound: Set<String>,
    allPaths: List<String>,
    onReadAgain: () -> Unit,
    onHome: () -> Unit,
) {
    val fredoka = fredokaFontFamily()
    Box(Modifier.fillMaxSize().background(Color(0xFF3A3354)), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .width(600.dp)
                .background(Color(0xFFFFFBF3), RoundedCornerShape(40.dp))
                .padding(horizontal = 30.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "The End",
                fontFamily = fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = 64.sp,
                color = Color(0xFFE8590C),
            )
            Text(
                story.title,
                fontFamily = fredoka,
                fontSize = 28.sp,
                color = Color(0xFF3B2F2F),
                textAlign = TextAlign.Center,
            )
            val found = (pathsFound + path).size
            Text(
                "You found $found of ${allPaths.size} ways this story can go",
                fontFamily = fredoka,
                fontSize = 24.sp,
                color = Color(0xFF3B2F2F),
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                BigButton("Read again", NoSounds, onReadAgain)
                BigButton("Home", NoSounds, onHome, color = Color(0xFFFF9F43))
            }
        }
    }
}
