package app.lived.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lived.R
import app.lived.data.Item
import app.lived.data.Scene
import app.lived.ui.motion.livedSharedElement
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType
import coil3.compose.AsyncImage
import java.io.File

/** The item's own photo, or a little drawn scene for the sample data, or an empty frame. */
@Composable
fun ItemPhoto(item: Item, modifier: Modifier = Modifier, shared: Boolean = true) {
    val m = if (shared) modifier.livedSharedElement("photo-${item.id}", RectangleShape) else modifier
    when {
        item.photo != null -> AsyncImage(
            model = File(item.photo),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = m.background(LivedColors.PaperShade),
        )
        item.scene != null -> Canvas(m) { drawScene(item.scene) }
        else -> Box(m.background(LivedColors.PaperShade), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_photo), null, tint = LivedColors.Rule, modifier = Modifier.size(28.dp))
        }
    }
}

/** A polaroid-ish snapshot with a handwritten caption. */
@Composable
fun Snapshot(
    item: Item,
    photoSize: DpSize,
    modifier: Modifier = Modifier,
    caption: String? = item.title,
    rotation: Float = 0f,
) {
    Column(
        modifier
            .graphicsLayer { rotationZ = rotation }
            .paper(RectangleShape, LivedColors.PhotoWhite, elevation = 6.dp)
            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = if (caption != null) 2.dp else 6.dp),
    ) {
        ItemPhoto(item, Modifier.size(photoSize))
        if (caption != null) {
            Text(
                caption,
                style = LivedType.Hand.copy(fontSize = 17.sp, lineHeight = 20.sp, color = LivedColors.PhotoInk),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(photoSize.width).padding(horizontal = 2.dp),
            )
        }
    }
}

/** Hand-made placeholder pictures used by the sample memories. */
fun DrawScope.drawScene(scene: Scene) {
    val sx = size.width / 100f
    val sy = size.height / 90f
    fun o(x: Float, y: Float) = Offset(x * sx, y * sy)
    fun poly(vararg p: Float) = Path().apply {
        moveTo(p[0] * sx, p[1] * sy)
        var i = 2
        while (i < p.size) { lineTo(p[i] * sx, p[i + 1] * sy); i += 2 }
        close()
    }
    fun band(color: Color, from: Float, to: Float = 90f) =
        drawRect(color, o(0f, from), Size(size.width, (to - from) * sy))
    fun lights(y: Float) {
        drawPath(
            Path().apply { moveTo(0f, y * sy); quadraticTo(50 * sx, (y + 22) * sy, 100 * sx, y * sy) },
            Color(0xFFF6D27A), style = Stroke(1.2f * sx),
        )
        listOf(12f, 30f, 50f, 70f, 88f).forEach { x ->
            val t = x / 100f
            val yy = y + 22 * 2 * t * (1 - t)
            drawCircle(Color(0xFFF6D27A), 2.2f * sx, o(x, yy))
        }
    }

    when (scene) {
        Scene.Aurora -> {
            band(Color(0xFF1B2A3A), 0f)
            drawPath(
                Path().apply {
                    moveTo(0f, 40 * sy)
                    cubicTo(20 * sx, 20 * sy, 40 * sx, 50 * sy, 60 * sx, 25 * sy)
                    cubicTo(75 * sx, 10 * sy, 90 * sx, 30 * sy, 100 * sx, 15 * sy)
                    lineTo(100 * sx, 35 * sy)
                    cubicTo(80 * sx, 45 * sy, 65 * sx, 40 * sy, 55 * sx, 50 * sy)
                    cubicTo(40 * sx, 56 * sy, 20 * sx, 45 * sy, 0f, 60 * sy)
                    close()
                },
                Color(0xFF6FD3A0), alpha = 0.75f,
            )
            drawPath(poly(0f, 75f, 25f, 55f, 40f, 68f, 60f, 50f, 80f, 70f, 100f, 58f, 100f, 90f, 0f, 90f), Color(0xFF0E1620))
        }
        Scene.Sea -> {
            band(Color(0xFF9ED3E6), 0f)
            drawCircle(Color(0xFFF6D27A), 9 * sx, o(75f, 22f))
            band(Color(0xFF2E8FB5), 45f)
            drawLine(Color(0xFFE6F5FA), o(0f, 54f), o(100f, 54f), 1.2f * sx)
            drawPath(poly(0f, 90f, 0f, 60f, 15f, 56f, 28f, 63f, 38f, 72f, 42f, 90f), Color(0xFF7A6A4F))
        }
        Scene.Skating -> {
            band(Color(0xFF22324A), 0f)
            lights(14f)
            drawPath(poly(12f, 64f, 22f, 38f, 32f, 64f), Color(0xFF1F4A3A))
            drawPath(poly(70f, 64f, 82f, 34f, 94f, 64f), Color(0xFF1F4A3A))
            band(Color(0xFFCFE3EE), 64f)
        }
        Scene.Sauna -> {
            band(Color(0xFFB9C9D3), 0f)
            band(Color(0xFF5D7C8E), 60f)
            drawPath(poly(20f, 60f, 20f, 40f, 36f, 28f, 52f, 40f, 52f, 60f), Color(0xFF8A5A3B))
            drawRect(Color(0xFF3B2618), o(31f, 46f), Size(9 * sx, 14 * sy))
        }
        Scene.Market -> {
            band(Color(0xFF2A2238), 0f)
            lights(10f)
            drawPath(poly(8f, 80f, 8f, 50f, 22f, 38f, 36f, 50f, 36f, 80f), Color(0xFFB0563A))
            drawPath(poly(44f, 80f, 44f, 46f, 60f, 34f, 76f, 46f, 76f, 80f), Color(0xFF8E3F2C))
            band(Color(0xFF3A3346), 80f)
        }
        Scene.Sunset -> {
            drawRect(
                Brush.verticalGradient(0f to Color(0xFFF2B66B), 1f to Color(0xFFE88A5A), endY = 50 * sy),
                size = Size(size.width, 50 * sy),
            )
            drawCircle(Color(0xFFFCE3A6), 10 * sx, o(62f, 46f))
            band(Color(0xFF1E4E66), 50f)
            drawPath(poly(0f, 90f, 0f, 58f, 22f, 54f, 34f, 62f, 40f, 90f), Color(0xFF4A3B2C))
            drawRect(Color(0xFFF7F1E4), o(14f, 32f), Size(6 * sx, 24 * sy))
            drawRect(Color(0xFFB0563A), o(14f, 38f), Size(6 * sx, 4 * sy))
        }
        Scene.Kitchen -> {
            band(Color(0xFFF1E3C8), 0f)
            band(Color(0xFFC99A6A), 58f)
            drawCircle(Color(0xFFFFFDF7), 22 * sx, o(50f, 64f))
            drawCircle(Color(0xFFF2C14E), 12 * sx, o(50f, 63f))
            drawCircle(Color(0xFFE8B23A), 6 * sx, o(46f, 61f))
        }
        Scene.Snow -> {
            band(Color(0xFFC9D8E6), 0f)
            drawPath(poly(0f, 70f, 30f, 30f, 55f, 62f, 75f, 40f, 100f, 70f, 100f, 90f, 0f, 90f), Color(0xFFF7F9FB))
            drawPath(poly(14f, 78f, 20f, 60f, 26f, 78f), Color(0xFF2F4B3C))
            drawPath(poly(80f, 80f, 86f, 62f, 92f, 80f), Color(0xFF2F4B3C))
        }
    }
}
