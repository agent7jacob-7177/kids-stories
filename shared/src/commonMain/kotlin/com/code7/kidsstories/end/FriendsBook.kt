@file:Suppress("MagicNumber", "TooManyFunctions")

package com.code7.kidsstories.end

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.fredokaFontFamily
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.KitFriend
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.displayName
import com.code7.kidsstories.help.friendVoice
import com.code7.kidsstories.home.bounceTap
import com.code7.kidsstories.keepsakes.DrawingFriend
import com.code7.kidsstories.keepsakes.Keepsake
import com.code7.kidsstories.keepsakes.Keepsakes
import com.code7.kidsstories.keepsakes.drawingFriends
import com.code7.kidsstories.keepsakes.drawingImage
import com.code7.kidsstories.keepsakes.playDrawing
import com.code7.kidsstories.nav.BackButton
import com.code7.kidsstories.nav.PlatformBackHandler
import com.code7.kidsstories.sound.Sounds

/** Sizes and colours of the prototype's `#friends` (index.html:33, player.js:622-629, player.css:183-192). */
private object FriendsConst {
    const val COLUMNS = 5
    const val BACK_POS = 24f
    const val BACK_TOUCH_INSET = 19f // (96 dp touch box - 58 dp circle) / 2
    const val TITLE_TOP = 38f
    const val TITLE_SIZE = 52f
    const val GRID_SIDE = 90f
    const val GRID_TOP = 130f
    const val GRID_BOTTOM = 40f
    const val GRID_GAP = 18f
    const val CELL_W = 185.6f // (1180 - 2*90 - 4*18) / 5
    const val CELL_H = 316f // (820 - 130 - 40 - 18) / 2
    const val CELL_RADIUS = 28f
    const val CELL_SHADOW_DY = 6f
    const val FRIEND_SCALE_MUL = 1.05f
    const val NAME_SIZE = 24f
    const val NAME_SLOT_H = 29f
    const val FAM_TOP = 10f
    const val FAM_RIGHT = 12f
    const val FAM_SIZE = 13f
    const val MORE_Q_SIZE = 90f
    const val MORE_BORDER = 4f
    const val DASH_ON = 10f
    const val DASH_OFF = 8f

    val BgTop = Color(0xFFFFF6E6)
    val BgBottom = Color(0xFFFFE9C9)
    val Orange = Color(0xFFE8590C)
    val Ink = Color(0xFF3B2F2F)
    val CellBg = Color(0xFFFFF9F0)
    val MoreAccent = Color(0xFFE8C9A0)
    val FamilyRed = Color(0xFFE63946)
}

/** Whether [friend] is gated behind the family pack (not in `"public"`). */
internal fun isFamilyFriend(friend: KitFriend): Boolean = "public" !in friend.packs

/**
 * The Animal Friends book (prototype `#friends`): a back button, "Animal Friends" heading, and a 5-column grid of
 * every friend in [kit] order followed by the dashed "New friends coming soon" cell. Friends in [met] appear in their
 * pop-up art with their name and play [friendVoice] on tap; unmet friends appear as a dark silhouette with "?" and
 * no name. Every cell bounces on tap; Back plays `Sfx.POP`.
 */
@Composable
fun FriendsBook(
    kit: Kit,
    met: Set<String>,
    sounds: Sounds,
    onBack: () -> Unit,
    keepsakes: Keepsakes? = null,
    soundOn: () -> Boolean = { true },
) {
    val fredoka = fredokaFontFamily()
    // The child's drawings, each with a page of its own (task 1980).
    val drawings = remember(keepsakes) { keepsakes?.drawingFriends().orEmpty() }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = drawings.firstOrNull { it.file == open }
    if (keepsakes != null) {
        DisposableEffect(Unit) { onDispose { keepsakes.stopPlaying() } }
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { keepsakes.stopPlaying() }
    }
    if (keepsakes != null && shown != null) {
        val close = {
            keepsakes.stopPlaying()
            open = null
        }
        PlatformBackHandler(close)
        DrawingBookPage(keepsakes, shown, sounds, soundOn, fredoka, close)
        return
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(FriendsConst.BgTop, FriendsConst.BgBottom))),
    ) {
        val scale = minOf(maxWidth.value / ArtGeometry.STAGE_W, maxHeight.value / ArtGeometry.STAGE_H)
        val units = EndUnits(scale, LocalDensity.current)

        Box(
            Modifier
                .align(Alignment.Center)
                .size(units.dp(ArtGeometry.STAGE_W.toFloat()), units.dp(ArtGeometry.STAGE_H.toFloat())),
        ) {
            with(units) {
                Text(
                    text = "Animal Friends",
                    modifier = Modifier.fillMaxWidth().offset(y = dp(FriendsConst.TITLE_TOP)),
                    fontFamily = fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = sp(FriendsConst.TITLE_SIZE),
                    color = FriendsConst.Orange,
                    textAlign = TextAlign.Center,
                )

                BackButton(
                    sounds = sounds,
                    onBack = onBack,
                    modifier =
                        Modifier
                            .offset(
                                dp(FriendsConst.BACK_POS) - FriendsConst.BACK_TOUCH_INSET.dp,
                                dp(FriendsConst.BACK_POS) - FriendsConst.BACK_TOUCH_INSET.dp,
                            ).testTag("friends-back"),
                )

                FriendsGrid(kit, met, sounds, fredoka, keepsakes, drawings) {
                    keepsakes?.playDrawing(it, sounds, soundOn())
                    open = it.file
                }
            }
        }
    }
}

private sealed interface BookCell {
    data class Friend(
        val id: String,
        val friend: KitFriend,
    ) : BookCell

    data class Drawing(
        val item: Keepsake,
    ) : BookCell

    data object More : BookCell
}

@Composable
private fun EndUnits.FriendsGrid(
    kit: Kit,
    met: Set<String>,
    sounds: Sounds,
    font: FontFamily,
    keepsakes: Keepsakes?,
    drawings: List<Keepsake>,
    onDrawing: (Keepsake) -> Unit,
) {
    // The child's own friends come first.
    val cells: List<BookCell> =
        drawings.map { BookCell.Drawing(it) } +
            kit.friends.entries.map { (id, f) -> BookCell.Friend(id, f) } +
            BookCell.More
    val rows = cells.chunked(FriendsConst.COLUMNS)
    val scrollModifier = if (rows.size > 2) Modifier.verticalScroll(rememberScrollState()) else Modifier

    Column(
        Modifier
            .fillMaxSize()
            .padding(
                start = dp(FriendsConst.GRID_SIDE),
                end = dp(FriendsConst.GRID_SIDE),
                top = dp(FriendsConst.GRID_TOP),
                bottom = dp(FriendsConst.GRID_BOTTOM),
            ).then(scrollModifier),
        verticalArrangement = Arrangement.spacedBy(dp(FriendsConst.GRID_GAP)),
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(dp(FriendsConst.GRID_GAP)),
            ) {
                row.forEach { cell ->
                    when (cell) {
                        is BookCell.Friend -> {
                            FriendCell(
                                id = cell.id,
                                friend = cell.friend,
                                isMet = cell.id in met,
                                sounds = sounds,
                                font = font,
                            )
                        }

                        is BookCell.Drawing -> {
                            if (keepsakes != null) {
                                DrawingCell(keepsakes, cell.item, sounds, font) { onDrawing(cell.item) }
                            }
                        }

                        BookCell.More -> {
                            MoreCell(sounds = sounds, font = font)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EndUnits.FriendCell(
    id: String,
    friend: KitFriend,
    isMet: Boolean,
    sounds: Sounds,
    font: FontFamily,
) {
    val tapDesc = if (isMet) friend.displayName(id) else "Mystery friend"
    val tapSound = if (isMet) friendVoice(id) else null

    Box(
        Modifier
            .size(dp(FriendsConst.CELL_W), dp(FriendsConst.CELL_H))
            .testTag("friend-cell-$id")
            .bounceTap(sounds, tapDesc, sound = tapSound) {}
            .drawBehind {
                drawRoundRect(
                    Color.Black.copy(alpha = 0.07f),
                    Offset(0f, px(FriendsConst.CELL_SHADOW_DY)),
                    size,
                    CornerRadius(px(FriendsConst.CELL_RADIUS)),
                )
            }.clip(RoundedCornerShape(dp(FriendsConst.CELL_RADIUS)))
            .background(FriendsConst.CellBg),
    ) {
        Column(
            Modifier.fillMaxSize().padding(top = dp(8f), bottom = dp(10f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            FriendCellArt(id = id, isMet = isMet, font = font)
            Spacer(Modifier.height(dp(4f)))
            if (isMet) {
                Text(
                    text = friend.displayName(id),
                    fontFamily = font,
                    fontWeight = FontWeight.Bold,
                    fontSize = sp(FriendsConst.NAME_SIZE),
                    color = FriendsConst.Ink,
                    textAlign = TextAlign.Center,
                )
            } else {
                Spacer(Modifier.height(dp(FriendsConst.NAME_SLOT_H)))
            }
        }

        if (isFamilyFriend(friend)) {
            Text(
                text = "Family",
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(dp(-FriendsConst.FAM_RIGHT), dp(FriendsConst.FAM_TOP))
                        .background(FriendsConst.FamilyRed, RoundedCornerShape(50))
                        .padding(horizontal = dp(9f), vertical = dp(2f))
                        .testTag("family-tag-$id"),
                fontFamily = font,
                fontWeight = FontWeight.SemiBold,
                fontSize = sp(FriendsConst.FAM_SIZE),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun EndUnits.FriendCellArt(
    id: String,
    isMet: Boolean,
    font: FontFamily,
) {
    val scale = (ArtGeometry.FRIENDS[id]?.scale ?: 1f) * FriendsConst.FRIEND_SCALE_MUL
    val drawW = ArtGeometry.FRIEND_BOX_W * scale
    val drawH = ArtGeometry.FRIEND_BOX_H * scale
    Box(
        Modifier.size(dp(ArtGeometry.FRIEND_BOX_W), dp(ArtGeometry.FRIEND_BOX_H)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (isMet) {
            if (id in ArtGeometry.FRIENDS) {
                PopUpFriend(
                    id = id,
                    pose = Pose.HAPPY,
                    unitDp = dp(1f),
                    modifier = Modifier.size(dp(drawW), dp(drawH)),
                )
            }
        } else {
            Box(Modifier.size(dp(drawW), dp(drawH))) {
                FriendSilhouette(
                    id = id,
                    font = font,
                    questionSize = sp(64f),
                    questionOffsetY = dp(drawH * 0.64f - 38f),
                    shadowBlurPx = 0f,
                    shadowDyPx = px(3f),
                )
            }
        }
    }
}

@Composable
private fun EndUnits.MoreCell(
    sounds: Sounds,
    font: FontFamily,
) {
    Box(
        Modifier
            .size(dp(FriendsConst.CELL_W), dp(FriendsConst.CELL_H))
            .testTag("friend-cell-more")
            .bounceTap(sounds, "New friends coming soon", sound = null) {}
            .drawBehind {
                val stroke = px(FriendsConst.MORE_BORDER)
                val inset = stroke / 2f
                drawRoundRect(
                    color = FriendsConst.MoreAccent,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(px(FriendsConst.CELL_RADIUS)),
                    style =
                        Stroke(
                            width = stroke,
                            pathEffect =
                                PathEffect.dashPathEffect(
                                    floatArrayOf(px(FriendsConst.DASH_ON), px(FriendsConst.DASH_OFF)),
                                ),
                        ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(dp(4f)),
        ) {
            Text(
                text = "?",
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = sp(FriendsConst.MORE_Q_SIZE),
                lineHeight = sp(FriendsConst.MORE_Q_SIZE),
                color = FriendsConst.MoreAccent,
            )
            Text(
                text = "New friends\ncoming soon",
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = sp(FriendsConst.NAME_SIZE),
                lineHeight = sp(FriendsConst.NAME_SIZE + 4f),
                color = FriendsConst.Ink,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun EndUnits.DrawingCell(
    keepsakes: Keepsakes,
    item: Keepsake,
    sounds: Sounds,
    font: FontFamily,
    onOpen: () -> Unit,
) {
    Column(
        Modifier
            .size(dp(FriendsConst.CELL_W), dp(FriendsConst.CELL_H))
            .testTag("drawing-cell-${item.file}")
            .bounceTap(sounds, item.label, sound = null, onClick = onOpen)
            .clip(RoundedCornerShape(dp(FriendsConst.CELL_RADIUS)))
            .background(FriendsConst.CellBg)
            .padding(dp(10f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val picture =
            remember(item.file, item.bytes) { keepsakes.drawingImage(item, px(FriendsConst.CELL_W).toInt() * 2) }
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            if (picture != null) Image(picture, null, Modifier.fillMaxSize())
        }
        Text(
            text = item.label,
            fontFamily = font,
            fontWeight = FontWeight.Bold,
            fontSize = sp(FriendsConst.NAME_SIZE),
            color = FriendsConst.Ink,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** One drawing's page: large, to be tapped and petted. No button but Back. */
@Composable
private fun DrawingBookPage(
    keepsakes: Keepsakes,
    item: Keepsake,
    sounds: Sounds,
    soundOn: () -> Boolean,
    font: FontFamily,
    onBack: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(FriendsConst.BgTop, FriendsConst.BgBottom)))
            .testTag("drawing-page"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().padding(8.dp)) {
            BackButton(sounds, onBack, Modifier.align(Alignment.CenterStart).testTag("drawing-back"))
            Text(
                text = item.label,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 100.dp),
                fontFamily = font,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                color = FriendsConst.Orange,
                textAlign = TextAlign.Center,
            )
        }
        DrawingFriend(
            keepsakes,
            item,
            Modifier.weight(1f).fillMaxWidth(0.7f).padding(top = 32.dp, bottom = 32.dp),
            sounds,
        ) { keepsakes.playDrawing(item, sounds, soundOn()) }
    }
}
