package app.lived.ui.components

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lived.R
import app.lived.haptics.Haptic
import app.lived.haptics.LocalHaptics
import app.lived.ui.motion.Motion
import app.lived.ui.theme.Fraunces
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType
import kotlin.math.floor

/**
 * Tally marks that draw themselves. When the count goes up, the new stroke is "written" with
 * a spring; the fifth mark slashes across the group.
 */
@Composable
fun TallyMarks(count: Int, modifier: Modifier = Modifier, color: Color = LivedColors.Ink) {
    val progress by animateFloatAsState(count.toFloat(), spring(dampingRatio = 0.9f, stiffness = 140f), label = "tally")
    val groups = ((count + 4) / 5).coerceAtLeast(1)
    Canvas(
        modifier
            .size(width = (groups * 36).dp, height = 22.dp)
            .semantics { contentDescription = "$count lived" },
    ) {
        val u = size.height / 22f
        val stroke = 2f * u
        val whole = floor(progress).toInt()
        val frac = progress - whole
        for (i in 0 until whole + 1) {
            val amount = if (i < whole) 1f else frac
            if (amount <= 0f) continue
            val group = i / 5
            val k = i % 5
            val x0 = (4f + group * 36f) * u
            if (k < 4) {
                val x = x0 + k * 6f * u
                drawLine(color, Offset(x, 3 * u), Offset(x, (3 + 16 * amount) * u), stroke, StrokeCap.Round)
            } else {
                val start = Offset(x0 - 3 * u, 15 * u)
                val end = Offset(x0 + 22 * u, 6 * u)
                drawLine(color, start, start + (end - start) * amount, stroke, StrokeCap.Round)
            }
        }
    }
}

/** A hand-drawn checkbox whose tick is drawn along its path. */
@Composable
fun LivedCheckbox(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    label: String,
) {
    val p by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 520f), label = "check")
    Box(
        modifier
            .size(44.dp) // touch target
            .springClick(role = Role.Checkbox, haptic = null, pressedScale = 0.85f, onClickLabel = label, onClick = onToggle)
            .semantics { contentDescription = if (checked) "$label, lived" else "$label, not lived yet" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val u = this.size.width / 24f
            drawRoundRect(
                LivedColors.Ink, topLeft = Offset(3 * u, 3 * u),
                size = androidx.compose.ui.geometry.Size(18 * u, 18 * u),
                cornerRadius = CornerRadius(2.5f * u), style = Stroke(1.8f * u),
            )
            if (p > 0.01f) {
                val full = Path().apply {
                    moveTo(7 * u, 12 * u); lineTo(11 * u, 16 * u); lineTo(20 * u, 5 * u)
                }
                val measure = PathMeasure().apply { setPath(full, false) }
                val part = Path()
                measure.getSegment(0f, measure.length * p.coerceIn(0f, 1f), part, true)
                drawPath(part, LivedColors.Forest, style = Stroke(2.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * The LIVED stamp. When [animateIn] it slams down from above with an overshoot, landing in
 * sync with the Stamp haptic (rise → thud).
 */
@Composable
fun LivedStamp(
    date: String,
    modifier: Modifier = Modifier,
    animateIn: Boolean = false,
    rotation: Float = -7f,
    small: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val anim = remember { Animatable(if (animateIn) 0f else 1f) }
    LaunchedEffect(animateIn) {
        if (animateIn && anim.value < 1f) {
            haptics.perform(Haptic.Stamp)
            anim.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 650f))
        }
    }
    Column(
        modifier
            .graphicsLayer {
                val v = anim.value
                val s = 1.9f - 0.9f * v
                scaleX = s
                scaleY = s
                alpha = v.coerceIn(0f, 1f)
                rotationZ = rotation - 10f * (1f - v)
            }
            .clearAndSetSemantics { contentDescription = "Lived on $date" }
            .border(2.dp, LivedColors.Forest, RoundedCornerShape(4.dp))
            .padding(horizontal = if (small) 6.dp else 8.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("LIVED", style = LivedType.Label.copy(color = LivedColors.Forest, fontSize = if (small) 8.sp else 9.sp, letterSpacing = 2.sp))
        Text(date, style = LivedType.Body.copy(fontFamily = Fraunces, color = LivedColors.Forest, fontSize = if (small) 11.sp else 13.sp))
    }
}

/** Heart that pops and plays a heartbeat haptic. */
@Composable
fun HeartButton(favourite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(favourite) {
        if (favourite) {
            pop.snapTo(0.6f)
            pop.animateTo(1f, Motion.bouncy())
        }
    }
    Box(
        modifier
            .size(44.dp)
            .springClick(haptic = if (favourite) Haptic.Tap else Haptic.Heart, onClickLabel = "Favourite", onClick = onToggle)
            .semantics { stateDescription = if (favourite) "Favourite" else "Not a favourite" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(if (favourite) R.drawable.ic_heart_filled else R.drawable.ic_heart),
            contentDescription = if (favourite) "Remove from favourites" else "Add to favourites",
            tint = if (favourite) LivedColors.Mustard else LivedColors.Ink,
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .drawBehind { },
        )
    }
}
