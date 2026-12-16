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
