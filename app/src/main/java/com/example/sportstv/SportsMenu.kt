package com.example.sportstv

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.InputType
import android.text.Editable
import android.text.TextWatcher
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
    val zoneLabel = zone.id.substringAfterLast('/').replace('_', ' ')
    private val clock = SimpleDateFormat("HH:mm", locale).apply { timeZone = zone }
    private val day = SimpleDateFormat("EEE d MMM", locale).apply { timeZone = zone }
    fun time(millis: Long?) = millis?.let { clock.format(Date(it)) } ?: "—"
    fun date(millis: Long?) = millis?.let { day.format(Date(it)) }
}

internal val lime = 0xffc3fa66.toInt()
private val ink = 0xff101319.toInt()
private val muted = 0xffa5adbb.toInt()
internal fun Context.dp(value: Int) = (resources.displayMetrics.density * value).toInt()

internal fun Context.rounded(color: Int, radius: Int = 14) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

internal fun Context.surface(base: Int, focus: Int = lime, radius: Int = 14) =
    StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), rounded(focus, radius))
        addState(intArrayOf(android.R.attr.state_focused), rounded(focus, radius))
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

internal class SportsMenu(
    private val host: Activity,
    private val worker: ExecutorService,
    private val current: String,
    private val memory: Memory,
    private val select: (String, String?, Channel?) -> Unit
) : Dialog(host, android.R.style.Theme_Material_NoActionBar) {
    var onPanelWidthChanged: (Int) -> Unit = {}
    private val playingSite = Website.forUrl(current)
    private var site: Website? = null
    private var lastSite = playingSite
    private val siteHeading = chip("") { websites() }
    private val wordmark = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
    // Activity-local only. Never write search text, a manual address or a signed URL to disk.
    class Memory {
        var tab = Tab.SITES
        var site: Website? = null
        var sport: String? = null
        var page: Channel? = null
        var query = ""
        var key: String? = null
        var offset = 0
        var fixtureKey: String? = null
    }
    private var restoreKey: String? = null
    private var restoreOffset = 0
    private var anchor: View? = null
    private var fixtureKey: String? = null
    enum class Tab(val title: String) {
        SITES("Websites"), CHANNELS("Channels"), SPORTS("Sports"), SEARCH("Search"), MANUAL("Enter URL")
    }
    private val panel = LinearLayout(host)
    private val body = LinearLayout(host)
    private val scroll = ScrollView(host)
    private val tabs = LinearLayout(host)
    private val footer = chip("＋   Enter URL") { manual() }
    @Volatile private var request = 0
    private var section = Tab.SITES
    private var sport: String? = null
    private var page: Channel? = null
    private var cached = emptyList<Fixture>()
    private var fixtureScroll = 0
    private var sportScroll = 0
    private var fixtureIndex = 0

    private fun Int.px() = host.dp(this)
    private fun pad(view: View, x: Int, y: Int) = view.setPadding(x.px(), y.px(), x.px(), y.px())

    private fun chip(text: String, selected: Boolean = false, click: () -> Unit) =
        host.caption(text, 15, if (selected) lime else muted, true).apply {
            gravity = Gravity.CENTER
            isFocusable = true
            background = host.surface(if (selected) 0xff28332a.toInt() else Color.TRANSPARENT)
            setOnFocusChangeListener { _, focused ->
                setTextColor(if (focused) ink else if (selected) lime else muted)
            }
            setOnClickListener { click() }
        }

    init {
        val root = FrameLayout(host)
        root.setOnClickListener { dismiss() }
        panel.orientation = LinearLayout.VERTICAL
        panel.isClickable = true
        val head = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
        val brand = host.caption("SPORTS", 22, Color.WHITE, true).apply {
            typeface = Typeface.create("sans-serif-black", Typeface.ITALIC)
            letterSpacing = -0.045f
        }
        siteHeading.isSingleLine = true
        siteHeading.ellipsize = android.text.TextUtils.TruncateAt.END
        siteHeading.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        siteHeading.setPadding(10.px(), 0, 8.px(), 0)
        head.addView(siteHeading, LinearLayout.LayoutParams(0, 48.px(), 1f))
        wordmark.addView(brand)
        wordmark.addView(host.caption(" TV", 22, lime).apply { typeface = brand.typeface })
        head.addView(wordmark, LinearLayout.LayoutParams(0, 48.px(), 1f))
        head.addView(chip("↻") { refresh() }.apply {
            textSize = 24f
            contentDescription = "Refresh menu"
        }, 48.px(), 48.px())
        head.addView(chip("×") { dismiss() }.apply {
            contentDescription = "Close"
            textSize = 26f
        }, 48.px(), 48.px())
        panel.addView(head)
        panel.addView(tabs, -1, 48.px())
        body.orientation = LinearLayout.VERTICAL
        scroll.addView(body)
        scroll.isVerticalScrollBarEnabled = false
        scroll.isFocusable = false
        panel.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = 10.px() })
        panel.addView(View(host).apply { setBackgroundColor(0xff292d35.toInt()) }, -1, 1.px())
        panel.addView(footer, -1, 48.px())
        root.addView(panel)
        resize(host.resources.configuration)
        setContentView(root)
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0f)
            setLayout(-1, -1)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            @Suppress("DEPRECATION")
            decorView.systemUiVisibility = host.window.decorView.systemUiVisibility
        }
    }

    fun resize(config: Configuration) {
        val wide = config.screenWidthDp > config.screenHeightDp
        val compact = config.screenHeightDp < 440
        panel.background = host.rounded(ink, if (wide) 0 else 26)
        val margin = if (compact) 12 else 20
        panel.setPadding(margin.px(), (if (compact) 4 else 16).px(), margin.px(), 8.px())
        val width = if (wide) minOf(430, config.screenWidthDp * 3 / 4).px() else -1
        onPanelWidthChanged(width.coerceAtLeast(0))
        panel.layoutParams = FrameLayout.LayoutParams(width, -1, Gravity.END).apply {
            if (!wide) topMargin = (config.screenHeightDp / 10).px()
        }
    }

    fun display(index: Int, page: Channel? = null) {
        resize(host.resources.configuration)
        show()
        if (page != null) {
            site = Website.forUrl(page.url)
            if (site != null) return feeds(page)
        }
        if (index == 1) {
            site = playingSite?.takeIf { it.sports.isNotEmpty() }
                ?: Website.entries.firstOrNull { it.sports.isNotEmpty() }
            if (site != null) return sports()
        }
        restore()
    }

    private fun rememberMenu() {
        memory.tab = section
        memory.site = site
        memory.sport = sport
        memory.page = page
        memory.fixtureKey = fixtureKey
        memory.query = (body.getChildAt(0) as? EditText)?.text?.toString().orEmpty()
        val item = visibleAnchor()
        if (item != null || restoreKey == null) {
            memory.key = item?.tag as? String
            memory.offset = (item?.top ?: 0) - scroll.scrollY
        }
    }

    private fun visibleAnchor(): View? {
        fun visible(v: View) = v.parent === body && v.tag is String &&
            v.bottom > scroll.scrollY && v.top < scroll.scrollY + scroll.height
        return anchor?.takeIf(::visible)
            ?: (0 until body.childCount).asSequence().map { body.getChildAt(it) }.firstOrNull(::visible)
    }

    private fun restore() {
        site = memory.site
        sport = memory.sport
        fixtureKey = memory.fixtureKey
        restoreKey = memory.key
        restoreOffset = memory.offset
        val match = memory.page
        val category = memory.sport
        when (memory.tab) {
            Tab.SITES -> websites()
            Tab.CHANNELS -> channelList()
            Tab.SEARCH -> search(memory.query)
            Tab.MANUAL -> manual(memory.query)
            Tab.SPORTS -> when {
                match != null -> feeds(match)
                category != null -> fixtures(category)
                else -> sports()
            }
        }
    }

    private fun refresh() {
        rememberMenu()
        cached = emptyList()
        Availability.invalidate()
        restore()
        if (section != Tab.CHANNELS) {
            val id = request
            Availability.check(channels, { request == id }) {
                host.runOnUiThread {
                    if (isShowing && id == request && section == Tab.SEARCH) {
                        rememberMenu()
                        restore()
                    }
                }
            }
        }
        Toast.makeText(host, "Refreshing menu…", Toast.LENGTH_SHORT).show()
    }

    private fun websites() {
        site?.let { lastSite = it }
        site = null
        reset(Tab.SITES)
        heading("BROWSE BY WEBSITE")
        Website.entries.forEachIndexed { index, provider ->
            val detail = listOfNotNull(
                provider.channels.size.takeIf { it > 0 }?.let { if (it == 1) "1 channel" else "$it channels" },
                provider.sports.joinToString().takeIf { provider.sports.size in 1..2 },
                provider.sports.size.takeIf { it > 2 }?.let { "$it sports" }
            ).joinToString("  ·  ")
            val playing = provider == playingSite
            row(provider.title, detail, if (playing) "●" else (index + 1).toString().padStart(2, '0'),
                selected = playing) {
                site = provider
                if (provider.channels.isEmpty()) sports() else channelList()
            }
        }
        focus(body.getChildAt(1 + (lastSite?.ordinal ?: 0)))
    }

    private fun reset(tab: Tab) {
        section = tab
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
        footer.visibility = if (section == Tab.MANUAL) View.GONE else View.VISIBLE
        tabs.removeAllViews()
        val provider = site
        siteHeading.visibility = if (provider == null) View.GONE else View.VISIBLE
        wordmark.visibility = if (provider == null) View.VISIBLE else View.GONE
        siteHeading.text = "‹   ${provider?.title.orEmpty()}"
        siteHeading.contentDescription = "All websites"
        val available = buildList {
            if (provider == null) add(Tab.SITES)
            if (!provider?.channels.isNullOrEmpty()) add(Tab.CHANNELS)
            if (!provider?.sports.isNullOrEmpty()) add(Tab.SPORTS)
            if (provider == null || provider.channels.isNotEmpty()) add(Tab.SEARCH)
        }
        for (item in available) {
            val button = chip(item.title, item == section) {
                when (item) {
                    Tab.SITES -> websites()
                    Tab.CHANNELS -> channelList()
                    Tab.SPORTS -> sports()
                    Tab.SEARCH -> search()
                    Tab.MANUAL -> manual()
                }
            }
            button.tag = item
            tabs.addView(button, LinearLayout.LayoutParams(0, -1, 1f))
        }
    }

    private fun activeTab() = tabs.findViewWithTag<View>(section) ?: tabs.getChildAt(0)

    private fun heading(text: String) {
        body.addView(host.caption(text, 11, muted, true).apply {
            letterSpacing = .10f
            pad(this, 12, 6)
        })
    }

    private fun focus(target: View?, scrollY: Int? = null) {
        val key = restoreKey
        restoreKey = null
        val saved = key?.let { body.findViewWithTag<View>(it) }
        val destination = saved ?: target
        val offset = restoreOffset
        val id = request
        scroll.post {
            if (request == id && isShowing && destination != null && destination.parent === body) {
                val y = if (saved != null) saved.top - offset else scrollY ?: destination.top
                scroll.scrollTo(0, y)
                destination.requestFocus()
                anchor = destination
            }
        }
    }

    override fun dismiss() {
        if (isShowing) rememberMenu()
        request++
        super.dismiss()
    }

    private fun channelList() {
        reset(Tab.CHANNELS)
        val items = requireNotNull(site).channels
        fun render(sorted: List<Channel>, target: String?, initial: Boolean) {
            body.removeAllViews()
            heading("CHANNEL FEEDS   ·   ${items.size}")
            sorted.forEachIndexed { index, item -> channel(item, index) }
            if (initial || target != null) {
                val index = sorted.indexOfFirst { it.url == target }.coerceAtLeast(0)
                focus(body.getChildAt(1 + index), if (index == 0) 0 else null)
            }
        }
        val original = Availability.sorted(items)
        render(original, current, true)
        val id = request
        Availability.check(items, { request == id }) {
            host.runOnUiThread {
                if (id == request && isShowing) {
                    val previous = visibleAnchor()
                    val focused = previous?.tag as? String
                    restoreKey = focused
                    restoreOffset = (previous?.top ?: 0) - scroll.scrollY
                    lastRow = null
                    render(Availability.sorted(items), focused, false)
                }
            }
        }
    }

    private fun channel(item: Channel, index: Int, from: Channel? = null) {
        val selected = item.url == current
        val marker = if (selected) "●" else (index + 1).toString().padStart(2, '0')
        val provider = site ?: Website.forUrl(item.url)
        val title = provider?.let { item.name.removeSuffix(" · ${it.title}") } ?: item.name
        val detail = listOfNotNull(provider?.title?.takeIf { site == null },
            Availability.status(item).label.takeIf { it.isNotEmpty() }).joinToString(" · ")
        row(title, detail, marker = marker, selected = selected, playable = true, key = item.url) {
            dismiss()
            select(item.url, item.name, from)
        }
    }

    private fun search(query: String = "") {
        reset(Tab.SEARCH)
        val channels = site?.channels ?: Website.entries.flatMap { it.channels }
        val field = EditText(host).apply {
            hint = "Find a channel"
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            background = host.surface(0xff20242d.toInt(), 0xff344054.toInt())
            pad(this, 14, 14)
        }
        body.addView(field)
        fun filter(query: String) {
            body.removeViews(1, body.childCount - 1)
            val matches = Availability.sorted(channels.filter { it.name.contains(query.trim(), ignoreCase = true) })
            if (matches.isEmpty()) heading("NO CHANNELS FOUND")
            matches.forEachIndexed { index, item -> channel(item, index) }
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) { filter(s.toString()) }
        })
        field.setText(query)
        field.setSelection(query.length)
        focus(field, 0)
    }

    private fun sports(restore: Boolean = false) {
        val selected = sport.takeIf { restore }
        sport = null
        page = null
        cached = emptyList()
        reset(Tab.SPORTS)
        val sports = requireNotNull(site).sports
        heading("MATCH GUIDES   ·   ${sports.size}")
        sports.forEachIndexed { index, label ->
            row(label, marker = (index + 1).toString().padStart(2, '0')) {
                sportScroll = scroll.scrollY
                fixtures(label)
            }
        }
        val offset = sports.indexOfFirst { it == selected }.coerceAtLeast(0)
        focus(body.getChildAt(1 + offset), if (restore) sportScroll else 0)
    }

    private fun fixtures(label: String, restore: Boolean = false) {
        if (restore && cached.isEmpty()) restoreKey = fixtureKey
        sport = label
        page = null
        reset(Tab.SPORTS)
        if (restore && cached.isNotEmpty()) {
            backButton()
            return showFixtures(cached, true)
        }
        cached = emptyList()
        val provider = requireNotNull(site)
        load({ provider.fixtures(label) }, { fixtures(label) }) { items ->
            cached = items
            showFixtures(items, false)
        }
    }

    private fun showFixtures(items: List<Fixture>, restore: Boolean) {
        val times = FixtureTimes()
        heading("LOCAL TIME   ·   ${times.zoneLabel}")
        val offset = body.childCount
        items.forEachIndexed { index, fixture ->
            val description = listOfNotNull(
                fixture.league.takeIf { it.isNotBlank() },
                times.date(fixture.startMillis)
            ).joinToString(" · ")
            row(fixture.title, description, times.time(fixture.startMillis), timed = true, key = fixture.url) {
                fixtureKey = fixture.url
                fixtureScroll = scroll.scrollY
                fixtureIndex = index
                feeds(Channel(fixture.title, fixture.url))
            }
        }
        focus(body.getChildAt(offset + if (restore) fixtureIndex else 0), if (restore) fixtureScroll else 0)
    }

    private fun feeds(match: Channel) {
        page = match
        reset(Tab.SPORTS)
        val provider = requireNotNull(site)
        load({ provider.feeds(match.url) }, { feeds(match) }) { items ->
            val offset = body.childCount
            items.forEachIndexed { index, item -> channel(item, index, match) }
            focus(body.getChildAt(offset), 0)
        }
    }

    private fun backButton() {
        val label = if (page == null || sport == null) "‹   All sports" else "‹   $sport"
        body.addView(chip(label) { backToList() }, -1, 48.px())
        body.addView(host.caption(page?.name ?: sport.orEmpty(), if (page == null) 22 else 20, Color.WHITE, true)
            .apply { pad(this, 12, 4) })
    }

    private fun <T> load(fetch: () -> List<T>, retry: () -> Unit, render: (List<T>) -> Unit) {
        val id = request
        backButton()
        val loading = host.caption("Loading…", 16, muted).apply { pad(this, 12, 22) }
        body.addView(loading)
        activeTab().requestFocus()
        worker.execute {
            val result = runCatching { fetch() }
            host.runOnUiThread {
                if (!isShowing || request != id || host.isDestroyed) return@runOnUiThread
                body.removeView(loading)
                val items = result.getOrNull().orEmpty()
                if (items.isNotEmpty()) render(items)
                else {
                    val message = when {
                        result.exceptionOrNull() is FootyStreams.WebPlayerOnly ->
                            "FootyStreams lists a web player for this event. Sports TV can’t play it yet."
                        result.isFailure -> "Couldn’t load the guide. Check your connection."
                        page == null -> "No fixtures available."
                        else -> "No native feeds available. Check again closer to the start or try another source."
                    }
                    body.addView(host.caption(message, 16, muted).apply { pad(this, 12, 16) })
                    val button = chip("Try again", true, retry)
                    body.addView(button, -1, 48.px())
                    button.requestFocus()
                }
            }
        }
    }

    private fun row(
        title: String, description: String = "", marker: String, timed: Boolean = false,
        selected: Boolean = false, playable: Boolean = false, key: String = title, click: () -> Unit
    ) {
        val row = LinearLayout(host).apply {
            tag = key
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = 58.px()
            pad(this, 12, 10)
            background = host.surface(if (selected) 0xff222f26.toInt() else Color.TRANSPARENT)
            isFocusable = true
        }
        val mark = host.caption(marker, 13, if (selected || timed) lime else muted, true)
        val name = host.caption(title, 17, if (selected) lime else Color.WHITE, true)
        val sub = host.caption(description, 14, muted)
        val end = host.caption(if (playable) "▶" else "›", if (playable) 12 else 24, muted)
        row.addView(mark, (if (timed) 54 else 36).px(), -2)
        end.setPadding(8.px(), 0, 0, 0)
        val labels = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            addView(name)
            if (description.isNotBlank()) addView(sub)
        }
        row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(end)
        row.setOnFocusChangeListener { _, focused ->
            if (focused) anchor = row
            name.setTextColor(if (focused) ink else if (selected) lime else Color.WHITE)
            mark.setTextColor(if (focused) ink else if (selected || timed) lime else muted)
            sub.setTextColor(if (focused) ink else muted)
            end.setTextColor(if (focused) ink else muted)
        }
        row.setOnClickListener { anchor = row; click() }
        body.addView(row)
    }

    private fun manual(draft: String? = null) {
        reset(Tab.MANUAL)
        val input = EditText(host).apply {
            hint = "https://"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            background = host.surface(0xff20242d.toInt(), 0xff344054.toInt())
            pad(this, 14, 14)
            if (draft != null) setText(draft)
            else if (channelFor(current) == null && !current.contains("#")) setText(current)
            selectAll()
        }
        body.addView(input)
        val note = host.caption("HTTPS link to HLS, DASH or a media file", 15, muted)
        pad(note, 8, 14)
        body.addView(note)
        body.addView(chip("Play stream", true) {
            val value = input.text.toString().trim()
            if (validSource(value)) {
                dismiss()
                select(value, null, null)
            } else note.setText(R.string.invalid_url)
        }, -1, 48.px())
        input.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO or
            android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        input.setOnEditorActionListener { _, action, _ ->
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_GO) {
                body.getChildAt(2).performClick()
                true
            } else false
        }
        restoreKey = null
        input.requestFocus()
    }

    // A long guide should never trap a remote user dozens of rows from the tabs.
    private var lastRow: View? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && section != Tab.MANUAL) {
            val row = currentFocus
            val key = event.keyCode
            if (row != null && row.parent === body && row !is EditText) {
                lastRow = row
                val first = (0 until body.childCount).firstOrNull { body.getChildAt(it).isFocusable }
                if (key == KeyEvent.KEYCODE_DPAD_LEFT ||
                    (key == KeyEvent.KEYCODE_DPAD_UP && body.indexOfChild(row) == first)) {
                    return activeTab().requestFocus()
                }
                if (key == KeyEvent.KEYCODE_DPAD_RIGHT) return footer.requestFocus()
            }
            if ((row === footer && key == KeyEvent.KEYCODE_DPAD_UP) ||
                (row?.parent === tabs && key == KeyEvent.KEYCODE_DPAD_DOWN)) {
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
            section == Tab.MANUAL || section == Tab.SEARCH -> when {
                site == null -> websites()
                site?.channels.isNullOrEmpty() -> sports()
                else -> channelList()
            }
            section == Tab.SPORTS && page != null && activeSport != null -> fixtures(activeSport, true)
            section == Tab.SPORTS && (page != null || activeSport != null) -> sports(true)
            site != null -> websites()
            else -> dismiss()
        }
    }

    @Deprecated("Dialog back navigation")
    override fun onBackPressed() {
        backToList()
    }
}
