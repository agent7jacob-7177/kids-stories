package com.code7.kidsstories.pack

import com.code7.kidsstories.platform.AppContext

internal actual fun packsRootPath(): String =
    AppContext.app.filesDir
        .resolve("packs")
        .path

internal actual fun platformPackTransport(): PackTransport = HttpUrlPackTransport()
