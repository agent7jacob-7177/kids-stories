@file:Suppress("MagicNumber")

package com.code7.kidsstories.help

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.engine.fillIns
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

/** Stub until task 1333: plain cards (portrait and label); a tap on a card picks that option. */
class ChooseMoment(
    override val spec: HelpSpec.Choose,
    private val env: HelpEnv,
) : HelpMoment {
    @Composable
    override fun Overlay(scope: HelpScope) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0x6B1E1932))) {
            val unit = maxWidth / ArtGeometry.STAGE_W
            val textSize = with(LocalDensity.current) { (unit * 34f).toSp() }
            Row(
                Modifier.align(Alignment.Center).padding(bottom = unit * 90f),
                horizontalArrangement = Arrangement.spacedBy(unit * 70f),
            ) {
                spec.options.forEachIndexed { i, option ->
                    Column(
                        Modifier
                            .size(unit * 300f, unit * 330f)
                            .clip(RoundedCornerShape(unit * 38f))
                            .background(Color.White)
                            .clickable { pick(i, scope) },
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(painterResource(Art.portrait(option.who)), null, Modifier.size(unit * 250f))
                        Box(Modifier.padding(bottom = unit * 14f)) {
                            Text(
                                fillIns(option.label, env.childName, null),
                                style =
                                    TextStyle(
                                        fontFamily = fredokaFontFamily(),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = textSize,
                                        color = Color(0xFF3B2F2F),
                                        textAlign = TextAlign.Center,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun pick(
        index: Int,
        scope: HelpScope,
    ) {
        scope.sounds.play(Sfx.YAY)
        scope.complete(HelpResult.Chosen(index))
    }

    // A choose page has no scene target: a scene tap is never the answer.
    override fun onTap(
        target: TargetRef?,
        scope: HelpScope,
    ): Boolean = false

    override fun hintTargets(scope: HelpScope): List<TargetRef> = emptyList()

    override suspend fun auto(scope: HelpScope) {
        delay(MomentConst.AUTO_FINGER_MS)
        pick(0, scope)
    }
}
