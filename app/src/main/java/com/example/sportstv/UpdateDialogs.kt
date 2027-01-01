package com.example.sportstv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/** The same release picker and actions are available to touch and TV remotes. */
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
    Dialog(
        onDismissRequest = updater::dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.92f),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xff181d25),
            tonalElevation = 6.dp
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (state) {
                    is UpdateDialogState.Loading -> {
                        DialogHeading(state.title, "Please wait.")
                        if (state.progress == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else {
                            LinearProgressIndicator(progress = { state.progress / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("${state.progress}%", style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(onClick = updater::dismiss, modifier = Modifier.focusRequester(focus)) { Text("Cancel") }
                    }
                    is UpdateDialogState.Releases -> {
                        DialogHeading("GitHub releases", "Choose a build to download or install.")
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(state.releases) { index, release ->
                                ReleaseRow(release, index == 0, if (index == 0) Modifier.focusRequester(focus) else Modifier) {
                                    updater.select(release)
                                }
                            }
                        }
                        TextButton(onClick = updater::dismiss) { Text("Close") }
                    }
                    is UpdateDialogState.Actions -> {
                        DialogHeading(state.release.title, state.release.date)
                        val build = state.release.build
                        val installed = updater.installedBuild()
                        when {
                            build != null && build < installed -> Text(
                                "Android normally blocks downgrades. Download this APK, uninstall Sports TV, then install the saved APK. Uninstalling removes local app data."
                            )
                            build != null && build == installed -> Text("This build is already installed. You can download a copy.")
                            else -> {
                                Text("Install this build over Sports TV or download a copy of the APK.")
                                Button(onClick = { updater.download(state.release, true) },
                                    modifier = Modifier.fillMaxWidth().focusRequester(focus)) { Text("Install update") }
                            }
                        }
                        val saveFocus = if (build != null && build <= installed) Modifier.focusRequester(focus) else Modifier
                        OutlinedButton(onClick = { updater.download(state.release, false) },
                            modifier = Modifier.fillMaxWidth().then(saveFocus)) { Text("Download APK") }
                        TextButton(onClick = updater::backToReleases) { Text("Back to releases") }
                    }
                    is UpdateDialogState.Ready -> {
                        DialogHeading("Ready to install", "Sports TV build ${state.build}")
                        Text("Android will ask you to confirm the update.")
                        Button(onClick = { updater.dismiss(); updater.install(state.file) },
                            modifier = Modifier.focusRequester(focus)) { Text("Install") }
                        TextButton(onClick = updater::dismiss) { Text("Cancel") }
                    }
                    is UpdateDialogState.Notice -> {
                        DialogHeading(state.title, state.message)
                        if (state.saveFile != null) {
                            Button(onClick = { updater.export(state.saveFile) },
                                modifier = Modifier.focusRequester(focus)) { Text("Download APK") }
                            TextButton(onClick = updater::dismiss) { Text("Close") }
                        } else {
                            TextButton(onClick = updater::dismiss, modifier = Modifier.focusRequester(focus)) { Text("OK") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color(0xffb9c1ce))
    }
}

@Composable
private fun ReleaseRow(release: UpdateRelease, latest: Boolean, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(16.dp),
        color = Color(0xff252c35),
        border = if (focused) BorderStroke(2.dp, Color.White) else null
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(release.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(listOfNotNull(if (latest) "Latest" else null, release.date.takeIf { it.isNotBlank() }).joinToString(" · "),
                color = Color(0xffb9c1ce), style = MaterialTheme.typography.bodySmall)
        }
    }
}
