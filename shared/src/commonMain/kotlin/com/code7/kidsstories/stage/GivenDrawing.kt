@file:Suppress("MagicNumber")

package com.code7.kidsstories.stage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import com.code7.kidsstories.art.Art
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.engine.GivenLook
import com.code7.kidsstories.engine.GivenThing
import org.jetbrains.compose.resources.painterResource

/**
 * Where a friend's scarf sits (task 2190), in the friend drawing's own units (feet at 0,0, view box
 * -100 -198 200 208). The band is [w] by [h] centred on ([cx], [cy]) and turned [angle] degrees; [head] is the part of
 * the drawing (left, top, right, bottom) that is drawn again over the scarf, so the chin and face stay in front of it.
 * The end hangs from ([endX], [endY]).
 */
internal class Neck(
    val cx: Float,
    val cy: Float,
    val w: Float,
    val head: List<Float>,
    val endX: Float,
    val endY: Float,
    val h: Float = 16f,
    val angle: Float = 0f,
)

internal object FriendNecks {
    private fun above(line: Float) = listOf(-100f, -200f, 100f, line)

    val ALL: Map<String, Neck> =
        mapOf(
            "bo" to Neck(0f, -56f, 66f, above(-62f), 14f, -46f),
            "pip" to Neck(-14f, -62f, 76f, above(-69f), 14f, -52f),
            "fern" to Neck(0f, -44f, 104f, above(-49f), 30f, -38f),
            "tully" to Neck(60f, -52f, 38f, listOf(66f, -200f, 100f, 10f), 56f, -38f, angle = 30f),
            "olive" to Neck(0f, -66f, 100f, above(-71f), 22f, -58f),
            "hazel" to Neck(-28f, -48f, 42f, listOf(-100f, -200f, -36f, 10f), -34f, -34f, angle = 85f),
            "luna" to Neck(0f, -76f, 70f, above(-82f), 16f, -68f),
            "matt" to Neck(0f, -92f, 66f, above(-98f), 16f, -82f),
            "misha" to Neck(0f, -92f, 62f, above(-98f), 16f, -82f),
        )
}

private val ScarfFallback = Color(0xFFE63946)

private fun scarfColor(name: String?): Color = name?.let { ArtGeometry.PAINT[it] }?.let { Color(it) } ?: ScarfFallback

/**
 * A scarf on [friendId]'s neck: in front of the body, then the friend's head drawn again over its top edge, then
 * the end of the scarf hanging down. Put it inside the friend's mirrored box.
 */
@Composable
internal fun FriendScarf(
    friendId: String,
    color: String?,
    painter: Painter,
    nightFilter: ColorFilter?,
) {
    val neck = FriendNecks.ALL[friendId] ?: return
    val c = scarfColor(color)
    val dark = Color(c.red * 0.72f, c.green * 0.72f, c.blue * 0.72f, 1f)
    val box = ArtGeometry.FRIEND_VIEW_BOX
    Canvas(Modifier.fillMaxSize()) {
        withTransform({
            scale(size.width / box[2], size.height / box[3], Offset.Zero)
            translate(-box[0], -box[1])
        }) {
            rotate(neck.angle, Offset(neck.cx, neck.cy)) {
                val tl = Offset(neck.cx - neck.w / 2, neck.cy - neck.h / 2)
                drawRoundRect(
                    dark,
                    tl - Offset(1.5f, 1.5f),
                    Size(neck.w + 3f, neck.h + 3f),
                    CornerRadius(neck.h / 2 + 1.5f),
                )
                drawRoundRect(c, tl, Size(neck.w, neck.h), CornerRadius(neck.h / 2))
                var x = tl.x + 10f
                while (x < tl.x + neck.w - 6f) {
                    drawLine(
                        Color.White.copy(alpha = 0.75f),
                        Offset(x, tl.y + 3f),
                        Offset(x + 3f, tl.y + neck.h - 3f),
                        3f,
                        StrokeCap.Round,
                    )
                    x += 14f
                }
            }
        }
    }
    Image(
        painter,
        null,
        Modifier.fillMaxSize().drawWithContent {
            val kx = size.width / box[2]
            val ky = size.height / box[3]
            val (l, t, r, b) = neck.head
            clipRect((l - box[0]) * kx, (t - box[1]) * ky, (r - box[0]) * kx, (b - box[1]) * ky) {
                this@drawWithContent.drawContent()
            }
        },
        contentScale = ContentScale.FillBounds,
        colorFilter = nightFilter,
    )
    Canvas(Modifier.fillMaxSize()) {
        withTransform({
            scale(size.width / box[2], size.height / box[3], Offset.Zero)
            translate(-box[0], -box[1])
        }) {
            val tl = Offset(neck.endX - 7f, neck.endY - 4f)
            drawRoundRect(dark, tl - Offset(1.5f, 1.5f), Size(17f, 34f), CornerRadius(6f))
            drawRoundRect(c, tl, Size(14f, 31f), CornerRadius(5f))
            drawLine(Color.White.copy(alpha = 0.75f), tl + Offset(3f, 10f), tl + Offset(11f, 12f), 3f, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.75f), tl + Offset(3f, 20f), tl + Offset(11f, 22f), 3f, StrokeCap.Round)
        }
    }
}

/** How big a given prop looks next to a friend, against its size on the ground. */
private const val HELD_SCALE = 0.72f
private const val OVER_SCALE = 0.7f

/**
 * What a friend holds in front of it, or has lying over its feet (a blanket), in the friend's box ([w] by [h] units,
 * [footFrac] down from the top is where the feet are). Things on the neck are [FriendScarf].
 */
@Composable
internal fun FriendHeldThings(
    worn: List<GivenThing>,
    w: Float,
    h: Float,
    footFrac: Float,
    ctx: SceneCtx,
) {
    val footY = h * footFrac
    for (thing in worn) {
        val geo = ArtGeometry.PROPS[thing.kind] ?: continue
        val k = if (thing.look == GivenLook.OVER) OVER_SCALE else HELD_SCALE
        val pad = ArtGeometry.PROP_PAD * k
        val drawW = geo.w * k + 2 * pad
        val drawH = geo.h * k + 2 * pad
        if (thing.look != GivenLook.OVER && thing.look != GivenLook.HELD) continue
        val painter = painterResource(Art.prop(thing.kind, thing.color?.takeIf { it in ArtGeometry.PAINT }))
        // The bottom of the drawing sits a little below the feet, in front of them.
        val left = w / 2 - drawW / 2
        val top = footY + 6f - geo.h * k - pad
        Box(Modifier.offset(ctx.u(left), ctx.u(top)).size(ctx.u(drawW), ctx.u(drawH))) {
            PaperImage(painter, ctx)
        }
    }
}
