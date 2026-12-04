package app.lived

import android.graphics.Color
import android.os.Bundle
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.lived.haptics.Haptics
import app.lived.haptics.LocalHaptics
import app.lived.ui.LivedApp
import app.lived.ui.theme.DarkPalette
import app.lived.ui.theme.LightPalette
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedTheme
import app.lived.ui.theme.Palette

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val vibrator = getSystemService(VibratorManager::class.java)?.defaultVibrator
        setContent {
            val vm: LivedViewModel = viewModel()
            val data by vm.data.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val dark = when (data.themeMode) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }
            // First frame: take the right palette straight away, no fade from the wrong one.
            remember { LivedColors.palette = if (dark) DarkPalette else LightPalette; Unit }
            ThemeCrossfade(dark)

            val hapticsOn by rememberUpdatedState(data.hapticsEnabled)
            val view = LocalView.current
            val haptics = remember(view) { Haptics(view, vibrator) { hapticsOn } }
            LivedTheme {
                CompositionLocalProvider(LocalHaptics provides haptics) {
                    LivedApp(vm)
                }
            }
        }
    }

    /**
     * Day/night switches blend every colour on screen with a soft spring rather than snapping,
     * and flip the system bar icons at the midpoint. uiMode is handled in-process (see the
     * manifest), so the activity is never recreated and nothing loses its place.
     */
    @androidx.compose.runtime.Composable
    private fun ThemeCrossfade(dark: Boolean) {
        LaunchedEffect(dark) {
            val bar = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
            val target = if (dark) DarkPalette else LightPalette
            if (LivedColors.palette == target) return@LaunchedEffect
            val from: Palette = LivedColors.palette
            val t = Animatable(0f)
            t.animateTo(1f, spring(dampingRatio = 1f, stiffness = 90f, visibilityThreshold = 0.002f)) {
                LivedColors.palette = Palette.lerp(from, target, value)
            }
            LivedColors.palette = target
        }
    }
}
