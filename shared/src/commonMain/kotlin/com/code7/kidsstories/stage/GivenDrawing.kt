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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
    /** The snail's neck is part of its head, so nothing is drawn again over its scarf (it goes on last). */
    private val nothing = listOf(0f, 0f, 0f, 0f)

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
            "otto" to Neck(-2f, -80f, 76f, above(-86f), 16f, -72f),
            "skip" to Neck(0f, -45f, 92f, above(-51f), 22f, -40f),
            "finn" to Neck(0f, -80f, 76f, above(-86f), 20f, -72f),
            "pebble" to Neck(0f, -69f, 60f, above(-75f), 14f, -62f),
            "dot" to Neck(0f, -71f, 70f, above(-77f), 16f, -63f),
            "nell" to Neck(0f, -72f, 70f, above(-78f), 18f, -64f),
            "maple" to Neck(-8f, -76f, 62f, above(-82f), 8f, -68f),
            "clover" to Neck(0f, -73f, 68f, above(-79f), 16f, -65f),
            "ember" to Neck(0f, -78f, 62f, above(-84f), 16f, -70f),
            "gus" to Neck(47f, -48f, 48f, nothing, 60f, -42f),
            "bramble" to Neck(0f, -80f, 84f, above(-86f), 22f, -72f),
            "willow" to Neck(0f, -76f, 44f, above(-82f), 10f, -68f),
            "matt" to Neck(0f, -92f, 66f, above(-98f), 16f, -82f),
            "misha" to Neck(0f, -92f, 62f, above(-98f), 16f, -82f),
        )
}

private val ScarfFallback = Color(0xFFE63946)
private val ScarfStripe = Color.White.copy(alpha = 0.75f)

private fun scarfColor(name: String?): Color = name?.let { ArtGeometry.PAINT[it] }?.let { Color(it) } ?: ScarfFallback

private fun darker(c: Color) = Color(c.red * 0.72f, c.green * 0.72f, c.blue * 0.72f, 1f)

/** Draws in the friend drawing's own units: scaled and moved so (0, 0) is the feet. */
private fun DrawScope.inFriendUnits(draw: DrawScope.() -> Unit) {
    val box = ArtGeometry.FRIEND_VIEW_BOX
    withTransform({
        scale(size.width / box[2], size.height / box[3], Offset.Zero)
        translate(-box[0], -box[1])
    }) { draw() }
}

private fun DrawScope.drawScarfBand(
    neck: Neck,
    c: Color,
) {
    rotate(neck.angle, Offset(neck.cx, neck.cy)) {
        val tl = Offset(neck.cx - neck.w / 2, neck.cy - neck.h / 2)
        val edge = Size(neck.w + 3f, neck.h + 3f)
        drawRoundRect(darker(c), tl - Offset(1.5f, 1.5f), edge, CornerRadius(neck.h / 2 + 1.5f))
        drawRoundRect(c, tl, Size(neck.w, neck.h), CornerRadius(neck.h / 2))
        var x = tl.x + 10f
        while (x < tl.x + neck.w - 6f) {
            drawLine(ScarfStripe, Offset(x, tl.y + 3f), Offset(x + 3f, tl.y + neck.h - 3f), 3f, StrokeCap.Round)
            x += 14f
        }
    }
}

private fun DrawScope.drawScarfEnd(
    neck: Neck,
    c: Color,
) {
    val tl = Offset(neck.endX - 7f, neck.endY - 4f)
    drawRoundRect(darker(c), tl - Offset(1.5f, 1.5f), Size(17f, 34f), CornerRadius(6f))
    drawRoundRect(c, tl, Size(14f, 31f), CornerRadius(5f))
    drawLine(ScarfStripe, tl + Offset(3f, 10f), tl + Offset(11f, 12f), 3f, StrokeCap.Round)
    drawLine(ScarfStripe, tl + Offset(3f, 20f), tl + Offset(11f, 22f), 3f, StrokeCap.Round)
}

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
    val box = ArtGeometry.FRIEND_VIEW_BOX
    Canvas(Modifier.fillMaxSize()) { inFriendUnits { drawScarfBand(neck, c) } }
    Image(
        painter,
        null,
        Modifier.fillMaxSize().drawWithContent {
            val kx = size.width / box[2]
            val ky = size.height / box[3]
            val head = neck.head
            clipRect(
                (head[0] - box[0]) * kx,
                (head[1] - box[1]) * ky,
                (head[2] - box[0]) * kx,
                (head[3] - box[1]) * ky,
            ) { this@drawWithContent.drawContent() }
        },
        contentScale = ContentScale.FillBounds,
        colorFilter = nightFilter,
    )
    Canvas(Modifier.fillMaxSize()) { inFriendUnits { drawScarfEnd(neck, c) } }
}

/** How big a given prop looks next to a friend, against its size on the ground. */
internal object GivenConst {
    const val HELD_SCALE = 0.72f
    const val OVER_SCALE = 0.7f

    /** Things at a prop sit this far up its height: an acorn on the blanket's cloth, a lantern on the log. */
    const val STAYS_LIFT = 0.55f
}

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
    for (thing in worn.filter { it.look == GivenLook.OVER || it.look == GivenLook.HELD }) {
        val geo = ArtGeometry.PROPS[thing.kind] ?: continue
        val k = if (thing.look == GivenLook.OVER) GivenConst.OVER_SCALE else GivenConst.HELD_SCALE
        val pad = ArtGeometry.PROP_PAD * k
        val drawW = geo.w * k + 2 * pad
        val drawH = geo.h * k + 2 * pad
        val painter = painterResource(Art.prop(thing.kind, thing.color?.takeIf { it in ArtGeometry.PAINT }))
        // The bottom of the drawing sits a little below the feet, in front of them.
        val left = w / 2 - drawW / 2
        val top = footY + 6f - geo.h * k - pad
        Box(Modifier.offset(ctx.u(left), ctx.u(top)).size(ctx.u(drawW), ctx.u(drawH))) {
            PaperImage(painter, ctx)
        }
    }
}
