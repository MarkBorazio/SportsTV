package com.example.sportstv

import androidx.appcompat.app.AppCompatActivity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.StateListDrawable
import androidx.activity.OnBackPressedCallback
import androidx.core.graphics.Insets
import android.app.Dialog
import android.app.PictureInPictureParams
import android.app.PictureInPictureUiState
import android.graphics.Rect
import android.os.Build
import android.util.Rational
import androidx.annotation.RequiresApi
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.media3.common.*
import androidx.media3.cast.CastPlayer
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import java.net.URI
import java.util.concurrent.Executors

@androidx.media3.common.util.UnstableApi
class MainActivity : AppCompatActivity() {
    internal lateinit var video: PlayerView
        private set
    private lateinit var playerRoot: FrameLayout
    private var phoneInsets = Insets.NONE
    private var browseInsets: Insets? = null
    private var playerOverlayVisible = false
    private var menuWidth = 0
    private var portraitMenu = false
    private var browseProgress = 0f
    private var navigationBarBacking: View? = null
    private lateinit var bar: LinearLayout
    private lateinit var playbackPanel: LinearLayout
    private var pipUi = false
    private lateinit var title: TextView
    private lateinit var status: TextView
    private lateinit var errorDetail: TextView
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
    internal var failed = false
        private set
    private var refreshed = false
    private val menuMemory = SportsMenu.Memory()
    private var menu: SportsMenu? = null
    private lateinit var releaseUpdater: ReleaseUpdater
    internal val updates get() = releaseUpdater
    private val saveApk = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri -> if (::releaseUpdater.isInitialized) releaseUpdater.saveTo(uri) }

    internal fun chooseApkDestination(name: String) = saveApk.launch(name)
    private var settingsNavigation: SettingsNavigation? = null
    private var restoreBrowseAfterPip = false
    private val isTv by lazy { packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK) }
    private val playerControls by lazy { PlayerControls(this, video) }
    private val playerOrientation by lazy { PlayerOrientationController(this) }
    private var playerOverlay: PlayerOverlay? = null

    internal fun holdPlayerOverlay(held: Boolean) = playerOverlay?.setHeld(held)
    internal fun keepPlayerOverlayVisible() = playerOverlay?.keepVisible()

    private fun focusButton(label: String, primary: Boolean = false, run: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 16f
        stateListAnimator = null
        setOnClickListener { run() }
        // Touch has no D-pad focus. Indicate the default action without consuming the first tap.
        if (primary) {
            val mode = ViewTreeObserver.OnTouchModeChangeListener { isActivated = it }
            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    v.isActivated = v.isInTouchMode
                    v.viewTreeObserver.addOnTouchModeChangeListener(mode)
                }
                override fun onViewDetachedFromWindow(v: View) {
                    v.viewTreeObserver.removeOnTouchModeChangeListener(mode)
                }
            })
        }
        styleFocusButton(this)
    }

    private fun styleFocusButton(button: Button) {
        fun highlighted() = rounded(accent, 24).apply { setStroke(dp(2), Color.WHITE) }
        button.setTextColor(accentButtonColors(Color.BLACK))
        button.background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), highlighted())
            addState(intArrayOf(android.R.attr.state_activated), highlighted())
            addState(intArrayOf(android.R.attr.state_focused), highlighted())
            addState(intArrayOf(), rounded(Color.WHITE, 24))
        }
    }

    private fun confirmExit() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xff151a21.toInt(), 22)
            setPadding(dp(24), dp(24), dp(24), dp(24))
            addView(caption("Exit Sports TV?", 21, Color.WHITE, true))
        }
        val stay = focusButton("Cancel", primary = true) { dialog.dismiss() }
        card.addView(LinearLayout(this).apply {
            setPadding(0, dp(22), 0, 0)
            addView(stay, LinearLayout.LayoutParams(0, dp(48), 1f))
            addView(focusButton("Exit") { dialog.dismiss(); finish() },
                LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(12) })
        })
        dialog.setContentView(card)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        dialog.window?.setLayout(minOf(dp(380), resources.displayMetrics.widthPixels - dp(32)), -2)
        stay.requestFocus()
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        releaseUpdater = ReleaseUpdater(this)
        releaseUpdater.restoreExport(state?.getString("pendingUpdateExport"))
        val prefs = getPreferences(0)
        // Discard legacy addresses entered manually, retaining provider selections.
        val saved = prefs.getString("url", null)
        val provider = saved?.let(Provider::forUrl)
        if (saved != null && (provider == null || (provider == Provider.AFL && Afl.feeds(saved).isEmpty()))) {
            prefs.edit().remove("url").remove("name").remove("fixture").remove("fixtureTitle").apply()
        }
        source = state?.getString("url") ?: prefs.getString("url", null) ?: channels.first().url
        fixture = (state?.getString("fixture") ?: prefs.getString("fixture", null))?.let {
            Channel(state?.getString("fixtureTitle") ?: prefs.getString("fixtureTitle", null) ?: "Match feeds", it)
        }
        position = state?.getLong("position") ?: 0
        autoplay = state?.getBoolean("play") ?: true
        if (!isTv) window.enablePhoneEdgeToEdge()
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        playerRoot = root
        if (!isTv) root.observePhoneSafeArea { insets ->
            if (phoneInsets != insets) {
                phoneInsets = insets
                updateNavigationBarBacking()
                applyPlayerInsets()
                if (!pipUi) {
                    applyVideoLayout()
                    menu?.takeIf { it.isShowing }?.resize(resources.configuration)
                }
            }
        }
        root.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob ->
            if (l != ol || t != ot || r != or || b != ob) {
                root.post {
                    if (!pipUi) {
                        applyVideoLayout()
                        menu?.takeIf { it.isShowing }?.resize(resources.configuration)
                    }
                }
            }
        }
        video = layoutInflater.inflate(if (isTv) R.layout.player_view else R.layout.player_view_phone, root, false) as PlayerView
        video.apply {
            if (!isTv) resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            setShowNextButton(false)
            setShowPreviousButton(false)
            playerControls.install()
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
        val channelButton = ImageButton(this).apply {
            contentDescription = if (isTv) "Back to providers" else "Browse"
            setImageResource(if (isTv) R.drawable.player_back else R.drawable.menu_browse)
            imageTintList = accentButtonColors(Color.BLACK)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            fun highlighted() = rounded(accent, 24).apply { setStroke(dp(2), Color.WHITE) }
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), highlighted())
                addState(intArrayOf(android.R.attr.state_pressed), highlighted())
                addState(intArrayOf(), rounded(Color.WHITE, 24))
            }
            setOnClickListener { showChannels() }
        }
        bar.addView(channelButton, dp(48), dp(48))
        bar.addView(title, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(12) })
        cast.button()?.let { bar.addView(it, dp(48), dp(48)) }
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        if (!isTv) applyPlayerInsets()
        playbackPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val panel = playbackPanel
        spinner = ProgressBar(this).apply { indeterminateTintList = android.content.res.ColorStateList.valueOf(accent) }
        panel.addView(spinner)
        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 17f
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(12), dp(24), dp(18))
        }
        panel.addView(status)
        errorDetail = caption("", 13, Color.LTGRAY).apply {
            visibility = View.GONE
            gravity = Gravity.CENTER
            setPadding(dp(16), 0, dp(16), dp(14))
        }
        panel.addView(errorDetail)
        retry = focusButton("Retry", primary = true) { start(refresh = true) }
        panel.addView(retry, dp(128), dp(48))
        alternatives = focusButton("Match feeds") {
            showMenu(1, fixture)
        }
        panel.addView(alternatives, LinearLayout.LayoutParams(dp(160), dp(48)).apply {
            topMargin = dp(12)
        })
        root.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        playerOverlay = PlayerOverlay(video, bar, isTv) { player is CastPlayer }
        video.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener {
            playerOverlayVisible = it == View.VISIBLE
            updatePhoneSystemBars()
            bar.visibility = when {
                pipUi || menu?.isShowing == true -> View.GONE
                player == null || failed -> View.VISIBLE
                else -> it
            }
            playerOverlay?.onVisibilityChanged(it == View.VISIBLE)
        })
        if (!isTv) {
            navigationBarBacking = View(this).apply {
                setBackgroundColor(Color.BLACK)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }.also { root.addView(it, FrameLayout.LayoutParams(-1, 0, Gravity.BOTTOM)) }
        }
        setContentView(root)
        video.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updatePipParams() }
        if (Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode) setPipUi(true)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (player is CastPlayer && !isTv) {
                    moveTaskToBack(true)
                } else if (!failed && player != null && (video.isControllerFullyVisible || bar.isShown)) {
                    playerOverlay?.hide()
                    if (!isTv) video.requestFocus()
                } else if (isTv) {
                    showChannels()
                } else if (!enterMobilePip()) moveTaskToBack(true)
            }
        })
    }

    /** Total portrait space above Browse, including the top safe inset. */
    internal fun portraitVideoHeight(): Int {
        if (!::playerRoot.isInitialized) return 0
        val safe = browseInsets ?: phoneInsets
        val width = (playerRoot.width - safe.left - safe.right).coerceAtLeast(0)
        val height = (playerRoot.height - safe.top - safe.bottom).coerceAtLeast(0)
        return safe.top + minOf(width * 9 / 16, height * 42 / 100)
    }

    /** The video and gradients fill the window. Only interactive controls use insets. */
    private fun applyPlayerInsets() {
        if (isTv || !::bar.isInitialized || !::video.isInitialized || pipUi) return
        val safe = phoneInsets
        bar.setPadding(dp(24) + safe.left, dp(20) + safe.top, dp(24) + safe.right, dp(30))
        val side = resources.getDimensionPixelSize(R.dimen.player_transport_inset)
        video.findViewById<View>(androidx.media3.ui.R.id.exo_bottom_bar)?.setPadding(
            side + safe.left, dp(36), side + safe.right, dp(16) + safe.bottom)
    }

    private fun resizeVideo(panelWidth: Int, portrait: Boolean = false) {
        menuWidth = panelWidth
        portraitMenu = portrait
        if (!portrait && panelWidth == 0) browseProgress = 0f
        applyVideoLayout()
    }

    private fun setBrowseProgress(progress: Float) {
        if (isTv) return
        browseProgress = progress.coerceIn(0f, 1f)
        applyVideoLayout()
    }

    private fun applyVideoLayout() {
        if (!::video.isInitialized) return
        val insetVideo = !isTv && !pipUi && (portraitMenu || menuWidth > 0)
        val safe = if (insetVideo) browseInsets ?: phoneInsets else Insets.NONE
        val fraction = if (insetVideo) browseProgress else 0f
        fun scaled(value: Int) = (value * fraction).toInt()
        val targetHeight = (portraitVideoHeight() - safe.top).coerceAtLeast(0)
        val height = if (portraitMenu && !pipUi && fraction > 0f) {
            if (fraction >= 1f) targetHeight
            else (playerRoot.height + (targetHeight - playerRoot.height) * fraction).toInt()
        } else -1
        val left = scaled(safe.left)
        val top = scaled(safe.top)
        val right = scaled(menuWidth + safe.right)
        val bottom = if (portraitMenu) 0 else scaled(safe.bottom)
        val old = video.layoutParams as FrameLayout.LayoutParams
        if (old.width != -1 || old.height != height || old.leftMargin != left ||
            old.topMargin != top || old.rightMargin != right || old.bottomMargin != bottom) {
            video.layoutParams = FrameLayout.LayoutParams(-1, height, Gravity.TOP or Gravity.LEFT).apply {
                setMargins(left, top, right, bottom)
            }
        }
    }

    private fun showChannels() = showMenu(0)

    internal fun isBrowseShowing() = menu?.isShowing == true
    internal fun isTvDevice() = isTv

    internal fun updateBrowseInsets(insets: Insets?) {
        if (browseInsets == insets) return
        browseInsets = insets
        applyVideoLayout()
    }
    internal fun menuVideoOverlay(): View = playerControls.menuOverlay()
    internal fun showMenuVideoOverlay(overlay: View) {
        if (!failed && player != null) playerControls.showMenuOverlay(overlay)
    }
    internal fun insetMenuVideoOverlay(overlay: View, left: Int, right: Int, bottom: Int) =
        playerControls.insetMenuOverlay(overlay, left, right, bottom)

    private fun showMenu(index: Int, page: Channel? = null) {
        if (menu?.isShowing == true) return
        val previous = menu
        if (index == 0 && page == null && previous != null) {
            video.useController = false
            bar.visibility = View.GONE
            if (previous.reopenProviders(source, fixture?.url)) return
        }
        menu = SportsMenu(this, guideWorker, source, fixture?.url, menuMemory, ::confirmExit, ::showSettings) { url, name, match ->
            select(url, name, match)
        }.also {
            it.onPanelLayoutChanged = { width, portrait -> resizeVideo(width, portrait) }
            it.onPanelProgress = ::setBrowseProgress
            it.setOnDismissListener {
                updateBrowseInsets(null)
                resizeVideo(0)
                if (settingsNavigation != null || pipUi) {
                    video.useController = false
                    bar.visibility = View.GONE
                } else if (failed || player == null) {
                    bar.visibility = View.VISIBLE
                    if (failed) retry.requestFocus()
                } else {
                    video.useController = true
                    video.requestFocus()
                    if (!video.isControllerFullyVisible) video.showController()
                    bar.visibility = View.VISIBLE
                }
                updatePipParams()
            }
            video.useController = false
            bar.visibility = View.GONE
            it.display(index, page)
            updatePipParams()
        }
    }

    internal fun showSettings() {
        if (settingsNavigation != null) return
        lateinit var navigation: SettingsNavigation
        navigation = SettingsNavigation(this) {
            if (settingsNavigation === navigation && !isFinishing && !isDestroyed) {
                if (menu?.detachSettings(navigation.view) != true)
                    (navigation.view.parent as? ViewGroup)?.removeView(navigation.view)
                navigation.view.disposeComposition()
                settingsNavigation = null
                if (navigation.changed) {
                    refreshAppearance()
                    menu?.takeIf { it.isShowing }?.refreshAppearance()
                }
                updatePipParams()
                updatePhoneSystemBars()
            }
        }
        settingsNavigation = navigation
        if (menu?.isShowing == true) menu?.attachSettings(navigation.view)
        else {
            video.useController = false
            bar.visibility = View.GONE
            playerRoot.addView(navigation.view, FrameLayout.LayoutParams(-1, -1))
        }
        updatePipParams()
        updatePhoneSystemBars()
    }

    internal fun closeSettingsFromBrowse() {
        settingsNavigation?.close()
    }

    /** Restyle controls in place. Keep the PlayerView and its player attached. */
    private fun refreshAppearance() {
        val back = bar.getChildAt(0) as ImageButton
        back.imageTintList = accentButtonColors(Color.BLACK)
        back.background = surface(Color.WHITE, radius = 24)
        spinner.indeterminateTintList = android.content.res.ColorStateList.valueOf(accent)
        styleFocusButton(retry)
        styleFocusButton(alternatives)
        playerControls.install()
    }

    internal fun select(url: String, name: String?, match: Channel?) {
        fixture = match
        val temporaryFeed = match?.url?.let(Provider::forUrl) == Provider.FOOTY && channelFor(url) == null
        val savedUrl = url.takeUnless { temporaryFeed || Sources.isStreamerPlaylist(it) }
        getPreferences(0).edit().putString("url", savedUrl)
            .putString("name", name.takeIf { savedUrl != null })
            .putString("fixture", match?.url.takeIf { savedUrl != null })
            .putString("fixtureTitle", match?.name.takeIf { savedUrl != null }).apply()
        if (source == url && !failed) {
            title.text = playbackTitle(url)
            return
        }
        source = url
        position = 0
        autoplay = true
        start()
    }

    private fun playbackTitle(url: String): String {
        val name = fixture?.name?.takeIf { it.isNotBlank() && it != "Match feeds" }
            ?: channelFor(url)?.name ?: getPreferences(0).getString("name", null) ?: URI(url).host
        return if (name.endsWith(" · CricGo")) name.substringBefore(" · ") + " · CricGo" else name
    }

    internal val resolutionSteps = mutableListOf<Resolution.Step>()

    private fun start(refresh: Boolean = false) {
        if (!refresh) resolutionSteps.clear()
        refreshed = refresh
        release()
        val request = generation
        val url = source
        val parent = fixture?.url
        failed = false
        title.text = playbackTitle(url)
        bar.visibility = if (menu?.isShowing == true) View.GONE else View.VISIBLE
        errorDetail.visibility = View.GONE
        status.setText(R.string.connecting)
        spinner.visibility = View.VISIBLE
        retry.visibility = View.GONE
        alternatives.visibility = View.GONE
        worker.execute {
            val steps = mutableListOf<Resolution.Step>()
            val result = runCatching { Resolution.trace(steps) { Sources.resolve(url, refresh, parent) } }
            runOnUiThread {
                if (generation != request) return@runOnUiThread
                Resolution.appendAttempt(resolutionSteps, steps)
                spinner.visibility = View.GONE
                result.fold(::play) {
                    fail(if (it is ProviderVerification) "This provider requires browser verification. Try another source."
                        else if (it is LiveLeagues.Offline) "This broadcast is offline. Try another feed."
                        else if (it is LiveLeagues.Expired) "This listing has moved or ended. Open Match feeds to refresh."
                        else if (it.formatFailure()) UPDATE_HINT
                        else "Couldn’t load the stream link.",
                        it.failureDetail() ?: when {
                            it is LiveLeagues.Offline || it is LiveLeagues.Expired -> null
                            it.formatFailure() -> "Unrecognized stream response"
                            else -> "The provider didn’t return a playable stream"
                        })
                }
            }
        }
    }

    private fun play(stream: Stream) {
        val engine = cast.connected ?: Playback.local(this, stream)
        status.text = if (engine is ExoPlayer) "" else "Casting"
        player = engine
        video.useController = !pipUi && menu?.isShowing != true
        video.visibility = View.VISIBLE
        video.player = engine
        updateControllerPolicy()
        if (engine is CastPlayer && video.useController) video.showController()
        playerControls.update()
        video.requestFocus()
        if (engine is ExoPlayer) {
            engine.setAudioAttributes(AudioAttributes.DEFAULT, true)
            engine.setHandleAudioBecomingNoisy(true)
        }
        val callbacks = object : Player.Listener {
            private var playingRun = 0
            override fun onEvents(player: Player, events: Player.Events) {
                playerControls.update()
                updatePipParams()
            }
            override fun onRenderedFirstFrame() {
                Availability.record(source, true)
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                video.keepScreenOn = isPlaying
                val run = ++playingRun
                if (isPlaying && refreshed) {
                    video.postDelayed({
                        if (player === engine && engine.isPlaying && playingRun == run) refreshed = false
                    }, 30_000)
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW &&
                    engine is ExoPlayer && !refreshed) {
                    video.post {
                        if (player === engine) {
                            refreshed = true
                            engine.seekToDefaultPosition()
                            engine.prepare()
                            engine.playWhenReady = autoplay
                        }
                    }
                    return
                }
                val badManifest = error.errorCode in setOf(
                    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
                    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                )
                val response = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
                val retryHttp = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                    PlaybackRecovery.refreshableStatus(response?.responseCode)
                val retryNetwork = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                val retryAfter = response?.headerFields?.entries?.firstOrNull { it.key.equals("Retry-After", true) }
                    ?.value?.firstOrNull()
                val delay = PlaybackRecovery.retryDelay(retryAfter)
                if (!refreshed && delay != null && (retryHttp || retryNetwork || badManifest)) {
                    video.postDelayed({ if (player === engine) start(refresh = true) }, delay)
                    return
                }
                if (engine is ExoPlayer && response?.responseCode in setOf(404, 410)) Availability.record(source, false)
                fail(when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> when (response?.responseCode) {
                        401, 403 -> "The server denied playback. Try another feed."
                        404, 410 -> "The server couldn’t find this stream."
                        429, 503 -> "The server is busy. Try again shortly."
                        301, 302, 303, 307, 308 -> "The stream link moved. Try again or choose another feed."
                        else -> "This feed is unavailable right now."
                    }
                    PlaybackException.ERROR_CODE_DRM_CONTENT_ERROR,
                    PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED -> "Unsupported broadcast format. Try another feed."
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "Check your internet connection."
                    else -> "Couldn’t play this stream."
                }, response?.let { "HTTP ${it.responseCode}" } ?: error.failureDetail()
                    ?: error.errorCodeName.removePrefix("ERROR_CODE_").replace('_', ' ').lowercase())
            }
        }
        listener = callbacks
        engine.addListener(callbacks)
        engine.setMediaItem(Playback.item(stream, title.text.toString()))
        if (position > 0) engine.seekTo(position)
        engine.playWhenReady = autoplay
        engine.prepare()
    }

    private fun fail(message: String, detail: String?) {
        failed = true
        updatePipParams()
        video.useController = false
        video.visibility = View.INVISIBLE
        bar.visibility = if (menu?.isShowing == true) View.GONE else View.VISIBLE
        status.text = message
        errorDetail.text = detail
        errorDetail.visibility = if (detail == null) View.GONE else View.VISIBLE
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
        updateControllerPolicy()
        video.keepScreenOn = false
        updatePipParams()
    }

    /** Re-evaluate the timeout after playback or a transport dialog changes. */
    internal fun updateControllerPolicy() {
        playerOverlay?.refreshTimeout()
    }

    private fun pipEligible(): Boolean = Build.VERSION.SDK_INT >= 26 && !isTv &&
        packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
        player is ExoPlayer && player?.playWhenReady == true && !failed &&
        player?.playbackState in listOf(Player.STATE_BUFFERING, Player.STATE_READY)

    @RequiresApi(26)
    private fun pipParams(): PictureInPictureParams {
        val size = player?.videoSize
        val ratio = if (size != null && size.width > 0 && size.height > 0)
            (size.width * size.pixelWidthHeightRatio / size.height).toDouble().coerceIn(1 / 2.39, 2.39)
        else 16.0 / 9
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational((ratio * 1000).toInt(), 1000))
        val bounds = Rect()
        if (::video.isInitialized && video.getGlobalVisibleRect(bounds) && !bounds.isEmpty)
            builder.setSourceRectHint(bounds)
        if (Build.VERSION.SDK_INT >= 31) {
            builder.setAutoEnterEnabled(pipEligible()).setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun updatePipParams() {
        if (Build.VERSION.SDK_INT >= 26 && !isTv && ::video.isInitialized &&
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
            !isFinishing && !isDestroyed) {
            runCatching { setPictureInPictureParams(pipParams()) }
        }
    }

    private fun setPipUi(inPip: Boolean) {
        pipUi = inPip
        if (!::video.isInitialized || !::playbackPanel.isInitialized) return
        if (inPip) {
            settingsNavigation?.dismissDialog()
            settingsNavigation?.view?.visibility = View.GONE
            if (menu?.isShowing == true) {
                settingsNavigation?.view?.let { view ->
                    if (menu?.detachSettings(view, restoreFocus = false) == true)
                        playerRoot.addView(view, FrameLayout.LayoutParams(-1, -1))
                }
                restoreBrowseAfterPip = true
                menu?.setOnDismissListener(null)
                menu?.closeImmediately()
                menu = null
                updateBrowseInsets(null)
            }
            resizeVideo(0)
            video.hideController()
            video.useController = false
            bar.visibility = View.GONE
            playbackPanel.visibility = View.GONE
        } else {
            applyPlayerInsets()
            if (!isTv) androidx.core.view.ViewCompat.requestApplyInsets(playerRoot)
            playbackPanel.visibility = View.VISIBLE
            video.useController = !failed && menu?.isShowing != true && settingsNavigation == null
            if (settingsNavigation == null && (failed || player == null)) bar.visibility = View.VISIBLE
            if (restoreBrowseAfterPip) {
                restoreBrowseAfterPip = false
                if (!isFinishing) showMenu(0)
            }
            settingsNavigation?.view?.let { view ->
                if (menu?.isShowing == true) menu?.attachSettings(view)
                view.visibility = View.VISIBLE
            }
        }
    }

    private fun enterMobilePip(): Boolean {
        if (Build.VERSION.SDK_INT < 26 || !pipEligible()) return false
        return runCatching { enterPictureInPictureMode(pipParams()) }.getOrDefault(false)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= 26 && !isInPictureInPictureMode) enterMobilePip()
    }

    @RequiresApi(35)
    override fun onPictureInPictureUiStateChanged(state: PictureInPictureUiState) {
        super.onPictureInPictureUiStateChanged(state)
        if (state.isTransitioningToPip) setPipUi(true)
    }

    @RequiresApi(26)
    override fun onPictureInPictureModeChanged(inPip: Boolean, config: Configuration) {
        super.onPictureInPictureModeChanged(inPip, config)
        setPipUi(inPip)
        updatePipParams()
    }

    internal fun togglePlayerOrientation() {
        if (!isTv) playerOrientation.toggle()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!isTv) playerOrientation.configurationChanged()
        if (::video.isInitialized) playerControls.updateOrientation()
        updatePhoneSystemBars()
        // PlayerView resizes with its parent. Keep the same player and live window.
        menu?.takeIf { it.isShowing }?.resize(newConfig) ?: resizeVideo(0)
    }

    override fun onStart() {
        super.onStart()
        if (!isTv) playerOrientation.start()
        started = true
        if (player == null || (cast.connected != null && player !== cast.connected)) start()
    }

    override fun onSaveInstanceState(out: Bundle) {
        remember()
        out.putString("pendingUpdateExport", releaseUpdater.pendingExportName())
        out.putString("url", source.takeUnless(Sources::isStreamerPlaylist))
        out.putString("fixture", fixture?.url)
        out.putString("fixtureTitle", fixture?.name)
        out.putLong("position", position)
        out.putBoolean("play", autoplay)
        super.onSaveInstanceState(out)
    }

    override fun onStop() {
        if (!isTv) playerOrientation.stop()
        started = false
        remember()
        // PiP remains visible while paused. A stop means the window is no longer
        // visible, including when the user dismisses it.
        if (Build.VERSION.SDK_INT >= 26 && (pipUi || isInPictureInPictureMode)) {
            autoplay = false
        }
        if (player == null || player !== cast.connected) release()
        super.onStop()
    }

    internal fun checkForUpdates() = releaseUpdater.show()

    override fun onResume() {
        super.onResume()
        if (::releaseUpdater.isInitialized) releaseUpdater.resume()
    }

    override fun onDestroy() {
        playerOverlay?.close()
        if (::releaseUpdater.isInitialized) releaseUpdater.close()
        menu?.setOnDismissListener(null)
        menu?.closeImmediately()
        settingsNavigation?.dismissDialog()
        settingsNavigation?.view?.disposeComposition()
        settingsNavigation = null
        release()
        cast.release()
        guideWorker.shutdownNow()
        worker.shutdownNow()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (settingsNavigation != null && !pipUi) return super.dispatchKeyEvent(event)
        // Let the activity Back dispatcher handle Back before PlayerView sees the key.
        if (event.keyCode == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
        if (event.keyCode == KeyEvent.KEYCODE_MENU || event.keyCode == KeyEvent.KEYCODE_INFO) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                if (event.keyCode == KeyEvent.KEYCODE_INFO) showMenu(1) else showChannels()
            }
            return true
        }
        // Do not send the release of a transport navigation key through PlayerView.
        if (event.action == KeyEvent.ACTION_UP && !failed && player != null &&
            video.findFocus()?.id in PlayerControls.transportIds &&
            (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && !failed && player != null) {
            if (isTv && video.isControllerFullyVisible) playerOverlay?.keepVisible()
            val focusedId = video.findFocus()?.id
            val transportIds = PlayerControls.transportIds
            if (focusedId in transportIds &&
                (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                val visibleIds = transportIds.filter { video.findViewById<View>(it).let { view -> view.isShown && view.isEnabled } }
                val index = visibleIds.indexOf(focusedId)
                val next = index + if (event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) 1 else -1
                if (index >= 0 && next in visibleIds.indices) {
                    playerControls.keepVisibleForNavigation()
                    video.findViewById<View>(visibleIds[next]).requestFocus()
                }
                return true
            }
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP && !bar.hasFocus() &&
                (focusedId in transportIds || !video.isControllerFullyVisible)) {
                video.showController()
                bar.getChildAt(0).requestFocus()
                return true
            }
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && bar.hasFocus()) {
                video.showController()
                video.findViewById<View>(R.id.player_play_pause).requestFocus()
                return true
            }
        }
        if (!failed && player != null && !bar.hasFocus() && !video.hasFocus() &&
            video.dispatchKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    internal fun showPhoneSystemBars(): Boolean = !isTv && !pipUi &&
        resources.configuration.let { it.screenWidthDp <= it.screenHeightDp } &&
        (menu?.isShowing == true || settingsNavigation != null || playerOverlayVisible && !failed)

    private fun updateNavigationBarBacking() {
        val backing = navigationBarBacking ?: return
        val height = if (showPhoneSystemBars()) phoneInsets.bottom else 0
        val params = backing.layoutParams as? FrameLayout.LayoutParams ?: return
        if (params.height != height) {
            params.height = height
            backing.layoutParams = params
        }
    }

    private fun updatePhoneSystemBars() {
        if (!isTv) {
            window.setPlayerSystemBarsVisible(showPhoneSystemBars())
            updateNavigationBarBacking()
        }
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        if (!isTv) updatePhoneSystemBars() else window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
}
