package com.code7.kidsstories.pack

import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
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
