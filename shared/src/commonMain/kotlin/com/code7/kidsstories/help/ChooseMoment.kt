@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.content.ChooseOption
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.engine.fillIns
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.TargetRef
import com.code7.kidsstories.text.hiddenFromReaders
import com.code7.kidsstories.text.largeText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import kotlin.math.pow

private object ChooseConst {
    const val CARD_W = 300f
    const val CARD_H = 330f
    const val CARD_RADIUS = 38f
    const val PORTRAIT_SIZE = 250f
    const val CARD_GAP = 70f
    const val BOTTOM_OFFSET = 90f
    const val LABEL_BOTTOM_PAD = 20f
    const val LABEL_SIZE = 30f

    /** With enlarged text the label may be this large (units), and the portrait takes what it leaves. */
    const val LABEL_W = 280f
    const val LABEL_H = 130f
    const val FADE_IN_MS = 300
    const val BOB_MS = 2400
    const val BOB_RISE = -8f
    const val PICK_ANIM_MS = 1000
    const val UNPICK_ANIM_MS = 300
    const val PICK_HOLD_MS = 1100L
    const val PICKED_RING = 10f
}

private val DimColor = Color(0xFF1E1932)
private val LabelInk = Color(0xFF3B2F2F)
private val BedtimeCard = Color(0xFFF6F1FF)
private val PickedRing = Color(0xFFFFD54A)

/**
 * player.js `HELPS.choose`: dims the stage and shows the choice cards with each friend's portrait and label.
 * Picking a card celebrates (`Sfx.YAY` + the friend's voice), animates the picked card, and branches to `option.next`.
 */
class ChooseMoment(
    override val spec: HelpSpec.Choose,
    private val env: HelpEnv,
) : HelpMoment {
    private var pickedIndex: Int? by mutableStateOf(null)

    @Composable
    override fun Overlay(scope: HelpScope) {
        val animate = LocalAnimateScene.current
        val backdrop = remember { Animatable(if (animate) 0f else 1f) }
        LaunchedEffect(animate) {
            if (animate) backdrop.animateTo(1f, tween(ChooseConst.FADE_IN_MS)) else backdrop.snapTo(1f)
        }
        val coroutines = rememberCoroutineScope()

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(DimColor.copy(alpha = 0.42f * backdrop.value)),
        ) {
            val unit = maxWidth / ArtGeometry.STAGE_W
            Row(
                Modifier.align(Alignment.Center).padding(bottom = unit * ChooseConst.BOTTOM_OFFSET),
                horizontalArrangement = Arrangement.spacedBy(unit * ChooseConst.CARD_GAP),
            ) {
                spec.options.forEachIndexed { i, option ->
                    ChoiceCard(
                        index = i,
                        option = option,
                        unit = unit,
                        animate = animate,
                        bedtime = env.bedtime,
                        childName = env.childName,
                        pickedIndex = pickedIndex,
                        onPick = { coroutines.launch { pick(i, scope) } },
                    )
                }
            }
        }
    }

    internal fun startPick(
        index: Int,
        scope: HelpScope,
    ): Boolean {
        val option = if (pickedIndex == null) spec.options.getOrNull(index) else null
        if (option == null) return false
        pickedIndex = index
        scope.sounds.play(Sfx.YAY)
        scope.sounds.play(friendVoice(option.who))
        return true
    }

    internal suspend fun pick(
        index: Int,
        scope: HelpScope,
    ) {
        if (!startPick(index, scope)) return
        delay(ChooseConst.PICK_HOLD_MS)
        scope.complete(HelpResult.Chosen(index))
    }

    // A choose page has no scene target: a scene tap is never the answer.
    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean = false

    override fun hintTargets(scope: HelpScope): List<TargetRef> = emptyList()

    override fun hintSpots(scope: HelpScope): List<HintSpot> =
        if (pickedIndex != null) {
            emptyList()
        } else {
            val card = Size(ChooseConst.CARD_W, ChooseConst.CARD_H)
            cardCenters(spec.options.size).map { HintSpot(it, card, HintStyle.RING, radius = ChooseConst.CARD_RADIUS) }
        }

    /** The centre of each card, in stage units: a centred row, lifted by [ChooseConst.BOTTOM_OFFSET]'s padding. */
    internal fun cardCenters(count: Int): List<Offset> {
        val rowW = count * ChooseConst.CARD_W + (count - 1) * ChooseConst.CARD_GAP
        val top = (ArtGeometry.STAGE_H - (ChooseConst.CARD_H + ChooseConst.BOTTOM_OFFSET)) / 2f
        return List(count) {
            Offset(
                (ArtGeometry.STAGE_W - rowW) / 2f + ChooseConst.CARD_W / 2f +
                    it * (ChooseConst.CARD_W + ChooseConst.CARD_GAP),
                top + ChooseConst.CARD_H / 2f,
            )
        }
    }

    override suspend fun auto(scope: HelpScope) {
        if (spec.options.isEmpty()) return
        scope.fingerTap(cardCenters(spec.options.size).first())
        pick(0, scope)
    }
}

@Composable
private fun rememberCardBobY(
    active: Boolean,
    index: Int,
): State<Float> {
    if (!active) return NoBob
    val inf = rememberInfiniteTransition()
    // A State, read in graphicsLayer {} only: a bob frame redraws the card and does not recompose it.
    return inf.animateFloat(
        0f,
        ChooseConst.BOB_RISE,
        infiniteRepeatable(
            tween(ChooseConst.BOB_MS / 2, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
            StartOffset(if (index % 2 == 1) ChooseConst.BOB_MS / 2 else 0),
        ),
    )
}

private val NoBob: State<Float> = mutableStateOf(0f)

private fun pickScaleAndRotation(
    isPicked: Boolean,
    progress: Float,
    unpickedScale: Float,
): Pair<Float, Float> =
    if (!isPicked) {
        unpickedScale to 0f
    } else if (progress <= 0.4f) {
        val f = progress / 0.4f
        (1f + 0.15f * f) to (-3f * f)
    } else {
        val f = (progress - 0.4f) / 0.6f
        (1.15f - 0.10f * f) to (-3f * (1f - f))
    }

@Suppress("LongParameterList", "LongMethod")
@Composable
private fun ChoiceCard(
    index: Int,
    option: ChooseOption,
    unit: Dp,
    animate: Boolean,
    bedtime: Boolean,
    childName: String?,
    pickedIndex: Int?,
    onPick: () -> Unit,
) {
    val label = fillIns(option.label, childName, null)
    val isPicked = pickedIndex == index
    val isUnpicked = pickedIndex != null && pickedIndex != index
    val bobY = rememberCardBobY(animate && pickedIndex == null, index)

    val pickedProgress = remember { Animatable(0f) }
    LaunchedEffect(isPicked, animate) {
        if (isPicked && !animate) {
            pickedProgress.snapTo(1f)
        } else if (isPicked) {
            pickedProgress.animateTo(
                1f,
                tween(ChooseConst.PICK_ANIM_MS, easing = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)),
            )
        }
    }
    val unpickedAlpha by animateFloatAsState(
        if (isUnpicked) 0f else 1f,
        tween(ChooseConst.UNPICK_ANIM_MS),
    )
    val unpickedScale by animateFloatAsState(
        if (isUnpicked && animate) 0.7f else 1f,
        tween(ChooseConst.UNPICK_ANIM_MS),
    )

    val pressScale = remember { Animatable(1f) }
    val coroutines = rememberCoroutineScope()
    val cardBg = if (bedtime) BedtimeCard else Color.White

    Box(
        Modifier
            .size(unit * ChooseConst.CARD_W, unit * ChooseConst.CARD_H)
            .graphicsLayer {
                val u = size.width / ChooseConst.CARD_W
                translationY = bobY.value * u
                alpha = unpickedAlpha
                val (pickScale, pickRot) = pickScaleAndRotation(isPicked, pickedProgress.value, unpickedScale)
                scaleX = pickScale * pressScale.value
                scaleY = pickScale * pressScale.value
                rotationZ = pickRot
            }.drawBehind {
                val u = size.width / ChooseConst.CARD_W
                val radius = ChooseConst.CARD_RADIUS * u
                drawRoundShadow(Color.Black.copy(alpha = 0.25f), dy = 22f * u, blur = 40f * u, radius = radius)
                if (isPicked) {
                    val ring = ChooseConst.PICKED_RING * u * pickedProgress.value
                    drawRoundRect(
                        PickedRing,
                        topLeft = Offset(-ring, -ring),
                        size = Size(size.width + 2 * ring, size.height + 2 * ring),
                        cornerRadius = CornerRadius(radius + ring),
                    )
                } else {
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.12f),
                        topLeft = Offset(0f, 10f * u),
                        size = size,
                        cornerRadius = CornerRadius(radius),
                    )
                }
            }.clip(RoundedCornerShape(unit * ChooseConst.CARD_RADIUS))
            .background(cardBg)
            .pointerInput(index, onPick, animate) {
                detectTapGestures(
                    onPress = {
                        if (!animate) return@detectTapGestures
                        coroutines.launch { pressScale.animateTo(0.95f, tween(70)) }
                        tryAwaitRelease()
                        coroutines.launch {
                            pressScale.animateTo(
                                1f,
                                spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                            )
                        }
                    },
                    onTap = { onPick() },
                )
            }.semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
                onClick(label = label) {
                    onPick()
                    true
                }
            },
    ) {
        ChoiceFace(option.who, label, unit)
    }
}

/** The portrait over the label. With enlarged text the portrait takes what the label leaves. */
@Composable
private fun ChoiceFace(
    who: String,
    label: String,
    unit: Dp,
) {
    val textSize = with(LocalDensity.current) { (unit * ChooseConst.LABEL_SIZE).toSp() }
    val fit =
        largeText(
            listOf(label),
            TextStyle(fontFamily = fredokaFontFamily(), fontWeight = FontWeight.Bold),
            (unit * ChooseConst.LABEL_SIZE).value,
            maxWidth = unit * ChooseConst.LABEL_W,
            maxHeight = unit * ChooseConst.LABEL_H,
        )
    Column(
        Modifier.fillMaxSize().padding(bottom = unit * ChooseConst.LABEL_BOTTOM_PAD),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(Art.portrait(who)),
            null,
            if (fit.enlarged) {
                Modifier.weight(1f).fillMaxWidth()
            } else {
                Modifier.size(unit * ChooseConst.PORTRAIT_SIZE)
            },
        )
        Text(
            label,
            modifier = Modifier.hiddenFromReaders(),
            style =
                TextStyle(
                    fontFamily = fredokaFontFamily(),
                    fontWeight = FontWeight.Bold,
                    fontSize = if (fit.enlarged) fit.fontSize else textSize,
                    lineHeight = if (fit.enlarged) fit.lineHeight else TextUnit.Unspecified,
                    color = LabelInk,
                    textAlign = TextAlign.Center,
                ),
        )
    }
}

/**
 * Multi-layer soft shadow matching CSS `box-shadow` blur without a blur filter, so Android and iOS render identically.
 */
internal fun DrawScope.drawRoundShadow(
    color: Color,
    dy: Float,
    blur: Float,
    radius: Float,
    steps: Int = 12,
) {
    val layerAlpha = 1f - (1f - color.alpha).pow(1f / steps)
    for (i in 1..steps) {
        val grow = blur * (i / steps.toFloat() - 0.5f)
        drawRoundRect(
            color.copy(alpha = layerAlpha),
            topLeft = Offset(-grow, dy - grow),
            size = Size(size.width + 2 * grow, size.height + 2 * grow),
            cornerRadius = CornerRadius((radius + grow).coerceAtLeast(0f)),
        )
    }
}
