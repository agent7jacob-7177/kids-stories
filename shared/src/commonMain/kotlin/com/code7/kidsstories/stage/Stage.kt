@file:Suppress("MatchingDeclarationName")

package com.code7.kidsstories.stage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.generated.ArtGeometry

/** What a phone's small stage changes (task 1987); a tablet, scaled to 0.7 and more, is not affected by any of it. */
object StageSizing {
    /** Text on Home and the end screen is never drawn under this many dp, and its line height never under [MIN_LINE_DP]. */
    const val MIN_TEXT_DP = 12f
    const val MIN_LINE_DP = 14.5f

    private const val SMALL_UNIT = 0.5f
    private const val FULL_UNIT = 0.7f
    private const val SMALL_TOUCH_DP = 56f
    private const val FULL_TOUCH_DP = 96f

    /**
     * The smallest touch slot, in dp, for a control on a stage scaled at [unit] dp per stage unit. A child's finger
     * gets 96 dp (the controls' size on a tablet); on a phone's small stage (unit 0.5 or less) that would be a
     * quarter of the screen, so it eases down to 56 dp, still over Android's 48 dp. In between it is in between.
     */
    fun minTouchDp(unit: Float): Float {
        val t = ((unit - SMALL_UNIT) / (FULL_UNIT - SMALL_UNIT)).coerceIn(0f, 1f)
        return SMALL_TOUCH_DP + (FULL_TOUCH_DP - SMALL_TOUCH_DP) * t
    }
}

/** The stage's content scope: [scale] dp per stage unit, and [su] to turn stage units into dp. */
interface StageScope : BoxScope {
    val scale: Float

    fun Float.su(): Dp
}

private class StageScopeImpl(
    box: BoxScope,
    override val scale: Float,
) : StageScope,
    BoxScope by box {
    override fun Float.su(): Dp = (this * scale).dp
}

/**
 * The fixed 1180 x 820 stage (`kit.stage`), scaled to fit the space it is given and centred, with bars in the look's
 * paper colour where the screen is a different shape. [content] is laid out in a box exactly the size of the stage.
 */
@Composable
fun Stage(
    modifier: Modifier = Modifier,
    look: Look = Look.PAPER,
    content: @Composable StageScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize().background(look.paperColor), contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth.value / ArtGeometry.STAGE_W, maxHeight.value / ArtGeometry.STAGE_H)
        Box(
            Modifier
                .size((ArtGeometry.STAGE_W * scale).dp, (ArtGeometry.STAGE_H * scale).dp)
                .clipToBounds()
                .testTag("stage"),
        ) {
            StageScopeImpl(this, scale).content()
        }
    }
}
