@file:Suppress("MagicNumber", "TooManyFunctions")

package com.code7.kidsstories.keepsakes

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.content.KitFriend
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.content.displayName
import com.code7.kidsstories.engine.fillIns
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/** A white row with a friend's picture, two lines and what can be done. */
@Composable
private fun FriendRow(
    friend: String,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(28.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(painterResource(Art.friend(friend, Pose.HAPPY)), null, Modifier.size(64.dp))
        Column(Modifier.weight(1f)) {
            Words(title, 26, bold = true)
            Words(detail, 20, Soft)
        }
        actions()
    }
}

/** Screen 9: which story to read, and how much of each is recorded. */
@Composable
internal fun StoriesPage(
    keepsakes: Keepsakes,
    stories: List<Story>,
    sounds: Sounds,
    onBack: () -> Unit,
    onStory: (String) -> Unit,
) {
    val recorded =
        remember(stories) {
            keepsakes.store
                .items()
                .filter { !it.broken }
                .map { it.item.file }
                .toSet()
        }
    Page("Read a story", sounds, onBack) {
        stories.forEach { story ->
            val done = story.pages.count { KeepsakeStore.pageFile(story.id, it.id) in recorded }
            val detail = if (done == 0) "Narrator reads it" else "$done of ${story.pages.size} pages in your voice"
            val tap = Modifier.testTag("story-${story.id}").clickable { onStory(story.id) }
            FriendRow(story.cast.firstOrNull() ?: "bo", story.title, detail, tap) { Words("›", 36, Soft) }
        }
    }
}

private fun firstUnrecorded(
    keepsakes: Keepsakes,
    story: Story,
): Int =
    maxOf(0, story.pages.indexOfFirst { keepsakes.store.playable(KeepsakeStore.pageFile(story.id, it.id)) == null })

/** Screens 10 to 12: one page at a time, its words large, while it is recorded. */
@Composable
internal fun PagesPage(
    keepsakes: Keepsakes,
    story: Story,
    childName: String?,
    narrator: Narrator,
    mic: MicAccess,
    sounds: Sounds,
    onBack: () -> Unit,
    onHome: () -> Unit,
) {
    // Opens at the first page that has no recording yet.
    var index by rememberSaveable(story.id) { mutableIntStateOf(firstUnrecorded(keepsakes, story)) }
    val page = story.pages[index.coerceIn(story.pages.indices)]
    val file = KeepsakeStore.pageFile(story.id, page.id)
    // A colour is only picked while the child plays, so its place is marked.
    val text = fillIns(page.text, childName, "(colour)")
    val scope = rememberCoroutineScope()
    val rate = if (story.mode == StoryMode.BEDTIME) Limits.BEDTIME_RATE else 1f

    fun hush() {
        narrator.stop()
        keepsakes.stopPlaying()
    }

    fun turn(by: Int) {
        hush()
        index = (index + by).coerceIn(story.pages.indices)
    }
    DisposableEffect(story.id) { onDispose { narrator.stop() } }

    fun read() {
        hush()
        narrator.startStory(story.id)
        scope.launch { narrator.say(text, rate) }
    }
    TakeStudio(
        keepsakes,
        mic,
        sounds,
        Limits.PAGE_MS,
        takeKey = page.id,
        title = { "Page ${index + 1} of ${story.pages.size}" },
        onBack = onBack,
        onHome = onHome,
    ) { take ->
        val state = take.recorder.state
        val stored = remember(state) { keepsakes.store.playable(file) != null }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val low = maxHeight < 320.dp
            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PageWords(story.title, text, low)
                if (stored && state == TakeState.READY) Words("Recorded in your voice.", 18, Green)
                TakeProblem(state)
                if (take.saveFailed) Words("Could not save it. Is the device full?", 20, Red)
                PageButtons(
                    take,
                    stored,
                    first = index == 0,
                    last = index == story.pages.lastIndex,
                    low = low,
                    onTurn = ::turn,
                    onNarrator = ::read,
                    onYours = {
                        hush()
                        keepsakes.play(file)
                    },
                    onRecord = {
                        hush()
                        take.record()
                    },
                    onSave = {
                        take.save(KeepsakeKind.PAGE, file, "${story.title}$Limits.PAGE_MARK${index + 1}") {
                            if (index == story.pages.lastIndex) onBack() else turn(1)
                        }
                    },
                )
            }
        }
    }
}

/** The row under a page's words: what can be done with it now. */
@Suppress("LongParameterList")
@Composable
private fun PageButtons(
    take: Take,
    stored: Boolean,
    first: Boolean,
    last: Boolean,
    low: Boolean,
    onTurn: (by: Int) -> Unit,
    onNarrator: () -> Unit,
    onYours: () -> Unit,
    onRecord: () -> Unit,
    onSave: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val even = Modifier.weight(1f)

        @Composable
        fun button(
            words: String,
            tag: String,
            color: Color = Color.White,
            onClick: () -> Unit,
        ) = Press(words, tag, even, color, if (low) 64 else 96, if (low) 18 else 26, 6, onClick)
        when (take.recorder.state) {
            TakeState.RECORDING -> {
                button("■ Stop", "stop", Red, take.stop)
            }

            TakeState.WORKING -> {
                Words("One moment…", 30)
            }

            TakeState.REVIEW -> {
                button("▶ Play", "listen") { take.recorder.listen() }
                button("Record again", "again", onClick = onRecord)
                button("Save and next", "save", Green, onSave)
            }

            else -> {
                if (!first) button("‹ Page", "page-back") { onTurn(-1) }
                button("▶ Narrator", "narrator", onClick = onNarrator)
                if (stored) button("▶ Yours", "yours", onClick = onYours)
                button(if (stored) "● Again" else "● Record", "record", Red, onRecord)
                if (!last) button("Page ›", "page-next") { onTurn(1) }
            }
        }
    }
}

@Composable
private fun ColumnScope.PageWords(
    title: String,
    text: String,
    low: Boolean,
) {
    Column(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(28.dp))
            .verticalScroll(rememberScrollState())
            .padding(if (low) 12.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Words(title, 18, Soft)
        Words(text, if (low) 24 else 40)
    }
}

private fun called(
    id: String,
    friend: KitFriend,
) = "${friend.displayName(id)} the ${friend.animal}"

/** Screen 13: the friends, and whose sound each one makes. */
@Composable
internal fun SoundsPage(
    keepsakes: Keepsakes,
    friends: Map<String, KitFriend>,
    sounds: Sounds,
    onBack: () -> Unit,
    onFriend: (String) -> Unit,
) {
    val items = remember { keepsakes.store.items().associateBy { it.item.file } }
    Page("Animal sounds", sounds, onBack) {
        friends.forEach { (id, friend) ->
            val file = KeepsakeStore.soundFile(id)
            val own = items[file]?.takeIf { !it.broken }
            val detail = own?.let { "Your sound · ${it.item.seconds} s" } ?: "The app’s sound"
            FriendRow(id, called(id, friend), detail) {
                if (own != null) {
                    Press("▶ Play", "play-$id", color = Green, textSize = 22) { keepsakes.play(file) }
                }
                val words = if (own != null) "Record again" else "● Record"
                Press(words, "sound-$id", color = if (own != null) Soft else Red, textSize = 22) { onFriend(id) }
            }
        }
    }
}

@Composable
internal fun SoundPage(
    keepsakes: Keepsakes,
    id: String,
    friend: KitFriend,
    mic: MicAccess,
    sounds: Sounds,
    onBack: () -> Unit,
    onHome: () -> Unit,
) {
    TakeStudio(
        keepsakes,
        mic,
        sounds,
        Limits.SOUND_MS,
        takeKey = id,
        title = { if (it == TakeState.REVIEW) "Listen first" else called(id, friend) },
        onBack = onBack,
        onHome = onHome,
    ) { take ->
        FriendBeside(id) {
            TakeControls(
                take,
                speakNow = "Make the sound now.",
                ask = "Make ${friend.displayName(id)}’s sound, like “${friend.sound}” Up to 10 seconds.",
                saved = "Plays wherever ${friend.displayName(id)} makes a sound.",
                onSave = {
                    take.save(
                        KeepsakeKind.SOUND,
                        KeepsakeStore.soundFile(id),
                        "${friend.displayName(id)}’s own sound",
                        onBack,
                    )
                },
            )
        }
    }
}
