@file:Suppress("MagicNumber")

package com.code7.kidsstories.keepsakes

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.settings.Orange
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import org.jetbrains.compose.resources.painterResource

/** The child's choice before a story that has a recording: the family voice or the narrator. Nothing records here. */
@Composable
fun WhoReads(
    sounds: Sounds,
    onPick: (family: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(sounds, onBack)
            Words("Who reads?", 36, Orange, bold = true, modifier = Modifier.padding(start = 12.dp))
        }
        Row(Modifier.weight(1f).fillMaxWidth().padding(16.dp), Arrangement.spacedBy(24.dp)) {
            listOf(true, false).forEach { family ->
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag(if (family) "reads-family" else "reads-narrator")
                        .background(Color.White, RoundedCornerShape(28.dp))
                        .clickable {
                            sounds.play(Sfx.POP)
                            onPick(family)
                        }.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.weight(1f), Alignment.Center) {
                        val friend = if (family) "bo" else "olive"
                        Image(painterResource(Art.friend(friend, Pose.HAPPY)), null, Modifier.fillMaxSize(0.8f))
                    }
                    Words(if (family) "My family" else "Narrator", 32, bold = true)
                }
            }
        }
    }
}
