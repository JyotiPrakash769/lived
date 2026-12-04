package app.lived.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.lived.R

/** Every colour the app uses. Light is a cork board by day; dark is the same desk at night. */
@Immutable
data class Palette(
    val isDark: Boolean,
    val cork: Color,
    val corkDeep: Color,
    val paper: Color,
    val paperShade: Color,
    val photoWhite: Color,
    val ink: Color,
    val muted: Color,
    val forest: Color,
    val forestDeep: Color,
    val mustard: Color,
    val sticky: Color,
    val stickyInk: Color,
    val rule: Color,
    val shadow: Color,
    val danger: Color,
    val listColors: List<Color>,
    /** 0 for day, 1 for night, in between while blending. */
    val darkness: Float = if (isDark) 1f else 0f,
) {
    companion object {
        /** Blend two palettes; used to animate theme changes instead of snapping. */
        fun lerp(a: Palette, b: Palette, t: Float) = Palette(
            isDark = if (t < 0.5f) a.isDark else b.isDark,
            cork = lerp(a.cork, b.cork, t),
            corkDeep = lerp(a.corkDeep, b.corkDeep, t),
            paper = lerp(a.paper, b.paper, t),
            paperShade = lerp(a.paperShade, b.paperShade, t),
            photoWhite = lerp(a.photoWhite, b.photoWhite, t),
            ink = lerp(a.ink, b.ink, t),
            muted = lerp(a.muted, b.muted, t),
            forest = lerp(a.forest, b.forest, t),
            forestDeep = lerp(a.forestDeep, b.forestDeep, t),
            mustard = lerp(a.mustard, b.mustard, t),
            sticky = lerp(a.sticky, b.sticky, t),
            stickyInk = lerp(a.stickyInk, b.stickyInk, t),
            rule = lerp(a.rule, b.rule, t),
            shadow = lerp(a.shadow, b.shadow, t),
            danger = lerp(a.danger, b.danger, t),
            listColors = a.listColors.zip(b.listColors) { x, y -> lerp(x, y, t) },
            darkness = a.darkness + (b.darkness - a.darkness) * t,
        )
    }
}

val LightPalette = Palette(
    isDark = false,
    cork = Color(0xFFC49A6C),
    corkDeep = Color(0xFF5A3D20),
    paper = Color(0xFFFBF6EA),
    paperShade = Color(0xFFF3EEE2),
    photoWhite = Color(0xFFFFFDF7),
    ink = Color(0xFF2B2A26),
    muted = Color(0xFF6B6458),
    forest = Color(0xFF2F4B3C),
    forestDeep = Color(0xFF1D3327),
    mustard = Color(0xFFE0A93B),
    sticky = Color(0xFFF6DD8A),
    stickyInk = Color(0xFF5E4A12),
    rule = Color(0xFFD8CDB6),
    shadow = Color(0xFF3C230A),
    danger = Color(0xFF9C3B28),
    listColors = listOf(Color(0xFFF2D38A), Color(0xFFC9D8C2), Color(0xFFC8D4DF), Color(0xFFE8C9C0), Color(0xFFD9CDE6)),
)

val DarkPalette = Palette(
    isDark = true,
    cork = Color(0xFF2E241B),
    corkDeep = Color(0xFFB8A58A),
    paper = Color(0xFF2A2621),
    paperShade = Color(0xFF211E1A),
    photoWhite = Color(0xFFEDE7DA),
    ink = Color(0xFFEFE8DA),
    muted = Color(0xFFA79E8E),
    forest = Color(0xFF9CC5A8),
    forestDeep = Color(0xFFB8D8C2),
    mustard = Color(0xFFD9A441),
    sticky = Color(0xFFDCC575),
    stickyInk = Color(0xFF4A3A0E),
    rule = Color(0xFF433D35),
    shadow = Color(0xFF000000),
    danger = Color(0xFFE59A84),
    listColors = listOf(Color(0xFF5C4A22), Color(0xFF3D5240), Color(0xFF3C4A57), Color(0xFF5A3D36), Color(0xFF4A3F5A)),
)

/**
 * The live palette. Reads happen in composition and drawing, so changing it (animated, in
 * MainActivity) redraws everything in step.
 */
object LivedColors {
    var palette: Palette by mutableStateOf(LightPalette)

    val isDark get() = palette.isDark
    val Cork get() = palette.cork
    val CorkDeep get() = palette.corkDeep
    val Paper get() = palette.paper
    val PaperShade get() = palette.paperShade
    val PhotoWhite get() = palette.photoWhite
    val Ink get() = palette.ink
    val Muted get() = palette.muted
    val Forest get() = palette.forest
    val ForestDeep get() = palette.forestDeep
    val Mustard get() = palette.mustard
    val Sticky get() = palette.sticky
    val StickyInk get() = palette.stickyInk
    val Rule get() = palette.rule
    val Shadow get() = palette.shadow
    val Danger get() = palette.danger

    /** Ink, accent and rules for things printed on photo paper, which stays light in both themes. */
    val PhotoInk = Color(0xFF2B2A26)
    val PhotoAccent = Color(0xFF2F4B3C)
    val PhotoRule = Color(0xFFD8CDB6)

    fun listColor(index: Int) = palette.listColors[Math.floorMod(index, palette.listColors.size)]
}

private fun weight(w: Int) = FontVariation.Settings(FontVariation.weight(w))

val Fraunces = FontFamily(
    Font(R.font.fraunces, FontWeight.Medium, variationSettings = weight(500)),
    Font(R.font.fraunces, FontWeight.Bold, variationSettings = weight(700)),
    Font(R.font.fraunces_italic, FontWeight.Normal, FontStyle.Italic, variationSettings = weight(400)),
)
val Caveat = FontFamily(
    Font(R.font.caveat, FontWeight.Medium, variationSettings = weight(500)),
    Font(R.font.caveat, FontWeight.Bold, variationSettings = weight(700)),
)
val Inter = FontFamily(
    Font(R.font.inter, FontWeight.Normal, variationSettings = weight(400)),
    Font(R.font.inter, FontWeight.Medium, variationSettings = weight(500)),
    Font(R.font.inter, FontWeight.SemiBold, variationSettings = weight(600)),
)

/** Text styles pick up the live palette each time they're read. */
object LivedType {
    val Display get() = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 36.sp, color = LivedColors.Ink)
    val Title get() = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp, color = LivedColors.Ink)
    val CardTitle get() = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = LivedColors.Ink)
    val Note get() = TextStyle(fontFamily = Fraunces, fontStyle = FontStyle.Italic, fontSize = 14.sp, lineHeight = 20.sp, color = lerp(LivedColors.Ink, LivedColors.Muted, 0.45f))
    val Hand get() = TextStyle(fontFamily = Caveat, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 24.sp, color = LivedColors.Ink)
    val HandBold get() = Hand.copy(fontWeight = FontWeight.Bold)
    val Body get() = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp, color = LivedColors.Ink)
    val Small get() = TextStyle(fontFamily = Inter, fontSize = 11.sp, lineHeight = 14.sp, color = LivedColors.Muted)
    val Label get() = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.4.sp, color = LivedColors.Muted)
    val Button get() = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
}

@Composable
fun LivedTheme(content: @Composable () -> Unit) {
    val p = LivedColors.palette
    val scheme = if (p.isDark) {
        darkColorScheme(
            primary = p.forest, onPrimary = p.paper, secondary = p.mustard, onSecondary = p.paper,
            background = p.paper, onBackground = p.ink, surface = p.paper, onSurface = p.ink,
            onSurfaceVariant = p.muted, surfaceContainerLow = p.paper, surfaceContainer = p.paper,
            surfaceContainerHigh = p.paperShade, surfaceContainerHighest = p.paperShade, outline = p.rule,
            primaryContainer = p.forest, onPrimaryContainer = p.paper,
        )
    } else {
        lightColorScheme(
            primary = p.forest, onPrimary = p.paper, secondary = p.mustard, onSecondary = p.ink,
            background = p.paper, onBackground = p.ink, surface = p.paper, onSurface = p.ink,
            onSurfaceVariant = p.muted, surfaceContainerLow = p.paper, surfaceContainer = p.paper,
            surfaceContainerHigh = p.paperShade, surfaceContainerHighest = p.paperShade, outline = p.rule,
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(
            bodyLarge = LivedType.Body.copy(fontSize = 15.sp),
            bodyMedium = LivedType.Body,
            labelLarge = LivedType.Button,
            titleLarge = LivedType.Title,
            headlineSmall = LivedType.Title,
        ),
        content = content,
    )
}
