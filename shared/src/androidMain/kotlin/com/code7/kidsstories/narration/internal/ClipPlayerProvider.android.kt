// ktlint:filename disable
package com.code7.kidsstories.narration.internal

import com.code7.kidsstories.narration.AndroidClipPlayer
import com.code7.kidsstories.narration.ClipPlayer

actual object ClipPlayerProvider {
    actual fun provide(): ClipPlayer = AndroidClipPlayer
}
