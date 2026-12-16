@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.stage

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HoldDetectorTest {
    @Test
    fun aPressHeld520MsWithoutMovingIsAHoldAndItsReleaseIsNotATap() =
        runTest {
            var holds = 0
            val h = HoldDetector(backgroundScope) { holds++ }
            h.press(100f, 100f)
            advanceTimeBy(519)
            runCurrent()
            assertEquals(0, holds)
            advanceTimeBy(2)
            runCurrent()
            assertEquals(1, holds)
            assertTrue(h.release(), "the release of a hold is not a tap")
            advanceTimeBy(5_000)
            runCurrent()
            assertEquals(1, holds, "once only")
        }

    @Test
    fun aShortPressIsNotAHoldSoItsReleaseIsATap() =
        runTest {
            var holds = 0
            val h = HoldDetector(backgroundScope) { holds++ }
            h.press(100f, 100f)
            advanceTimeBy(300)
            assertFalse(h.release())
            advanceTimeBy(2_000)
            runCurrent()
            assertEquals(0, holds)
        }

    @Test
    fun movingMoreThan14UnitsCancelsTheHold() =
        runTest {
            var holds = 0
            val h = HoldDetector(backgroundScope) { holds++ }
            h.press(100f, 100f)
            h.move(108f, 100f)
            h.move(116f, 100f) // 16 units in all
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(0, holds)
            assertFalse(h.release())
        }

    @Test
    fun smallWobbleUnder14UnitsStillHolds() =
        runTest {
            var holds = 0
            val h = HoldDetector(backgroundScope) { holds++ }
            h.press(100f, 100f)
            h.move(105f, 100f)
            h.move(100f, 100f) // 10 units of travel
            advanceTimeBy(600)
            runCurrent()
            assertEquals(1, holds)
        }

    @Test
    fun aNewPressStartsAgain() =
        runTest {
            var holds = 0
            val h = HoldDetector(backgroundScope) { holds++ }
            h.press(0f, 0f)
            advanceTimeBy(300)
            h.release()
            h.press(0f, 0f)
            advanceTimeBy(300)
            runCurrent()
            assertEquals(0, holds)
            advanceTimeBy(300)
            runCurrent()
            assertEquals(1, holds)
        }
}
