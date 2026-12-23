package com.code7.kidsstories.pack

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

internal actual fun packsRootPath(): String {
    val support =
        NSSearchPathForDirectoriesInDomains(
            NSApplicationSupportDirectory,
            NSUserDomainMask,
            true,
        ).first() as String
    return "$support/giggle_hollow/packs"
}

internal actual fun platformPackTransport(wifiOnly: () -> Boolean): PackTransport = UrlSessionPackTransport(wifiOnly)

internal actual fun onUnmeteredNetwork(): Boolean = true

@OptIn(ExperimentalForeignApi::class)
internal actual fun keepOutOfBackup(path: String) {
    NSFileManager.defaultManager.createDirectoryAtPath(path, true, null, null)
    NSURL.fileURLWithPath(path, isDirectory = true).setResourceValue(true, NSURLIsExcludedFromBackupKey, null)
}
