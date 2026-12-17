package com.code7.kidsstories.narration

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.platform.AppContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidClipPlayerTest : PlatformTestBase() {
    private lateinit var tempCacheDir: File

    @Before
    fun setUp() {
        tempCacheDir = Files.createTempDirectory("android-clip-player-test").toFile()
    }

    @After
    fun tearDown() {
        tempCacheDir.deleteRecursively()
    }

    @Test
    fun deletesTempFileAndReleasesPlayerOnNaturalCompletion() =
        runBlocking {
            val fake =
                FakeClipMediaPlayer(
                    positionsMs = listOf(10, 60),
                    onSetDataSource = { path ->
                        assertTrue(File(path).exists(), "Temp clip file should exist before playback")
                    },
                )
            val engine = AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { fake })
            val words = mutableListOf<Int>()

            engine.play(
                clipBytes = byteArrayOf(1, 2, 3, 4),
                wordTimings = listOf(listOf(0.0, 0.05), listOf(0.05, 0.12)),
                onWord = { words += it },
            )

            assertEquals(listOf(0, 1, -1), words)
            assertEquals(1, fake.releaseCalls)
            assertEquals(0, fake.stopCalls)
            assertTrue(
                tempCacheDir.listFiles().orEmpty().isEmpty(),
                "Temp clip file should be deleted after completion",
            )

            engine.stop()
            assertEquals(0, fake.stopCalls)
            assertEquals(1, fake.releaseCalls)
        }

    @Test
    fun deletesTempFileAndReleasesPlayerWhenStoppedMidPlayback() =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val fake =
                FakeClipMediaPlayer(
                    stayPlayingUntilStopped = true,
                    onStart = { started.complete(Unit) },
                )
            val engine = AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { fake })
            val words = mutableListOf<Int>()

            val job =
                launch(Dispatchers.Default) {
                    engine.play(
                        clipBytes = byteArrayOf(5, 6, 7),
                        wordTimings = listOf(listOf(0.0, 0.5)),
                        onWord = { words += it },
                    )
                }

            started.await()
            engine.stop()
            job.join()

            assertEquals(1, fake.stopCalls)
            assertEquals(1, fake.releaseCalls)
            assertFalse(words.contains(-1), "END_OF_LINE should not be emitted when stopped")
            assertTrue(tempCacheDir.listFiles().orEmpty().isEmpty(), "Temp clip file should be deleted after stop")
        }

    @Test
    fun deletesTempFileAndReleasesPlayerWhenPrepareFails() =
        runBlocking {
            val fake =
                FakeClipMediaPlayer(
                    prepareError = IOException("corrupt clip"),
                )
            val engine = AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { fake })

            assertFailsWith<IOException> {
                engine.play(
                    clipBytes = byteArrayOf(9, 8, 7),
                    wordTimings = listOf(listOf(0.0, 0.5)),
                    onWord = {},
                )
            }

            assertEquals(0, fake.stopCalls, "stop() must not be called when player was never prepared")
            assertEquals(1, fake.releaseCalls)
            assertTrue(tempCacheDir.listFiles().orEmpty().isEmpty(), "Temp clip file should be deleted after failure")
        }

    @Test
    fun deletesTempFileAndReleasesPlayerWhenCoroutineIsCancelled() =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val fake =
                FakeClipMediaPlayer(
                    stayPlayingUntilStopped = true,
                    onStart = { started.complete(Unit) },
                )
            val engine = AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { fake })

            val job =
                launch(Dispatchers.Default) {
                    engine.play(
                        clipBytes = byteArrayOf(1, 2, 3),
                        wordTimings = listOf(listOf(0.0, 0.5)),
                        onWord = {},
                    )
                }

            started.await()
            job.cancelAndJoin()

            assertEquals(1, fake.releaseCalls)
            assertTrue(
                tempCacheDir.listFiles().orEmpty().isEmpty(),
                "Temp clip file should be deleted after cancellation",
            )
        }

    @Test
    fun stopIsSafeBeforePreparedAndWhenMediaPlayerStopThrowsIllegalState() =
        runBlocking {
            val idleEngine = AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir })
            idleEngine.stop()
            idleEngine.stop()

            lateinit var engineDuringPrepare: AndroidClipPlayerEngine
            val unpreparedFake =
                FakeClipMediaPlayer(
                    onPrepare = { engineDuringPrepare.stop() },
                )
            engineDuringPrepare =
                AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { unpreparedFake })
            engineDuringPrepare.play(byteArrayOf(1), listOf(listOf(0.0, 0.5))) {}
            assertEquals(0, unpreparedFake.stopCalls, "stop() must not invoke MediaPlayer.stop() before prepared")
            assertEquals(1, unpreparedFake.releaseCalls)
            assertTrue(tempCacheDir.listFiles().orEmpty().isEmpty())

            val started = CompletableDeferred<Unit>()
            val throwingStopFake =
                FakeClipMediaPlayer(
                    stayPlayingUntilStopped = true,
                    stopError = IllegalStateException("Error state"),
                    onStart = { started.complete(Unit) },
                )
            val throwingEngine =
                AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { throwingStopFake })
            val job =
                launch(Dispatchers.Default) {
                    throwingEngine.play(byteArrayOf(2), listOf(listOf(0.0, 0.5))) {}
                }
            started.await()
            throwingEngine.stop()
            job.join()

            assertEquals(1, throwingStopFake.stopCalls)
            assertEquals(1, throwingStopFake.releaseCalls)
            assertTrue(tempCacheDir.listFiles().orEmpty().isEmpty())
        }

    @Test
    fun androidClipPlayerCleansUpTempFileOnInvalidClipInAppCacheDir() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            AppContext.app = context
            AndroidClipPlayer.stop()

            val before =
                context.cacheDir
                    .listFiles()
                    .orEmpty()
                    .map { it.name }
                    .toSet()
            try {
                AndroidClipPlayer.play(byteArrayOf(1, 2, 3, 4), listOf(listOf(0.0, 0.1))) {}
            } catch (_: Throwable) {
                // Invalid bytes may fail in MediaPlayer; temp file cleanup must still happen.
            }
            val after =
                context.cacheDir
                    .listFiles()
                    .orEmpty()
                    .map { it.name }
                    .toSet()
            assertEquals(before, after, "No leftover clip temp files should remain in cacheDir")
        }

    @Test
    fun speedReachesThePlayerAtBedtimeRateAndStartsOnce() =
        runBlocking {
            val fake = FakeClipMediaPlayer(positionsMs = listOf(10))
            val engine = AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { fake })

            engine.play(byteArrayOf(1), listOf(listOf(0.0, 0.5)), 0.85f) {}

            assertEquals(listOf(0.85f), fake.speeds)
            assertEquals(0, fake.startCalls, "setSpeed starts a prepared player, so start() must not follow it")
            assertEquals(1, fake.releaseCalls)
        }

    @Test
    fun speedIsNotSetAtNormalRate() =
        runBlocking {
            val fake = FakeClipMediaPlayer(positionsMs = listOf(10))
            val engine = AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { fake })

            engine.play(byteArrayOf(1), listOf(listOf(0.0, 0.5))) {}

            assertTrue(fake.speeds.isEmpty())
            assertEquals(1, fake.startCalls)
        }

    @Test
    fun spanSeeksToStartStopsAtEndAndDeletesTempFile() =
        runBlocking {
            val fake =
                FakeClipMediaPlayer(positionsMs = listOf(500, 600, 700, 800, 900), stayPlayingUntilStopped = true)
            val engine = AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { fake })

            engine.playSpan(byteArrayOf(1, 2), startS = 0.5, endS = 0.8)

            assertEquals(listOf(500), fake.seeks)
            assertEquals(1, fake.startCalls)
            assertEquals(1, fake.stopCalls, "the span must be stopped at its end")
            assertEquals(1, fake.releaseCalls)
            assertTrue(tempCacheDir.listFiles().orEmpty().isEmpty(), "Temp clip file should be deleted after a span")
        }

    @Test
    fun spanAtBedtimeRateSetsSpeedAndSeeksBeforeStarting() =
        runBlocking {
            val fake = FakeClipMediaPlayer(positionsMs = listOf(100, 300))
            val engine = AndroidClipPlayerEngine(cacheDirProvider = { tempCacheDir }, playerFactory = { fake })

            engine.playSpan(byteArrayOf(1), startS = 0.1, endS = 0.2, rate = 0.85f)

            assertEquals(listOf(100), fake.seeks)
            assertEquals(listOf(0.85f), fake.speeds)
            assertEquals(0, fake.startCalls)
        }

    private class FakeClipMediaPlayer(
        private val positionsMs: List<Int> = emptyList(),
        private val stayPlayingUntilStopped: Boolean = false,
        private val prepareError: Throwable? = null,
        private val stopError: Throwable? = null,
        private val onSetDataSource: (String) -> Unit = {},
        private val onPrepare: () -> Unit = {},
        private val onStart: () -> Unit = {},
    ) : ClipMediaPlayer {
        private var playing = false
        private var pollIndex = 0
        var stopCalls = 0
            private set
        var releaseCalls = 0
            private set
        var startCalls = 0
            private set
        val speeds = mutableListOf<Float>()
        val seeks = mutableListOf<Int>()

        override fun seekTo(positionMs: Int) {
            seeks += positionMs
        }

        override fun setDataSource(path: String) {
            onSetDataSource(path)
        }

        override fun prepare() {
            onPrepare()
            prepareError?.let { throw it }
        }

        override fun start() {
            startCalls += 1
            playing = true
            onStart()
        }

        override fun setSpeed(speed: Float) {
            speeds += speed
            playing = true
            onStart()
        }

        override fun stop() {
            stopCalls += 1
            playing = false
            stopError?.let { throw it }
        }

        override fun release() {
            releaseCalls += 1
            playing = false
        }

        override val isPlaying: Boolean
            get() {
                if (!playing) return false
                if (stayPlayingUntilStopped) return true
                return pollIndex < positionsMs.size
            }

        override val currentPositionMs: Int
            get() {
                if (positionsMs.isEmpty()) return 0
                val idx = pollIndex.coerceAtMost(positionsMs.lastIndex)
                pollIndex += 1
                return positionsMs[idx]
            }
    }
}
