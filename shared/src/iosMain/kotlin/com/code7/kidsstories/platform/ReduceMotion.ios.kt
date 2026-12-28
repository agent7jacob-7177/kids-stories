package com.code7.kidsstories.platform

import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

actual fun isReduceMotionEnabled(): Boolean = UIAccessibilityIsReduceMotionEnabled()
