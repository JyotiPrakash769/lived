@file:OptIn(ExperimentalSharedTransitionApi::class)

package app.lived.ui.motion

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape

/**
 * One motion vocabulary for the whole app. Everything that moves uses springs (never fixed
 * durations) so motion stays fluid when interrupted, and so it matches 90/120 Hz displays.
 */
object Motion {
    /** Big spatial moves: screens, container transforms, sheets. Calm, no bounce. */
    fun <T> gentle(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.9f, stiffness = 380f, visibilityThreshold = visibilityThreshold)

    /** Small things that should feel alive: stamps, hearts, pins. */
    fun <T> bouncy(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.55f, stiffness = 520f, visibilityThreshold = visibilityThreshold)

    /** Quick UI feedback: presses, tab indicator, toggles. */
    fun <T> snappy(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium, visibilityThreshold = visibilityThreshold)

    val bounds: BoundsTransform = BoundsTransform { _, _ ->
        spring(dampingRatio = 0.88f, stiffness = 360f, visibilityThreshold = Rect.VisibilityThreshold)
    }
}

val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Container transform: the element grows into (or shrinks from) the matching element on the
 * next screen. No-op outside a navigation transition (e.g. in previews).
 */
@Composable
fun Modifier.livedSharedBounds(key: Any, shape: Shape = RectangleShape): Modifier {
    val sts = LocalSharedTransitionScope.current ?: return this
    val avs = LocalNavAnimatedVisibilityScope.current ?: return this
    return with(sts) {
        this@livedSharedBounds.sharedBounds(
            rememberSharedContentState(key),
            avs,
            enter = fadeIn(tween(durationMillis = 220, delayMillis = 40)),
            exit = fadeOut(tween(durationMillis = 140)),
            boundsTransform = Motion.bounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/** The same picture flying between screens (polaroid → notebook → postcard). */
@Composable
fun Modifier.livedSharedElement(key: Any, shape: Shape = RectangleShape): Modifier {
    val sts = LocalSharedTransitionScope.current ?: return this
    val avs = LocalNavAnimatedVisibilityScope.current ?: return this
    return with(sts) {
        this@livedSharedElement.sharedElement(
            rememberSharedContentState(key),
            avs,
            boundsTransform = Motion.bounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}
