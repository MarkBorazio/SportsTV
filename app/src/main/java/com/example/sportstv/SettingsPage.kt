package com.example.sportstv

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsPage(screen: SettingsScreen, updater: ReleaseUpdater, tv: Boolean, onBack: () -> Unit) {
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
                        IconButton(onClick = onBack) {
                            Icon(painterResource(R.drawable.player_back), contentDescription = "Back")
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
                modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
            )
        }
        UpdateDialogs(updater, tv)
    }
}
