@file:Suppress("MagicNumber")

package com.code7.kidsstories.keepsakes

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Size
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors

/** Enough for a cut-out of [DrawingCutOut.LONGEST] pixels after the frame has been cut out. */
private val PHOTO_SIZE = Size(2048, 1536)

/** Both the live picture and the photo in the camera's own 4:3, so that both see the same. */
private fun shape(size: Size?) =
    ResolutionSelector
        .Builder()
        .setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO))
        .apply {
            if (size != null) {
                setResolutionStrategy(
                    ResolutionStrategy(size, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                )
            }
        }.build()

/** An open camera: the live picture goes to [onSurface], and nothing is ever given a file to write to. */
private class LiveCamera(
    private val context: Context,
    private val owner: LifecycleOwner,
    private val rotation: () -> Int,
    private val onSurface: (SurfaceRequest?) -> Unit,
) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = ContextCompat.getMainExecutor(context)
    private val preview = Preview.Builder().setResolutionSelector(shape(null)).build()
    private val capture =
        ImageCapture
            .Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setFlashMode(ImageCapture.FLASH_MODE_OFF)
            .setResolutionSelector(shape(PHOTO_SIZE))
            .build()
    private var provider: ProcessCameraProvider? = null
    private var closed = false

    fun open(onReady: (Shutter?) -> Unit) {
        preview.setSurfaceProvider { if (!closed) onSurface(it) }
        val coming = ProcessCameraProvider.getInstance(context)
        coming.addListener({
            // Leaving before the camera was ready: it is never opened.
            if (!closed) {
                val ready =
                    try {
                        bind(coming.get())
                    } catch (ignored: ExecutionException) {
                        false
                    } catch (ignored: IllegalArgumentException) {
                        false
                    } catch (ignored: IllegalStateException) {
                        false
                    }
                onReady(if (ready) Shutter(::take) else null)
            }
        }, main)
    }

    private fun bind(found: ProcessCameraProvider): Boolean {
        val side =
            listOf(CameraSelector.DEFAULT_BACK_CAMERA, CameraSelector.DEFAULT_FRONT_CAMERA)
                .firstOrNull(found::hasCamera) ?: return false
        found.unbindAll()
        found.bindToLifecycle(owner, side, preview, capture)
        provider = found
        return true
    }

    private fun take(done: (Picture?) -> Unit) {
        if (closed) return
        capture.targetRotation = rotation()
        capture.takePicture(
            worker,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val picture = image.use { it.toPicture() }
                    main.execute { done(picture) }
                }

                override fun onError(exception: ImageCaptureException) = main.execute { done(null) }
            },
        )
    }

    fun close() {
        closed = true
        provider?.unbind(preview, capture)
        provider = null
        onSurface(null)
        worker.shutdown()
    }
}

/** The photo turned upright, no larger than needed. */
private fun ImageProxy.toPicture(): Picture? =
    try {
        val photo = toBitmap()
        val scale = minOf(1f, PHOTO_SIZE.width.toFloat() / maxOf(photo.width, photo.height))
        val turn =
            Matrix().apply {
                postScale(scale, scale)
                postRotate(imageInfo.rotationDegrees.toFloat())
            }
        Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, turn, true).toPicture()
    } catch (ignored: IllegalArgumentException) {
        null
    } catch (ignored: UnsupportedOperationException) {
        null
    }

internal fun Bitmap.toPicture(): Picture {
    val pixels = IntArray(width * height)
    getPixels(pixels, 0, width, 0, 0, width, height)
    return Picture(width, height, pixels)
}

private fun Picture.toBitmap() = Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888)

internal actual fun Picture.toImageBitmap(): ImageBitmap = toBitmap().asImageBitmap()

internal actual fun Picture.encodePng(): ByteArray? {
    val out = ByteArrayOutputStream()
    return if (toBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)) out.toByteArray() else null
}

@Composable
private fun LivePicture(
    modifier: Modifier,
    onReady: (Shutter?) -> Unit,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val ready by rememberUpdatedState(onReady)
    var surface by remember { mutableStateOf<SurfaceRequest?>(null) }
    DisposableEffect(owner) {
        val camera = LiveCamera(context, owner, { view.display?.rotation ?: 0 }) { surface = it }
        camera.open { ready(it) }
        onDispose { camera.close() }
    }
    surface?.let { CameraXViewfinder(it, modifier) }
}

@Composable
internal actual fun rememberDrawingCamera(): DrawingCamera {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { waiting?.invoke(it) }
    val current by rememberUpdatedState(context)
    return remember(launcher) {
        object : DrawingCamera {
            override fun granted() =
                current.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

            override fun request(done: (Boolean) -> Unit) {
                waiting = done
                launcher.launch(Manifest.permission.CAMERA)
            }

            override fun openSettings() {
                val uri = Uri.fromParts("package", current.packageName, null)
                current.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
            }

            @Composable
            override fun Live(
                modifier: Modifier,
                onReady: (Shutter?) -> Unit,
            ) = LivePicture(modifier, onReady)
        }
    }
}

private fun Activity.keepRecentsPicture(keep: Boolean) {
    when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> setRecentsScreenshotEnabled(keep)
        keep -> window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else -> window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

@Composable
internal actual fun NoRecentsPicture() {
    val activity = LocalActivity.current ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(activity, lifecycle) {
        activity.keepRecentsPicture(false)
        onDispose {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                activity.keepRecentsPicture(true)
            } else {
                // The app is being left, and the system may take its picture of the last frame only now.
                lifecycle.addObserver(
                    object : DefaultLifecycleObserver {
                        override fun onResume(owner: LifecycleOwner) {
                            activity.keepRecentsPicture(true)
                            lifecycle.removeObserver(this)
                        }
                    },
                )
            }
        }
    }
}
