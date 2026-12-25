@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef

/** What the registry hands every moment: the kit, whether the story is a bedtime one, and the shared drawings. */
class HelpEnv(
    val kit: Kit,
    val bedtime: Boolean = false,
    val childName: String? = null,
    val fx: HelpFx = HelpFx(),
)

/** The tap target a spec names: a friend when the kit knows the id, else the first prop of that kind. */
internal fun HelpEnv.refOf(target: String): TargetRef =
    if (target in kit.friends) TargetRef.Friend(target) else TargetRef.Prop(target, 0)

/** The sound of each friend's own voice (player.js `SFX.voice`); a friend the kit adds later gets a boing. */
@Suppress("CyclomaticComplexMethod") // one line per friend
internal fun friendVoice(id: String): Sfx =
    when (id) {
        "pip" -> Sfx.VOICE_PIP
        "fern" -> Sfx.VOICE_FERN
        "tully" -> Sfx.VOICE_TULLY
        "olive" -> Sfx.VOICE_OLIVE
        "bo" -> Sfx.VOICE_BO
        "hazel" -> Sfx.VOICE_HAZEL
        "luna" -> Sfx.VOICE_LUNA
        "dot" -> Sfx.VOICE_DOT
        "pebble" -> Sfx.VOICE_PEBBLE
        "otto" -> Sfx.VOICE_OTTO
        "ember" -> Sfx.VOICE_EMBER
        "nell" -> Sfx.VOICE_NELL
        "clover" -> Sfx.VOICE_CLOVER
        "bramble" -> Sfx.VOICE_BRAMBLE
        "skip" -> Sfx.VOICE_SKIP
        "gus" -> Sfx.VOICE_GUS
        "finn" -> Sfx.VOICE_FINN
        "maple" -> Sfx.VOICE_MAPLE
        "willow" -> Sfx.VOICE_WILLOW
        "matt" -> Sfx.VOICE_MATT
        "misha" -> Sfx.VOICE_MISHA
        else -> Sfx.BOING
    }

/** player.js `poke`'s sound for a prop. */
internal fun propSound(kind: String): Sfx =
    when (kind) {
        "bell" -> Sfx.JINGLE
        "cookie" -> Sfx.CRUNCH
        "apple", "berry" -> Sfx.POP
        "stone", "lily-pad", "puddle" -> Sfx.SPLASH
        "gift", "star", "lantern", "firefly", "shell", "lamp" -> Sfx.SPARKLE
        "kite" -> Sfx.WHOOSH
        else -> Sfx.BOING
    }

/**
 * player.js `react(el, id, big, word)`: the friend's voice, its word in a bubble above it, and a move; Matt and Misha
 * also sparkle. A moment's own reaction is "big" and never counts toward the rest rule (that is the friends' own life,
 * `friends/FriendLife.kt`).
 */
internal fun HelpEnv.react(
    refs: SceneRefs,
    sounds: Sounds,
    id: String,
    word: String? = null,
    big: Boolean = true,
) {
    sounds.play(friendVoice(id))
    fx.topOf(refs, TargetRef.Friend(id))?.let { fx.bubble(it, word ?: kit.friends[id]?.sound.orEmpty(), big) }
    val moves = ArtGeometry.FRIENDS[id]?.moves.orEmpty()
    fx.move(id, if (moves.isEmpty()) "hop" else moves[1 % moves.size])
    if (id == "matt" || id == "misha") fx.centerOf(refs, TargetRef.Friend(id))?.let { fx.sparkles(it, 5) }
}

/** player.js `poke(el, kind, strong)`: the prop's sound, and sparkles when [strong]. */
internal fun HelpEnv.poke(
    refs: SceneRefs,
    sounds: Sounds,
    kind: String,
    strong: Boolean,
) {
    sounds.play(propSound(kind))
    val at = fx.centerOf(refs, TargetRef.Prop(kind, 0))
    if (strong && at != null) fx.sparkles(at, 6)
}

/** The reaction to a touch on [ref], friend or prop. */
internal fun HelpEnv.touch(
    refs: SceneRefs,
    sounds: Sounds,
    ref: TargetRef,
    word: String? = null,
) = when (ref) {
    is TargetRef.Friend -> react(refs, sounds, ref.id, word)
    is TargetRef.Prop -> poke(refs, sounds, ref.kind, strong = true)
    TargetRef.Celestial -> sounds.play(Sfx.SPARKLE)
}
