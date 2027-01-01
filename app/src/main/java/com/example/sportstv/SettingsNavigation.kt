package com.example.sportstv

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.delay

/** A transparent player destination with a full-width settings destination above it. */
@androidx.media3.common.util.UnstableApi
internal class SettingsNavigation(
    private val host: MainActivity,
    private val onFinished: () -> Unit
) {
    private sealed interface Route
    private data object PlayerRoute : Route
    private data object SettingsRoute : Route

    private val stack = mutableStateListOf<Route>(PlayerRoute)
    private val screen = SettingsScreen(host)
    val changed get() = screen.changed

    val view = ComposeView(host).apply {
        isClickable = true
        setViewTreeLifecycleOwner(host)
        setViewTreeSavedStateRegistryOwner(host)
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            LaunchedEffect(Unit) { if (!closing && stack.size == 1) stack.add(SettingsRoute) }
            CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides host) {
                NavDisplay(
                    backStack = stack,
                    onBack = ::close,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        slideInVertically(tween(300)) { it } togetherWith ExitTransition.None
                    },
                    popTransitionSpec = {
                        EnterTransition.None togetherWith slideOutVertically(tween(300)) { it }
                    },
                    entryProvider = entryProvider {
                        entry<PlayerRoute> { Box(Modifier.fillMaxSize()) }
                        entry<SettingsRoute> {
                            SettingsPage(screen, host.updates, host.isTvDevice(), ::close)
                        }
                    }
                )
            }
            LaunchedEffect(stack.size, closing) {
                if (stack.size == 1 && closing) {
                    delay(300)
                    onFinished()
                }
            }
        }
    }

    private var closing by androidx.compose.runtime.mutableStateOf(false)

    fun dismissDialog() {
        screen.dismissDialog()
        host.updates.dismiss()
    }

    fun close() {
        if (closing) return
        closing = true
        host.updates.dismiss()
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
}
