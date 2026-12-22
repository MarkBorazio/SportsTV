package com.example.sportstv

import androidx.appcompat.app.AppCompatActivity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.net.URI
import java.util.concurrent.Executors

@androidx.media3.common.util.UnstableApi
class MainActivity : AppCompatActivity() {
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
    private var player: Player? = null
    private var listener: Player.Listener? = null
    private var started = false
    private val cast = CastSender(this) {
        if (started) {
            remember()
            start()
        }
    }
    private var source = channels.first().url
    private var fixture: Channel? = null
    private var position = 0L
    private var autoplay = true
    private var failed = false
    private var refreshed = false
    private val menuMemory = SportsMenu.Memory()
    private var menu: SportsMenu? = null

    private fun action(label: String, run: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 16f
        setTextColor(Color.BLACK)
        background = surface(lime, Color.WHITE, 24)
        stateListAnimator = null
        setOnClickListener { run() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        source = state?.getString("url") ?: getPreferences(0).getString("url", channels.first().url)!!
        val prefs = getPreferences(0)
        fixture = (state?.getString("fixture") ?: prefs.getString("fixture", null))?.let {
            Channel(state?.getString("fixtureTitle") ?: prefs.getString("fixtureTitle", null) ?: "Match feeds", it)
        } ?: if (source.startsWith(Football.matches) && '#' in source) {
            Channel("Match feeds", source.substringBefore('#'))
        } else null
        position = state?.getLong("position") ?: 0
        autoplay = state?.getBoolean("play") ?: true
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        video = PlayerView(this).apply {
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            setShowNextButton(false)
            setShowPreviousButton(false)
            findViewById<androidx.media3.ui.DefaultTimeBar>(androidx.media3.ui.R.id.exo_progress)?.apply {
                setPlayedColor(lime)
                setScrubberColor(lime)
            }
            findViewById<ImageButton>(androidx.media3.ui.R.id.exo_play_pause)?.apply {
                background = surface(0xcc13171c.toInt(), lime, 48)
                setOnFocusChangeListener { _, focused ->
                    setColorFilter(if (focused) Color.BLACK else Color.WHITE)
                }
            }
        }
        root.addView(video)
        bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackground(GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xef0c1015.toInt(), Color.TRANSPARENT)))
            setPadding(dp(24), dp(20), dp(24), dp(30))
        }
        title = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 21f
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        title.setPadding(0, 0, dp(8), 0)
        bar.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        val channelButton = action("Browse") { showChannels() }
        channelButton.setOnFocusChangeListener { _, focused ->
            video.controllerShowTimeoutMs = if (focused) 0 else 5000
        }
        bar.addView(channelButton, dp(102), dp(48))
        cast.button()?.let { bar.addView(it, dp(48), dp(48)) }
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        spinner = ProgressBar(this).apply { indeterminateTintList = android.content.res.ColorStateList.valueOf(lime) }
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
            showMenu(1, fixture)
        }
        panel.addView(alternatives, LinearLayout.LayoutParams(dp(160), dp(48)).apply {
            topMargin = dp(12)
        })
        root.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        video.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener {
            bar.visibility = when {
                menu?.isShowing == true -> View.GONE
                player == null || failed -> View.VISIBLE
                else -> it
            }
        })
        setContentView(root)
    }

    private fun resizeVideo(panelWidth: Int) {
        val params = video.layoutParams as FrameLayout.LayoutParams
        if (params.marginEnd != panelWidth) {
            params.marginEnd = panelWidth
            video.layoutParams = params
        }
    }

    private fun showChannels() = showMenu(0)

    private fun showMenu(index: Int, page: Channel? = null) {
        if (menu?.isShowing == true) return
        menu = SportsMenu(this, guideWorker, source, menuMemory) { url, name, match ->
            select(url, name, match)
        }.also {
            it.onPanelWidthChanged = ::resizeVideo
            it.setOnDismissListener {
                resizeVideo(0)
                menu = null
                if (failed || player == null) {
                    bar.visibility = View.VISIBLE
                    if (failed) retry.requestFocus()
                } else {
                    video.useController = true
                    video.requestFocus()
                    if (!video.isControllerFullyVisible) video.showController()
                    bar.visibility = View.VISIBLE
                }
            }
            video.useController = false
            bar.visibility = View.GONE
            it.display(index, page)
        }
    }

    private fun select(url: String, name: String?, match: Channel?) {
        fixture = match
        val temporaryFeed = match?.url?.let(Website::forUrl) == Website.FOOTY && channelFor(url) == null
        val savedUrl = url.takeUnless { temporaryFeed || Sources.isStreamerPlaylist(it) }
        getPreferences(0).edit().putString("url", savedUrl)
            .putString("name", name.takeIf { savedUrl != null })
            .putString("fixture", match?.url.takeIf { savedUrl != null })
            .putString("fixtureTitle", match?.name.takeIf { savedUrl != null }).apply()
        if (source == url && !failed) return
        source = url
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
        val name = channelFor(url)?.name ?: fixture?.name?.takeIf { FootyPlayer.supports(url) }
            ?: getPreferences(0).getString("name", null) ?: URI(url).host
        title.text = if (name.endsWith(" · CricGo")) name.substringBefore(" · ") + " · CricGo" else name
        bar.visibility = if (menu?.isShowing == true) View.GONE else View.VISIBLE
        status.setText(R.string.connecting)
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
        val engine = cast.connected ?: Playback.local(this, stream)
        status.text = if (engine is ExoPlayer) "" else "Casting"
        player = engine
        video.useController = menu?.isShowing != true
        video.visibility = View.VISIBLE
        video.player = engine
        video.requestFocus()
        if (engine is ExoPlayer) {
            engine.setAudioAttributes(AudioAttributes.DEFAULT, true)
            engine.setHandleAudioBecomingNoisy(true)
        }
        val callbacks = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                Availability.record(source, true)
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                video.keepScreenOn = isPlaying
            }
            override fun onPlayerError(error: PlaybackException) {
                if (!refreshed && stream.headers.isNotEmpty() &&
                    error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
                    video.post { if (player === engine) start(refresh = true) }
                    return
                }
                val response = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
                if (engine is ExoPlayer && response != null) Availability.record(source, false)
                fail(when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> when (response?.responseCode) {
                        403 -> "The server denied playback (403). Try another feed."
                        404 -> "The server couldn’t find this stream (404)."
                        else -> "This feed is unavailable right now."
                    }
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "Check your internet connection."
                    else -> "Couldn’t play this stream."
                })
            }
        }
        listener = callbacks
        engine.addListener(callbacks)
        engine.setMediaItem(Playback.item(stream, title.text.toString()))
        if (position > 0) engine.seekTo(position)
        engine.playWhenReady = autoplay
        engine.prepare()
    }

    private fun fail(message: String) {
        failed = true
        video.useController = false
        video.visibility = View.INVISIBLE
        bar.visibility = if (menu?.isShowing == true) View.GONE else View.VISIBLE
        status.text = message
        retry.visibility = View.VISIBLE
        if (fixture != null) {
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
        listener?.let { player?.removeListener(it) }
        listener = null
        (player as? ExoPlayer)?.release()
        player = null
        video.keepScreenOn = false
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // PlayerView resizes with its parent. Keep the same player and live window.
        menu?.resize(newConfig)
    }

    override fun onStart() {
        super.onStart()
        started = true
        if (player == null || player !== cast.connected) start()
    }

    override fun onSaveInstanceState(out: Bundle) {
        remember()
        out.putString("url", source.takeUnless(Sources::isStreamerPlaylist))
        out.putString("fixture", fixture?.url)
        out.putString("fixtureTitle", fixture?.name)
        out.putLong("position", position)
        out.putBoolean("play", autoplay)
        super.onSaveInstanceState(out)
    }

    override fun onStop() {
        started = false
        remember()
        if (player == null || player !== cast.connected) release()
        super.onStop()
    }

    override fun onDestroy() {
        menu?.setOnDismissListener(null)
        menu?.dismiss()
        release()
        cast.release()
        guideWorker.shutdownNow()
        worker.shutdownNow()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_MENU || event.keyCode == KeyEvent.KEYCODE_INFO) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                if (event.keyCode == KeyEvent.KEYCODE_INFO) showMenu(1) else showChannels()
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
