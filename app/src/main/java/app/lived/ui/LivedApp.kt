@file:OptIn(ExperimentalSharedTransitionApi::class)

package app.lived.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lived.system.DeepLink
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.lived.LivedViewModel
import app.lived.ui.board.BoardScreen
import app.lived.ui.components.FloatingTabBar
import app.lived.ui.map.MapScreen
import app.lived.ui.motion.LocalNavAnimatedVisibilityScope
import app.lived.ui.motion.LocalSharedTransitionScope
import app.lived.ui.notebook.NotebookScreen
import app.lived.ui.theme.LivedColors
import kotlinx.serialization.Serializable

@Serializable object BoardRoute
@Serializable data class NotebookRoute(val notebookId: String, val focusItemId: String? = null)
@Serializable data class MapRoute(val memoryId: String? = null)

private fun NavDestination?.tabIndex(): Int = when {
    this == null -> 0
    hasRoute<MapRoute>() -> 2
    hasRoute<NotebookRoute>() -> 1
    else -> 0
}

private fun NavController.openNotebook(id: String, focus: String?) =
    navigate(NotebookRoute(id, focus)) { popUpTo<BoardRoute>() }

private fun NavController.openMap(memoryId: String? = null) =
    navigate(MapRoute(memoryId)) {
        popUpTo<BoardRoute>()
        launchSingleTop = memoryId == null
    }

/*
 * Screen-to-screen motion. Tabs slide in the direction you're travelling with a soft parallax
 * (a fifth of the width) plus a tiny scale for depth, all on springs. Predictive back drives
 * these same transitions with your finger. Where an element exists on both screens (the list
 * card ↔ notebook, a photo ↔ postcard), shared-element transforms take over from the slide.
 */
private val slideSpring = spring(dampingRatio = 0.92f, stiffness = 420f, visibilityThreshold = IntOffset.VisibilityThreshold)

private fun direction(from: Int, to: Int) = if (to >= from) 1 else -1

private fun enter(from: Int, to: Int): EnterTransition =
    slideInHorizontally(slideSpring) { w -> direction(from, to) * w / 5 } +
        fadeIn(tween(durationMillis = 220, delayMillis = 40)) +
        scaleIn(spring(stiffness = 420f), initialScale = 0.98f)

private fun exit(from: Int, to: Int): ExitTransition =
    slideOutHorizontally(slideSpring) { w -> -direction(from, to) * w / 5 } +
        fadeOut(tween(durationMillis = 160)) +
        scaleOut(spring(stiffness = 420f), targetScale = 0.97f)

@Composable
fun LivedApp(vm: LivedViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val tab = entry?.destination.tabIndex()

    // Notification and widget taps land here once the nav graph exists.
    val link by vm.pendingLink.collectAsStateWithLifecycle()
    LaunchedEffect(link) {
        when (val l = link) {
            is DeepLink.Memory -> nav.openMap(l.itemId)
            is DeepLink.Page -> {
                vm.setActive(l.notebookId)
                nav.openNotebook(l.notebookId, l.itemId)
            }
            null -> return@LaunchedEffect
        }
        vm.pendingLink.value = null
    }

    SharedTransitionLayout(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            Box(Modifier.fillMaxSize().background(LivedColors.Cork)) {
                NavHost(
                    navController = nav,
                    startDestination = BoardRoute,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = { enter(initialState.destination.tabIndex(), targetState.destination.tabIndex()) },
                    exitTransition = { exit(initialState.destination.tabIndex(), targetState.destination.tabIndex()) },
                    popEnterTransition = { enter(initialState.destination.tabIndex(), targetState.destination.tabIndex()) },
                    popExitTransition = { exit(initialState.destination.tabIndex(), targetState.destination.tabIndex()) },
                ) {
                    composable<BoardRoute> {
                        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                            BoardScreen(
                                vm = vm,
                                onOpenNotebook = { id, focus -> nav.openNotebook(id, focus) },
                                onOpenMap = { nav.openMap() },
                            )
                        }
                    }
                    composable<NotebookRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<NotebookRoute>()
                        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                            NotebookScreen(vm, route.notebookId, route.focusItemId)
                        }
                    }
                    composable<MapRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<MapRoute>()
                        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                            MapScreen(vm, initialMemoryId = route.memoryId, onOpenItem = { nav.openNotebook(it.notebookId, it.id) })
                        }
                    }
                }

                FloatingTabBar(
                    selected = tab,
                    onSelect = { index ->
                        if (index == tab) return@FloatingTabBar
                        when (index) {
                            0 -> nav.popBackStack<BoardRoute>(inclusive = false)
                            1 -> nav.openNotebook(vm.data.value.activeNotebookId, null)
                            2 -> nav.openMap()
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
