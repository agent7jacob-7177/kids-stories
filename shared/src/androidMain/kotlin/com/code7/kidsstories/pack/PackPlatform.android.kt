package com.code7.kidsstories.pack

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.code7.kidsstories.platform.AppContext

internal actual fun packsRootPath(): String =
    AppContext.app.filesDir
        .resolve("packs")
        .path

internal actual fun platformPackTransport(wifiOnly: () -> Boolean): PackTransport = HttpUrlPackTransport()

/** Needs ACCESS_NETWORK_STATE. No active network, or one that cannot be read, counts as not allowed. */
internal actual fun onUnmeteredNetwork(): Boolean =
    try {
        val manager = AppContext.app.getSystemService(ConnectivityManager::class.java)
        val caps = manager?.getNetworkCapabilities(manager.activeNetwork)
        caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
    } catch (ignored: SecurityException) {
        false
    }

/** Nothing to do: `android:allowBackup` is false in the manifest. */
internal actual fun keepOutOfBackup(path: String) = Unit
