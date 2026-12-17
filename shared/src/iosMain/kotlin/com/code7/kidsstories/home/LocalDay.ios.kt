package com.code7.kidsstories.home

import platform.Foundation.NSDate
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSTimeZone
import platform.Foundation.localTimeZone

// KS_DAY_SHIFT moves the day for simulator walks only (dayShiftSeconds); a device never sets it.
internal actual fun localUtcOffsetSeconds(): Long =
    NSTimeZone.localTimeZone.secondsFromGMTForDate(NSDate()) +
        dayShiftSeconds(NSProcessInfo.processInfo.environment["KS_DAY_SHIFT"] as? String)
