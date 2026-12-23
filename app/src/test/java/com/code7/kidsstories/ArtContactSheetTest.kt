package com.code7.kidsstories

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.GrassRow
import com.code7.kidsstories.art.SettingLayer
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.Pose
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Dumps every drawing as the app renders it into build/art-app/<name>.png, for tools/art_export/contact_sheet.py.
 * Runs only when ART_SHEET is set, so the normal gate stays fast.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h900dp-land-mdpi")
class ArtContactSheetTest {
    @get:Rule
    val rule = createComposeRule()

    private class Item(
        val name: String,
        val res: DrawableResource,
        val w: Float,
        val h: Float,
    )

    private fun propItems(): List<Item> {
        val list = mutableListOf<Item>()
        for ((kind, p) in ArtGeometry.PROPS) {
            val key = kind.replace('-', '_')
            val (w, h) = propBoxSize(kind)
            list += Item("prop_$key", Art.prop(kind), w, h)
            if (p.colorable) for (c in ArtGeometry.PAINT.keys) list += Item("prop_${key}_$c", Art.prop(kind, c), w, h)
        }
        val (lanternW, lanternH) = propBoxSize("lantern")
        val (fireflyW, fireflyH) = propBoxSize("firefly")
        val (sw, sh) = propBoxSize("snowman")
        list += Item("prop_firefly_body", Art.fireflyBody, fireflyW, fireflyH)
        list += Item("prop_firefly_glow", Art.fireflyGlow, fireflyW, fireflyH)
        list += Item("prop_lantern_dim", Art.lanternDim, lanternW, lanternH)
        list += Item("prop_snowman_nose", Art.snowmanNose, sw, sh)
        list += Item("prop_snowman_scarf", Art.snowmanScarf(), sw, sh)
        for (c in ArtGeometry.PAINT.keys) list += Item("prop_snowman_scarf_$c", Art.snowmanScarf(c), sw, sh)
        return list
    }

    private fun propBoxSize(kind: String): Pair<Float, Float> {
        val p = ArtGeometry.PROPS.getValue(kind)
        return (p.w + 2 * ArtGeometry.PROP_PAD) to (p.h + 2 * ArtGeometry.PROP_PAD)
    }

    private fun items(): List<Item> {
        val list = mutableListOf<Item>()
        val fw = ArtGeometry.FRIEND_VIEW_BOX[2]
        val fh = ArtGeometry.FRIEND_VIEW_BOX[3]
        for ((id, f) in ArtGeometry.FRIENDS) {
            val key = id.replace('-', '_')
            for (pose in Pose.entries) {
                list +=
                    Item("friend_${key}_${pose.name.lowercase()}", Art.friend(id, pose), fw, fh)
            }
            for (pose in listOf(Pose.HAPPY, Pose.WORRIED)) {
                list += Item("friend_${key}_${pose.name.lowercase()}_blink", Art.friendBlink(id, pose), fw, fh)
            }
            list += Item("friend_${key}_bliss", Art.friendBliss(id), fw, fh)
            f.portraitViewBox?.let { list += Item("friend_${key}_portrait", Art.portrait(id), it[2], it[3]) }
        }
        list += propItems()
        for ((id, s) in ArtGeometry.SETTINGS) {
            for (time in s.sky.keys) {
                for (layer in SettingLayer.entries) {
                    val name = "setting_${id.replace('-', '_')}_${time}_${layer.name.lowercase()}"
                    list +=
                        Item(
                            name,
                            Art.settingLayer(id, time, layer)!!,
                            ArtGeometry.STAGE_W.toFloat(),
                            ArtGeometry.STAGE_H.toFloat(),
                        )
                }
            }
        }
        for (id in ArtGeometry.SETTINGS.keys) {
            for (row in GrassRow.entries) {
                list +=
                    Item(
                        "grass_${id.replace('-', '_')}_${row.name.lowercase()}",
                        Art.grass(id, row),
                        ArtGeometry.STAGE_W.toFloat(),
                        GRASS_STRIP_H,
                    )
            }
        }
        list += Item("sun", Art.sun, SUN_SIZE, SUN_SIZE)
        list += Item("sun_bliss", Art.sunBliss, SUN_SIZE, SUN_SIZE)
        list += Item("sun_rays", Art.sunRays, SUN_SIZE, SUN_SIZE)
        list += Item("sun_disc", Art.sunDisc(), SUN_SIZE, SUN_SIZE)
        list += Item("sun_disc_bliss", Art.sunDisc(bliss = true), SUN_SIZE, SUN_SIZE)
        list += Item("moon", Art.moon, MOON_SIZE, MOON_SIZE)
        list += Item("cloud", Art.cloud, CLOUD_W, CLOUD_H)
        list += Item("hand", Art.hand, HAND_W, HAND_H)
        return list
    }

    @Test
    fun dumpAll() {
        assumeTrue(System.getenv("ART_SHEET") != null)
        val out = File("../build/art-app").apply { deleteRecursively() }
        out.mkdirs()
        var current by mutableStateOf<Item?>(null)
        rule.setContent {
            current?.let {
                Box(Modifier.requiredSize(it.w.dp, it.h.dp).background(Color.White)) {
                    Image(painterResource(it.res), null, Modifier.requiredSize(it.w.dp, it.h.dp))
                }
            }
        }
        for (item in items()) {
            current = item
            rule.waitForIdle()
            File(out, "${item.name}.png").outputStream().use {
                rule.onRoot().captureToImage().asAndroidBitmap().compress(
                    android.graphics.Bitmap.CompressFormat.PNG,
                    100,
                    it,
                )
            }
        }
    }

    private companion object {
        const val SUN_SIZE = 150f
        const val GRASS_STRIP_H = 70f
        const val MOON_SIZE = 170f
        const val CLOUD_W = 160f
        const val CLOUD_H = 100f
        const val HAND_W = 64f
        const val HAND_H = 80f
    }
}
