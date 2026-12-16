package com.code7.kidsstories.home

import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
import platform.Foundation.localTimeZone

internal actual fun localUtcOffsetSeconds(): Long = NSTimeZone.localTimeZone.secondsFromGMTForDate(NSDate())
