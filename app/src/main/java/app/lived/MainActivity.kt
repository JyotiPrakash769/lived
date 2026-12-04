package app.lived

import android.app.UiModeManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lived.haptics.Haptics
import app.lived.haptics.LocalHaptics
import app.lived.system.DeepLink
import app.lived.ui.LivedApp
import app.lived.ui.UpdateSheet
import app.lived.ui.components.corkTexture
import app.lived.ui.motion.Motion
import app.lived.ui.tour.Tour
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import app.lived.ui.theme.DarkPalette
import app.lived.ui.theme.LightPalette
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedTheme
import app.lived.ui.theme.Palette

class MainActivity : ComponentActivity() {
    private val vm: LivedViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) DeepLink.from(intent)?.let { vm.pendingLink.value = it }
        val vibrator = getSystemService(VibratorManager::class.java)?.defaultVibrator
        setContent {
            val data by vm.data.collectAsStateWithLifecycle()

            // The theme choice is handed to Android as this app's own night mode, so the
            // launch screen and widgets already match it before the app draws anything.
            LaunchedEffect(data.themeMode) {
                getSystemService(UiModeManager::class.java)?.setApplicationNightMode(
                    when (data.themeMode) {
                        "dark" -> UiModeManager.MODE_NIGHT_YES
                        "light" -> UiModeManager.MODE_NIGHT_NO
                        else -> UiModeManager.MODE_NIGHT_AUTO
                    },
                )
            }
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
            val strength by rememberUpdatedState(data.hapticStrength)
            val view = LocalView.current
            val haptics = remember(view) { Haptics(view, vibrator, enabled = { hapticsOn }, strength = { strength }) }
            LivedTheme {
                CompositionLocalProvider(LocalHaptics provides haptics) {
                    val replay by vm.replayTour.collectAsStateWithLifecycle()
                    Box(Modifier.fillMaxSize().corkTexture()) {
                        // On a first run the app itself waits behind the tour, so the board's
                        // pins drop in as the tour fades away.
                        if (data.tourSeen) LivedApp(vm)
                        AnimatedVisibility(
                            visible = !data.tourSeen || replay,
                            enter = fadeIn(Motion.gentle()) + scaleIn(Motion.gentle(), initialScale = 1.04f),
                            exit = fadeOut(Motion.gentle()) + scaleOut(Motion.gentle(), targetScale = 1.04f),
                        ) {
                            val firstRun = remember { !data.tourSeen }
                            Tour(firstRun) { title, endsOn, idea -> vm.finishTour(title, endsOn, idea) }
                        }
                        // A new version on GitHub: offer it once the user is past the tour.
                        val update by vm.update.collectAsStateWithLifecycle()
                        LaunchedEffect(data.tourSeen) { if (data.tourSeen) vm.checkForUpdatesIfDue() }
                        update?.takeIf { data.tourSeen }?.let { UpdateSheet(vm, it) }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.resumeUpdate()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        DeepLink.from(intent)?.let { vm.pendingLink.value = it }
    }

    /**
     * Day/night switches blend every colour on screen with a soft spring rather than snapping,
     * and flip the system bar icons at the midpoint. uiMode is handled in-process (see the
     * manifest), so the activity is never recreated and nothing loses its place.
     */
    @Composable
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
