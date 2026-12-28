package com.code7.kidsstories.platform

import android.provider.Settings

actual fun isReduceMotionEnabled(): Boolean {
    val context = AppContext.app ?: return false
    val scale =
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    return scale <= 0f
}
