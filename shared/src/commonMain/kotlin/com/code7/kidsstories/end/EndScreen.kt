@file:Suppress("MagicNumber", "TooManyFunctions")

package com.code7.kidsstories.end

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Page
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.content.displayName
import com.code7.kidsstories.engine.GivenRules
import com.code7.kidsstories.engine.GivenState
import com.code7.kidsstories.engine.StoryMemory
import com.code7.kidsstories.home.bounceTap
import com.code7.kidsstories.home.tomorrowFriend
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.Look
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.SceneView
import com.code7.kidsstories.stage.StageSizing
import com.code7.kidsstories.stage.snowmanStartItems
import com.code7.kidsstories.text.LargeText
import com.code7.kidsstories.text.hiddenFromReaders
import com.code7.kidsstories.text.largeText
import com.code7.kidsstories.text.textScale
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

/** Sizes, colours and timings of the prototype's `#end` (player.js `showEnd`, player.css:193-213). */
private object EndConst {
    const val CARD_CENTER_X = 0.44f
    const val CARD_CENTER_Y = 0.48f
    const val CARD_W = 600f
    const val CARD_RADIUS = 40f
    const val CARD_PAD_H = 30f
    const val CARD_PAD_TOP = 28f
    const val CARD_PAD_BOTTOM = 14f
    const val TITLE_SIZE = 64f
    const val ROW_H = 170f
    const val ROW_GAP = 4f
    const val ROW_FRIEND_SCALE = 0.9f
    const val MAX_CAST = 4
    const val PATHS_SIZE = 26f
    const val PAW_SIZE = 26f
    const val PAW_GAP = 8f
    const val BTN_GAP = 22f
    const val BTN_PAD_H = 34f
    const val BTN_PAD_V = 16f
    const val BTN_SIZE = 28f
    const val BTN_SHADOW_DY = 7f
    const val TOMORROW_RIGHT = 34f
    const val TOMORROW_W = 200f
    const val TOMORROW_PAD = 14f
    const val TOMORROW_RADIUS = 30f
    const val TOMORROW_SIL_W = 150f
    const val TOMORROW_SIL_H = 156f
    const val TOMORROW_TEXT_SIZE = 24f
    const val TOMORROW_TEXT_LINE = 27.6f
    const val SLEEP_DELAY_MS = 3_500L
    const val SLEEP_FADE_MS = 5_000
    const val CARD_POP_MS = 600
    const val HOP_MS = 1_600
    const val HOP_HEIGHT = 22f
    const val SHADOW_STEPS = 5

    // With the system's text enlarged the two cards get more room (stage units), see largeText.
    const val LARGE_CARD_LEFT = 130f
    const val LARGE_CARD_W = 700f
    const val LARGE_TOMORROW_W = 300f
    const val TITLE_H = 170f
    const val PATHS_H = 150f
    const val BTN_TEXT_H = 90f
    const val TOMORROW_TEXT_H = 300f
    val DayBackdrop = Color(0xFF19142D)
    val DayScrim = Color(0x5919142D) // rgba(25,20,45,.35)
    val BedtimeBackdrop = Color(0xFF0A0A23)
    val BedtimeScrim = Color(0x8C0A0A23) // rgba(10,10,35,.55)
    val BedtimeSleepScrim = Color(0xDB060616) // rgba(6,6,22,.86)
    val CardDay = Color(0xFFFFFBF3)
    val CardNight = Color(0xFF2E2A52)
    val TitleDay = Color(0xFFE8590C)
    val TitleNight = Color(0xFFFFE08A)
    val PathsDay = Color(0xFF6B5A50)
    val PathsNight = Color(0xFFCFC6F0)
    val PawOff = Color(0xFFE8DFD3)
    val PawOn = Color(0xFFFF9F43)
    val BlueBtn = Color(0xFF4D96FF)
    val BlueBtnShadow = Color(0xFF2F6FC8)
    val OrangeBtn = Color(0xFFFF9F43)
    val OrangeBtnShadow = Color(0xFFD9782A)
    val Ink = Color(0xFF3B2F2F)
    val GroundShadow = Color(0xFF2B1E10)
}

/** Scales stage units (1180 x 820) to the screen. */
internal class EndUnits(
    val k: Float,
    private val density: Density,
) {
    fun dp(v: Float): Dp = (v * k).dp

    /**
     * Text size for [v] stage units, but not under 12 dp: on a phone's small stage (k about 0.44) the smallest label
     * ("Animal Friends", 22 units) would be under 10 dp (task 1987). A tablet (k 0.7 and up) never reaches the floor.
     */
    fun sp(v: Float): TextUnit = with(density) { size(v).dp.toSp() }

    /** [sp] in dp: what [largeText] starts from. */
    fun size(v: Float): Float = maxOf(v * k, StageSizing.MIN_TEXT_DP)

    /** True when the system asks for larger text than the default; the layout then makes more room for it. */
    val large: Boolean = density.textScale(StageSizing.MIN_TEXT_DP) > 1f

    /** A line height for [v] stage units, with the floor that goes with [sp]'s. */
    fun spLine(v: Float): TextUnit = with(density) { line(v).dp.toSp() }

    fun line(v: Float): Float = maxOf(v * k, StageSizing.MIN_LINE_DP)

    fun px(v: Float): Float = v * k * density.density
}

private val EndUnits.cardWidth: Float get() = if (large) EndConst.LARGE_CARD_W else EndConst.CARD_W

/** Title shown at the top of [EndScreen], matching `player.js` `showEnd()`. */
internal fun endTitle(
    story: Story,
    bedtime: Boolean,
    childName: String,
    kit: Kit? = null,
): String =
    when {
        bedtime -> {
            val first = story.cast.firstOrNull()
            val name =
                if (first == null) {
                    ""
                } else {
                    kit?.friends?.get(first)?.displayName(first) ?: first.replaceFirstChar { it.uppercaseChar() }
                }
            if (name.isEmpty()) "Good night!" else "Good night, $name!"
        }

        story.pack == "family" -> {
            "The End · Merry Christmas, ${childName.ifBlank { "friend" }}!"
        }

        else -> {
            "The End"
        }
    }

/** Resolves the ending [Page] reached by following [path] from [Story.start], falling back to the last end page. */
internal fun endPageFor(
    story: Story,
    path: String,
): Page? {
    val byId = story.pages.associateBy { it.id }
    var current = byId[story.start]
    var choiceIdx = 0
    repeat(story.pages.size + 1) {
        val page = current ?: return@repeat
        if (page.end) return page
        val help = page.help
        current =
            if (help is HelpSpec.Choose) {
                val idx = path.getOrNull(choiceIdx)?.digitToIntOrNull()
                choiceIdx++
                idx?.let { help.options.getOrNull(it)?.next }?.let { byId[it] }
            } else {
                page.next?.let { byId[it] }
            }
    }
    return story.pages.lastOrNull { it.end }
}

/** What the path gave to friends and places, as the end page's scene shows it (task 2190). */
private fun endGiven(
    story: Story,
    path: String,
    colors: Map<String, String>,
    endPage: Page?,
): GivenState =
    endPage?.let { GivenRules.stateFor(story, GivenRules.trailForPath(story, path, colors), it) } ?: GivenState.None

private fun scenePageCanRender(page: Page?): Boolean {
    val scene = page?.scene
    val geo = scene?.let { ArtGeometry.SETTINGS[it.setting] }
    return scene != null &&
        geo != null &&
        scene.time in geo.sky &&
        scene.friends.all { it.who in ArtGeometry.FRIENDS } &&
        scene.props.all { it.kind in ArtGeometry.PROPS }
}

/**
 * The end of a story (prototype `#end`): plays [Sfx.YAY] once on appearance, shows the title (day, bedtime or family),
 * the story's cast in their pop-up art, how many ways this story can go the child has found as paw dots, "Read again"
 * and "Home" buttons, and the silhouette card of [tomorrow]
 * (the same friend as on Home; null until it is known). At [bedtime], dims to `rgba(6,6,22,.86)` after 3.5 s.
 *
 * Beyond the contract's 6-argument signature (task 1337), adds defaulted parameters [sounds], [childName], [bedtime],
 * [kit], and [animate] (false: nothing pops or hops, for reduce motion and goldens; the bedtime dim, a fade, stays).
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun EndScreen(
    story: Story,
    path: String,
    pathsFound: Set<String>,
    allPaths: List<String>,
    onReadAgain: () -> Unit,
    onHome: () -> Unit,
    sounds: Sounds = NoSounds,
    childName: String = "",
    bedtime: Boolean = story.mode == StoryMode.BEDTIME,
    kit: Kit? = null,
    animate: Boolean = true,
    tomorrow: String? = tomorrowFriend(story),
    colors: Map<String, String> = emptyMap(),
) {
    LaunchedEffect(story.id, path) {
        sounds.play(Sfx.YAY)
    }

    // The dim is a fade, so it stays with reduce motion.
    var sleep by remember(story.id, path, bedtime) { mutableStateOf(false) }
    LaunchedEffect(story.id, path, bedtime) {
        if (bedtime) {
            delay(EndConst.SLEEP_DELAY_MS)
            sleep = true
        }
    }

    val scrimColor by animateColorAsState(
        targetValue =
            when {
                !bedtime -> EndConst.DayScrim
                sleep -> EndConst.BedtimeSleepScrim
                else -> EndConst.BedtimeScrim
            },
        animationSpec = tween(if (bedtime) EndConst.SLEEP_FADE_MS else 0),
        label = "endScrim",
    )

    val fredoka = fredokaFontFamily()
    val endPage = remember(story, path) { endPageFor(story, path) }
    val hasScene = remember(endPage) { scenePageCanRender(endPage) }
    val snowman = remember(story) { snowmanStartItems(story) }
    val given = remember(story, path, colors, endPage) { endGiven(story, path, colors, endPage) }
    val foundSet = remember(pathsFound, path) { pathsFound + path }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(if (bedtime) EndConst.BedtimeBackdrop else EndConst.DayBackdrop),
    ) {
        val scale = minOf(maxWidth.value / ArtGeometry.STAGE_W, maxHeight.value / ArtGeometry.STAGE_H)
        val units = EndUnits(scale, LocalDensity.current)

        if (hasScene && endPage != null) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(units.dp(ArtGeometry.STAGE_W.toFloat()), units.dp(ArtGeometry.STAGE_H.toFloat()))
                    .clearAndSetSemantics {},
            ) {
                SceneView(
                    scene = endPage.scene,
                    memory = StoryMemory(),
                    refs = remember { SceneRefs() },
                    modifier = Modifier.fillMaxSize(),
                    animate = false,
                    snowmanItems = snowman,
                    given = given,
                )
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(scrimColor)
                .testTag(if (sleep) "end-backdrop-sleep" else "end-backdrop"),
        )

        Box(
            Modifier
                .align(Alignment.Center)
                .size(units.dp(ArtGeometry.STAGE_W.toFloat()), units.dp(ArtGeometry.STAGE_H.toFloat())),
        ) {
            with(units) {
                EndCard(
                    story = story,
                    foundSet = foundSet,
                    allPaths = allPaths,
                    bedtime = bedtime,
                    childName = childName,
                    kit = kit,
                    sounds = sounds,
                    animate = animate,
                    font = fredoka,
                    onReadAgain = onReadAgain,
                    onHome = onHome,
                )
                if (tomorrow != null) TomorrowCard(friend = tomorrow, font = fredoka)
            }
        }
    }
}

@Suppress("LongParameterList", "LongMethod")
@Composable
private fun EndUnits.EndCard(
    story: Story,
    foundSet: Set<String>,
    allPaths: List<String>,
    bedtime: Boolean,
    childName: String,
    kit: Kit?,
    sounds: Sounds,
    animate: Boolean,
    font: FontFamily,
    onReadAgain: () -> Unit,
    onHome: () -> Unit,
) {
    val pop = remember(story.id, animate) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(story.id, animate) {
        if (animate) {
            pop.animateTo(1f, tween(EndConst.CARD_POP_MS, easing = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)))
        }
    }
    val cardPop = pop.value
    val cardScale = 0.3f + 0.7f * cardPop
    val cardLeft =
        if (large) EndConst.LARGE_CARD_LEFT else ArtGeometry.STAGE_W * EndConst.CARD_CENTER_X - EndConst.CARD_W / 2f
    // Approximate vertical centering at 48% of the 820 stage; wrapContentHeight centers nicely around this.
    val cast = remember(story.cast) { story.cast.take(EndConst.MAX_CAST) }

    Box(
        Modifier
            .fillMaxSize()
            .padding(start = dp(cardLeft)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(
            Modifier
                .offset(y = dp((EndConst.CARD_CENTER_Y - 0.5f) * ArtGeometry.STAGE_H))
                .width(dp(cardWidth))
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                    alpha = cardPop.coerceIn(0f, 1f)
                }.endCardShadow(this@EndCard, EndConst.CARD_RADIUS)
                .clip(RoundedCornerShape(dp(EndConst.CARD_RADIUS)))
                .background(if (bedtime) EndConst.CardNight else EndConst.CardDay)
                .padding(
                    start = dp(EndConst.CARD_PAD_H),
                    end = dp(EndConst.CARD_PAD_H),
                    top = dp(EndConst.CARD_PAD_TOP),
                    bottom = dp(EndConst.CARD_PAD_BOTTOM),
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val title = endTitle(story, bedtime, childName, kit)
            val titleFit =
                largeText(
                    listOf(title),
                    TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                    size(EndConst.TITLE_SIZE),
                    maxWidth = dp(cardWidth - 2f * EndConst.CARD_PAD_H),
                    maxHeight = dp(EndConst.TITLE_H),
                    lineDp = line(EndConst.TITLE_SIZE),
                )
            Text(
                text = title,
                modifier = Modifier.testTag("end-title").semantics { heading() },
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = if (titleFit.enlarged) titleFit.fontSize else sp(EndConst.TITLE_SIZE),
                lineHeight = if (titleFit.enlarged) titleFit.lineHeight else spLine(EndConst.TITLE_SIZE),
                color = if (bedtime) EndConst.TitleNight else EndConst.TitleDay,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(dp(4f)))
            CastRow(cast = cast, bedtime = bedtime, animate = animate)

            Spacer(Modifier.height(dp(6f)))
            PathsRow(
                foundSet = foundSet,
                allPaths = allPaths,
                bedtime = bedtime,
                font = font,
            )

            Spacer(Modifier.height(dp(2f)))
            // Both buttons get the same size: the two words and the padding must fit side by side.
            val padding = dp(4f * EndConst.BTN_PAD_H + EndConst.BTN_GAP)
            val room = dp(cardWidth - 2f * EndConst.CARD_PAD_H) - padding
            val roomPx = with(LocalDensity.current) { room.toPx() }
            val buttonFit =
                largeText(
                    listOf("Read again", "Home"),
                    TextStyle(fontFamily = font, fontWeight = FontWeight.Bold),
                    size(EndConst.BTN_SIZE),
                    maxWidth = room,
                    maxHeight = dp(EndConst.BTN_TEXT_H),
                    fitsRow = { it.sum() <= roomPx },
                )
            Row(
                horizontalArrangement = Arrangement.spacedBy(dp(EndConst.BTN_GAP)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EndBigButton(
                    label = "Read again",
                    color = EndConst.BlueBtn,
                    shadowColor = EndConst.BlueBtnShadow,
                    sounds = sounds,
                    font = font,
                    fit = buttonFit,
                    onClick = onReadAgain,
                )
                EndBigButton(
                    label = "Home",
                    color = EndConst.OrangeBtn,
                    shadowColor = EndConst.OrangeBtnShadow,
                    sounds = sounds,
                    font = font,
                    fit = buttonFit,
                    onClick = onHome,
                )
            }
        }
    }
}

@Composable
private fun EndUnits.CastRow(
    cast: List<String>,
    bedtime: Boolean,
    animate: Boolean,
) {
    val innerW = cardWidth - 2f * EndConst.CARD_PAD_H
    val n = cast.size.coerceAtLeast(1)
    val slotW = minOf(ArtGeometry.FRIEND_BOX_W, (innerW - (n - 1) * EndConst.ROW_GAP) / n)
    val fitScale = minOf(slotW / ArtGeometry.FRIEND_BOX_W, 1f) * EndConst.ROW_FRIEND_SCALE
    val drawW = ArtGeometry.FRIEND_BOX_W * fitScale
    val drawH = ArtGeometry.FRIEND_BOX_H * fitScale
    val rowH = minOf(EndConst.ROW_H, drawH + 8f)
    val hopOffsets = listOf(0, -500, -1000, -250)
    val transition = if (animate) rememberInfiniteTransition(label = "hopwave") else null

    Row(
        Modifier.fillMaxWidth().height(dp(rowH)),
        horizontalArrangement = Arrangement.spacedBy(dp(EndConst.ROW_GAP), Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        cast.forEachIndexed { index, id ->
            val pose = if (bedtime && index == 0) Pose.SLEEPY else Pose.HAPPY
            val hop =
                transition
                    ?.animateFloat(
                        initialValue = 0f,
                        targetValue = 0f,
                        animationSpec =
                            infiniteRepeatable(
                                keyframes {
                                    durationMillis = EndConst.HOP_MS
                                    0f at 0
                                    1f at (EndConst.HOP_MS * 0.4f).toInt()
                                    0f at (EndConst.HOP_MS * 0.6f).toInt()
                                    0f at EndConst.HOP_MS
                                },
                                RepeatMode.Restart,
                                StartOffset(hopOffsets[index % hopOffsets.size], StartOffsetType.FastForward),
                            ),
                        label = "hop$index",
                    )?.value ?: 0f

            Box(
                Modifier
                    .width(dp(slotW))
                    .height(dp(rowH))
                    .testTag("end-friend-$id-${pose.name.lowercase()}"),
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (id in ArtGeometry.FRIENDS) {
                    PopUpFriend(
                        id = id,
                        pose = pose,
                        unitDp = dp(1f),
                        modifier =
                            Modifier
                                .size(dp(drawW), dp(drawH))
                                .graphicsLayer { translationY = -px(EndConst.HOP_HEIGHT) * hop },
                    )
                }
            }
        }
    }
}

@Composable
private fun EndUnits.PathsRow(
    foundSet: Set<String>,
    allPaths: List<String>,
    bedtime: Boolean,
    font: FontFamily,
) {
    val foundCount = allPaths.count { it in foundSet }.let { if (allPaths.isEmpty()) foundSet.size else it }
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(dp(6f)),
    ) {
        val found = "You found $foundCount of ${allPaths.size} ways this story can go"
        val fit =
            largeText(
                listOf(found),
                TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                size(EndConst.PATHS_SIZE),
                maxWidth = dp(cardWidth - 2f * EndConst.CARD_PAD_H),
                maxHeight = dp(EndConst.PATHS_H),
            )
        Text(
            text = found,
            modifier = Modifier.testTag("end-paths-text"),
            fontFamily = font,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (fit.enlarged) fit.fontSize else sp(EndConst.PATHS_SIZE),
            lineHeight = if (fit.enlarged) fit.lineHeight else TextUnit.Unspecified,
            color = if (bedtime) EndConst.PathsNight else EndConst.PathsDay,
            textAlign = TextAlign.Center,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(dp(EndConst.PAW_GAP), Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            allPaths.forEachIndexed { index, p ->
                val isFound = p in foundSet
                Box(
                    Modifier
                        .size(dp(EndConst.PAW_SIZE))
                        .clip(CircleShape)
                        .background(if (isFound) EndConst.PawOn else EndConst.PawOff)
                        .testTag("end-dot-$index")
                        // The line above the dots says how many were found. Before the name: on iOS this
                        // clears only what comes after it.
                        .hiddenFromReaders()
                        .semantics {
                            contentDescription = if (isFound) "Path found" else "Path not found"
                        },
                )
            }
        }
    }
}

@Composable
private fun EndUnits.EndBigButton(
    label: String,
    color: Color,
    shadowColor: Color,
    sounds: Sounds,
    font: FontFamily,
    fit: LargeText,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .testTag("end-btn-${label.lowercase().replace(' ', '-')}")
            .bounceTap(sounds, label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .drawBehind {
                    val r = CornerRadius(size.height / 2f)
                    drawRoundRect(shadowColor, Offset(0f, px(EndConst.BTN_SHADOW_DY)), size, r)
                }.background(color, RoundedCornerShape(50))
                .padding(horizontal = dp(EndConst.BTN_PAD_H), vertical = dp(EndConst.BTN_PAD_V)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                modifier = Modifier.hiddenFromReaders(),
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = if (fit.enlarged) fit.fontSize else sp(EndConst.BTN_SIZE),
                lineHeight = if (fit.enlarged) fit.lineHeight else TextUnit.Unspecified,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun EndUnits.TomorrowCard(
    friend: String,
    font: FontFamily,
) {
    val width = if (large) EndConst.LARGE_TOMORROW_W else EndConst.TOMORROW_W
    val words = "Who's coming\ntomorrow?"
    val fit =
        largeText(
            listOf(words),
            TextStyle(fontFamily = font, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            size(EndConst.TOMORROW_TEXT_SIZE),
            maxWidth = dp(width - 2f * EndConst.TOMORROW_PAD),
            maxHeight = dp(EndConst.TOMORROW_TEXT_H),
            lineDp = line(EndConst.TOMORROW_TEXT_LINE),
        )
    Box(
        Modifier
            .fillMaxSize()
            .padding(end = dp(EndConst.TOMORROW_RIGHT)),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            Modifier
                .width(dp(width))
                .tomorrowShadow(this@TomorrowCard, EndConst.TOMORROW_RADIUS)
                .clip(RoundedCornerShape(dp(EndConst.TOMORROW_RADIUS)))
                .background(Color.White)
                .padding(dp(EndConst.TOMORROW_PAD))
                .testTag("end-tomorrow-$friend"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(dp(EndConst.TOMORROW_SIL_W), dp(EndConst.TOMORROW_SIL_H))) {
                FriendSilhouette(
                    id = friend,
                    font = font,
                    questionSize = sp(64f),
                    questionOffsetY = dp(EndConst.TOMORROW_SIL_H * 0.64f - 38f),
                    shadowBlurPx = 0f,
                    shadowDyPx = px(3f),
                )
            }
            Text(
                text = words,
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = if (fit.enlarged) fit.fontSize else sp(EndConst.TOMORROW_TEXT_SIZE),
                lineHeight = if (fit.enlarged) fit.lineHeight else spLine(EndConst.TOMORROW_TEXT_LINE),
                color = EndConst.Ink,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** `box-shadow: 0 12px 0 rgba(0,0,0,.1), 0 30px 60px rgba(0,0,0,.35)` on `#end .card2`. */
private fun Modifier.endCardShadow(
    u: EndUnits,
    radius: Float,
): Modifier =
    drawBehind {
        val r = u.px(radius)
        val steps = EndConst.SHADOW_STEPS
        for (i in steps downTo 1) {
            val grow = u.px(30f) * i / steps
            drawRoundRect(
                Color.Black.copy(alpha = 0.35f / steps),
                Offset(-grow, u.px(30f) - grow),
                Size(size.width + 2 * grow, size.height + 2 * grow),
                CornerRadius(r + grow),
            )
        }
        drawRoundRect(
            Color.Black.copy(alpha = 0.10f),
            Offset(0f, u.px(12f)),
            size,
            CornerRadius(r),
        )
    }

/** `box-shadow: 0 10px 30px rgba(0,0,0,.25)` on `#end .tomorrow`. */
private fun Modifier.tomorrowShadow(
    u: EndUnits,
    radius: Float,
): Modifier =
    drawBehind {
        val r = u.px(radius)
        val steps = EndConst.SHADOW_STEPS
        for (i in steps downTo 1) {
            val grow = u.px(15f) * i / steps
            drawRoundRect(
                Color.Black.copy(alpha = 0.25f / steps),
                Offset(-grow, u.px(10f) - grow),
                Size(size.width + 2 * grow, size.height + 2 * grow),
                CornerRadius(r + grow),
            )
        }
    }

/**
 * Draws a friend in its paper pop-up art: ground shadow ellipse at the feet, stacked paper drop shadow from
 * [Look.PAPER], and the friend drawing on top. Shared with [FriendsBook].
 */
@Composable
internal fun PopUpFriend(
    id: String,
    pose: Pose,
    unitDp: Dp,
    modifier: Modifier = Modifier,
) {
    val painter = painterResource(Art.friend(id, pose))
    val box = ArtGeometry.FRIEND_VIEW_BOX
    val tint = remember { ColorFilter.tint(Look.PAPER.shadowColor, BlendMode.SrcIn) }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val kx = size.width / box[2]
            val ky = size.height / box[3]
            val rx = 60f * kx
            val ry = 9f * ky
            drawOval(
                EndConst.GroundShadow.copy(alpha = 0.16f),
                Offset(size.width / 2f - rx, (-box[1] - 1f) * ky - ry),
                Size(2f * rx, 2f * ry),
            )
        }
        val k = (unitDp / 1.dp)
        for (tap in Look.PAPER.shadowTaps) {
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().offset((tap.x * k).dp, (tap.y * k).dp),
                contentScale = ContentScale.FillBounds,
                alpha = Look.PAPER.shadowTapAlpha,
                colorFilter = tint,
            )
        }
        Image(
            painter = painter,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
    }
}

/** Dark silhouette of friend [id] with a centered white "?" overlay, matching Home's tomorrow silhouette. */
@Composable
internal fun FriendSilhouette(
    id: String,
    font: FontFamily,
    questionSize: TextUnit,
    questionOffsetY: Dp,
    shadowBlurPx: Float,
    shadowDyPx: Float,
) {
    val resolvedId = if (id in ArtGeometry.FRIENDS) id else "pip"
    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(Art.friend(resolvedId, Pose.HAPPY)),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(Color.Black.copy(alpha = 0.55f), BlendMode.SrcIn),
        )
        Text(
            text = "?",
            modifier = Modifier.align(Alignment.TopCenter).offset(y = questionOffsetY).hiddenFromReaders(),
            style =
                TextStyle(
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = questionSize,
                    color = Color.White,
                    shadow = Shadow(Color(0x40000000), Offset(0f, shadowDyPx), shadowBlurPx),
                ),
        )
    }
}
