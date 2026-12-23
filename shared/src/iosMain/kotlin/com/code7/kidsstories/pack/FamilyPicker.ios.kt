@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.code7.kidsstories.pack

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UniformTypeIdentifiers.UTType
import platform.UniformTypeIdentifiers.UTTypeData
import platform.UniformTypeIdentifiers.UTTypeZIP
import platform.darwin.NSObject

/** Copies [url] into [target] (a security-scoped URL is opened for the copy). Null when too big or on any error. */
@Suppress("ReturnCount")
internal fun copyUrl(
    url: NSURL,
    target: String,
): String? {
    val manager = NSFileManager.defaultManager
    val scoped = url.startAccessingSecurityScopedResource()
    try {
        val source = url.path ?: return null
        val size = (manager.attributesOfItemAtPath(source, null)?.get(NSFileSize) as? NSNumber)?.longLongValue
        if (size == null || size > FamilyLimits.FILE_BYTES) return null
        val parent = target.substringBeforeLast('/')
        manager.createDirectoryAtPath(parent, withIntermediateDirectories = true, attributes = null, error = null)
        manager.removeItemAtPath(target, null)
        val ok =
            memScoped {
                val error = alloc<ObjCObjectVar<NSError?>>()
                manager.copyItemAtPath(source, toPath = target, error = error.ptr)
            }
        return if (ok) target else null
    } finally {
        if (scoped) url.stopAccessingSecurityScopedResource()
    }
}

/** Keeps a strong reference while the picker is on screen (UIKit holds its delegate weakly). */
private class PickerDelegate(
    val target: String,
    val onPicked: (String?) -> Unit,
) : NSObject(),
    UIDocumentPickerDelegateProtocol {
    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>,
    ) {
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
        onPicked(url?.let { copyUrl(it, target) })
        active = null
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        active = null
    }
}

private var active: PickerDelegate? = null

private fun topController(): UIViewController? {
    val windows = UIApplication.sharedApplication.windows.filterIsInstance<UIWindow>()
    var top = (windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull())?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

@Composable
actual fun rememberPackFilePicker(
    target: String,
    onPicked: (String?) -> Unit,
): () -> Unit {
    val latest = rememberUpdatedState(onPicked)
    return remember(target) {
        {
            val delegate = PickerDelegate(target) { latest.value(it) }
            active = delegate
            // asCopy: the system hands over a copy inside this app, so nothing outside is opened in place.
            val types = listOfNotNull(UTType.typeWithFilenameExtension("ghpack"), UTTypeZIP, UTTypeData)
            val picker = UIDocumentPickerViewController(forOpeningContentTypes = types, asCopy = true)
            picker.delegate = delegate
            picker.allowsMultipleSelection = false
            topController()?.presentViewController(picker, animated = true, completion = null)
        }
    }
}
