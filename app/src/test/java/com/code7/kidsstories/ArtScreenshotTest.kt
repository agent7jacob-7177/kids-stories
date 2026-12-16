package com.code7.kidsstories

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.SettingLayer
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.Pose
import com.github.takahirom.roborazzi.captureRoboImage
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Golden of the pond (day), Pip, Bo, Fern and three apples, laid out from ArtGeometry on a 1280x800 dp tablet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class ArtScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun pondDayWithFriendsAndApples() {
        rule.setContent { PondScene() }
        rule.onRoot().captureRoboImage("src/test/screenshots/art_pond_day_tablet_landscape.png")
    }
}

private object Layout {
    const val SCREEN_W = 1280f
    const val SCREEN_H = 800f
    const val SKY_BOTTOM_STOP = 0.6f
    const val FACING_SPLIT_LEFT = 560f
    const val FACING_SPLIT_RIGHT = 620f
}

@Composable
private fun PondScene() {
    val geo = ArtGeometry.SETTINGS.getValue("pond")
    val stageW = ArtGeometry.STAGE_W.toFloat()
    val stageH = ArtGeometry.STAGE_H.toFloat()
    val fit = minOf(Layout.SCREEN_W / stageW, Layout.SCREEN_H / stageH)
    Box(Modifier.fillMaxSize().background(Color(0xFFF3E9D2)), contentAlignment = Alignment.Center) {
        Box(Modifier.requiredSize(stageW.dp, stageH.dp).scale(fit)) {
            val (top, bottom) = geo.sky.getValue("day").map { Color(it) }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0f to top, Layout.SKY_BOTTOM_STOP to bottom, 1f to bottom),
                ),
            )
            val sun = geo.celestial.getValue("day")
            Piece(Art.sun, sun.x - sun.size / 2, sun.y - sun.size / 2, sun.size, sun.size)
            Piece(Art.settingLayer("pond", "day", SettingLayer.FAR)!!, 0f, 0f, stageW, stageH)
            Piece(Art.settingLayer("pond", "day", SettingLayer.MID)!!, 0f, 0f, stageW, stageH)
            val apple = ArtGeometry.PROPS.getValue("apple")
            val pad = ArtGeometry.PROP_PAD
            geo.zones.getValue(ArtGeometry.ZONE_OF.getValue("apple")).take(3).forEach { (x, y) ->
                Piece(Art.prop("apple"), x - apple.w / 2 - pad, y - apple.h - pad, apple.w + 2 * pad, apple.h + 2 * pad)
            }
            Friend("pip", Pose.HAPPY, geo.spots.getValue("left").x, geo.spots.getValue("left").y)
            Friend("bo", Pose.SLEEPY, geo.spots.getValue("middle").x, geo.spots.getValue("middle").y)
            Friend("fern", Pose.WORRIED, geo.spots.getValue("right").x, geo.spots.getValue("right").y)
        }
    }
}

@Composable
private fun Friend(
    id: String,
    pose: Pose,
    x: Float,
    y: Float,
) {
    val geo = ArtGeometry.FRIENDS.getValue(id)
    val vy = ArtGeometry.FRIEND_VIEW_BOX[1]
    val vh = ArtGeometry.FRIEND_VIEW_BOX[3]
    val mirror =
        (geo.faces == "left" && x < Layout.FACING_SPLIT_LEFT) || (geo.faces == "right" && x > Layout.FACING_SPLIT_RIGHT)
    val w = ArtGeometry.FRIEND_BOX_W * geo.scale
    val h = ArtGeometry.FRIEND_BOX_H * geo.scale
    Piece(
        Art.friend(id, pose),
        x - w / 2,
        y - h * (-vy / vh),
        w,
        h,
        if (mirror) Modifier.scale(scaleX = -1f, scaleY = 1f) else Modifier,
    )
}

@Composable
private fun Piece(
    res: DrawableResource,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    modifier: Modifier = Modifier,
) {
    Image(painterResource(res), null, Modifier.offset(x.dp, y.dp).requiredSize(w.dp, h.dp).then(modifier))
}
