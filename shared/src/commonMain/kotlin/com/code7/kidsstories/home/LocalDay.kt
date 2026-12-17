package com.code7.kidsstories.home

/** Seconds the tablet's time zone is ahead of UTC right now (negative west of Greenwich, DST included). */
internal expect fun localUtcOffsetSeconds(): Long

private object DayShift {
    const val SECONDS_PER_DAY = 86_400L
    const val MAX_DAYS = 366L
}

/**
 * Test hook for iPad simulator walks (task 1541): the simulator runs on the Mac's clock, which cannot be set per
 * device, so the iOS local day adds the whole days in the `KS_DAY_SHIFT` environment variable
 * (`SIMCTL_CHILD_KS_DAY_SHIFT=2 xcrun simctl launch ...` shows the story of two days ahead). Returns that shift in
 * seconds, or 0 for no value or anything but a whole number of days from -366 to 366. A device never has the variable.
 */
internal fun dayShiftSeconds(value: String?): Long {
    val days = value?.trim()?.toLongOrNull() ?: return 0L
    return if (days in -DayShift.MAX_DAYS..DayShift.MAX_DAYS) days * DayShift.SECONDS_PER_DAY else 0L
}
