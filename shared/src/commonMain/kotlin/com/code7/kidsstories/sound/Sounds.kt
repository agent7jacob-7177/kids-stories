package com.code7.kidsstories.sound

/**
 * The short effects from the prototype (`player.js` SFX).
 * Clips live in `composeResources/files/sfx/<fileName>.wav` (task 1336).
 */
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
    VOICE_MATT("voice_matt"),
    VOICE_MISHA("voice_misha"),
}

/** Plays short effects. Implementations never block the caller and stay silent while sound is off. */
interface Sounds {
    fun play(sfx: Sfx)
}

/** Silent implementation for tests, previews and until the platform player exists (task 1336). */
object NoSounds : Sounds {
    override fun play(sfx: Sfx) = Unit
}
