package com.code7.kidsstories.nav

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
internal actual fun PlatformBackHandler(onBack: () -> Unit) {
    BackHandler(enabled = true, onBack = onBack)
}
