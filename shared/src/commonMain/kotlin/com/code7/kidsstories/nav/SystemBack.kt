package com.code7.kidsstories.nav

import androidx.compose.runtime.Composable

/**
 * The system back button: Home from any screen, nothing on Home. It is always enabled, so on Home the press is
 * swallowed instead of closing the app, which a 5-year-old would do by accident.
 */
@Composable
internal fun SystemBack(nav: AppNav) {
    PlatformBackHandler { nav.back() }
}

/**
 * Calls [onBack] when the system back button is pressed. Compose Multiplatform's own `BackHandler` is in an artifact
 * this project does not depend on, so Android uses activity-compose's and iOS, which has no back button, does nothing.
 */
@Composable
internal expect fun PlatformBackHandler(onBack: () -> Unit)
