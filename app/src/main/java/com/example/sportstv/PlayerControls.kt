package com.example.sportstv

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.StateListDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageButton
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.ui.PlayerView
import androidx.media3.ui.PlayerControlView
import java.util.Locale

/** Shared transport actions and playback settings for touch and remote controls. */
@androidx.media3.common.util.UnstableApi
internal class PlayerControls(private val host: MainActivity, private val video: PlayerView) {
    companion object {
        val transportIds = listOf(R.id.player_play_pause, R.id.player_rewind_15,
            R.id.player_forward_15, R.id.player_speed, R.id.player_audio, R.id.player_subtitles)
        val speeds = listOf(.125f, .25f, .5f, .75f, 1f, 1.25f, 1.5f, 2f)
    }

    private var showPause: Boolean? = null
    private var dialog: Dialog? = null
    private var compact: MenuOverlay? = null

    private fun toggle(player: Player) {
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
            if (player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE)) player.pause()
        } else if (player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE)) {
            if (player.playbackState == Player.STATE_IDLE && player.isCommandAvailable(Player.COMMAND_PREPARE))
                player.prepare()
            if (player.playbackState == Player.STATE_ENDED &&
                player.isCommandAvailable(Player.COMMAND_SEEK_TO_DEFAULT_POSITION)) player.seekToDefaultPosition()
            player.play()
        }
    }

    private fun seek(player: Player, offset: Long) {
        if (player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM))
            player.seekTo((player.currentPosition + offset).coerceAtLeast(0))
    }

    fun install() {
        video.setControllerAnimationEnabled(false)
        if (!host.isTvDevice()) {
            val row = video.findViewById<LinearLayout>(androidx.media3.ui.R.id.exo_bottom_bar)
            if (row.findViewById<View>(R.id.player_orientation) == null) row.addView(ImageButton(host).apply {
                id = R.id.player_orientation
                setOnClickListener { host.togglePlayerOrientation(); updateOrientationButton(this) }
            }, LinearLayout.LayoutParams(host.dp(48), host.dp(48)).apply { marginStart = host.dp(4) })
            updateOrientationButton(row.findViewById(R.id.player_orientation))
        }
        val styledIds = transportIds + if (host.isTvDevice()) emptyList() else listOf(R.id.player_orientation)
        styledIds.forEach { id ->
            video.findViewById<View>(id).apply {
                fun highlighted() = host.rounded(accent, 24).apply { setStroke(host.dp(2), Color.WHITE) }
                backgroundTintList = null
                background = StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_focused), highlighted())
                    addState(intArrayOf(android.R.attr.state_pressed), highlighted())
                    addState(intArrayOf(), host.rounded(Color.WHITE, 24))
                }
                stateListAnimator = null
                foreground = null
                if (Build.VERSION.SDK_INT >= 26) setDefaultFocusHighlightEnabled(false)
                setPadding(0, 0, 0, 0)
                when (this) {
                    is ImageButton -> {
                        scaleType = android.widget.ImageView.ScaleType.CENTER
                        imageTintList = accentButtonColors(Color.BLACK)
                    }
                    is Button -> {
                        isAllCaps = false
                        textSize = 16f
                        gravity = Gravity.CENTER
                        setTextColor(accentButtonColors(Color.BLACK))
                    }
                }
            }
        }
        fun action(id: Int, run: (Player) -> Unit) {
            video.findViewById<View>(id).setOnClickListener {
                video.player?.let(run)
                video.showController()
                host.keepPhoneOverlayVisible()
            }
        }
        action(R.id.player_play_pause, ::toggle)
        action(R.id.player_rewind_15) { seek(it, -15_000) }
        action(R.id.player_forward_15) { seek(it, 15_000) }
        video.findViewById<View>(R.id.player_speed).setOnClickListener { open("Playback speed") }
        video.findViewById<View>(R.id.player_audio).setOnClickListener { open("Audio track") }
        video.findViewById<View>(R.id.player_subtitles).setOnClickListener { open("Subtitles") }
        update()
    }

    private fun updateOrientationButton(button: ImageButton) {
        val landscape = host.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        button.setImageResource(if (landscape) R.drawable.player_portrait else R.drawable.player_landscape)
        button.contentDescription = if (landscape) "Enter portrait" else "Enter landscape"
    }

    fun updateOrientation() {
        if (host.isTvDevice()) return
        video.findViewById<ImageButton>(R.id.player_orientation)?.let(::updateOrientationButton)
        compact?.refresh()
    }

    /** Extend the timeout without showing or rebuilding an already visible controller. */
    fun keepVisibleForNavigation() {
        if (!video.isControllerFullyVisible) {
            video.showController()
        } else {
            video.findViewById<PlayerControlView>(androidx.media3.ui.R.id.exo_controller)
                ?.setShowTimeoutMs(video.controllerShowTimeoutMs)
        }
    }

    fun update() {
        val player = video.player
        val pause = player?.let { it.playWhenReady && it.playbackState != Player.STATE_ENDED } == true
        if (showPause != pause) {
            showPause = pause
            video.findViewById<ImageButton>(R.id.player_play_pause).apply {
                setImageResource(if (pause) R.drawable.player_pause else R.drawable.player_play)
                contentDescription = if (pause) "Pause" else "Play"
            }
        }
        fun enabled(id: Int, enabled: Boolean) {
            video.findViewById<View>(id).apply {
                isEnabled = enabled
                alpha = if (enabled) 1f else .4f
            }
        }
        val seek = player?.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) == true
        enabled(R.id.player_rewind_15, seek)
        enabled(R.id.player_forward_15, seek)
        enabled(R.id.player_play_pause, player?.isCommandAvailable(Player.COMMAND_PLAY_PAUSE) == true)
        enabled(R.id.player_speed, player?.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH) == true)
        fun trackButton(id: Int, type: Int) {
            val count = player?.currentTracks?.groups?.filter { it.type == type }?.sumOf { group ->
                (0 until group.length).count { group.isTrackSupported(it) }
            } ?: 0
            val button = video.findViewById<View>(id)
            val available = count > if (type == C.TRACK_TYPE_TEXT) 0 else 1
            if (!available && button.hasFocus()) video.findViewById<View>(R.id.player_speed).requestFocus()
            button.visibility = if (available) View.VISIBLE else View.GONE
        }
        trackButton(R.id.player_audio, C.TRACK_TYPE_AUDIO)
        trackButton(R.id.player_subtitles, C.TRACK_TYPE_TEXT)
        compact?.refresh()
    }

    /** Transport controls for the small portrait video above Browse. */
    fun menuOverlay(): View = MenuOverlay().also { compact = it; it.refresh() }

    private inner class MenuOverlay : FrameLayout(host) {
        private val row = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
        private val buttons = mutableMapOf<Int, View>()
        private val timeout = Runnable { hide() }
        private var hiding = false

        init {
            isClickable = true
            visibility = View.GONE
            fun shade(top: Boolean) = View(host).apply {
                background = GradientDrawable(if (top) GradientDrawable.Orientation.TOP_BOTTOM else GradientDrawable.Orientation.BOTTOM_TOP,
                    intArrayOf(0xef0c1015.toInt(), 0x000c1015))
            }
            addView(shade(true), LayoutParams(-1, host.dp(52), Gravity.TOP))
            addView(shade(false), LayoutParams(-1, host.dp(70), Gravity.BOTTOM))
            addView(row, LayoutParams(-1, host.dp(48), Gravity.BOTTOM).apply {
                leftMargin = host.dp(12); rightMargin = host.dp(12); bottomMargin = host.dp(4)
            })
            fun add(id: Int, label: String, icon: Int = 0, run: () -> Unit) {
                val button = if (icon != 0) ImageButton(host).apply {
                    setImageResource(icon)
                    imageTintList = accentButtonColors(Color.BLACK)
                    scaleType = android.widget.ImageView.ScaleType.CENTER
                } else Button(host).apply {
                    text = label
                    isAllCaps = false
                    textSize = 14f
                    setTextColor(accentButtonColors(Color.BLACK))
                }
                button.apply {
                    contentDescription = label
                    background = host.surface(Color.WHITE, radius = 20)
                    stateListAnimator = null
                    setPadding(0, 0, 0, 0)
                    setOnClickListener {
                        run()
                        refresh()
                        if (dialog?.isShowing == true) holdVisible() else keepVisible()
                    }
                }
                buttons[id] = button
                row.addView(button, LinearLayout.LayoutParams(host.dp(40), host.dp(40)).apply { marginEnd = host.dp(4) })
            }
            add(R.id.player_play_pause, "Pause", R.drawable.player_pause) { video.player?.let(::toggle) }
            add(R.id.player_rewind_15, "−15") { video.player?.let { seek(it, -15_000) } }
            add(R.id.player_forward_15, "+15") { video.player?.let { seek(it, 15_000) } }
            row.addView(View(host), LinearLayout.LayoutParams(0, 1, 1f))
            add(R.id.player_speed, "Playback speed", R.drawable.player_speed) { open("Playback speed") }
            add(R.id.player_audio, "Audio track", R.drawable.player_audio) { open("Audio track") }
            add(R.id.player_subtitles, "Subtitles", R.drawable.player_subtitles) { open("Subtitles") }
            if (!host.isTvDevice()) {
                add(R.id.player_orientation, "Enter landscape", R.drawable.player_landscape) { host.togglePlayerOrientation() }
                updateOrientationButton(buttons.getValue(R.id.player_orientation) as ImageButton)
            }
            setOnClickListener { hide() }
        }

        fun keepVisible() {
            animate().cancel()
            row.animate().cancel()
            if (visibility != View.VISIBLE) {
                alpha = 0f
                row.translationY = host.dp(32).toFloat()
                visibility = View.VISIBLE
            }
            hiding = false
            animate().alpha(1f).setDuration(220)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            row.animate().translationY(0f).setDuration(220)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            removeCallbacks(timeout)
            postDelayed(timeout, 5000)
        }

        fun holdVisible() {
            keepVisible()
            removeCallbacks(timeout)
        }

        private fun hide(immediately: Boolean = false) {
            removeCallbacks(timeout)
            if (visibility != View.VISIBLE || hiding && !immediately) return
            animate().cancel()
            row.animate().cancel()
            hiding = true
            fun finish() {
                visibility = View.GONE
                alpha = 1f
                row.translationY = 0f
                hiding = false
            }
            if (immediately) finish() else {
                row.animate().translationY(host.dp(32).toFloat()).setDuration(180)
                    .setInterpolator(android.view.animation.AccelerateInterpolator()).start()
                animate().alpha(0f).setDuration(180)
                    .setInterpolator(android.view.animation.AccelerateInterpolator())
                    .withEndAction { if (hiding) finish() }.start()
            }
        }

        fun safeInsets(left: Int, right: Int, bottom: Int) {
            (row.layoutParams as LayoutParams).apply {
                leftMargin = host.dp(12) + left
                rightMargin = host.dp(12) + right
                bottomMargin = host.dp(4) + bottom
                row.layoutParams = this
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            compact = this
            refresh()
        }

        fun refresh() {
            (buttons[R.id.player_orientation] as? ImageButton)?.let(::updateOrientationButton)
            val player = video.player
            val pause = player?.let { it.playWhenReady && it.playbackState != Player.STATE_ENDED } == true
            (buttons[R.id.player_play_pause] as? ImageButton)?.apply {
                setImageResource(if (pause) R.drawable.player_pause else R.drawable.player_play)
                contentDescription = if (pause) "Pause" else "Play"
            }
            for (id in listOf(R.id.player_play_pause, R.id.player_rewind_15, R.id.player_forward_15, R.id.player_speed,
                R.id.player_audio, R.id.player_subtitles)) {
                val source = video.findViewById<View>(id)
                buttons[id]?.apply {
                    visibility = if (id == R.id.player_audio || id == R.id.player_subtitles) source.visibility else View.VISIBLE
                    isEnabled = source.isEnabled
                    alpha = source.alpha
                }
            }
        }

        override fun onDetachedFromWindow() {
            hide(immediately = true)
            if (compact === this) compact = null
            super.onDetachedFromWindow()
        }
    }

    fun showMenuOverlay(overlay: View) {
        (overlay as? MenuOverlay)?.keepVisible()
    }

    fun insetMenuOverlay(overlay: View, left: Int, right: Int, bottom: Int) {
        (overlay as? MenuOverlay)?.safeInsets(left, right, bottom)
    }

    private fun open(page: String) {
        val player = video.player ?: return
        if (dialog?.isShowing == true) return
        if (!host.isBrowseShowing()) {
            video.showController()
            video.controllerShowTimeoutMs = 0
            host.holdPhoneOverlay(true)
        } else compact?.holdVisible()
        val sheet = SettingsDialog(player, page)
        dialog = sheet
        sheet.setOnDismissListener {
            dialog = null
            host.holdPhoneOverlay(false)
            host.updateControllerPolicy()
            if (host.isBrowseShowing()) compact?.keepVisible()
            if (!host.isBrowseShowing() && video.isShown && video.useController) {
                video.showController()
                val id = when (page) {
                    "Audio track" -> R.id.player_audio
                    "Subtitles" -> R.id.player_subtitles
                    else -> R.id.player_speed
                }
                video.findViewById<View>(id).takeIf { it.isShown }?.requestFocus()
            }
        }
        sheet.show()
        if (!host.isTvDevice()) sheet.window?.setPlayerSystemBarsVisible(host.showPhoneSystemBars())
        sheet.window?.setBackgroundDrawableResource(android.R.color.transparent)
        sheet.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        sheet.window?.setLayout(minOf(host.dp(420), host.resources.displayMetrics.widthPixels - host.dp(32)), -2)
    }

    private inner class SettingsDialog(private val player: Player, private val page: String) : Dialog(host) {
        override fun onCreate(state: android.os.Bundle?) {
            super.onCreate(state)
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            val content = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                background = host.rounded(0xff151a21.toInt(), 22)
                setPadding(host.dp(22), host.dp(16), host.dp(22), host.dp(20))
            }
            val header = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
            val back = ImageButton(host).apply {
                contentDescription = "Back"
                setImageResource(R.drawable.player_back)
                imageTintList = accentButtonColors(Color.BLACK)
                setPadding(0, 0, 0, 0)
                stateListAnimator = null
                background = StateListDrawable().apply {
                    fun focused() = host.rounded(accent, 24).apply { setStroke(host.dp(2), Color.WHITE) }
                    addState(intArrayOf(android.R.attr.state_focused), focused())
                    addState(intArrayOf(android.R.attr.state_pressed), focused())
                    addState(intArrayOf(), host.rounded(Color.WHITE, 24))
                }
                setOnClickListener { dismiss() }
            }
            header.addView(back, host.dp(48), host.dp(48))
            header.addView(TextView(host).apply {
                text = page
                textSize = 22f
                setTextColor(Color.WHITE)
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = host.dp(12) })
            content.addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = host.dp(12) })
            val list = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
            val scroll = ScrollView(host).apply { addView(list) }
            content.addView(scroll, LinearLayout.LayoutParams(-1, -2))
            fun option(label: String, selected: Boolean = false, action: () -> Unit) {
                val button = Button(host).apply {
                    text = (if (selected) "✓  " else "") + label
                    isAllCaps = false
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    textSize = 16f
                    setPadding(host.dp(16), 0, host.dp(12), 0)
                    fun focused() = host.rounded(accent, 14).apply { setStroke(host.dp(2), Color.WHITE) }
                    backgroundTintList = null
                    background = StateListDrawable().apply {
                        addState(intArrayOf(android.R.attr.state_focused), focused())
                        addState(intArrayOf(android.R.attr.state_pressed), focused())
                        addState(intArrayOf(), host.rounded(0xff252c35.toInt(), 14))
                    }
                    stateListAnimator = null
                    setTextColor(accentButtonColors(Color.WHITE))
                    setOnClickListener { action(); dismiss() }
                }
                list.addView(button, LinearLayout.LayoutParams(-1, host.dp(50)).apply { bottomMargin = host.dp(6) })
                if (selected) button.post { button.requestFocus() }
            }
            when (page) {
                "Playback speed" -> speeds.forEach { speed ->
                    option(if (speed == 1f) "Normal" else speed.toString() + "×", player.playbackParameters.speed == speed) {
                        if (player.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH)) player.setPlaybackSpeed(speed)
                    }
                }
                else -> {
                    val type = if (page == "Audio track") C.TRACK_TYPE_AUDIO else C.TRACK_TYPE_TEXT
                    val tracks = player.currentTracks.groups.filter { it.type == type }
                    if (type == C.TRACK_TYPE_TEXT) {
                        option("Off", tracks.none { it.isSelected }) {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(type).setTrackTypeDisabled(type, true).build()
                        }
                    } else {
                        option("Automatic") {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(type).setTrackTypeDisabled(type, false).build()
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
                            val label = format.label?.takeIf(String::isNotBlank) ?: language ?: "Track ${count + 1}"
                            count++
                            option(label, group.isTrackSelected(index)) {
                                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .clearOverridesOfType(type).setTrackTypeDisabled(type, false)
                                    .addOverride(TrackSelectionOverride(group.mediaTrackGroup, index)).build()
                            }
                        }
                    }
                }
            }
            val height = minOf(host.dp(56 * list.childCount + 8), (host.resources.displayMetrics.heightPixels * .58).toInt())
            scroll.layoutParams = LinearLayout.LayoutParams(-1, height)
            setContentView(content)
        }
    }
}
