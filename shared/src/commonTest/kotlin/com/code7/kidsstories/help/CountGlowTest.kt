package com.code7.kidsstories.help

import androidx.compose.ui.geometry.Rect
import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.countChime
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CountGlowTest : PlatformTestBase() {
    private val spec = HelpSpec.Count(kind = "mushroom", n = 3, prompt = "Count!", after = "Three.")

    @Test
    fun afterTwoTapsTheTwoCountedPropsGlowAndTheThirdDoesNot() =
        runTest {
            val moment = CountMoment(spec, HelpEnv(ContentRepository().kit()))
            val refs =
                SceneRefs().apply {
                    repeat(3) { i -> put(TargetRef.Prop("mushroom", i), Rect(100f * i, 600f, 100f * i + 58f, 662f)) }
                }
            val sounds = FakeSounds()
            val scope = HelpScope(refs, sounds, FakeNarrator(), {})
            assertEquals(emptySet(), moment.glowProps)
            moment.onTap(TargetRef.Prop("mushroom", 2), scope)
            moment.onTap(TargetRef.Prop("mushroom", 0), scope)
            assertEquals(setOf(TargetRef.Prop("mushroom", 2), TargetRef.Prop("mushroom", 0)), moment.glowProps)
            assertEquals(listOf(Sfx.CHIME_2, Sfx.BOING, Sfx.CHIME_3, Sfx.BOING), sounds.played)
        }

    @Test
    fun countChimesFollowThePrototypeFromTheSecondNoteAndFiveAndAboveReplayTheTop() {
        // player.js: notes = [523, 587, 659, 784, 880, 1047]; n++ then chime(n) plays notes[Math.min(n, 5)].
        val expected = listOf(Sfx.CHIME_2, Sfx.CHIME_3, Sfx.CHIME_4, Sfx.CHIME_5, Sfx.CHIME_6, Sfx.CHIME_6)
        assertEquals(expected, (1..6).map { countChime(it) })
        assertEquals(Sfx.CHIME_6, countChime(12))
    }
}
