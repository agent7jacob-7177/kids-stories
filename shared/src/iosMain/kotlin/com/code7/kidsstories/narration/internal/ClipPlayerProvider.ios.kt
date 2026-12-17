package com.code7.kidsstories.narration.internal

import com.code7.kidsstories.narration.ClipPlayer
import com.code7.kidsstories.narration.IosClipPlayer

actual object ClipPlayerProvider {
    actual fun provide(): ClipPlayer = IosClipPlayer
}
