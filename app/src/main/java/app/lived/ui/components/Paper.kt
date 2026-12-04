package app.lived.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lived.ui.theme.LivedColors
import androidx.compose.ui.util.lerp
import kotlin.random.Random

/** A sheet of paper lying on the board: warm brown shadow, no hard edges. */
fun Modifier.paper(
    shape: Shape = RoundedCornerShape(4.dp),
    color: Color = LivedColors.Paper,
    elevation: Dp = 8.dp,
): Modifier = this
    .shadow(elevation, shape, clip = false, ambientColor = LivedColors.Shadow, spotColor = LivedColors.Shadow)
    .background(color, shape)

/**
 * Cork texture. The specks are drawn once into a small transparent tile and repeated with a
 * shader; the cork colour is painted underneath at draw time, so a theme change only redraws
 * and never rebuilds the tile.
 */
fun Modifier.corkTexture(): Modifier = this.drawWithCache {
    val tile = 96.dp.toPx().toInt().coerceAtLeast(8)
    val bitmap = ImageBitmap(tile, tile)
    val canvas = Canvas(bitmap)
    val paint = Paint()
    val rnd = Random(42)
    repeat(tile * tile / 70) {
        paint.color = if (rnd.nextFloat() < 0.6f) Color(0x555A3719) else Color(0x40FFF0D2)
        canvas.drawCircle(
            Offset(rnd.nextFloat() * tile, rnd.nextFloat() * tile),
            (0.5f + rnd.nextFloat()) * density,
            paint,
        )
    }
    val texture = ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
    val vignette = Brush.radialGradient(
        0.55f to Color.Transparent,
        1f to Color(0x30000000),
        center = Offset(size.width / 2f, size.height * 0.45f),
        radius = size.maxDimension * 0.8f,
    )
    onDrawBehind {
        drawRect(LivedColors.Cork)
        // At night the pale specks read as noise; soften the grain so the cork stays calm.
        drawRect(texture, alpha = lerp(1f, 0.4f, LivedColors.palette.darkness))
        drawRect(vignette)
    }
}

/** Dotted notebook paper. The dot tile is a mask, tinted with the live palette when drawn. */
fun Modifier.dottedPaper(): Modifier = this.drawWithCache {
    val tile = 16.dp.toPx().toInt().coerceAtLeast(4)
    val bitmap = ImageBitmap(tile, tile)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply { color = Color.White }
    canvas.drawCircle(Offset(tile / 2f, tile / 2f), 1.dp.toPx(), paint)
    val brush = ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
    onDrawBehind {
        drawRect(LivedColors.Paper)
        drawRect(brush, colorFilter = ColorFilter.tint(LivedColors.Forest.copy(alpha = 0.16f), BlendMode.SrcIn))
    }
}

/** Ruled index-card lines. */
fun Modifier.ruledLines(spacing: Dp = 24.dp, color: Color = LivedColors.Forest.copy(alpha = 0.12f)) =
    this.drawBehind {
        val step = spacing.toPx()
        var y = step
        while (y < size.height) {
            drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            y += step
        }
    }

@Composable
fun PushPin(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(14.dp)
            .shadow(3.dp, CircleShape, ambientColor = LivedColors.Shadow, spotColor = LivedColors.Shadow)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        0f to Color(0xFFF6D27A),
                        0.6f to Color(0xFFD9962A),
                        1f to Color(0xFF9A6512),
                        center = Offset(size.width * 0.35f, size.height * 0.3f),
                        radius = size.minDimension * 0.75f,
                    ),
                )
            },
    )
}

@Composable
fun Tape(modifier: Modifier = Modifier, width: Dp = 44.dp, rotation: Float = 0f) {
    Box(
        modifier
            .graphicsLayer { rotationZ = rotation }
            .size(width, 16.dp)
            .background(LivedColors.Mustard.copy(alpha = 0.82f)),
    )
}

/**
 * A soft fade under the status bar so content scrolling or panning beneath it never collides
 * with the clock and icons. Draw-only: it reads the palette while drawing, so it follows
 * theme changes without recomposing.
 */
@Composable
fun StatusBarFade(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars.add(WindowInsets(top = 14.dp)))
            .drawBehind {
                val c = LivedColors.Paper
                drawRect(Brush.verticalGradient(0f to c.copy(alpha = 0.92f), 0.6f to c.copy(alpha = 0.6f), 1f to c.copy(alpha = 0f)))
            },
    )
}
