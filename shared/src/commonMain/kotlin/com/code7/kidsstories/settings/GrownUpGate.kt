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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.home.bounceTap
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.text.hiddenFromReaders
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private object GateConst {
    const val HOLD_MS = 3_000
    const val BANNER_MS = 2_000L
    const val EMPTY_MS = 200
    const val HIT_DP = 96
    const val LOOK_DP = 58
    const val RING_DP = 74
    const val PRESS_SCALE = 0.92f
    const val MAX_DIGITS = 3
    const val COMPACT_UNDER_DP = 480
    const val COMPACT_BUTTON_DP = 52
    const val MAX_WRONG = 3
    const val BANNER_TEXT = "Grown-ups: hold for 3 seconds"
}

/**
 * The small lock for grown-ups: hold it for 3 seconds and a question appears in a dialog over the screen; the right
 * answer calls [onOpen]. It is the only way into settings and, behind them, About and the licences.
 *
 * While the finger is down a ring fills around the lock over 3 s and the banner shows. Letting go early empties the
 * ring and does nothing else; a short tap just shows the banner for about 2 s. The touch area is 96 dp.
 * The question is a two-digit multiplication a 6-year-old cannot answer, new each time, and is never read aloud
 * (nothing here touches the narrator). [random] is for tests. Cancel, the scrim, system Back and three wrong
 * answers close it.
 */
@Suppress("LongMethod")
@Composable
fun GrownUpGate(
    onOpen: () -> Unit,
    sounds: Sounds = NoSounds,
    random: Random = Random,
) {
    val latest = rememberUpdatedState(onOpen)
    val ring = remember { Animatable(0f) }
    val coroutines = rememberCoroutineScope()
    var holding by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf(false) }
    var bannerTimer by remember { mutableStateOf<Job?>(null) }
    var asking by remember { mutableStateOf(false) }

    fun hideBannerSoon() {
        bannerTimer?.cancel()
        bannerTimer =
            coroutines.launch {
                delay(GateConst.BANNER_MS)
                banner = false
            }
    }

    Box(
        Modifier
            .size(GateConst.HIT_DP.dp)
            .testTag("grown-up-gate")
            .semantics {
                role = Role.Button
                contentDescription = GateConst.BANNER_TEXT
                // A screen reader takes the finger for itself, so the hold below never sees it. Its double-tap is
                // the short tap, its double-tap and hold opens the question (task 3049).
                onClick {
                    banner = true
                    hideBannerSoon()
                    true
                }
                onLongClick {
                    banner = false
                    asking = true
                    true
                }
            }.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    holding = true
                    banner = true
                    bannerTimer?.cancel()
                    // The ring follows the real time held, frame by frame, and the question comes at 3 s. An
                    // animation can't time this: with the system's "remove animations" setting it ends on its first
                    // frame, and any press then opened the gate (found on the tablet emulator in review).
                    val hold =
                        coroutines.launch {
                            ring.snapTo(0f)
                            val start = withFrameMillis { it }
                            var held = 0L
                            while (held < GateConst.HOLD_MS) {
                                held = withFrameMillis { it } - start
                                ring.snapTo((held.toFloat() / GateConst.HOLD_MS).coerceAtMost(1f))
                            }
                            holding = false
                            banner = false
                            ring.snapTo(0f)
                            asking = true
                        }
                    waitForUpOrCancellation()
                    holding = false
                    if (hold.isActive) {
                        hold.cancel()
                        coroutines.launch { ring.animateTo(0f, tween(GateConst.EMPTY_MS)) }
                    } else {
                        coroutines.launch { ring.snapTo(0f) }
                    }
                    hideBannerSoon()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (banner) GateBanner()
        GateLock(ring.value, holding)
    }

    if (asking) {
        GateQuestionDialog(
            sounds = sounds,
            random = random,
            onClose = { asking = false },
            onPassed = {
                asking = false
                latest.value()
            },
        )
    }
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
                // The button already says these words.
                .hiddenFromReaders()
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
        // The track shows only while held, so the idle lock looks as it always did.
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

/**
 * The question, centred over the screen. A dialog window blocks the scene behind it; the scrim, system Back and
 * Cancel close it. On a phone held sideways the field and the buttons share one row, so all of it fits above the
 * keyboard (task 1987). All its state lives here, so closing (or passing) and opening again starts clean.
 */
@Suppress("LongMethod")
@Composable
private fun GateQuestionDialog(
    sounds: Sounds,
    random: Random,
    onClose: () -> Unit,
    onPassed: () -> Unit,
) {
    var question by remember { mutableStateOf(GateMath.nextQuestion(random)) }
    var answer by remember { mutableStateOf("") }
    var wrong by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    val fredoka = fredokaFontFamily()
    val check = {
        val n = GateMath.parseAnswer(answer)
        if (n != null) {
            if (GateMath.isCorrect(question, n)) {
                onPassed()
            } else {
                wrong++
                answer = ""
                question = GateMath.nextQuestion(random)
                if (wrong >= GateConst.MAX_WRONG) onClose()
            }
        }
    }
    // Read from the screen, not from the space left by the keyboard: a layout that changed when the keyboard came up
    // would move the field and close the keyboard again.
    val compact =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height
                .toDp()
        } <
            GateConst.COMPACT_UNDER_DP.dp
    LaunchedEffect(Unit) { focus.requestFocus() }

    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier
                .testTag("gate-question")
                .imePadding()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 420.dp)
                .background(Color(0xFFFFF6E6), RoundedCornerShape(28.dp))
                .padding(if (compact) 10.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
        ) {
            Text(
                "Grown-ups: what is ${question.display}?",
                modifier = Modifier.semantics { heading() },
                fontFamily = fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 20.sp else 26.sp,
                color = Ink,
                textAlign = TextAlign.Center,
            )
            if (!compact) AnswerField(answer, 160.dp, focus, { answer = it }, check)
            if (wrong > 0) {
                Text(
                    "Not quite. Here is a new one.",
                    fontFamily = fredoka,
                    fontSize = if (compact) 16.sp else 20.sp,
                    color = Orange,
                    modifier = Modifier.testTag("gate-wrong"),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GateButton("Cancel", Color(0xFFE6D5B8), Ink, sounds, compact, onClose)
                if (compact) AnswerField(answer, 84.dp, focus, { answer = it }, check)
                GateButton("Check", Orange, Color.White, sounds, compact, check)
            }
        }
    }
}

/** The digits field. A phone held sideways puts it between the buttons ([GateQuestionDialog]'s compact layout). */
@Composable
private fun AnswerField(
    answer: String,
    width: Dp,
    focus: FocusRequester,
    onAnswer: (String) -> Unit,
    onDone: () -> Unit,
) {
    BasicTextField(
        value = answer,
        onValueChange = { v -> onAnswer(v.filter { it in '0'..'9' }.take(GateConst.MAX_DIGITS)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        textStyle =
            TextStyle(
                fontFamily = fredokaFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                color = Ink,
                textAlign = TextAlign.Center,
            ),
        cursorBrush = SolidColor(Orange),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) { inner() }
        },
        modifier =
            Modifier
                .width(width)
                .background(Color.White, RoundedCornerShape(28.dp))
                .border(3.dp, Color(0xFFE6D5B8), RoundedCornerShape(28.dp))
                .focusRequester(focus)
                .testTag("gate-answer")
                .semantics { contentDescription = "Answer" },
    )
}

@Composable
private fun GateButton(
    label: String,
    fill: Color,
    textColor: Color,
    sounds: Sounds,
    compact: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .testTag("gate-" + label.lowercase())
            // For a grown-up's finger: under the 96 dp of the child's buttons, over Android's 48 dp.
            .then(if (compact) Modifier.height(GateConst.COMPACT_BUTTON_DP.dp) else Modifier)
            .bounceTap(sounds, label, onClick = onClick)
            .background(fill, RoundedCornerShape(50))
            .padding(horizontal = if (compact) 12.dp else 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            modifier = Modifier.hiddenFromReaders(),
            fontFamily = fredokaFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 20.sp else 24.sp,
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}
