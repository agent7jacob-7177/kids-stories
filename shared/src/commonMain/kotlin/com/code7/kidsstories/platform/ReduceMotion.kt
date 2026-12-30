package com.code7.kidsstories.platform

/**
 * True when the system asks for reduced motion (Android animator duration scale 0 or "Remove animations",
 * iOS Reduce Motion).
 */
expect fun isReduceMotionEnabled(): Boolean
