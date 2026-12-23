package com.code7.kidsstories.pack

/** The app's private folder for downloaded packs (never shared, not a user-visible folder). */
internal expect fun packsRootPath(): String

/** The platform's plain HTTPS GET (section 7 timeouts: 10 s to connect, 30 s with no data). */
internal expect fun platformPackTransport(wifiOnly: () -> Boolean): PackTransport

/**
 * True when the device is on Wi-Fi or another unmetered connection. iOS answers true: there the transport itself is
 * told not to use the cellular network, so a Wi-Fi-only check on cellular fails as a network error instead.
 */
internal expect fun onUnmeteredNetwork(): Boolean

/**
 * Keeps the folder at [path] (created if missing) out of the device's cloud and computer backups, so a private family
 * pack never leaves the device. iOS marks the folder; Android's backup is off for the whole app (`allowBackup`).
 */
internal expect fun keepOutOfBackup(path: String)
