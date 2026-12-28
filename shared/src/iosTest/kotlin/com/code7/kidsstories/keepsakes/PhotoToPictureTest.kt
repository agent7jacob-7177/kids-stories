package com.code7.kidsstories.keepsakes

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIImage
import platform.UIKit.UIImageOrientation
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val RED = 0xFF shl 24 or 0xFF0000
private const val GREEN = 0xFF shl 24 or 0x00FF00
private const val BLUE = 0xFF shl 24 or 0x0000FF
private const val WHITE = 0xFF shl 24 or 0xFFFFFF

/** What the iPad's camera hands over becomes the same picture, upright (task 1979). */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class PhotoToPictureTest {
    private val raw = Picture(3, 2, intArrayOf(RED, GREEN, BLUE, WHITE, WHITE, RED))

    private fun image(): UIImage {
        val png = assertNotNull(raw.toPng())
        val data = png.usePinned { NSData.create(bytes = it.addressOf(0), length = png.size.toULong()) }
        return assertNotNull(UIImage.imageWithData(data))
    }

    @Test
    fun coloursAndRowsStayInPlace() = assertLooksLike(raw, image().toPicture())

    @Test
    fun aPhotoFromATurnedCameraIsUpright() {
        // "Right": the photo has to be turned clockwise by a quarter, as with an iPad held upright.
        val turned = UIImage.imageWithCGImage(image().CGImage, 1.0, UIImageOrientation.UIImageOrientationRight)
        assertLooksLike(Picture(2, 3, intArrayOf(WHITE, RED, WHITE, GREEN, RED, BLUE)), turned.toPicture())
    }

    private fun assertLooksLike(
        expected: Picture,
        actual: Picture?,
    ) {
        assertNotNull(actual)
        assertTrue(actual.width == expected.width && actual.height == expected.height)
        for (i in expected.argb.indices) {
            for (shift in listOf(0, 8, 16, 24)) {
                val step = (expected.argb[i] shr shift and 255) - (actual.argb[i] shr shift and 255)
                assertTrue(abs(step) < 12, "pixel $i: ${actual.argb[i].toUInt().toString(16)}")
            }
        }
    }
}
