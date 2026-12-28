package com.code7.kidsstories.keepsakes

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.code7.kidsstories.sound.Sounds

/** Recording the own sound of the drawing [item] (F5: `sounds/<drawing id>.m4a`). */
@Composable
internal fun DrawingSoundPage(
    keepsakes: Keepsakes,
    item: Keepsake,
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
        takeKey = item.file,
        title = { if (it == TakeState.REVIEW) "Listen first" else item.label },
        onBack = onBack,
        onHome = onHome,
    ) { take ->
        val drawing = remember { item }
        Beside(picture = { DrawingFriend(keepsakes, drawing, it.fillMaxHeight(SoundPicture.HEIGHT)) }) {
            TakeControls(
                take,
                speakNow = "Make the sound now.",
                ask = "Make a sound for “${item.label}”. Up to 10 seconds.",
                saved = "Plays when your child taps this friend.",
                onSave = {
                    take.save(
                        KeepsakeKind.SOUND,
                        KeepsakeStore.soundFileOfDrawing(item.file),
                        "Sound of ${item.label}",
                        onBack,
                    )
                },
            )
        }
    }
}

private object SoundPicture {
    const val HEIGHT = 0.8f
}
