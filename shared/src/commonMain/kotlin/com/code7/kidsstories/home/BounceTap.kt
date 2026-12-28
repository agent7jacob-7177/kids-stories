package com.code7.kidsstories.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.launch

private object BounceTapConst {
    const val MIN_HIT_DP = 96
    const val PRESS_SCALE = 0.9f
    const val POP_SCALE = 1.1f
    const val POP_MS = 90
    const val DAMPING = 0.35f
    const val STIFFNESS = 500f
}

/**
 * Makes a thing a button that always registers (docs/APP_ARCHITECTURE.md section 1): at least 96 dp wide and high
 * (the touch area grows, the drawing does not), it shrinks while pressed, bounces when tapped, and plays `Sfx.POP`.
 * [sound] is what a tap plays (null when [onClick] plays its own). Taps are never ignored here; [onClick] decides
 * what a tap during an animation means.
 */
@Composable
internal fun Modifier.bounceTap(
    sounds: Sounds,
    description: String,
    sound: Sfx? = Sfx.POP,
    onClick: () -> Unit,
): Modifier {
    val animate = LocalAnimateScene.current
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(
        if (pressed && animate) BounceTapConst.PRESS_SCALE else 1f,
        if (animate) spring(BounceTapConst.DAMPING, BounceTapConst.STIFFNESS) else tween(0),
    )
    val pop = remember { Animatable(1f) }
    val coroutines = rememberCoroutineScope()
    val latest = rememberUpdatedState(onClick)
    return this
        .defaultMinSize(BounceTapConst.MIN_HIT_DP.dp, BounceTapConst.MIN_HIT_DP.dp)
        .graphicsLayer {
            scaleX = press * pop.value
            scaleY = press * pop.value
        }.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                },
                onTap = {
                    sound?.let { sounds.play(it) }
                    if (animate) {
                        coroutines.launch {
                            pop.animateTo(BounceTapConst.POP_SCALE, tween(BounceTapConst.POP_MS))
                            pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                        }
                    }
                    latest.value()
                },
            )
        }.semantics(mergeDescendants = true) {
            role = Role.Button
            contentDescription = description
            onClick {
                latest.value()
                true
            }
        }
}
