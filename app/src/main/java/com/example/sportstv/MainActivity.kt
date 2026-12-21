package com.example.sportstv

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.text.InputType
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import java.net.URI
import java.util.concurrent.Executors

@androidx.media3.common.util.UnstableApi
class MainActivity : Activity() {
    private lateinit var video: PlayerView
    private lateinit var bar: LinearLayout
    private lateinit var title: TextView
    private lateinit var status: TextView
    private lateinit var retry: Button
    private lateinit var alternatives: Button
    private lateinit var spinner: ProgressBar
    private val worker = Executors.newSingleThreadExecutor()
    private val guideWorker = Executors.newFixedThreadPool(2)
    private var generation = 0
    private var player: ExoPlayer? = null
    private var source = channels.first().url
    private var position = 0L
    private var autoplay = true
    private var failed = false
    private var refreshed = false
    private val mint = Color.rgb(99, 244, 193)
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun action(label: String, run: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.BLACK)
        fun pill(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setColor(color)
        }
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), pill(Color.WHITE))
            addState(intArrayOf(android.R.attr.state_pressed), pill(Color.WHITE))
            addState(intArrayOf(), pill(mint))
        }
        setOnClickListener { run() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        source = state?.getString("url") ?: getPreferences(0).getString("url", channels.first().url)!!
        position = state?.getLong("position") ?: 0
        autoplay = state?.getBoolean("play") ?: true
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        video = PlayerView(this).apply {
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
        }
        root.addView(video)
        bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackground(GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xee081522.toInt(), Color.TRANSPARENT)))
            setPadding(dp(24), dp(20), dp(24), dp(30))
        }
        title = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 21f
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        bar.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        val channelButton = action("Channels") { showChannels() }
        channelButton.setOnFocusChangeListener { _, focused ->
            video.controllerShowTimeoutMs = if (focused) 0 else 5000
        }
        bar.addView(channelButton, dp(120), dp(48))
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        spinner = ProgressBar(this)
        panel.addView(spinner)
        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 17f
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(12), dp(24), dp(18))
        }
        panel.addView(status)
        retry = action("Retry") { start() }
        panel.addView(retry, dp(128), dp(48))
        alternatives = action("Match feeds") {
            loadGuide(true, Channel("Match feeds", source.substringBefore('#')))
        }
        panel.addView(alternatives, LinearLayout.LayoutParams(dp(160), dp(48)).apply {
            topMargin = dp(12)
        })
        root.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        video.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener {
            bar.visibility = if (player == null || failed) View.VISIBLE else it
        })
        setContentView(root)
    }

    private fun showChannels() {
        val active = channels.indexOfFirst { it.url == source }
        val menu = AlertDialog.Builder(this)
            .setTitle("${getString(R.string.app_name)}  ·  Channels")
            .setSingleChoiceItems(channels.map { it.name }.toTypedArray(), active) { dialog, index ->
                dialog.dismiss()
                val url = channels[index].url
                if (url != source || failed) select(url)
            }
            .setNeutralButton("Enter URL") { _, _ -> showUrlEntry() }
            .setNegativeButton("Match guide") { _, _ -> openGuide() }
            .show()
        menu.listView.requestFocus()
        menu.listView.setSelection(active.coerceAtLeast(0))
    }

    private fun openGuide() {
        AlertDialog.Builder(this)
            .setTitle("Match guide")
            .setItems(arrayOf("Cricket", "Football")) { _, index -> loadGuide(index == 1) }
            .setNegativeButton("Back") { _, _ -> showChannels() }.show()
    }

    private fun loadGuide(football: Boolean, page: Channel? = null) {
        val heading = page?.name?.substringBefore('\n') ?: if (football) "Football · local time" else "Cricket · UTC"
        val loading = AlertDialog.Builder(this)
            .setTitle(heading).setMessage("Loading CricHD listings…")
            .setNegativeButton("Cancel", null).show()
        guideWorker.execute {
            val result = runCatching {
                val html = Sources.readPage(page?.url ?: if (football) Football.schedule else Guide.home)
                when {
                    football && page == null -> Football.listings(html)
                    football -> Football.feeds(page!!.url, html).map { it.first }
                    page == null -> Guide.listings(html)
                    else -> Guide.streams(html)
                }
            }
            runOnUiThread {
                if (!loading.isShowing || isFinishing || isDestroyed) return@runOnUiThread
                loading.dismiss()
                val entries = result.getOrNull().orEmpty()
                val dialog = AlertDialog.Builder(this).setTitle(heading)
                    .setNegativeButton("Back") { _, _ ->
                        if (page == null) openGuide() else loadGuide(football)
                    }
                if (football && page != null) {
                    dialog.setNeutralButton("Match page") { _, _ ->
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(page.url))
                        try {
                            startActivity(intent)
                        } catch (_: android.content.ActivityNotFoundException) {
                            Toast.makeText(this, "No browser installed", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                if (entries.isEmpty()) {
                    dialog.setMessage(when {
                        result.isFailure -> "Couldn’t reach CricHD."
                        page == null -> "No listings found."
                        else -> "No supported links yet. Check again closer to the start."
                    }).setPositiveButton("Retry") { _, _ -> loadGuide(football, page) }
                } else {
                    dialog.setItems(entries.map { it.name }.toTypedArray()) { _, index ->
                        val entry = entries[index]
                        if (page == null) loadGuide(football, entry) else select(entry.url, entry.name)
                    }
                }
                dialog.show()
            }
        }
    }

    private fun showUrlEntry() {
        val input = EditText(this).apply {
            hint = "https://…"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine()
            if (channelFor(source) == null && !source.startsWith(Football.matches)) setText(source)
            selectAll()
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Enter stream URL")
            .setMessage("Enter an HTTPS link to HLS, DASH or a media file.")
            .setView(FrameLayout(this).apply { setPadding(dp(24), dp(8), dp(24), dp(8)); addView(input) })
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Play", null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val url = input.text.toString().trim()
            if (validSource(url)) {
                dialog.dismiss()
                select(url)
            } else input.error = "Enter a valid HTTPS URL"
        }
    }

    private fun select(url: String, name: String? = null) {
        source = url
        getPreferences(0).edit().putString("url", url).putString("name", name).apply()
        position = 0
        autoplay = true
        start()
    }

    private fun start(refresh: Boolean = false) {
        refreshed = refresh
        release()
        val request = generation
        val url = source
        failed = false
        title.text = channelFor(url)?.name ?: getPreferences(0).getString("name", null) ?: URI(url).host
        bar.visibility = View.VISIBLE
        status.text = "Connecting…"
        spinner.visibility = View.VISIBLE
        retry.visibility = View.GONE
        alternatives.visibility = View.GONE
        worker.execute {
            val result = runCatching { Sources.resolve(url) }
            runOnUiThread {
                if (generation != request) return@runOnUiThread
                spinner.visibility = View.GONE
                result.fold(::play) { fail("Couldn’t load the stream link. Check the network or choose another stream.") }
            }
        }
    }

    private fun play(stream: Stream) {
        status.text = ""
        val http = DefaultHttpDataSource.Factory().setDefaultRequestProperties(stream.headers)
        val factory = DefaultMediaSourceFactory(this).setDataSourceFactory(http)
        val engine = ExoPlayer.Builder(this).setMediaSourceFactory(factory).build()
        player = engine
        video.useController = true
        video.visibility = View.VISIBLE
        video.player = engine
        video.requestFocus()
        engine.setAudioAttributes(AudioAttributes.DEFAULT, true)
        engine.setHandleAudioBecomingNoisy(true)
        engine.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                video.keepScreenOn = isPlaying
            }
            override fun onPlayerError(error: PlaybackException) {
                if (!refreshed && stream.headers.isNotEmpty() &&
                    error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
                    video.post { if (player === engine) start(refresh = true) }
                    return
                }
                fail("Playback failed · " + error.errorCodeName.removePrefix("ERROR_CODE_")
                    .replace('_', ' ').lowercase())
            }
        })
        engine.setMediaItem(MediaItem.fromUri(stream.url))
        if (position > 0) engine.seekTo(position)
        engine.playWhenReady = autoplay
        engine.prepare()
    }

    private fun fail(message: String) {
        failed = true
        video.useController = false
        video.visibility = View.INVISIBLE
        bar.visibility = View.VISIBLE
        status.text = message
        retry.visibility = View.VISIBLE
        if (source.startsWith(Football.matches) && '#' in source) {
            alternatives.visibility = View.VISIBLE
        }
        retry.requestFocus()
    }

    private fun remember() {
        player?.let {
            position = if (it.isCurrentMediaItemLive) 0 else it.currentPosition
            autoplay = it.playWhenReady
        }
    }

    private fun release() {
        generation++
        video.player = null
        player?.release()
        player = null
        video.keepScreenOn = false
    }

    override fun onStart() {
        super.onStart()
        start()
    }

    override fun onSaveInstanceState(out: Bundle) {
        remember()
        out.putString("url", source)
        out.putLong("position", position)
        out.putBoolean("play", autoplay)
        super.onSaveInstanceState(out)
    }

    override fun onStop() {
        remember()
        release()
        super.onStop()
    }

    override fun onDestroy() {
        guideWorker.shutdownNow()
        worker.shutdownNow()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_MENU || event.keyCode == KeyEvent.KEYCODE_INFO) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                if (event.keyCode == KeyEvent.KEYCODE_INFO) openGuide() else showChannels()
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && !failed && player != null) {
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP && !bar.hasFocus() &&
                (video.findFocus()?.id == androidx.media3.ui.R.id.exo_play_pause ||
                    !video.isControllerFullyVisible)) {
                video.showController()
                bar.getChildAt(1).requestFocus()
                return true
            }
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && bar.hasFocus()) {
                video.showController()
                video.findViewById<View>(androidx.media3.ui.R.id.exo_play_pause).requestFocus()
                return true
            }
        }
        if (!failed && player != null && !bar.hasFocus() && !video.hasFocus() &&
            video.dispatchKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
}
