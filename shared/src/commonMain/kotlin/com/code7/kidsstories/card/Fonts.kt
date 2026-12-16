package com.code7.kidsstories.card

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.code7.kidsstories.resources.Res
import com.code7.kidsstories.resources.andika_bold
import com.code7.kidsstories.resources.andika_regular
import com.code7.kidsstories.resources.fredoka_bold
import com.code7.kidsstories.resources.fredoka_medium
import com.code7.kidsstories.resources.fredoka_semibold
import org.jetbrains.compose.resources.Font

/**
 * Andika, for story text (player.css `font:400 33px/1.36 Andika`). Static TTFs made by `tools/fonts/convert_fonts.py`.
 * Compose Multiplatform loads font resources inside composition, so this is a composable.
 */
@Composable
fun andikaFontFamily(): FontFamily {
    val regular = Font(Res.font.andika_regular, FontWeight.Normal, FontStyle.Normal)
    val bold = Font(Res.font.andika_bold, FontWeight.Bold, FontStyle.Normal)
    return remember(regular, bold) { FontFamily(regular, bold) }
}

/**
 * Fredoka, for titles and buttons. `Fredoka.woff2` is a variable font, so there is one static instance for each weight
 * player.css uses: 500, 600 and 700. Other weights fall back to the nearest of these.
 */
@Composable
fun fredokaFontFamily(): FontFamily {
    val medium = Font(Res.font.fredoka_medium, FontWeight.Medium, FontStyle.Normal)
    val semiBold = Font(Res.font.fredoka_semibold, FontWeight.SemiBold, FontStyle.Normal)
    val bold = Font(Res.font.fredoka_bold, FontWeight.Bold, FontStyle.Normal)
    return remember(medium, semiBold, bold) { FontFamily(medium, semiBold, bold) }
}
