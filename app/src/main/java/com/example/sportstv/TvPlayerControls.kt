package com.example.sportstv

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.ui.PlayerView
import java.util.Locale

/** TV transport actions and the playback settings dialog. */
@androidx.media3.common.util.UnstableApi
internal class TvPlayerControls(private val host: MainActivity, private val video: PlayerView) {
    companion object {
        val transportIds = listOf(androidx.media3.ui.R.id.exo_play_pause,
            R.id.tv_rewind_15, R.id.tv_rewind_5, R.id.tv_forward_15, R.id.tv_settings)
    }

    fun install() {
        video.setControllerAnimationEnabled(false)
        transportIds.forEach { id ->
            video.findViewById<View>(id).apply {
                fun highlighted() = host.rounded(lime, 24).apply { setStroke(host.dp(2), Color.WHITE) }
                background = StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_focused), highlighted())
                    addState(intArrayOf(android.R.attr.state_pressed), highlighted())
                    addState(intArrayOf(), host.rounded(Color.TRANSPARENT, 24).apply {
                        if (id in listOf(R.id.tv_rewind_15, R.id.tv_rewind_5, R.id.tv_forward_15))
                            setStroke(host.dp(1), Color.WHITE)
                    })
                }
                stateListAnimator = null
                if (this is Button) {
                    isAllCaps = false
                    textSize = 16f
                    setPadding(0, 0, 0, 0)
                }
                setOnFocusChangeListener { view, focused ->
                    val color = if (focused) Color.BLACK else Color.WHITE
                    when (view) {
                        is ImageButton -> view.setColorFilter(color)
                        is Button -> view.setTextColor(color)
                    }
                }
                when (this) {
                    is ImageButton -> setColorFilter(Color.WHITE)
                    is Button -> setTextColor(Color.WHITE)
                }
            }
        }
        video.findViewById<View>(R.id.tv_rewind_15).setOnClickListener {
            video.player?.takeIf { it.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) }
                ?.let { it.seekTo((it.currentPosition - 15_000).coerceAtLeast(0)) }
            video.showController()
        }
        video.findViewById<View>(R.id.tv_rewind_5).setOnClickListener {
            video.player?.takeIf { it.isCommandAvailable(Player.COMMAND_SEEK_BACK) }?.seekBack()
            video.showController()
        }
        video.findViewById<View>(R.id.tv_forward_15).setOnClickListener {
            video.player?.takeIf { it.isCommandAvailable(Player.COMMAND_SEEK_FORWARD) }?.seekForward()
            video.showController()
        }
        video.findViewById<View>(R.id.tv_settings).setOnClickListener { settings() }
    }

    fun update() {
        val player = video.player
        fun enabled(id: Int, enabled: Boolean) {
            video.findViewById<View>(id).apply {
                isEnabled = enabled
                alpha = if (enabled) 1f else .4f
            }
        }
        enabled(R.id.tv_rewind_15, player?.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) == true)
        enabled(R.id.tv_rewind_5, player?.isCommandAvailable(Player.COMMAND_SEEK_BACK) == true)
        enabled(R.id.tv_forward_15, player?.isCommandAvailable(Player.COMMAND_SEEK_FORWARD) == true)
        enabled(R.id.tv_settings, player != null)
    }

    private fun settings() {
        val player = video.player ?: return
        video.showController()
        video.controllerShowTimeoutMs = 0
        val dialog = SettingsDialog(player)
        dialog.setOnDismissListener {
            video.controllerShowTimeoutMs = 5000
            if (video.isShown && video.useController) {
                video.showController()
                video.findViewById<View>(R.id.tv_settings).requestFocus()
            }
        }
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.window?.setLayout(minOf(host.dp(420), host.resources.displayMetrics.widthPixels - host.dp(32)), -2)
    }

    private inner class SettingsDialog(private val player: Player) : Dialog(host) {
        private var page = "Settings"
        private val content = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            background = host.rounded(0xff151a21.toInt(), 22)
            setPadding(host.dp(22), host.dp(20), host.dp(22), host.dp(20))
        }
        override fun onCreate(state: android.os.Bundle?) {
            super.onCreate(state)
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(content)
            open("Settings")
        }
        private fun open(destination: String) {
            page = destination
            fillPage(content, player, page, this, ::open)
        }
        @Deprecated("Deprecated in Android")
        override fun onBackPressed() {
            if (page == "Settings") super.onBackPressed() else open("Settings")
        }
    }

    private fun fillPage(content: LinearLayout, player: Player, page: String, dialog: Dialog, navigate: (String) -> Unit) {
        content.removeAllViews()
        content.addView(TextView(host).apply {
            text = page
            textSize = 22f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, host.dp(12))
        })
        val list = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(host).apply { addView(list) }
        content.addView(scroll, -1, -2)
        fun option(label: String, selected: Boolean = false, action: () -> Unit) {
            val button = Button(host).apply {
                text = (if (selected) "✓  " else "") + label
                isAllCaps = false
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                textSize = 16f
                setPadding(host.dp(16), 0, host.dp(12), 0)
                fun focused() = host.rounded(lime, 14).apply { setStroke(host.dp(2), Color.WHITE) }
                background = StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_focused), focused())
                    addState(intArrayOf(android.R.attr.state_pressed), focused())
                    addState(intArrayOf(), host.rounded(0xff252c35.toInt(), 14))
                }
                stateListAnimator = null
                setTextColor(Color.WHITE)
                setOnFocusChangeListener { _, focus -> setTextColor(if (focus) Color.BLACK else Color.WHITE) }
                setOnClickListener { action() }
            }
            list.addView(button, LinearLayout.LayoutParams(-1, host.dp(50)).apply { bottomMargin = host.dp(6) })
            if (selected) button.post { button.requestFocus() }
        }
        when (page) {
            "Settings" -> {
                option("Playback speed") { navigate("Playback speed") }
                option("Audio track") { navigate("Audio track") }
                option("Subtitles") { navigate("Subtitles") }
            }
            "Playback speed" -> listOf(.5f, .75f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                option(if (speed == 1f) "Normal" else speed.toString() + "×", player.playbackParameters.speed == speed) {
                    if (player.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH)) player.setPlaybackSpeed(speed)
                    dialog.dismiss()
                }
            }
            "Audio track", "Subtitles" -> {
                val type = if (page == "Audio track") C.TRACK_TYPE_AUDIO else C.TRACK_TYPE_TEXT
                val tracks = player.currentTracks.groups.filter { it.type == type }
                if (type == C.TRACK_TYPE_TEXT) {
                    option("Off", tracks.none { it.isSelected }) {
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .clearOverridesOfType(type).setTrackTypeDisabled(type, true).build()
                        dialog.dismiss()
                    }
                } else {
                    option("Automatic") {
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .clearOverridesOfType(type).setTrackTypeDisabled(type, false).build()
                        dialog.dismiss()
                    }
                }
                var count = 0
                tracks.forEach { group ->
                    for (index in 0 until group.length) {
                        if (!group.isTrackSupported(index)) continue
                        val format = group.getTrackFormat(index)
                        val language = format.language?.takeUnless { it == "und" }?.let {
                            Locale.forLanguageTag(it).getDisplayName(Locale.getDefault()).takeIf(String::isNotBlank)
                        }
                        val label = format.label?.takeIf(String::isNotBlank) ?: language ?: ("Track " + (count + 1))
                        count++
                        option(label, group.isTrackSelected(index)) {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(type).setTrackTypeDisabled(type, false)
                                .addOverride(TrackSelectionOverride(group.mediaTrackGroup, index)).build()
                            dialog.dismiss()
                        }
                    }
                }
                if (count == 0) list.addView(TextView(host).apply {
                    text = if (type == C.TRACK_TYPE_TEXT) "No subtitle tracks available" else "No audio tracks available"
                    setTextColor(Color.LTGRAY)
                    setPadding(host.dp(12), host.dp(12), 0, host.dp(12))
                })
            }
        }
        if (page != "Settings") option("Back") { navigate("Settings") }
        scroll.layoutParams = LinearLayout.LayoutParams(-1,
            minOf(host.dp(56 * list.childCount + 20), (host.resources.displayMetrics.heightPixels * .58).toInt()))
        list.getChildAt(0)?.post { if (list.findFocus() == null) list.getChildAt(0)?.requestFocus() }
    }
}
