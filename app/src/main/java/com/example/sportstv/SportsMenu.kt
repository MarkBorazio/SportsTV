package com.example.sportstv

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import androidx.core.graphics.Insets
import androidx.core.view.doOnPreDraw
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.navigationevent.setViewTreeNavigationEventDispatcherOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import android.view.*
import android.widget.*
import java.util.concurrent.ExecutorService

internal class FixtureTimes(
    zone: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.getDefault()
) {
    private val clock = SimpleDateFormat("h:mm a", Locale.US).apply { timeZone = zone }
    private val day = SimpleDateFormat("EEE d MMM", locale).apply { timeZone = zone }
    fun time(millis: Long?) = millis?.let { clock.format(Date(it)) } ?: "—"
    fun date(millis: Long?) = millis?.let { day.format(Date(it)) }
}

private val ink = 0xff101319.toInt()
private val muted = 0xffa5adbb.toInt()
internal fun Context.dp(value: Int) = (resources.displayMetrics.density * value).toInt()

internal fun Context.rounded(color: Int, radius: Int = 14) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

internal fun Context.surface(base: Int, focus: Int = accent, radius: Int = 14) =
    StateListDrawable().apply {
        fun highlighted() = rounded(focus, radius).apply { setStroke(dp(2), Color.WHITE) }
        addState(intArrayOf(android.R.attr.state_pressed), highlighted())
        addState(intArrayOf(android.R.attr.state_focused), highlighted())
        addState(intArrayOf(android.R.attr.state_activated), highlighted())
        addState(intArrayOf(), rounded(base, radius))
    }

internal fun Context.caption(value: String, size: Int, color: Int, bold: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER_VERTICAL
    }

@androidx.media3.common.util.UnstableApi
internal class SportsMenu(
    private val host: MainActivity,
    private val worker: ExecutorService,
    private var current: String,
    private var playingMatch: String?,
    private val memory: Memory,
    private val onExit: () -> Unit,
    private val onSettings: () -> Unit,
    private val select: (String, String?, Channel?) -> Unit
) : Dialog(host, R.style.PhoneBrowse) {
    var onPanelLayoutChanged: (Int, Boolean) -> Unit = { _, _ -> }
    var onPanelProgress: (Float) -> Unit = {}
    private var playingProvider = Provider.forUrl(current)
    private var selectedProvider: Provider? = null
    private var lastProvider: Provider? = null
    private val providerHeading = chip("") { backToList() }
    private val refreshButton = chip("↻") { refresh() }.apply {
        textSize = 24f
        contentDescription = "Refresh menu"
        visibility = View.GONE
    }
    private val wordmark = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
    // Activity-local only. Never write a signed URL to disk.
    class Memory {
        var tab = Tab.PROVIDERS
        var selectedProvider: Provider? = null
        var sport: String? = null
        var page: Channel? = null
        var key: String? = null
        var offset = 0
        var fixtureKey: String? = null
    }
    private var restoreKey: String? = null
    private var restoreOffset = 0
    private var anchor: View? = null
    private var fixtureKey: String? = null
    enum class Tab(val title: String) {
        PROVIDERS("Providers"), CHANNELS("Channels"), SPORTS("Sports")
    }
    private val root = FrameLayout(host)
    private var settingsLayer: View? = null
    private var focusBeforeSettings: View? = null
    private val panel = LinearLayout(host)
    private val navigationBarBacking = View(host).apply {
        setBackgroundColor(Color.BLACK)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private var closing = false
    private val tv = host.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
    private val body: ViewGroup = if (tv) TvShelf(host) else LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
    private val rail = LinearLayout(host)
    private lateinit var backToLiveButton: View
    private val heroTitle = host.caption("", 32, Color.WHITE, true)
    private val breadcrumb = host.caption("", 12, accentText, true).apply {
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
    }
    private val heroDetail = host.caption("", 15, muted)
    private var keepHeader: View? = null
    private val scroll = ScrollView(host)
    private val tabs = LinearLayout(host)
    private var phoneInsets = Insets.NONE
    private val videoArea = FrameLayout(host)
    private var videoOverlay: View? = null
    private var phoneHead: View? = null
    @Volatile private var request = 0
    private var section = Tab.PROVIDERS
    private var sport: String? = null
    private var page: Channel? = null
    private var cached = emptyList<Fixture>()
    private var fixtureScroll = 0
    private var sportScroll = 0
    private var scheduleUpdate: Runnable? = null

    private fun Int.px() = host.dp(this)
    private fun pad(view: View, x: Int, y: Int) = view.setPadding(x.px(), y.px(), x.px(), y.px())

    private fun chip(text: String, selected: Boolean = false, click: () -> Unit) =
        host.caption(text, 15, if (selected) accentText else muted, true).apply {
            gravity = Gravity.CENTER
            isFocusable = true
            background = host.surface(if (selected) AccentTheme.tintedBackground(.14) else Color.TRANSPARENT)
            setTextColor(accentButtonColors(if (selected) accentText else muted))
            setOnClickListener { click() }
        }

    private fun railAction(view: TextView, icon: Int) {
        view.apply {
            background = host.surface(Color.TRANSPARENT)
            setTextColor(accentButtonColors(muted))
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPadding(10.px(), 0, 4.px(), 0)
            compoundDrawablePadding = 10.px()
            val drawable = host.getDrawable(icon)?.mutate()
            drawable?.setTintList(ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf(android.R.attr.state_focused), intArrayOf()),
                intArrayOf(onAccent, onAccent, muted)
            ))
            setCompoundDrawablesRelativeWithIntrinsicBounds(drawable, null, null, null)
        }
    }

    init {
        // Compose Settings shares this dialog window. Window recomposition looks up
        // owners from the content root, before it reaches the ComposeView.
        root.setViewTreeLifecycleOwner(host)
        root.setViewTreeSavedStateRegistryOwner(host)
        root.setViewTreeNavigationEventDispatcherOwner(host)
        root.setOnClickListener { if (settingsLayer == null) dismiss() }
        if (!tv) {
            root.observePhoneSafeArea { insets ->
                if (phoneInsets != insets) {
                    phoneInsets = insets
                    if (isShowing) {
                        host.updateBrowseInsets(insets)
                        root.post { resize(host.resources.configuration) }
                    }
                }
            }
            videoOverlay = host.menuVideoOverlay().also { overlay ->
                videoArea.addView(overlay, FrameLayout.LayoutParams(-1, -1))
                videoArea.setOnClickListener { host.showMenuVideoOverlay(overlay) }
            }
            root.addView(videoArea)
        }
        panel.orientation = LinearLayout.VERTICAL
        panel.isClickable = true
        val head = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
        val brand = host.caption("SPORTS", 22, Color.WHITE, true).apply {
            typeface = Typeface.create("sans-serif-black", Typeface.ITALIC)
            letterSpacing = -0.045f
        }
        providerHeading.isSingleLine = true
        providerHeading.ellipsize = android.text.TextUtils.TruncateAt.END
        providerHeading.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        providerHeading.setPadding(10.px(), 0, 8.px(), 0)
        head.addView(providerHeading, LinearLayout.LayoutParams(0, 48.px(), 1f))
        wordmark.addView(brand)
        wordmark.addView(host.caption(" TV", 22, accentText).apply { typeface = brand.typeface })
        head.addView(wordmark, LinearLayout.LayoutParams(0, 48.px(), 1f))
        head.addView(android.widget.ImageButton(host).apply {
            contentDescription = "Settings"
            setImageResource(R.drawable.menu_settings)
            imageTintList = accentButtonColors(muted)
            background = host.surface(Color.TRANSPARENT)
            setPadding(12.px(), 12.px(), 12.px(), 12.px())
            setOnClickListener { onSettings() }
        }, 48.px(), 48.px())
        head.addView(refreshButton, 48.px(), 48.px())
        head.addView(chip("×") { dismiss() }.apply {
            contentDescription = "Close"
            textSize = 26f
        }, 48.px(), 48.px())
        if (tv) {
            head.removeAllViews()
            panel.orientation = LinearLayout.HORIZONTAL
            rail.orientation = LinearLayout.VERTICAL
            rail.setBackgroundColor(0xff090b10.toInt())
            pad(rail, 14, 22)
            rail.addView(wordmark, -1, 64.px())
            rail.addView(providerHeading, -1, 46.px())
            rail.addView(View(host), LinearLayout.LayoutParams(-1, 0, 1f))
            refreshButton.text = "Refresh"
            refreshButton.textSize = 15f
            railAction(providerHeading, R.drawable.player_back)
            railAction(refreshButton, R.drawable.menu_refresh)
            rail.addView(refreshButton, -1, 46.px())
            rail.addView(chip("Back to live") { dismiss() }.also {
                backToLiveButton = it
                railAction(it, R.drawable.player_play)
            }, -1, 46.px())
            rail.addView(chip("Settings") { onSettings() }.also {
                railAction(it, R.drawable.menu_settings)
            }, -1, 46.px())
            rail.addView(chip("Exit") { onExit() }.also {
                railAction(it, R.drawable.menu_exit)
            }, -1, 46.px())
            panel.addView(rail, 176.px(), -1)
        } else {
            phoneHead = head
            panel.addView(head)
            panel.addView(tabs, -1, 48.px())
        }
        scroll.addView(body)
        scroll.isVerticalScrollBarEnabled = false
        scroll.isFocusable = false
        if (tv) {
            val content = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
            val hero = FrameLayout(host).apply {
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(ink, AccentTheme.tintedBackground(.18)))
                addView(Pitch(host), -1, -1)
            }
            val labels = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(28.px(), 0, 154.px(), 0)
                addView(breadcrumb)
                heroTitle.maxLines = 2
                heroTitle.ellipsize = android.text.TextUtils.TruncateAt.END
                addView(heroTitle)
                addView(heroDetail)
            }
            hero.addView(labels, -1, -1)
            content.addView(hero, -1, 146.px())
            scroll.overScrollMode = View.OVER_SCROLL_NEVER
            scroll.setPadding(0, 10.px(), 0, 12.px())
            scroll.clipToPadding = false
            content.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            panel.addView(content, LinearLayout.LayoutParams(0, -1, 1f))
        } else {
            scroll.clipToPadding = false
            panel.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = 10.px() })
        }
        root.addView(panel)
        if (!tv) root.addView(navigationBarBacking, FrameLayout.LayoutParams(-1, 0, Gravity.BOTTOM))
        resize(host.resources.configuration)
        setContentView(root)
        window?.apply {
            if (!tv) enablePhoneEdgeToEdge()
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0f)
            setWindowAnimations(0)
            setLayout(-1, -1)
            if (!tv) setPlayerSystemBarsVisible(host.resources.configuration.let { it.screenWidthDp <= it.screenHeightDp })
            else {
                @Suppress("DEPRECATION")
                decorView.systemUiVisibility = host.window.decorView.systemUiVisibility
            }
        }
    }

    /** Keep the current guide attached while Settings covers the Browse window. */
    fun attachSettings(view: View) {
        if (settingsLayer === view) return
        focusBeforeSettings = currentFocus
        (view.parent as? ViewGroup)?.removeView(view)
        settingsLayer = view
        panel.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        panel.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        videoArea.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        videoArea.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        root.addView(view, FrameLayout.LayoutParams(-1, -1))
        view.bringToFront()
        if (!tv) navigationBarBacking.bringToFront()
        if (tv) view.post { view.requestFocus() }
    }

    fun detachSettings(view: View, restoreFocus: Boolean = true): Boolean {
        if (settingsLayer !== view) return false
        root.removeView(view)
        settingsLayer = null
        panel.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        panel.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        videoArea.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        videoArea.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        val previous = focusBeforeSettings
        focusBeforeSettings = null
        if (restoreFocus && tv) previous?.takeIf { it.isAttachedToWindow }?.requestFocus()
        return true
    }

    fun refreshAppearance() {
        if (tv) {
            railAction(providerHeading, R.drawable.player_back)
            railAction(refreshButton, R.drawable.menu_refresh)
            for (index in 0 until rail.childCount) {
                val action = rail.getChildAt(index) as? TextView ?: continue
                when (action.text.toString()) {
                    "Back to live" -> railAction(action, R.drawable.player_play)
                    "Settings" -> railAction(action, R.drawable.menu_settings)
                    "Exit" -> railAction(action, R.drawable.menu_exit)
                }
            }
            breadcrumb.setTextColor(accentText)
            (heroTitle.parent as? View)?.let { labels ->
                (labels.parent as? ViewGroup)?.let { hero ->
                    hero.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(ink, AccentTheme.tintedBackground(.18)))
                    for (index in 0 until hero.childCount) (hero.getChildAt(index) as? Pitch)?.invalidate()
                }
            }
        } else {
            fun refreshChip(view: TextView, selected: Boolean = false) {
                view.background = host.surface(if (selected) AccentTheme.tintedBackground(.14) else Color.TRANSPARENT)
                view.setTextColor(accentButtonColors(if (selected) accentText else muted))
            }
            refreshChip(providerHeading)
            refreshChip(refreshButton)
            for (index in 0 until tabs.childCount) {
                val button = tabs.getChildAt(index) as? TextView ?: continue
                refreshChip(button, button.tag == section)
            }
            phoneHead?.let { head ->
                for (index in 0 until (head as ViewGroup).childCount) {
                    when (val child = head.getChildAt(index)) {
                        is android.widget.ImageButton -> {
                            child.background = host.surface(Color.TRANSPARENT)
                            child.imageTintList = accentButtonColors(muted)
                        }
                        is TextView -> if (child.text == "×") refreshChip(child)
                    }
                }
            }
        }
        (wordmark.getChildAt(1) as? TextView)?.setTextColor(accentText)
        fun refreshRows(view: View) {
            when (view) {
                is AccentFrameLayout -> {
                    view.background = if (tv) (body as TvShelf).tileBackground(view.isSelected)
                        else host.surface(if (view.isSelected) AccentTheme.tintedBackground(.10) else Color.TRANSPARENT)
                    view.refreshForeground()
                }
                is ViewGroup -> for (index in 0 until view.childCount) refreshRows(view.getChildAt(index))
                is Pitch -> view.invalidate()
            }
        }
        refreshRows(body)
    }

    fun resize(config: Configuration) {
        if (tv) {
            panel.setBackgroundColor(ink)
            panel.layoutParams = FrameLayout.LayoutParams(-1, -1)
            onPanelLayoutChanged(0, false)
            return
        }
        val wide = config.screenWidthDp > config.screenHeightDp
        window?.setPlayerSystemBarsVisible(!wide)
        val compact = config.screenHeightDp < 440
        panel.setBackgroundColor(ink)
        val barParams = navigationBarBacking.layoutParams as? FrameLayout.LayoutParams
        if (barParams != null) {
            val height = if (wide) 0 else phoneInsets.bottom
            if (barParams.height != height) {
                barParams.height = height
                navigationBarBacking.layoutParams = barParams
            }
        }
        val margin = if (compact) 12 else 20
        panel.setPadding(0, 0, 0, 0)
        val width = if (wide) minOf(430, config.screenWidthDp * 3 / 4).px() else -1
        onPanelLayoutChanged(width.coerceAtLeast(0), !wide)
        val left = if (wide) 0 else phoneInsets.left
        val right = phoneInsets.right
        phoneHead?.setPadding(margin.px() + left, (if (compact) 4 else 16).px() + if (wide) phoneInsets.top else 0,
            margin.px() + right, 0)
        tabs.setPadding(margin.px() + left, 0, margin.px() + right, 0)
        scroll.setPadding(margin.px() + left, 0, margin.px() + right, 8.px() + phoneInsets.bottom)
        val videoBottom = host.portraitVideoHeight()
        videoArea.visibility = View.VISIBLE
        videoArea.layoutParams = FrameLayout.LayoutParams(-1, if (wide) -1 else videoBottom, Gravity.TOP or Gravity.LEFT).apply {
            if (wide) rightMargin = width + right
        }
        videoOverlay?.let {
            host.insetMenuVideoOverlay(it, phoneInsets.left, if (wide) 0 else right, if (wide) phoneInsets.bottom else 0)
        }
        panel.layoutParams = FrameLayout.LayoutParams(if (wide) width + right else -1, -1, Gravity.END).apply {
            if (!wide) topMargin = videoBottom
        }
    }

    private fun browseOffset(): Pair<Float, Float> {
        val wide = host.resources.configuration.let { it.screenWidthDp > it.screenHeightDp }
        return when {
            tv -> -host.dp(24).toFloat() to 0f
            wide -> panel.width.toFloat() to 0f
            else -> 0f to panel.height.toFloat()
        }
    }

    private fun showAnimated() {
        panel.animate().cancel()
        closing = false
        panel.alpha = 0f
        onPanelProgress(0f)
        panel.translationX = 0f
        panel.translationY = 0f
        show()
        panel.doOnPreDraw {
            if (!isShowing || closing) return@doOnPreDraw
            val (x, y) = browseOffset()
            panel.translationX = x
            panel.translationY = y
            panel.animate().alpha(1f).translationX(0f).translationY(0f)
                .setUpdateListener { onPanelProgress(panel.alpha) }
                .setDuration(220).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    fun display(index: Int, page: Channel? = null) {
        resize(host.resources.configuration)
        showAnimated()
        // Let the first transition frame draw before constructing the catalogue.
        panel.postOnAnimation {
            panel.post { if (isShowing && !closing) displayContents(index, page) }
        }
    }

    private fun displayContents(index: Int, page: Channel?) {
        if (page != null) {
            selectedProvider = Provider.forUrl(page.url)
            if (selectedProvider != null) return feeds(page, refresh = true)
        }
        if (index == 1) {
            selectedProvider = playingProvider?.takeIf { it.sports.isNotEmpty() }
                ?: Provider.entries.firstOrNull { it.sports.isNotEmpty() }
            if (selectedProvider != null) return sports()
        }
        restore()
    }

    private fun rememberMenu() {
        memory.tab = section
        memory.selectedProvider = selectedProvider
        memory.sport = sport
        memory.page = page
        memory.fixtureKey = fixtureKey
        val item = visibleAnchor()
        if (item != null || restoreKey == null) {
            memory.key = item?.tag as? String
            memory.offset = (item?.let(::topInBody) ?: 0) - scroll.scrollY
        }
    }

    private fun topInBody(view: View): Int {
        val rect = android.graphics.Rect()
        view.getDrawingRect(rect)
        body.offsetDescendantRectToMyCoords(view, rect)
        return rect.top
    }

    private fun visibleAnchor(): View? {
        if (tv) return anchor?.takeIf { it.isAttachedToWindow }
        fun visible(v: View) = v.parent === body && v.tag is String &&
            v.bottom > scroll.scrollY && v.top < scroll.scrollY + scroll.height
        return anchor?.takeIf(::visible)
            ?: (0 until body.childCount).asSequence().map { body.getChildAt(it) }.firstOrNull(::visible)
    }

    private fun restore(refresh: Boolean = false) {
        selectedProvider = memory.selectedProvider
        sport = memory.sport
        fixtureKey = memory.fixtureKey
        restoreKey = memory.key
        restoreOffset = memory.offset
        val match = memory.page
        val category = memory.sport
        when (memory.tab) {
            Tab.PROVIDERS -> providers()
            Tab.CHANNELS -> channelList()
            Tab.SPORTS -> when {
                match != null -> feeds(match, refresh)
                category != null -> fixtures(category)
                else -> sports()
            }
        }
    }

    private fun refresh() {
        if (section != Tab.SPORTS || (page == null && sport == null)) return
        rememberMenu()
        cached = emptyList()
        Availability.invalidate()
        Playsza.invalidateAll()
        restore(refresh = true)
        if (section != Tab.CHANNELS && section != Tab.PROVIDERS) {
            val id = request
            Availability.check(channels, { request == id }) {}
        }
        Toast.makeText(host, "Refreshing menu…", Toast.LENGTH_SHORT).show()
    }

    private fun providers() {
        selectedProvider?.let { lastProvider = it }
        selectedProvider = null
        reset(Tab.PROVIDERS)
        if (!tv) heading("PROVIDERS")
        val ordered = Provider.entries.sortedWith(compareBy<Provider> { tv && it.sports.isEmpty() }
            .thenBy { it != Provider.CRICHDIS })
        val singles = ordered.filter { it.singleChannel != null }
        ordered.forEachIndexed { index, provider ->
            if (tv && index == 0) heading("Sport guides")
            if (tv && index == ordered.count { it.sports.isNotEmpty() }) heading("Live TV providers")
            val single = provider.singleChannel
            val detail = single?.let { if (Availability.pending(it)) checkingLabel else providerStatus(it) }.orEmpty()
            val playing = provider == playingProvider
            row(provider.title, if (single != null) detail else "",
                selected = playing, playable = single != null, showStatus = single != null,
                unavailable = single?.let { Availability.status(it) == Availability.Status.OFFLINE } == true,
                logo = CardArt.brand(provider), sportIcon = single?.sport?.let(CardArt::sport),
                source = provider.listingSource) {
                if (single != null) {
                    dismiss()
                    select(single.url, single.name, null)
                } else {
                    selectedProvider = provider
                    if (provider.channels.isEmpty()) sports() else channelList()
                }
            }
        }
        val initialProvider = playingProvider ?: lastProvider ?: ordered.first()
        focus(body.findViewWithTag(initialProvider.title), if (playingProvider == null) 0 else null,
            preferTarget = playingProvider != null)
        checkProviders(singles)
    }

    private fun checkProviders(singles: List<Provider>) {
        val id = request
        Availability.check(singles.map { it.channels.single() }, { request == id }) { item ->
            host.runOnUiThread {
                if (id != request || !isShowing) return@runOnUiThread
                val provider = singles.firstOrNull { it.channels.single().url == item.url } ?: return@runOnUiThread
                val tile = body.findViewWithTag<View>(provider.title) ?: return@runOnUiThread
                updateStatus(tile, item, providerStatus(item), provider.title)
            }
        }
    }

    /** Reuse the rendered provider screen for a quick return from playback. */
    fun reopenProviders(currentUrl: String, matchUrl: String?): Boolean {
        if (section != Tab.PROVIDERS || body.childCount == 0) return false
        val previous = playingProvider
        current = currentUrl
        playingMatch = matchUrl
        playingProvider = Provider.forUrl(currentUrl)
        if (previous != playingProvider) {
            listOfNotNull(previous, playingProvider).forEach { provider ->
                val tile = body.findViewWithTag<View>(provider.title) ?: return@forEach
                val playing = provider == playingProvider
                tile.isSelected = playing
                tile.background = if (tv) (body as TvShelf).tileBackground(playing)
                    else host.surface(if (playing) AccentTheme.tintedBackground(.10) else Color.TRANSPARENT)
                (tile as? AccentFrameLayout)?.refreshForeground()
                if (tv) {
                    tile.findViewWithTag<LinearLayout>(cornerTag)?.apply {
                        removeAllViews()
                        if (playing) addView(LiveDot(host), LinearLayout.LayoutParams(9.px(), 9.px()))
                    }
                } else {
                    updateMobileDot(tile)
                }
            }
        }
        resize(host.resources.configuration)
        showAnimated()
        scroll.post {
            if (isShowing) anchor?.takeIf { it.isAttachedToWindow }?.requestFocus()
        }
        checkProviders(Provider.entries.filter { it.singleChannel != null })
        return true
    }

    private fun providerStatus(item: Channel) = Availability.status(item).label.ifBlank { "Availability unknown" }

    private fun updateMobileDot(tile: View) {
        val dot = tile.findViewWithTag<View>(mobileDotTag) ?: return
        dot.visibility = if (tile.isSelected) View.VISIBLE else View.GONE
        dot.contentDescription = "Now playing"
    }

    private val tvSubtitleSources = java.util.WeakHashMap<TextView, ListingSource>()

    private fun subtitleText(label: String, source: ListingSource?) =
        listOfNotNull(label.takeIf { it.isNotBlank() }, source?.label).joinToString("\u00a0·\u00a0")

    private fun updateStatus(tile: View, item: Channel, label: String, fallback: String) {
        val badge = tile.findViewWithTag<TextView>(statusTag) ?: return
        val status = Availability.status(item)
        val tvSource = if (tv) tvSubtitleSources[badge] else null
        val source = tvSource?.label ?: tile.findViewWithTag<TextView>(sourceTag)?.text?.toString()
        if (tv && tile.hasFocus()) heroDetail.text = listOfNotNull(label.ifBlank { null }, source)
            .joinToString(" · ").ifBlank { fallback }
        tile.findViewWithTag<View>(checkingTag)?.visibility = View.GONE
        val text = if (tv) subtitleText(label, tvSource) else label
        badge.text = text
        badge.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        tile.findViewWithTag<View>(separatorTag)?.visibility = if (label.isEmpty()) View.GONE else View.VISIBLE
        badge.setTypeface(Typeface.DEFAULT, if (status == Availability.Status.OFFLINE) Typeface.BOLD else Typeface.NORMAL)
        badge.setTextColor(statusColor(status == Availability.Status.OFFLINE, tile.isFocused || tile.isPressed))
    }

    private fun reset(tab: Tab) {
        keepHeader = null
        section = tab
        scheduleUpdate?.let(body::removeCallbacks)
        scheduleUpdate = null
        request++
        lastRow = null
        anchor = null
        if (section != Tab.SPORTS) {
            page = null
            sport = null
            cached = emptyList()
        }
        body.removeAllViews()
        scroll.scrollTo(0, 0)
        tabs.removeAllViews()
        refreshButton.visibility = if (section == Tab.SPORTS && (page != null || sport != null))
            View.VISIBLE else View.GONE
        val provider = selectedProvider
        providerHeading.visibility = if (!tv && provider == null) View.GONE else View.VISIBLE
        wordmark.visibility = if (tv || provider == null) View.VISIBLE else View.GONE
        val detail = page != null || sport != null
        val backLabel = if (page != null && sport != null) sport else provider?.title
        providerHeading.text = if (tv) "Back" else "‹   ${backLabel.orEmpty()}"
        providerHeading.contentDescription = if (tv) "Back" else if (detail) "Back to $backLabel" else "Back to Providers"
        val available = buildList {
            if (!provider?.channels.isNullOrEmpty()) add(Tab.CHANNELS)
            if (!provider?.sports.isNullOrEmpty()) add(Tab.SPORTS)
        }
        tabs.visibility = if (!tv && !detail && available.size > 1) View.VISIBLE else View.GONE
        if (tv) {
            breadcrumb.text = listOfNotNull(provider?.title, sport, page?.name)
                .joinToString("   /   ").ifBlank { "Providers" }
            heroTitle.text = page?.name ?: sport ?: provider?.title ?: "Providers"
            heroDetail.text = ""
        }
        if (tabs.visibility == View.GONE) return
        for (item in available) {
            val button = chip(item.title, item == section) {
                when (item) {
                    Tab.PROVIDERS -> providers()
                    Tab.CHANNELS -> channelList()
                    Tab.SPORTS -> sports()
                }
            }
            button.tag = item
            tabs.addView(button, if (tv) LinearLayout.LayoutParams(-1, 46.px()) else LinearLayout.LayoutParams(0, -1, 1f))
        }
    }

    private fun activeTab(): View = when {
        tv -> providerHeading
        selectedProvider == null -> (phoneHead as? ViewGroup)?.let { it.getChildAt(it.childCount - 1) } ?: providerHeading
        else -> tabs.findViewWithTag<View>(section) ?: providerHeading
    }

    private fun heading(text: String) {
        body.addView(host.caption(text, if (tv) 17 else 11, if (tv) Color.WHITE else muted, true).apply {
            letterSpacing = if (tv) 0f else .10f
            pad(this, if (tv) 0 else 12, 6)
        })
    }

    private fun focus(target: View?, scrollY: Int? = null, preferTarget: Boolean = false) {
        val key = restoreKey
        restoreKey = null
        val header = keepHeader
        keepHeader = null
        val saved = if (preferTarget) null else key?.let { body.findViewWithTag<View>(it) }
        val destination = saved ?: target
        (body as? TvShelf)?.pack()
        val offset = restoreOffset
        val id = request
        scroll.post {
            if (request == id && isShowing && destination != null && destination.isAttachedToWindow) {
                val y = if (saved != null) topInBody(saved) - offset else scrollY ?: if (tv) 0 else destination.top
                scroll.scrollTo(0, y)
                if (header == null) destination.requestFocus() else header.requestFocus()
                anchor = destination
                if (header == null) (body as? TvShelf)?.reveal(destination, false)
            }
        }
    }

    override fun dismiss() {
        if (closing) return
        if (!isShowing || host.isFinishing || host.isDestroyed || host.isChangingConfigurations ||
            !panel.isAttachedToWindow || panel.alpha == 0f) {
            closeImmediately()
            return
        }
        closing = true
        panel.animate().cancel()
        val (x, y) = browseOffset()
        panel.animate().alpha(0f).translationX(x).translationY(y)
            .setUpdateListener { onPanelProgress(panel.alpha) }
            .setDuration(180).setInterpolator(AccelerateInterpolator())
            .withEndAction { closeImmediately() }.start()
    }

    fun closeImmediately() {
        panel.animate().cancel()
        if (isShowing) rememberMenu()
        scheduleUpdate?.let(body::removeCallbacks)
        scheduleUpdate = null
        request++
        closing = false
        onPanelProgress(0f)
        super.dismiss()
        panel.animate().setUpdateListener(null)
        panel.alpha = 1f
        panel.translationX = 0f
        panel.translationY = 0f
    }

    private val checkingTag = Any()
    private val checkingLabel = "Checking availability…"
    private val statusTag = Any()
    private val sourceTag = Any()
    private val separatorTag = Any()
    private val tileNameTag = Any()
    private val cornerTag = Any()
    private val mobileDotTag = Any()
    private fun statusColor(offline: Boolean, focused: Boolean) = when {
        offline && focused -> onAccent
        offline -> 0xffff7878.toInt()
        focused -> onAccent
        else -> muted
    }

    private fun channelList() {
        reset(Tab.CHANNELS)
        val items = requireNotNull(selectedProvider).channels
        val original = Availability.sorted(items)
        original.forEachIndexed { index, item ->
            if (tv && index % 8 == 0) heading(if (index == 0) "Channels" else "More channels")
            channel(item)
        }
        val selectedIndex = original.indexOfFirst { it.url == current }.coerceAtLeast(0)
        val guides = requireNotNull(selectedProvider).sports
        if (tv && guides.isNotEmpty()) {
            heading("Match guides")
            guides.forEach { label ->
                row(label, icon = CardArt.sport(label)) { fixtures(label) }
            }
        }
        val target = original.getOrNull(selectedIndex)?.let { body.findViewWithTag<View>(it.url) }
        focus(target, if (selectedIndex == 0) 0 else null, preferTarget = original.any { it.url == current })
        val id = request
        Availability.check(items, { request == id }) { item ->
            host.runOnUiThread {
                if (id == request && isShowing) {
                    // Update labels in place. Apply live-first ordering on the next visit.
                    val tile = body.findViewWithTag<View>(item.url) ?: return@runOnUiThread
                    updateStatus(tile, item, Availability.status(item).label, selectedProvider?.title.orEmpty())
                }
            }
        }
    }

    private fun channel(item: Channel, from: Channel? = null) {
        val selected = item.url == current
        val title = item.name.removeSuffix(" · ${requireNotNull(selectedProvider).title}")
        val status = Availability.status(item)
        val badge = if (from == null && Availability.pending(item)) checkingLabel else status.label
        val logo = CardArt.channel(title) ?: selectedProvider?.takeIf { from == null }?.let(CardArt::brand)
        row(title, badge, logo = logo, icon = CardArt.sport(item.sport ?: sport), selected = selected, playable = true, key = item.url,
            source = selectedProvider?.listingSource,
            unavailable = status == Availability.Status.OFFLINE) {
            dismiss()
            select(item.url, item.name, from)
        }
    }

    private fun sports(restore: Boolean = false) {
        val selected = sport.takeIf { restore }
        sport = null
        page = null
        cached = emptyList()
        reset(Tab.SPORTS)
        val sports = requireNotNull(selectedProvider).sports
        heading("MATCH GUIDES")
        sports.forEachIndexed { index, label ->
            if (tv && index > 0 && index % 8 == 0) heading("More sports")
            row(label, icon = CardArt.sport(label)) {
                sportScroll = scroll.scrollY
                fixtures(label)
            }
        }
        val offset = sports.indexOfFirst { it == selected }.coerceAtLeast(0)
        focus(sports.getOrNull(offset)?.let { body.findViewWithTag<View>(it) }, if (restore) sportScroll else 0)
    }

    private fun fixtures(label: String, restore: Boolean = false) {
        if (restore && cached.isEmpty()) restoreKey = fixtureKey
        sport = label
        page = null
        reset(Tab.SPORTS)
        if (restore && cached.isNotEmpty()) {
            pageTitle()
            return showFixtures(cached, true)
        }
        cached = emptyList()
        val provider = requireNotNull(selectedProvider)
        load({ provider.fixtures(label) }, { fixtures(label) }) { items ->
            cached = items
            showFixtures(items, false)
        }
    }

    private fun showFixtures(items: List<Fixture>, restore: Boolean) {
        val times = FixtureTimes()
        val now = System.currentTimeMillis()
        val (channels, events) = items.partition { selectedProvider == Provider.LIVELEAGUES && it.startMillis == null }
        val schedule = Schedule(events, now)
        fun section(label: String, fixtures: List<Fixture>, empty: String) {
            heading(label)
            if (fixtures.isEmpty()) {
                body.addView(host.caption(empty, 15, muted).apply { pad(this, 12, 12) })
            }
            fixtures.forEach { fixture ->
                val description = listOfNotNull(fixture.league, times.date(fixture.startMillis)).joinToString(" · ")
                row(fixture.title, description, time = fixture.startMillis?.let(times::time),
                    selected = fixture.url == playingMatch || fixture.url == current,
                    icon = CardArt.sport(fixture.sport), key = fixture.url) {
                    fixtureKey = fixture.url
                    fixtureScroll = scroll.scrollY
                    feeds(Channel(fixture.title, fixture.url))
                }
            }
        }
        if (channels.isNotEmpty()) section("CHANNELS", channels, "")
        section("LIVE NOW", schedule.live, "No events are live right now.")
        section("UPCOMING", schedule.upcoming, "No upcoming events.")
        val first = (0 until body.childCount).map { body.getChildAt(it) }.firstOrNull { it.isFocusable }
        val previous = if (restore) fixtureKey?.let { body.findViewWithTag<View>(it) } else null
        val playing = playingMatch?.let { body.findViewWithTag<View>(it) } ?: body.findViewWithTag<View>(current)
        val preferPlaying = !restore && playing != null
        focus(if (preferPlaying) playing else previous ?: playing ?: first,
            if (!preferPlaying && previous != null) fixtureScroll else null, preferTarget = preferPlaying)
        schedule.nextChange?.let { change ->
            val id = request
            val update = Runnable {
                if (isShowing && request == id) {
                    val anchor = visibleAnchor()
                    restoreKey = anchor?.tag as? String
                    restoreOffset = (anchor?.let(::topInBody) ?: 0) - scroll.scrollY
                    val header = currentFocus?.takeIf { it.parent === rail || it.parent === tabs }
                    fixtures(requireNotNull(sport), restore = true)
                    if (header != null) scroll.post { if (isShowing && header.isAttachedToWindow) header.requestFocus() }
                }
            }
            scheduleUpdate = update
            body.postDelayed(update, change - now)
        }
    }

    private fun feeds(match: Channel, refresh: Boolean = false) {
        page = match
        reset(Tab.SPORTS)
        val provider = requireNotNull(selectedProvider)
        val parent = sport?.takeIf { provider == Provider.LIVELEAGUES && it in LiveLeagues.sports }?.let(LiveLeagues::guideUrl)
        load({ provider.feeds(match.url, refresh, parent) }, { feeds(match, refresh = true) }) { items ->
            val offset = body.childCount
            items.forEach { item -> channel(item, match) }
            val playing = body.findViewWithTag<View>(current)
            focus(playing ?: body.getChildAt(offset), preferTarget = playing != null)
        }
    }

    private fun pageTitle() {
        body.addView(host.caption(page?.name ?: sport.orEmpty(), if (page == null) 22 else 20, Color.WHITE, true)
            .apply { pad(this, 12, 4) })
    }

    private fun <T> load(fetch: () -> List<T>, retry: () -> Unit, render: (List<T>) -> Unit) {
        val id = request
        pageTitle()
        val loading = host.caption("Loading…", 16, muted).apply { pad(this, 12, 22) }
        body.addView(loading)
        val loadingTab = if (tv) loading.apply { isFocusable = true } else activeTab()
        loadingTab.requestFocus()
        worker.execute {
            val result = runCatching { fetch() }
            host.runOnUiThread {
                if (!isShowing || request != id || host.isDestroyed) return@runOnUiThread
                keepHeader = currentFocus?.takeUnless { it === loadingTab }
                body.removeView(loading)
                val items = result.getOrNull().orEmpty()
                if (items.isNotEmpty() || (result.isSuccess && page == null)) render(items)
                else {
                    val failure = result.exceptionOrNull()
                    val message = when {
                        failure is LiveTv.Ended -> "This match has finished. Refresh the guide for current broadcasts."
                        failure is ProviderVerification -> "This provider requires browser verification. Try another source."
                        failure is LiveLeagues.Expired -> "This listing has moved or ended. Refresh the guide to check for current events."
                        failure is FootyStreams.NoLinksPublished ->
                            "FootyStreams hasn’t posted any links for this game yet. Try again near the start."
                        failure is FootyStreams.WebPlayerOnly ->
                            "FootyStreams lists a web player for this event. Sports TV can’t play it yet."
                        failure?.formatFailure() == true -> UPDATE_HINT
                        result.isFailure -> "Couldn’t load the guide."
                        else -> "No native feeds available. Check again closer to the start or try another source."
                    }
                    body.addView(host.caption(message, 16, muted).apply { pad(this, 12, 16) })
                    val detail = failure?.failureDetail() ?: when {
                        message == UPDATE_HINT -> "Unrecognized provider response"
                        failure is LiveTv.Ended -> null
                        failure is LiveLeagues.Expired -> null
                        failure is java.io.IOException -> "Provider request failed"
                        else -> null
                    }
                    if (detail != null) body.addView(host.caption(detail, 13, muted).apply { pad(this, 12, 6) })
                    val button = chip("Try again", true, retry)
                    body.addView(button, -1, 48.px())
                    if (keepHeader == null) button.requestFocus()
                }
            }
        }
    }

    private fun row(
        title: String, description: String = "", time: String? = null,
        selected: Boolean = false, playable: Boolean = false, key: String = title,
        unavailable: Boolean = false, logo: Int? = null, icon: Int? = null, sportIcon: Int? = null,
        showStatus: Boolean = false, source: ListingSource? = null, click: () -> Unit
    ) {
        val horizontalInset = 12
        val verticalInset = 5
        val row = AccentFrameLayout(host).apply {
            tag = key
            isSelected = selected
            pad(this, horizontalInset, verticalInset)
            background = if (tv) (body as TvShelf).tileBackground(selected)
                else host.surface(if (selected) AccentTheme.tintedBackground(.10) else Color.TRANSPARENT)
            isFocusable = true
        }
        val name = host.caption(title, if (tv) 16 else 17, Color.WHITE, true).apply {
            tag = tileNameTag
            maxLines = 2
            includeFontPadding = false
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val status = host.caption(if (tv) subtitleText(description, source) else description,
            if (tv) 12 else 14, if (unavailable) 0xffff7878.toInt() else muted).apply {
            if (unavailable) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            maxLines = 2
            if (!tv && source != null) maxWidth = 200.px()
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val hasStatus = (section == Tab.CHANNELS && playable) || showStatus
        if (hasStatus) status.tag = statusTag
        if (tv && source != null) tvSubtitleSources[status] = source
        val sourceLabel = source?.takeUnless { tv }?.let {
            host.caption(it.label, if (tv) 12 else 13, muted).apply {
                tag = sourceTag
                contentDescription = it.description
            }
        }
        val timeLabel = time?.let { host.caption(it, if (tv) 12 else 14, accentText, true) }
        val art = logo ?: icon ?: sportIcon
        val stack = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
        }
        fun artwork(resource: Int) = ImageView(host).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            if (logo != null && art != null) {
                background = host.rounded(if (CardArt.lightPlate(logo)) Color.WHITE else 0xff111725.toInt(), 7)
                pad(this, 5, 4)
            } else if (!tv && art == null) {
                background = host.rounded(0xff242a34.toInt(), 8)
                pad(this, 8, 8)
            }
            TileArtwork.load(this, resource)
        }
        val providerTile = section == Tab.PROVIDERS && source != null
        if (tv) {
            if (art != null) stack.addView(artwork(art), (if (logo == null) 34 else 54).px(), 34.px())
            stack.addView(name, LinearLayout.LayoutParams(-1, -2).apply { if (art != null) topMargin = 3.px() })
            row.addView(stack, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL or Gravity.START))
            if (selected || timeLabel != null || providerTile) {
                val corner = LinearLayout(host).apply {
                    if (providerTile) tag = cornerTag
                    gravity = Gravity.CENTER_VERTICAL
                    if (selected) addView(LiveDot(host), LinearLayout.LayoutParams(9.px(), 9.px()).apply {
                        if (timeLabel != null) marginEnd = 5.px()
                    })
                    timeLabel?.let { addView(it) }
                }
                row.addView(corner, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
                    if (selected || providerTile) topMargin = horizontalInset.px() - verticalInset.px()
                })
            }
        } else {
            row.setPadding(12.px(), 0, 12.px(), 0)
            row.minimumHeight = 60.px()
            stack.addView(name, -1, -2)
        }
        val footer = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.START }
        val separator = host.caption(" · ", if (tv) 12 else 14, muted).apply { tag = separatorTag }
        if (hasStatus && description == checkingLabel) {
            footer.addView(ProgressBar(host, null, android.R.attr.progressBarStyleSmall).apply { tag = checkingTag },
                LinearLayout.LayoutParams(status.lineHeight, status.lineHeight).apply { marginEnd = 5.px() })
        }
        val subtitle = if (tv) subtitleText(description, source) else description
        if (subtitle.isNotBlank() || hasStatus) {
            status.visibility = if (subtitle.isBlank()) View.GONE else View.VISIBLE
            if (tv) footer.addView(status, LinearLayout.LayoutParams(0, -2, 1f))
            else footer.addView(status)
        }
        if (sourceLabel != null) {
            separator.visibility = if (description.isNotBlank()) View.VISIBLE else View.GONE
            footer.addView(separator)
            footer.addView(sourceLabel)
        }
        val footerHeight = maxOf((if (tv) 36 else 42).px(), status.lineHeight * 2 + 3.px())
        if (footer.childCount > 0) stack.addView(footer, -1, -2)
        if (!tv) {
            val content = LinearLayout(host).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 8.px(), 0, 8.px())
            }
            content.addView(artwork(art ?: R.drawable.ic_list_item), 40.px(), 40.px())
            content.addView(stack, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = 12.px() })
            timeLabel?.let { content.addView(it, LinearLayout.LayoutParams(-2, -2).apply { marginStart = 8.px() }) }
            val dot = View(host).apply {
                tag = mobileDotTag
                background = host.rounded(0xffff343e.toInt(), 9)
            }
            row.addView(content, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL).apply {
                marginEnd = 17.px()
            })
            row.addView(dot, FrameLayout.LayoutParams(9.px(), 9.px(), Gravity.CENTER_VERTICAL or Gravity.END))
            updateMobileDot(row)
            row.addView(View(host).apply { setBackgroundColor(0x18ffffff) },
                FrameLayout.LayoutParams(-1, 1, Gravity.BOTTOM).apply { marginStart = 52.px() })
        }
        // Use the same space for every tile, even when a title or footer is short.
        val contentHeight = 34.px() + 3.px() + name.lineHeight * 2 + footerHeight + 10.px()
        val tileHeight = maxOf((if (tv) 128 else 140).px(), contentHeight)
        row.setOnFocusChangeListener { _, focused ->
            if (focused) {
                anchor = row
                if (tv) {
                    heroTitle.text = title
                    heroDetail.text = listOfNotNull(time, description.takeIf { it.isNotBlank() && it != checkingLabel },
                        source?.label).joinToString(" · ").ifBlank { selectedProvider?.title.orEmpty() }
                }
            }
        }
        row.onHighlightChanged = { highlighted ->
            name.setTextColor(if (highlighted) onAccent else Color.WHITE)
            timeLabel?.setTextColor(if (highlighted) onAccent else accentText)
            val offline = status.text.startsWith(Availability.Status.OFFLINE.label)
            status.setTextColor(statusColor(offline, highlighted))
            sourceLabel?.setTextColor(if (highlighted) onAccent else muted)
            separator.setTextColor(if (highlighted) onAccent else muted)
        }
        row.refreshForeground()
        row.setOnClickListener { anchor = row; click() }
        body.addView(row, -1, if (tv) tileHeight else -2)
    }

    // A long guide should never trap a remote user dozens of rows from the tabs.
    private var lastRow: View? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (settingsLayer != null) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) {
            val row = currentFocus
            val key = event.keyCode
            if (tv && row != null) {
                if (row.parent === body && key == KeyEvent.KEYCODE_DPAD_LEFT) return providerHeading.requestFocus()
                if (row.tag is String && (body as TvShelf).move(row, key, activeTab(), backToLiveButton)) return true
                if ((row.parent === rail || row.parent === tabs) && key == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    return anchor?.requestFocus() ?: false
                }
                if (row.parent === rail || row.parent === tabs) {
                    if (key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN) {
                        val controls = rail.getFocusables(View.FOCUS_FORWARD)
                        val step = if (key == KeyEvent.KEYCODE_DPAD_UP) -1 else 1
                        controls.getOrNull(controls.indexOf(row) + step)?.requestFocus()
                        return true
                    }
                    if (key == KeyEvent.KEYCODE_DPAD_LEFT) return true
                    return super.dispatchKeyEvent(event)
                }
            }
            if (row != null && row.parent === body) {
                lastRow = row
                val first = (0 until body.childCount).firstOrNull { body.getChildAt(it).isFocusable }
                if ((key == KeyEvent.KEYCODE_DPAD_LEFT && (!tv || row.left == 0)) ||
                    (key == KeyEvent.KEYCODE_DPAD_UP && (body.indexOfChild(row) == first || tv && first != null && row.top == body.getChildAt(first).top))) {
                    return activeTab().requestFocus()
                }
            }
            if ((row?.parent === tabs || row === activeTab() && tabs.visibility == View.GONE) &&
                key == KeyEvent.KEYCODE_DPAD_DOWN) {
                val target = lastRow?.takeIf { it.parent === body }
                    ?: (0 until body.childCount).map { body.getChildAt(it) }
                        .firstOrNull { it.isFocusable && it.bottom > scroll.scrollY }
                if (target != null) return target.requestFocus()
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun backToList() {
        val activeSport = sport
        when {
            section == Tab.SPORTS && page != null && activeSport != null -> fixtures(activeSport, true)
            section == Tab.SPORTS && (page != null || activeSport != null) -> {
                if (tv && !selectedProvider?.channels.isNullOrEmpty()) {
                    restoreKey = activeSport
                    restoreOffset = 0
                    channelList()
                } else sports(true)
            }
            selectedProvider != null -> providers()
            else -> dismiss()
        }
    }

    @Deprecated("Dialog back navigation")
    override fun onBackPressed() {
        if (settingsLayer != null) {
            host.closeSettingsFromBrowse()
            return
        }
        backToList()
    }
}
