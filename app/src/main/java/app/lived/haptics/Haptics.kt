package app.lived.haptics

import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition.PRIMITIVE_CLICK
import android.os.VibrationEffect.Composition.PRIMITIVE_LOW_TICK
import android.os.VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
import android.os.VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
import android.os.VibrationEffect.Composition.PRIMITIVE_SLOW_RISE
import android.os.VibrationEffect.Composition.PRIMITIVE_SPIN
import android.os.VibrationEffect.Composition.PRIMITIVE_THUD
import android.os.VibrationEffect.Composition.PRIMITIVE_TICK
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.staticCompositionLocalOf

/** Every haptic moment in the app, named by what the user is doing. */
enum class Haptic {
    /** Any ordinary press. */
    Tap,
    /** Switching tabs, chips, toggles. */
    Toggle,
    /** Ticking an item off: anticipation rise, then a heavy "thunk" as the LIVED stamp lands. */
    Stamp,
    /** Un-ticking: a soft falling release. */
    Unstamp,
    /** Shuffling the sticky note: a little rattle of ticks. */
    Shuffle,
    /** Saving or adding something. */
    Confirm,
    /** Deleting / destructive. */
    Reject,
    /** Selecting a pin on the map. */
    Pin,
    /** Favouriting: a double heartbeat. */
    Heart,
    /** Opening something big (container transform). */
    Open,
    /** Detents while scrolling or dragging. */
    Tick,
    LongPress,
}

/**
 * Pixel phones support the full set of vibration primitives, which feel far crisper than
 * plain vibrations. Compositions are played with USAGE_TOUCH so they follow the user's
 * "touch feedback" intensity setting. Devices without primitives fall back to the
 * system's tuned HapticFeedbackConstants, which also respect that setting.
 */
class Haptics(
    private val view: View,
    private val vibrator: Vibrator?,
    private val enabled: () -> Boolean,
    /** 0.5–1.5, from Settings. Scales every primitive so the whole set stays in proportion. */
    private val strength: () -> Float = { 1f },
) {
    private val attributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)

    private val supported: Set<Int> = run {
        val v = vibrator?.takeIf { it.hasVibrator() } ?: return@run emptySet()
        val all = intArrayOf(
            PRIMITIVE_CLICK, PRIMITIVE_TICK, PRIMITIVE_LOW_TICK, PRIMITIVE_THUD,
            PRIMITIVE_QUICK_RISE, PRIMITIVE_QUICK_FALL, PRIMITIVE_SLOW_RISE, PRIMITIVE_SPIN,
        )
        val flags = v.arePrimitivesSupported(*all)
        all.filterIndexed { i, _ -> flags[i] }.toSet()
    }

    private class Step(val primitive: Int, val scale: Float, val delayMs: Int = 0)

    private fun play(vararg steps: Step): Boolean {
        val v = vibrator ?: return false
        if (steps.any { it.primitive !in supported }) return false
        val composition = VibrationEffect.startComposition()
        val k = strength()
        steps.forEach { composition.addPrimitive(it.primitive, (it.scale * k).coerceIn(0.05f, 1f), it.delayMs) }
        v.vibrate(composition.compose(), attributes)
        return true
    }

    private fun system(constant: Int) {
        view.performHapticFeedback(constant)
    }

    /** True when this phone plays the full primitive set (Pixel 6 and later, for example). */
    val rich: Boolean get() = supported.size == 8

    /** [force] plays even with haptics switched off, for the Settings preview. */
    fun perform(kind: Haptic, force: Boolean = false) {
        if (!force && !enabled()) return
        when (kind) {
            Haptic.Tap ->
                if (!play(Step(PRIMITIVE_TICK, 0.55f))) system(HapticFeedbackConstants.VIRTUAL_KEY)
            Haptic.Toggle ->
                if (!play(Step(PRIMITIVE_CLICK, 0.45f))) system(HapticFeedbackConstants.CLOCK_TICK)
            Haptic.Stamp ->
                if (!play(
                        Step(PRIMITIVE_QUICK_RISE, 0.3f),
                        Step(PRIMITIVE_THUD, 1f),
                        Step(PRIMITIVE_TICK, 0.35f, 40),
                    )
                ) system(HapticFeedbackConstants.CONFIRM)
            Haptic.Unstamp ->
                if (!play(Step(PRIMITIVE_QUICK_FALL, 0.5f), Step(PRIMITIVE_LOW_TICK, 0.4f, 20))) {
                    system(HapticFeedbackConstants.CLOCK_TICK)
                }
            Haptic.Shuffle ->
                if (!play(
                        Step(PRIMITIVE_LOW_TICK, 0.6f),
                        Step(PRIMITIVE_LOW_TICK, 0.7f, 45),
                        Step(PRIMITIVE_LOW_TICK, 0.8f, 45),
                        Step(PRIMITIVE_CLICK, 0.5f, 60),
                    )
                ) system(HapticFeedbackConstants.CLOCK_TICK)
            Haptic.Confirm ->
                if (!play(Step(PRIMITIVE_CLICK, 0.8f), Step(PRIMITIVE_TICK, 0.5f, 70))) {
                    system(HapticFeedbackConstants.CONFIRM)
                }
            Haptic.Reject ->
                if (!play(Step(PRIMITIVE_QUICK_FALL, 0.7f), Step(PRIMITIVE_THUD, 0.5f, 30))) {
                    system(HapticFeedbackConstants.REJECT)
                }
            Haptic.Pin ->
                if (!play(Step(PRIMITIVE_CLICK, 0.7f), Step(PRIMITIVE_LOW_TICK, 0.4f, 40))) {
                    system(HapticFeedbackConstants.CONTEXT_CLICK)
                }
            Haptic.Heart ->
                if (!play(
                        Step(PRIMITIVE_CLICK, 0.9f),
                        Step(PRIMITIVE_TICK, 0.6f, 90),
                        Step(PRIMITIVE_TICK, 0.35f, 60),
                    )
                ) system(HapticFeedbackConstants.CONFIRM)
            Haptic.Open ->
                if (!play(Step(PRIMITIVE_QUICK_RISE, 0.22f), Step(PRIMITIVE_CLICK, 0.4f, 30))) {
                    system(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            Haptic.Tick ->
                if (!play(Step(PRIMITIVE_LOW_TICK, 0.35f))) {
                    system(
                        if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                        else HapticFeedbackConstants.CLOCK_TICK,
                    )
                }
            Haptic.LongPress -> system(HapticFeedbackConstants.LONG_PRESS)
        }
    }
}

val LocalHaptics = staticCompositionLocalOf<Haptics> { error("Haptics not provided") }
