package com.code7.kidsstories.help

import androidx.compose.runtime.Composable
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.narration.wordsOf
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.delay

/** Records what it was asked to say; each line takes [lineMs] of (virtual) time. */
class FakeNarrator(
    private val lineMs: Long = 400,
) : Narrator {
    val said = mutableListOf<String>()
    val rates = mutableListOf<Float>()
    var stops = 0

    override suspend fun say(
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        said += text
        rates += rate
        try {
            wordsOf(text).indices.forEach { onWord(it) }
            delay(lineMs)
        } finally {
            onWord(-1)
        }
    }

    override fun stop() {
        stops++
    }
}

class FakeSounds : Sounds {
    val played = mutableListOf<Sfx>()

    override fun play(sfx: Sfx) {
        played += sfx
    }
}

/** A moment that completes when `pip` is tapped, and records `auto`. */
class FakeMoment(
    override val spec: HelpSpec = HelpSpec.Tap("pip", "Tap Pip!", "Hello!"),
) : HelpMoment {
    var autoRan = false

    @Composable
    override fun Overlay(scope: HelpScope) = Unit

    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean {
        if (target != TargetRef.Friend("pip")) return false
        scope.complete(HelpResult.Done)
        return true
    }

    override fun hintTargets(scope: HelpScope) = listOf<TargetRef>(TargetRef.Friend("pip"))

    override suspend fun auto(scope: HelpScope) {
        autoRan = true
        scope.complete(HelpResult.Done)
    }
}
