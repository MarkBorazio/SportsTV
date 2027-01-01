package com.example.sportstv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/** Release actions use the same dark surfaces and focused rows as playback settings. */
@Composable
internal fun UpdateDialogs(updater: ReleaseUpdater, tv: Boolean) {
    val state = updater.state ?: return
    val focus = remember(state) { FocusRequester() }
    LaunchedEffect(state) {
        if (tv) {
            delay(100)
            runCatching { focus.requestFocus() }
        }
    }
    val back = {
        if (state is UpdateDialogState.Actions) updater.backToReleases() else updater.dismiss()
    }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(0.92f),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xff151a21)
        ) {
            Column(Modifier.padding(start = 22.dp, top = 16.dp, end = 22.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val title = when (state) {
                    is UpdateDialogState.Loading -> state.title
                    is UpdateDialogState.Releases -> "GitHub releases"
                    is UpdateDialogState.Actions -> state.release.title
                    is UpdateDialogState.Ready -> "Ready to install"
                    is UpdateDialogState.Notice -> state.title
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    var focused by remember { mutableStateOf(false) }
                    Surface(onClick = back, modifier = Modifier.size(48.dp).onFocusChanged { focused = it.isFocused },
                        shape = RoundedCornerShape(50), color = if (focused) Color(accent) else Color.White,
                        border = if (focused) BorderStroke(2.dp, Color.White) else null) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.player_back), "Back",
                                tint = if (focused) Color(AccentTheme.foreground(accent)) else Color.Black,
                                modifier = Modifier.size(24.dp))
                        }
                    }
                    Text(title, color = Color.White, fontSize = 22.sp)
                }
                when (state) {
                    is UpdateDialogState.Loading -> {
                        DialogNote("Please wait.")
                        if (state.progress == null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(accentText))
                        else {
                            LinearProgressIndicator(progress = { state.progress / 100f }, modifier = Modifier.fillMaxWidth(), color = Color(accentText))
                            DialogNote("${state.progress}%")
                        }
                        DialogAction("Cancel", Modifier.focusRequester(focus), onClick = updater::dismiss)
                    }
                    is UpdateDialogState.Releases -> {
                        DialogNote("Choose a build to download or install.")
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(state.releases) { index, release ->
                                DialogAction(release.title, if (index == 0) Modifier.focusRequester(focus) else Modifier,
                                    listOfNotNull(if (index == 0) "Latest" else null, release.date.takeIf { it.isNotBlank() }).joinToString(" · ")) {
                                    updater.select(release)
                                }
                            }
                        }
                        DialogAction("Close", onClick = updater::dismiss)
                    }
                    is UpdateDialogState.Actions -> {
                        DialogNote(state.release.date)
                        val build = state.release.build
                        val installed = updater.installedBuild()
                        when {
                            build != null && build < installed -> DialogNote("Android normally blocks downgrades. Download this APK, uninstall Sports TV, then install the saved APK. Uninstalling removes local app data.")
                            build != null && build == installed -> DialogNote("This build is already installed. You can download a copy.")
                            else -> {
                                DialogNote("Install this build over Sports TV or download a copy of the APK.")
                                DialogAction("Install update", Modifier.focusRequester(focus)) { updater.download(state.release, true) }
                            }
                        }
                        DialogAction("Download APK", if (build != null && build <= installed) Modifier.focusRequester(focus) else Modifier) {
                            updater.download(state.release, false)
                        }
                        DialogAction("Back to releases", onClick = updater::backToReleases)
                    }
                    is UpdateDialogState.Ready -> {
                        DialogNote("Sports TV build ${state.build}. Android will ask you to confirm the update.")
                        DialogAction("Install", Modifier.focusRequester(focus)) { updater.dismiss(); updater.install(state.file) }
                        DialogAction("Cancel", onClick = updater::dismiss)
                    }
                    is UpdateDialogState.Notice -> {
                        DialogNote(state.message)
                        if (state.saveFile != null) {
                            DialogAction("Download APK", Modifier.focusRequester(focus)) { updater.export(state.saveFile) }
                            DialogAction("Close", onClick = updater::dismiss)
                        } else DialogAction("OK", Modifier.focusRequester(focus), onClick = updater::dismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogNote(text: String) {
    Text(text, color = Color(0xffb9c1ce), fontSize = 14.sp)
}

@Composable
private fun DialogAction(label: String, modifier: Modifier = Modifier, detail: String = "", onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(14.dp), color = if (focused) Color(accent) else Color(0xff252c35),
        border = if (focused) BorderStroke(2.dp, Color.White) else null) {
        Column(Modifier.heightIn(min = 50.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center) {
            val foreground = if (focused) Color(AccentTheme.foreground(accent)) else Color.White
            Text(label, color = foreground, fontSize = 16.sp)
            if (detail.isNotBlank()) Text(detail, color = foreground, fontSize = 12.sp)
        }
    }
}
