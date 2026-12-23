package com.code7.kidsstories.platform

/**
 * The app's real version as the store shows it: Android `versionName`, iOS `CFBundleShortVersionString`. About shows
 * it and `PackApp.VERSION` compares it with a pack's `min_app_version`. "0.0.0" when the platform gives none, which
 * a pack with a minimum version then refuses, never the other way round.
 */
expect fun appVersionName(): String
