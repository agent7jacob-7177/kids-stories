// The numbers are those of the PNG format; its reader stops at the first thing that is wrong.
@file:Suppress("MagicNumber", "ReturnCount")

package com.code7.kidsstories.keepsakes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

/** Takes one picture with a live camera. It is handed over in memory and never written (F6); null when it failed. */
fun interface Shutter {
    fun take(done: (Picture?) -> Unit)
}

/** The device's camera and its permission. Tests use a fake. */
interface DrawingCamera {
    fun granted(): Boolean

    /** Shows the system prompt. */
    fun request(done: (Boolean) -> Unit)

    /** Opens the device's settings page of this app. */
    fun openSettings()

    /**
     * The live picture, upright, filling its place and cut at the sides or at the top and bottom. The camera is on
     * exactly as long as this is on screen. [onReady] gets the shutter, or null when the camera could not be opened.
     */
    @Composable
    fun Live(
        modifier: Modifier,
        onReady: (Shutter?) -> Unit,
    )
}

@Composable
internal expect fun rememberDrawingCamera(): DrawingCamera

internal expect fun Picture.toImageBitmap(): ImageBitmap

/** The picture as a PNG file, or null when it could not be made. Use [Picture.toPng]. */
internal expect fun Picture.encodePng(): ByteArray?

/**
 * While this is on screen, and until the app is in front again after it was left, the system keeps no picture of the
 * screen for its list of recent apps: a photo on screen would end up in a file that way (F6).
 */
@Composable
internal expect fun NoRecentsPicture()

private val PNG_START = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)
private val PNG_NEEDED = setOf("IHDR", "PLTE", "tRNS", "IDAT", "IEND")

/** The picture as a PNG with nothing but its pixels: no date, place, camera or program is in the file. */
internal fun Picture.toPng(): ByteArray? = encodePng()?.let(::onlyPixels)

/** [png] without the blocks that are not needed to show it, or null when it is not a PNG. */
internal fun onlyPixels(png: ByteArray): ByteArray? {
    if (png.size < PNG_START.size || !png.copyOf(PNG_START.size).contentEquals(PNG_START)) return null
    val parts = mutableListOf(PNG_START)
    var at = PNG_START.size
    // Each block: its length, a name of four letters, the content and a checksum, so 12 bytes more than the content.
    val extra = 12
    while (at + extra <= png.size) {
        val length = (0 until 4).fold(0) { sum, k -> (sum shl 8) or (png[at + k].toInt() and 255) }
        if (length < 0 || length > png.size - at - extra) return null
        val end = at + extra + length
        val name = png.decodeToString(at + 4, at + 8)
        if (name in PNG_NEEDED) parts += png.copyOfRange(at, end)
        if (name == "IEND") return parts.reduce { all, part -> all + part }
        at = end
    }
    return null
}
