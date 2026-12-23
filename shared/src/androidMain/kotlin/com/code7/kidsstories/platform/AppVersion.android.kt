package com.code7.kidsstories.platform

actual fun appVersionName(): String =
    runCatching {
        val context = AppContext.app
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "0.0.0"
