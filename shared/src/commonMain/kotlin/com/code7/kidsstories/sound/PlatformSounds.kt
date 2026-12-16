package com.code7.kidsstories.sound

internal object PlatformSounds {
    const val MAX_VOLUME = 0.6f
}

/** Returns the platform [Sounds] player backed by the bundled SFX clips. */
expect fun platformSounds(): Sounds
