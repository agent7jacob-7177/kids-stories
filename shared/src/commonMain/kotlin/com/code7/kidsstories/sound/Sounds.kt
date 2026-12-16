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
}

/** Plays short effects. Implementations never block the caller and stay silent while sound is off. */
interface Sounds {
    fun play(sfx: Sfx)
}

/** Silent implementation for tests, previews and until the platform player exists (task 1336). */
object NoSounds : Sounds {
    override fun play(sfx: Sfx) = Unit
}
