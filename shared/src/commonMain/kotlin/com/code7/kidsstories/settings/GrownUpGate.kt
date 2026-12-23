@file:Suppress("MagicNumber")

package com.code7.kidsstories.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.home.bounceTap
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object GateConst {
    const val HOLD_MS = 3_000
    const val BANNER_MS = 2_000L
    const val EMPTY_MS = 200
    const val HIT_DP = 96
    const val LOOK_DP = 58
    const val RING_DP = 74
    const val PRESS_SCALE = 0.92f
    const val BANNER_TEXT = "Grown-ups: hold for 3 seconds"
}

/**
 * The small lock for grown-ups: hold it for 3 seconds to pass to a math question, then enter
 * the correct answer to call [onOpen].
 *
 * While the finger is down a ring fills around the lock over 3 s and the banner shows.
 * Letting go early empties the ring and does nothing else; a short tap just shows the banner.
 * The touch area is 96 dp.
 *
 * After the hold, a random two-digit multiplication question appears. The question is never
 * read aloud. A correct answer calls [onOpen]; a wrong answer shows "Not quite — try again!"
 * and gives a new question.
 */
@Suppress("LongMethod")
@Composable
fun GrownUpGate(
    onOpen: () -> Unit,
    sounds: Sounds = NoSounds,
) {
    val latest = rememberUpdatedState(onOpen)
    val ring = remember { Animatable(0f) }
    val coroutines = rememberCoroutineScope()
    var holding by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf(false) }
    var bannerTimer by remember { mutableStateOf<Job?>(null) }
    var phase by remember { mutableStateOf<GatePhase>(GatePhase.Idle) }
    var question by remember { mutableStateOf<GateMath.Question?>(null) }
    var answerText by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    Box(
        Modifier
            .size(GateConst.HIT_DP.dp)
            .testTag("grown-up-gate")
            .semantics {
                role = Role.Button
                contentDescription = GateConst.BANNER_TEXT
            }.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    // If already in the question phase, ignore touches on the lock area
                    // (they go to the question UI below instead)
                    if (phase !is GatePhase.Idle) return@awaitEachGesture
                    holding = true
                    banner = true
                    bannerTimer?.cancel()
                    val hold =
                        coroutines.launch {
                            ring.snapTo(0f)
                            val start = withFrameMillis { it }
                            var held = 0L
                            while (held < GateConst.HOLD_MS) {
                                held = withFrameMillis { it } - start
                                ring.snapTo((held.toFloat() / GateConst.HOLD_MS).coerceAtMost(1f))
                            }
                            // Hold complete: show the math question
                            phase = GatePhase.Question
                            question = GateMath.nextQuestion()
                            answerText = ""
                            feedback = null
                        }
                    waitForUpOrCancellation()
                    holding = false
                    if (hold.isActive) {
                        hold.cancel()
                        coroutines.launch { ring.animateTo(0f, tween(GateConst.EMPTY_MS)) }
                    } else {
                        coroutines.launch { ring.snapTo(0f) }
                    }
                    bannerTimer =
                        coroutines.launch {
                            delay(GateConst.BANNER_MS)
                            banner = false
                        }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (banner && phase is GatePhase.Idle) GateBanner()
        GateLock(ring.value, holding)
    }

    // The question UI is drawn below the lock when in question phase
    if (phase is GatePhase.Question && question != null) {
        GateQuestion(
            question = question!!,
            answerText = answerText,
            onAnswerChange = { answerText = it },
            feedback = feedback,
            onCheck = {
                if (GateMath.isCorrect(question!!, GateMath.parseAnswer(answerText) ?: -1)) {
                    latest.value()
                } else {
                    feedback = "Not quite — try again!"
                    answerText = ""
                    question = GateMath.nextQuestion()
                }
            },
            onTryAgain = {
                question = GateMath.nextQuestion()
                answerText = ""
                feedback = null
            },
            sounds = sounds,
        )
    }
}

private sealed interface GatePhase {
    data object Idle : GatePhase

    data object Question : GatePhase
}

@Composable
private fun GateBanner() {
    Text(
        GateConst.BANNER_TEXT,
        fontFamily = fredokaFontFamily(),
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        color = Color.White,
        modifier =
            Modifier
                .wrapContentSize(Alignment.CenterEnd, unbounded = true)
                .offset(x = -(GateConst.HIT_DP + 4).dp)
                .background(Color(0xCC3B2F2F), RoundedCornerShape(50))
                .padding(horizontal = 20.dp, vertical = 10.dp),
    )
}

@Composable
private fun GateLock(
    progress: Float,
    holding: Boolean,
) {
    Canvas(Modifier.size(GateConst.RING_DP.dp).scale(if (holding) GateConst.PRESS_SCALE else 1f)) {
        val ringWidth = 7.dp.toPx()
        val inset = ringWidth / 2
        if (holding || progress > 0f) {
            drawArc(
                Color(0x33000000),
                0f,
                360f,
                false,
                Offset(inset, inset),
                Size(size.width - ringWidth, size.height - ringWidth),
                style = Stroke(ringWidth),
            )
        }
        if (progress > 0f) {
            drawArc(
                Color(0xFFE8590C),
                -90f,
                360f * progress,
                false,
                Offset(inset, inset),
                Size(size.width - ringWidth, size.height - ringWidth),
                style = Stroke(ringWidth, cap = StrokeCap.Round),
            )
        }
        val lookPx = GateConst.LOOK_DP.dp.toPx()
        val shift = (size.width - lookPx) / 2
        drawCircle(if (holding) Color(0xFFFFE0B2) else Color.White, radius = lookPx / 2)
        val lock = Color(0xFF8E8AA6)

        fun x(f: Float) = shift + lookPx * f
        drawRoundRect(
            lock,
            Offset(x(0.3f), x(0.48f)),
            Size(lookPx * 0.4f, lookPx * 0.3f),
            CornerRadius(lookPx * 0.07f),
        )
        drawArc(
            lock,
            180f,
            180f,
            false,
            Offset(x(0.36f), x(0.24f)),
            Size(lookPx * 0.28f, lookPx * 0.34f),
            style = Stroke(lookPx * 0.07f, cap = StrokeCap.Butt),
        )
    }
}

@Suppress("LongMethod")
@Composable
private fun GateQuestion(
    question: GateMath.Question,
    answerText: String,
    onAnswerChange: (String) -> Unit,
    feedback: String?,
    onCheck: () -> Unit,
    onTryAgain: () -> Unit,
    sounds: Sounds,
) {
    val fredoka = fredokaFontFamily()
    val orange = Color(0xFFE8590C)
    val ink = Color(0xFF3B2F2F)

    Box(
        Modifier.padding(top = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Question text
            Text(
                "What is ${question.display}?",
                fontFamily = fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                color = ink,
                textAlign = TextAlign.Center,
            )

            // Answer input
            BasicTextField(
                value = answerText,
                onValueChange = onAnswerChange,
                singleLine = true,
                textStyle =
                    TextStyle(
                        fontFamily = fredoka,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        color = ink,
                        textAlign = TextAlign.Center,
                    ),
                cursorBrush =
                    androidx.compose.ui.graphics
                        .SolidColor(orange),
                modifier =
                    Modifier
                        .width(140.dp)
                        .size(height = 56.dp, width = 140.dp)
                        .background(Color.White, RoundedCornerShape(28.dp))
                        .border(3.dp, Color(0xFFE6D5B8), RoundedCornerShape(28.dp))
                        .testTag("gate-answer-input"),
            )

            // Check button
            Box(
                Modifier
                    .size(width = 120.dp, height = 56.dp)
                    .bounceTap(sounds, "Check", onClick = onCheck)
                    .background(orange, RoundedCornerShape(28.dp))
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Check",
                    fontFamily = fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = Color.White,
                )
            }

            // Feedback message
            feedback?.let { msg ->
                Text(
                    msg,
                    fontFamily = fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = Color(0xFFE8590C),
                )
            }

            // Try again button
            Box(
                Modifier
                    .size(width = 180.dp, height = 48.dp)
                    .bounceTap(sounds, "Try again", onClick = onTryAgain)
                    .background(Color(0xFFE6D5B8), RoundedCornerShape(28.dp))
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Try again",
                    fontFamily = fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = ink,
                )
            }
        }
    }
}
