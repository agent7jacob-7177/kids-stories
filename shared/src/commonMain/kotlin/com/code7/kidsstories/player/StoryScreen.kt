package com.code7.kidsstories.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.StoryCard
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.content.displayName
import com.code7.kidsstories.friends.FriendLife
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.progress.ProgressStore
import com.code7.kidsstories.sound.Sounds
import com.code7.kidsstories.stage.FriendLook
import com.code7.kidsstories.stage.SceneView
import com.code7.kidsstories.stage.Stage
import com.code7.kidsstories.stage.TargetA11y
import com.code7.kidsstories.stage.TargetRef
import com.code7.kidsstories.stage.snowmanStartItems

private object StoryTraversal {
    const val SCENE = 1f
    const val OVERLAY = 1.5f
    const val CARD = 2f
}

/** Tests (goldens) set this to false to freeze the scene's drift and entrance; the app leaves it on. */
val LocalAnimateScene = compositionLocalOf { true }

/**
 * One story, start to end (docs/APP_ARCHITECTURE.md section 9). It drives a [com.code7.kidsstories.engine.StoryEngine]
 * and lays out the stage: the scene, the help moment's overlay, the shared drawings and the hint, with the card at
 * the bottom and the prompt banner at the top as in the prototype.
 *
 * A scene tap goes to the help moment first and to [onUnconsumedTap] when the moment does not use it. Every tap
 * (scene, arrow, speaker, word) plays `Sfx.POP` and bounces what was touched. When the story ends, the path and the
 * friends met go to [progress], then [onEnd] gets the path.
 *
 * [life] (task 1335, null keeps the old behaviour) is the friends' own life: the screen binds it, lets it run the idle
 * breath and blink, shows its poses, and tells it about a held press. The caller wires the rest through the
 * contract's hooks: `friendModifier = { Modifier.friendLife(it, life) }` and `onUnconsumedTap = life::onTap`.
 */
@Suppress("LongParameterList", "LongMethod")
@Composable
fun StoryScreen(
    story: Story,
    kit: Kit,
    narrator: Narrator,
    sounds: Sounds,
    progress: ProgressStore,
    childName: String?,
    timings: HelpTimings = HelpTimings(),
    friendModifier: (String) -> Modifier = { Modifier },
    onUnconsumedTap: (TargetRef?) -> Unit = {},
    onEnd: (path: String) -> Unit,
    life: FriendLife? = null,
    onColors: (Map<String, String>) -> Unit = {},
) {
    val coroutines = rememberCoroutineScope()
    val latestUnconsumed by rememberUpdatedState(onUnconsumedTap)
    val latestEnd by rememberUpdatedState(onEnd)
    val latestColors by rememberUpdatedState(onColors)
    val session =
        remember(story, kit, childName, narrator, sounds, progress, timings, life) {
            StorySession(
                story,
                kit,
                childName,
                narrator,
                sounds,
                progress,
                timings,
                coroutines,
                onUnconsumedTap = { latestUnconsumed(it) },
                onEnd = { latestEnd(it) },
                life = life,
                onColors = { latestColors(it) },
            ).also { it.showPage() }
        }
    DisposableEffect(session) { onDispose { session.stop() } }

    val state by session.engine.state.collectAsState()
    val host = session.host
    val snowman = remember(story) { snowmanStartItems(story) }
    val bedtime = story.mode == StoryMode.BEDTIME
    val density = LocalDensity.current

    val activeTargets = host.moment.accessibleTargets(session.refs)
    val targetA11y: (TargetRef) -> TargetA11y? = { ref ->
        val isMomentTarget = ref in activeTargets
        val isFriend = ref is TargetRef.Friend
        if (!isMomentTarget && !isFriend) {
            null
        } else {
            val multiple =
                ref is TargetRef.Prop &&
                    activeTargets.count { it is TargetRef.Prop && it.kind == ref.kind } > 1
            val label = targetLabel(kit, ref, state.page.scene.time == "night", multiple)
            val stateDesc = if (isMomentTarget) host.moment.targetState(ref) else null
            TargetA11y(label = label, state = stateDesc) {
                if (!host.moment.onAccessibleActivate(ref, host.scope)) {
                    session.onSceneTap(ref)
                }
            }
        }
    }

    Stage {
        val stageScale = scale
        val unitPx = with(density) { stageScale.dp.toPx() }
        var lastUp = Offset.Zero
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(unitPx) {
                    // Watches without consuming, to know where a tap landed (the scene reports only what it hit).
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent(PointerEventPass.Initial)
                            e.changes.firstOrNull { !it.pressed && it.previousPressed }?.let {
                                lastUp = it.position / unitPx
                            }
                        }
                    }
                },
        ) {
            SceneView(
                scene = state.page.scene,
                memory = state.memory,
                refs = session.refs,
                modifier =
                    Modifier.fillMaxSize().semantics {
                        isTraversalGroup = true
                        traversalIndex = StoryTraversal.SCENE
                    },
                onTap = { target ->
                    session.fx.ripple(lastUp)
                    session.onSceneTap(target)
                },
                friendModifier = { id ->
                    friendModifier(id).then(session.fx.friendModifier(id)).then(host.hints.friendGlow(id))
                },
                animate = LocalAnimateScene.current,
                snowmanItems = snowman,
                revealed = session.revealed,
                hiddenProps = host.moment.hiddenProps,
                onHold = { life?.pet(it.id) },
                friendLook = { id -> life?.lookOf(id) ?: FriendLook.None },
                celestialBliss = life?.celestialBliss == true,
                glowProps = host.moment.glowProps,
                given = state.given,
                targetA11y = targetA11y,
            )
            life?.RunIdle(LocalAnimateScene.current)
            Box(
                Modifier.fillMaxSize().semantics {
                    isTraversalGroup = true
                    traversalIndex = StoryTraversal.OVERLAY
                },
            ) { host.moment.Overlay(host.scope) }
            Box(Modifier.fillMaxSize()) { session.fx.Draw() }
            Box(Modifier.fillMaxSize()) { host.hints.Overlay(host.scope) }
            SlideAway(
                away = session.ended,
                stageScale = stageScale,
                modifier =
                    Modifier.semantics {
                        isTraversalGroup = true
                        traversalIndex = StoryTraversal.CARD
                    },
            ) {
                StoryCard(
                    text = state.text,
                    highlightedWord = session.highlight,
                    nextVisible = host.nextUnlocked && state.nextAvailable,
                    bedtime = bedtime,
                    onNext = session::next,
                    onSpeak = session::speak,
                    onWordTap = session::sayWord,
                )
            }
            PromptBanner(host.banner, bedtime, stageScale)
        }
    }
}

/** player.css `#card.away{transform:translateY(180px)}`, in stage units. */
object CardSlide {
    const val AWAY_UNITS = 180f
    const val MS = 450
}

/** `transition: transform .45s cubic-bezier(.3,1.4,.5,1)`: overshoots a little, then settles. */
internal val CardSlideEasing = CubicBezierEasing(0.3f, 1.4f, 0.5f, 1f)

/** The card's offset in stage units [fraction] (0 = home, 1 = away) of the way through its slide. */
internal fun cardSlideOffsetUnits(fraction: Float): Float = CardSlide.AWAY_UNITS * fraction

/**
 * Moves [content] down off the stage while [away] and back when it is not, with the prototype's timing and easing.
 * The animated value is read in the layer's draw phase only, so a slide does not recompose anything.
 */
@Composable
fun SlideAway(
    away: Boolean,
    stageScale: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val animate = LocalAnimateScene.current
    val slide = remember { Animatable(if (away) 1f else 0f) }
    LaunchedEffect(away, animate) {
        val target = if (away) 1f else 0f
        if (animate) slide.animateTo(target, tween(CardSlide.MS, easing = CardSlideEasing)) else slide.snapTo(target)
    }
    val density = LocalDensity.current
    Box(
        modifier.fillMaxSize().graphicsLayer {
            translationY = cardSlideOffsetUnits(slide.value) * stageScale * density.density
        },
    ) { content() }
}

private fun targetLabel(
    kit: Kit,
    ref: TargetRef,
    night: Boolean,
    numberFirstProp: Boolean = false,
): String =
    when (ref) {
        is TargetRef.Friend -> {
            kit.friends[ref.id]?.displayName(ref.id)
                ?: ref.id.replaceFirstChar { it.uppercaseChar() }
        }

        is TargetRef.Prop -> {
            val base = ref.kind.replace('-', ' ').replaceFirstChar { it.uppercaseChar() }
            if (ref.index > 0 || numberFirstProp) "$base ${ref.index + 1}" else base
        }

        TargetRef.Celestial -> {
            if (night) "Moon" else "Sun"
        }
    }
