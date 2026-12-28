@file:Suppress("MagicNumber", "LongMethod", "LongParameterList")

package com.code7.kidsstories.card

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.code7.kidsstories.narration.wordRanges
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.text.largeText
import kotlin.math.roundToInt

/**
 * The card's text at the system's larger size: it scrolls inside the card, a new page starts at the top, and the word
 * being read is brought into view (without sliding when nothing may move).
 */
@Composable
internal fun LargeCardText(
    text: String,
    highlightedWord: Int,
    colors: CardColors,
    unit: Float,
    textDp: Float,
    onWordTap: (Int) -> Unit,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier) {
        val fit =
            largeText(
                listOf(text),
                TextStyle(fontFamily = andikaFontFamily(), lineBreak = LineBreak.Paragraph),
                textDp,
                maxWidth = maxWidth,
                // Long text scrolls, so only the width limits it: no word may be split.
                maxHeight = Dp.Infinity,
                lineDp = textDp * CardMetrics.LINE_EM,
            )
        val scroll = remember(text) { ScrollState(0) }
        var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
        val animate = LocalAnimateScene.current
        val room = (textDp * fit.factor * CardMetrics.PILL_ROOM_EM + 3f * unit).dp
        val density = LocalDensity.current
        val viewport = scroll.viewportSize
        LaunchedEffect(highlightedWord, layout, viewport, animate) {
            val result = layout ?: return@LaunchedEffect
            val range = wordRanges(text).getOrNull(highlightedWord) ?: return@LaunchedEffect
            if (viewport == 0) return@LaunchedEffect
            val line = result.getLineForOffset(range.first)
            val pad = with(density) { room.toPx() }
            val top = result.getLineTop(line)
            val bottom = result.getLineBottom(line) + 2 * pad
            if (top < scroll.value || bottom > scroll.value + viewport) {
                // The word's line in the middle of what shows.
                val target = ((top + bottom - viewport) / 2).roundToInt()
                if (animate) scroll.animateScrollTo(target) else scroll.scrollTo(target)
            }
        }
        // The scroll is a box of its own, so that the text's node says where the text really is.
        Box(Modifier.verticalScroll(scroll).padding(vertical = room)) {
            CardText(
                text,
                highlightedWord,
                colors,
                unit,
                onWordTap,
                textDp * fit.factor,
                Modifier.fillMaxWidth(),
                // In em, as the helper gives it: Android 14's text scaling would stretch one given in sp.
                lineHeight = CardMetrics.LINE_EM.em,
                onLayout = { layout = it },
            )
        }
    }
}
