package com.code7.kidsstories.home

import java.util.TimeZone
import java.util.concurrent.TimeUnit

internal actual fun localUtcOffsetSeconds(): Long =
    TimeUnit.MILLISECONDS.toSeconds(TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong())
