package com.code7.kidsstories

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.narration.platformNarrator
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.platformSounds
import kotlin.math.abs
import kotlin.math.max

private object AppConst {
    const val CHILD_NAME = "Aditi"
    const val TITLE_HEIGHT_DP = 96
}

/** Warm paper background of every screen. */
internal val PaperColor = Color(0xFFFFF5DF)
private val InkColor = Color(0xFF3B2A1A)

/** Placeholder home screen: the app title and the titles of the bundled stories; a title opens that story. */
@Suppress("LongMethod")
@Composable
fun App() {
    var stories by remember { mutableStateOf<List<Story>>(emptyList()) }
    var kit by remember { mutableStateOf<Kit?>(null) }
    var playing by remember { mutableStateOf<Story?>(null) }
    val progress = remember { InMemoryProgressStore() }
    val titleBounds = remember { mutableMapOf<Int, Rect>() }
    LaunchedEffect(Unit) {
        val repository = ContentRepository()
        kit = repository.kit()
        stories = repository.storyIds().map { repository.story(it) }
    }

    val story = playing
    val loadedKit = kit
    if (story != null && loadedKit != null) {
        // Made when a story opens, not before: the platform voice and sounds need the Android context.
        val narrator = remember { platformNarrator() }
        val sounds = remember { platformSounds() }
        StoryScreen(
            story = story,
            kit = loadedKit,
            narrator = narrator,
            sounds = sounds,
            progress = progress,
            childName = AppConst.CHILD_NAME,
            onEnd = { playing = null },
        )
        return
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(PaperColor)
                .pointerInput(stories) {
                    // Every title is a touch target of at least 96 dp, whatever its drawn size: the nearest one wins.
                    detectTapGestures { at ->
                        val min = AppConst.TITLE_HEIGHT_DP.dp.toPx()
                        titleBounds.entries
                            .filter { (_, r) ->
                                abs(at.y - r.center.y) <= max(r.height, min) / 2 &&
                                    at.x in r.left - min..r.right + min
                            }.minByOrNull { (_, r) -> abs(at.y - r.center.y) }
                            ?.let { playing = stories[it.key] }
                    }
                }.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Giggle Hollow", color = InkColor, fontSize = 56.sp, fontWeight = FontWeight.Bold)
        stories.forEachIndexed { i, s ->
            Text(
                s.title,
                color = InkColor,
                fontSize = 28.sp,
                modifier =
                    Modifier.onGloballyPositioned {
                        titleBounds[i] =
                            Rect(it.positionInParent(), it.size.toSize())
                    },
            )
        }
    }
}
