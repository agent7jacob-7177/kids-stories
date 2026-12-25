package com.code7.kidsstories.sound

import kotlin.experimental.ExperimentalObjCRefinement
import kotlin.native.HiddenFromObjC

/**
 * The short effects from the prototype (`player.js` SFX).
 * Clips live in `composeResources/files/sfx/<fileName>.wav` (task 1336).
 *
 * Hidden from Objective-C: the export would turn the entries into camel-case names (`VOICE_...` to `voice...`), which
 * Swift never uses and which `tools/check_private_names.py` stops as a person's name in the iPad app.
 */
@OptIn(ExperimentalObjCRefinement::class)
@HiddenFromObjC
enum class Sfx(
    val fileName: String,
) {
    BOING("boing"),
    BRUSH("brush"),
    CHIME("chime"),
    CRUNCH("crunch"),
    JINGLE("jingle"),
    POP("pop"),
    PURR("purr"),
    SPARKLE("sparkle"),
    SPLASH("splash"),
    WHOOSH("whoosh"),
    YAY("yay"),

    // Each friend's own voice (player.js SFX.voice, task 1335).
    VOICE_PIP("voice_pip"),
    VOICE_FERN("voice_fern"),
    VOICE_TULLY("voice_tully"),
    VOICE_OLIVE("voice_olive"),
    VOICE_BO("voice_bo"),
    VOICE_HAZEL("voice_hazel"),
    VOICE_LUNA("voice_luna"),
    VOICE_DOT("voice_dot"),
    VOICE_PEBBLE("voice_pebble"),
    VOICE_OTTO("voice_otto"),
    VOICE_EMBER("voice_ember"),
    VOICE_NELL("voice_nell"),
    VOICE_CLOVER("voice_clover"),
    VOICE_BRAMBLE("voice_bramble"),
    VOICE_SKIP("voice_skip"),
    VOICE_GUS("voice_gus"),
    VOICE_FINN("voice_finn"),
    VOICE_MAPLE("voice_maple"),
    VOICE_WILLOW("voice_willow"),
    VOICE_MATT("voice_matt"),
    VOICE_MISHA("voice_misha"),

    // The count chime for each number, rising in pitch (player.js SFX.chime, task 1482). Use [countChime].
    CHIME_1("chime_1"),
    CHIME_2("chime_2"),
    CHIME_3("chime_3"),
    CHIME_4("chime_4"),
    CHIME_5("chime_5"),
    CHIME_6("chime_6"),
}

/**
 * The chime for counting [number] (1, 2, ...), as player.js `SFX.chime(n)` plays `notes[Math.min(n, 5)]`: the first
 * count is the second note (587 Hz), each count one note higher, and 5 and above replay the top note (1047 Hz).
 * CHIME_1 (523 Hz, `notes[0]`) is rendered with the set but never played, as in the prototype.
 */
fun countChime(number: Int): Sfx = CountChimes[number.coerceIn(1, CountChimes.lastIndex)]

private val CountChimes = listOf(Sfx.CHIME_1, Sfx.CHIME_2, Sfx.CHIME_3, Sfx.CHIME_4, Sfx.CHIME_5, Sfx.CHIME_6)

/** Plays short effects. Implementations never block the caller and stay silent while sound is off. */
interface Sounds {
    fun play(sfx: Sfx)
}

/** Silent implementation for tests, previews and until the platform player exists (task 1336). */
object NoSounds : Sounds {
    override fun play(sfx: Sfx) = Unit
}
