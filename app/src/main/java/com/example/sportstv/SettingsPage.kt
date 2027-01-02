package com.example.sportstv

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun SettingsPage(screen: SettingsScreen, updater: ReleaseUpdater, tv: Boolean, onBack: () -> Unit) {
    var backFocused by remember { mutableStateOf(false) }
    val backFocus = remember { FocusRequester() }
    val contentFocus = remember { FocusRequester() }
    LaunchedEffect(tv) { if (tv) runCatching { backFocus.requestFocus() } }
    SideEffect {
        screen.onBackFromFirstAction = {
            runCatching { backFocus.requestFocus(); true }.getOrDefault(false)
        }
    }
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(accent),
        onPrimary = Color(AccentTheme.foreground(accent)),
        background = Color(0xff101319),
        surface = Color(0xff181d25)
    )) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color(0xff101319),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("Settings") },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.focusRequester(backFocus)
                            .onFocusChanged { backFocused = it.isFocused }
                            .then(if (tv && backFocused) Modifier.background(Color(accent), CircleShape)
                                .border(2.dp, Color.White, CircleShape) else Modifier)
                            .onPreviewKeyEvent { event ->
                                if (!tv || event.key !in setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)) false
                                else {
                                    if (event.key == Key.DirectionDown && event.type == KeyEventType.KeyDown) {
                                        runCatching { contentFocus.requestFocus() }
                                        screen.focusFirstAction()
                                    }
                                    true
                                }
                            }) {
                            Icon(painterResource(R.drawable.player_back), contentDescription = "Back",
                                tint = if (tv && backFocused) Color(AccentTheme.foreground(accent)) else Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xff101319), titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    )
                )
            }
        ) { padding ->
            AndroidView(
                factory = { screen.createView() },
                modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).focusRequester(contentFocus)
            )
        }
        UpdateDialogs(updater, tv)
    }
}
