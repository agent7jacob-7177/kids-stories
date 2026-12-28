@file:Suppress("MagicNumber")

package com.code7.kidsstories.keepsakes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.delay
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureFlashModeOff
import platform.AVFoundation.AVCapturePhoto
import platform.AVFoundation.AVCapturePhotoCaptureDelegateProtocol
import platform.AVFoundation.AVCapturePhotoOutput
import platform.AVFoundation.AVCapturePhotoSettings
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetPhoto
import platform.AVFoundation.AVCaptureVideoOrientationLandscapeLeft
import platform.AVFoundation.AVCaptureVideoOrientationLandscapeRight
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.fileDataRepresentation
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGContextScaleCTM
import platform.CoreGraphics.CGContextTranslateCTM
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.kCGBitmapByteOrder32Little
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.QuartzCore.CATransaction
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIColor
import platform.UIKit.UIGraphicsPopContext
import platform.UIKit.UIGraphicsPushContext
import platform.UIKit.UIImage
import platform.UIKit.UIInterfaceOrientationLandscapeLeft
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create
import kotlin.math.roundToInt

private object Photo {
    /** Enough for a cut-out of [DrawingCutOut.LONGEST] pixels after the frame has been cut out. */
    const val LONGEST = 2048.0
}

/** The live picture. Its layer follows the size of the view. */
@OptIn(ExperimentalForeignApi::class)
private class LiveView(
    private val live: AVCaptureVideoPreviewLayer,
) : UIView(CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    init {
        backgroundColor = UIColor.blackColor
        clipsToBounds = true
        live.videoGravity = AVLayerVideoGravityResizeAspectFill
        layer.addSublayer(live)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        // Without the layer's own animation.
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        live.frame = bounds
        CATransaction.commit()
        turn()
    }

    /** Both landscape directions are allowed, so the picture is turned with the screen. */
    fun turn() = live.connection?.let { turnUpright(it, this) }
}

private fun turnUpright(
    connection: AVCaptureConnection,
    view: UIView,
) {
    val left = view.window?.windowScene?.interfaceOrientation == UIInterfaceOrientationLandscapeLeft
    val wanted = if (left) AVCaptureVideoOrientationLandscapeLeft else AVCaptureVideoOrientationLandscapeRight
    if (connection.supportsVideoOrientation && connection.videoOrientation != wanted) {
        connection.videoOrientation = wanted
    }
}

/** Gets the photo in memory. The output holds its delegate only weakly, so [LiveCamera] keeps this one. */
private class PhotoReceiver(
    private val done: (Picture?) -> Unit,
) : NSObject(),
    AVCapturePhotoCaptureDelegateProtocol {
    override fun captureOutput(
        output: AVCapturePhotoOutput,
        didFinishProcessingPhoto: AVCapturePhoto,
        error: NSError?,
    ) {
        val data = if (error == null) didFinishProcessingPhoto.fileDataRepresentation() else null
        val picture = data?.let { UIImage.imageWithData(it) }?.toPicture()
        dispatch_async(dispatch_get_main_queue()) { done(picture) }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class LiveCamera {
    private val session = AVCaptureSession()
    private val output = AVCapturePhotoOutput()

    // Starting and stopping block, so they have a queue of their own, in order.
    private val queue = dispatch_queue_create("drawing-camera", null)
    private var receiver: PhotoReceiver? = null
    private var closed = false
    val view = LiveView(AVCaptureVideoPreviewLayer(session = session))

    fun open(onReady: (Shutter?) -> Unit) {
        val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
        val input = device?.let { AVCaptureDeviceInput.deviceInputWithDevice(it, null) }
        if (input == null || !session.canAddInput(input) || !session.canAddOutput(output)) {
            // Not during composition, which is where this is called from.
            dispatch_async(dispatch_get_main_queue()) { if (!closed) onReady(null) }
            return
        }
        session.beginConfiguration()
        session.sessionPreset = AVCaptureSessionPresetPhoto
        session.addInput(input)
        session.addOutput(output)
        session.commitConfiguration()
        dispatch_async(queue) {
            session.startRunning()
            dispatch_async(dispatch_get_main_queue()) {
                if (!closed) {
                    view.turn()
                    onReady(Shutter(::take))
                }
            }
        }
    }

    private fun take(done: (Picture?) -> Unit) {
        if (closed) return
        // Without a running camera (a call, or another app beside this one, has it) the capture ends the app with an
        // Objective-C exception, which Kotlin cannot catch.
        val connection = output.connectionWithMediaType(AVMediaTypeVideo)?.takeIf { it.active && it.enabled }
        if (!session.running || connection == null) return done(null)
        turnUpright(connection, view)
        val settings = AVCapturePhotoSettings.photoSettings()
        settings.flashMode = AVCaptureFlashModeOff
        receiver = PhotoReceiver(done).also { output.capturePhotoWithSettings(settings, it) }
    }

    fun close() {
        closed = true
        dispatch_async(queue) { session.stopRunning() }
    }
}

/** Upright pixels, at most [Photo.LONGEST] on the longer side. Drawing it applies the turn noted in the file. */
@OptIn(ExperimentalForeignApi::class)
internal fun UIImage.toPicture(): Picture? {
    val (w, h) = size.useContents { width * scale to height * scale }
    val factor = minOf(1.0, Photo.LONGEST / maxOf(w, h))
    val width = (w * factor).roundToInt()
    val height = (h * factor).roundToInt()
    if (width <= 0 || height <= 0) return null
    val pixels = IntArray(width * height)
    val space = CGColorSpaceCreateDeviceRGB()
    // One Int per pixel, alpha in its highest byte.
    val layout = CGImageAlphaInfo.kCGImageAlphaPremultipliedFirst.value or kCGBitmapByteOrder32Little
    val drawn =
        pixels.usePinned { pinned ->
            val context =
                CGBitmapContextCreate(
                    pinned.addressOf(0),
                    width.toULong(),
                    height.toULong(),
                    8u,
                    width.toULong() * 4u,
                    space,
                    layout,
                )
            if (context != null) {
                // UIKit counts from the top, a bitmap from the bottom.
                CGContextTranslateCTM(context, 0.0, height.toDouble())
                CGContextScaleCTM(context, 1.0, -1.0)
                UIGraphicsPushContext(context)
                drawInRect(CGRectMake(0.0, 0.0, width.toDouble(), height.toDouble()))
                UIGraphicsPopContext()
                CGContextRelease(context)
            }
            context != null
        }
    CGColorSpaceRelease(space)
    return if (drawn) Picture(width, height, pixels) else null
}

private fun Picture.toBitmap(): Bitmap {
    val bytes = ByteArray(argb.size * 4)
    for (i in argb.indices) {
        val p = argb[i]
        for (k in 0..3) bytes[i * 4 + k] = (p shr (8 * k)).toByte()
    }
    // Not in an `apply`: there, width and height would be those of the empty bitmap.
    val bitmap = Bitmap()
    bitmap.installPixels(ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL), bytes, width * 4)
    bitmap.setImmutable()
    return bitmap
}

internal actual fun Picture.toImageBitmap(): ImageBitmap = toBitmap().asComposeImageBitmap()

internal actual fun Picture.encodePng(): ByteArray? =
    Image.makeFromBitmap(toBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes

@OptIn(ExperimentalForeignApi::class)
@Composable
private fun LivePicture(
    modifier: Modifier,
    onReady: (Shutter?) -> Unit,
) {
    val camera = remember { LiveCamera() }
    val ready by rememberUpdatedState(onReady)
    DisposableEffect(camera) {
        camera.open { ready(it) }
        onDispose { camera.close() }
    }
    // Turning the iPad from one landscape side to the other changes no size, so nothing else would tell the view.
    LaunchedEffect(camera) {
        while (true) {
            delay(300)
            camera.view.turn()
        }
    }
    UIKitView(factory = { camera.view }, modifier = modifier)
}

@OptIn(BetaInteropApi::class)
@Composable
internal actual fun rememberDrawingCamera(): DrawingCamera =
    remember {
        object : DrawingCamera {
            override fun granted() =
                AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo) == AVAuthorizationStatusAuthorized

            override fun request(done: (Boolean) -> Unit) {
                AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { yes ->
                    dispatch_async(dispatch_get_main_queue()) { done(yes) }
                }
            }

            override fun openSettings() {
                val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
                UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
            }

            @Composable
            override fun Live(
                modifier: Modifier,
                onReady: (Shutter?) -> Unit,
            ) = LivePicture(modifier, onReady)
        }
    }

/** Nothing to switch off here: the page covers a picture itself before iPadOS takes its own of the screen. */
@Composable
internal actual fun NoRecentsPicture() = Unit
