package com.code7.kidsstories.stage

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.GrassRow
import com.code7.kidsstories.content.Scene
import org.jetbrains.compose.resources.painterResource

/**
 * The front grass (task 1966): two rows of tufts along the bottom edge, drawn over the friends and props, under the
 * light and the grain. It is two images and takes no touch (no pointer input, no [TrackBounds]), so
 * taps and drags go through it to the scene, and no spot, prop or hint is placed where it grows (the lowest spot is
 * y 656, the grass starts near y 760).
 */
@Composable
internal fun GrassLayer(
    scene: Scene,
    ctx: SceneCtx,
) {
    val tint = grassTint(scene.time, ctx.indoors)
    SceneLayer {
        Box(Modifier.fillMaxSize().pop(ctx, SceneConstants.POP_DELAY_FRIENDS)) {
            val strip =
                Modifier
                    .offset(y = ctx.u(SceneConstants.GRASS_TOP))
                    .fillMaxWidth()
                    .height(ctx.u(SceneConstants.GRASS_H))
            Box(strip) {
                PaperImage(
                    painterResource(Art.grass(scene.setting, GrassRow.BACK)),
                    ctx,
                    colorFilter = tint,
                    depth = ShadowDepth.GRASS_BACK,
                )
                PaperImage(
                    painterResource(Art.grass(scene.setting, GrassRow.FRONT)),
                    ctx,
                    colorFilter = tint,
                    depth = ShadowDepth.GRASS_FRONT,
                )
            }
        }
    }
}

/**
 * The time tint is multiplied over the scene below the friends (see [tintFor]); the grass is above it, so it is
 * multiplied by the same colour here: an opaque colour of `1 - a + a * c` per channel, applied as a modulate.
 */
@Suppress("MagicNumber")
private fun grassTint(
    time: String,
    indoors: Boolean,
): ColorFilter? {
    val t = tintFor(time, indoors) ?: return null

    fun f(c: Float) = 1f - t.alpha + t.alpha * c
    return ColorFilter.tint(Color(f(t.red), f(t.green), f(t.blue)), BlendMode.Modulate)
}
