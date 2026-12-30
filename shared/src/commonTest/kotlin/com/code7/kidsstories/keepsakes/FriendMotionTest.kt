package com.code7.kidsstories.keepsakes

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** A drawing left alone keeps moving, also after a child touched it in the middle of a move (task 1980). */
class FriendMotionTest {
    private class Frames(
        private val scope: TestScope,
    ) : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            delay(16)
            return onFrame(scope.currentTime * 1_000_000)
        }
    }

    private suspend fun moves(motion: FriendMotion): Boolean {
        repeat(500) {
            delay(16)
            if (motion.hop.value > 0f) return true
        }
        return false
    }

    @Test
    fun aTouchInTheMiddleOfAMoveDoesNotEndTheMoves() =
        runTest {
            val motion = FriendMotion(lively = true)
            val idle = launch(Frames(this)) { motion.idle() }
            delay(3_300)
            assertTrue(motion.wiggle.value > 0f, "it wiggles by itself after 3 s")
            launch(Frames(this)) { motion.wiggleOnce() }.join()
            assertTrue(idle.isActive)
            assertTrue(moves(motion), "it hops later")
            idle.cancel()
        }
}
