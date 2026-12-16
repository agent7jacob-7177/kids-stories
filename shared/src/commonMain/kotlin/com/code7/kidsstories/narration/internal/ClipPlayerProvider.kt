package com.code7.kidsstories.narration.internal

import com.code7.kidsstories.narration.ClipPlayer

/**
 * Platform-specific clip player provider. Implemented via expect/actual for Android and iOS.
 */
@Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
expect object ClipPlayerProvider {
    fun provide(): ClipPlayer
}
