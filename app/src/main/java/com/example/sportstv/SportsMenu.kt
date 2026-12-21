package com.example.sportstv

import android.app.Activity
import android.app.Dialog
import android.content.Context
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
    private val select: (String, String?, Channel?) -> Unit
) : Dialog(host, android.R.style.Theme_Material_NoActionBar) {
    private val config = host.resources.configuration
    private val wide = config.screenWidthDp > config.screenHeightDp
    private val compact = config.screenHeightDp < 440
    private val panel = LinearLayout(host)
    private val body = LinearLayout(host)
    private val scroll = ScrollView(host)
    private val tabs = LinearLayout(host)
    private val footer = chip("＋   Enter URL") { manual() }
    private var request = 0
    private var section = 0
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
        panel.background = host.rounded(ink, if (wide) 0 else 26)
        val margin = if (compact) 12 else 20
        panel.setPadding(margin.px(), (if (compact) 4 else 16).px(), margin.px(), 8.px())
        val head = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
        val brand = host.caption("SPORTS", 22, Color.WHITE, true).apply {
            typeface = Typeface.create("sans-serif-black", Typeface.ITALIC)
            letterSpacing = -0.045f
        }
        head.addView(brand)
        head.addView(host.caption(" TV", 22, lime).apply { typeface = brand.typeface })
        head.addView(Space(host), LinearLayout.LayoutParams(0, 1, 1f))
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
        val width = if (wide) minOf(430, config.screenWidthDp * 3 / 4).px() else -1
        root.addView(panel, FrameLayout.LayoutParams(width, -1, Gravity.END).apply {
            if (!wide) topMargin = (config.screenHeightDp / 10).px()
        })
        setContentView(root)
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(.52f)
            setLayout(-1, -1)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            @Suppress("DEPRECATION")
            decorView.systemUiVisibility = host.window.decorView.systemUiVisibility
        }
    }

    fun display(index: Int, page: Channel? = null) {
        show()
        if (page != null) feeds(page)
        else if (index == 0) channelList() else sports()
    }

    private fun reset(tab: Int) {
        section = tab
        request++
        lastRow = null
        body.removeAllViews()
        scroll.scrollTo(0, 0)
        footer.visibility = if (section < 0) View.GONE else View.VISIBLE
        tabs.removeAllViews()
        listOf("Channels", "Sports", "Search").forEachIndexed { index, text ->
            tabs.addView(chip(text, section == index) {
                when (index) {
                    0 -> channelList()
                    1 -> sports()
                    else -> search()
                }
            }, LinearLayout.LayoutParams(0, -1, 1f))
        }
    }

    private fun heading(text: String) {
        body.addView(host.caption(text, 11, muted, true).apply {
            letterSpacing = .10f
            pad(this, 12, 6)
        })
    }

    private fun focus(target: View?, scrollY: Int? = null) {
        val id = request
        scroll.post {
            if (request == id && isShowing && target != null && target.parent === body) {
                scroll.scrollTo(0, scrollY ?: target.top)
                target.requestFocus()
            }
        }
    }

    private fun channelList() {
        reset(0)
        heading("CHANNEL FEEDS   ·   ${channels.size}")
        val active = channels.indexOfFirst { it.url == current }
        channels.forEachIndexed { index, item -> channel(item, index) }
        focus(body.getChildAt(1 + maxOf(active, 0)), if (active <= 0) 0 else null)
    }

    private fun channel(item: Channel, index: Int, from: Channel? = null) {
        val selected = item.url == current
        val marker = if (selected) "●" else (index + 1).toString().padStart(2, '0')
        val alternate = item.name.endsWith(" · CricGo")
        val title = item.name.removeSuffix(" · CricGo")
        val detail = if (alternate) "CricGo · Alternate feed" else ""
        row(title, detail, marker = marker, selected = selected, playable = true) {
            dismiss()
            select(item.url, item.name, from)
        }
    }

    private fun search() {
        reset(2)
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
            val matches = channels.filter { it.name.contains(query.trim(), ignoreCase = true) }
            if (matches.isEmpty()) heading("NO CHANNELS FOUND")
            matches.forEachIndexed { index, item -> channel(item, index) }
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) { filter(s.toString()) }
        })
        filter("")
        focus(field, 0)
    }

    private fun sports(restore: Boolean = false) {
        val selected = sport.takeIf { restore }
        sport = null
        page = null
        cached = emptyList()
        reset(1)
        heading("MATCH GUIDES   ·   ${Guide.sports.size}")
        Guide.sports.forEachIndexed { index, label ->
            row(label, marker = (index + 1).toString().padStart(2, '0')) {
                sportScroll = scroll.scrollY
                fixtures(label)
            }
        }
        val offset = Guide.sports.indexOfFirst { it == selected }.coerceAtLeast(0)
        focus(body.getChildAt(1 + offset), if (restore) sportScroll else 0)
    }

    private fun fixtures(label: String, restore: Boolean = false) {
        sport = label
        page = null
        reset(1)
        if (restore && cached.isNotEmpty()) {
            backButton()
            return showFixtures(cached, true)
        }
        cached = emptyList()
        load({ Guide.fixtures(label) }, { fixtures(label) }) { items ->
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
            row(fixture.title, description, times.time(fixture.startMillis), timed = true) {
                fixtureScroll = scroll.scrollY
                fixtureIndex = index
                feeds(Channel(fixture.title, fixture.url))
            }
        }
        focus(body.getChildAt(offset + if (restore) fixtureIndex else 0), if (restore) fixtureScroll else 0)
    }

    private fun feeds(match: Channel) {
        page = match
        reset(1)
        load({ Guide.feeds(match.url) }, { feeds(match) }) { items ->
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
        tabs.getChildAt(section).requestFocus()
        worker.execute {
            val result = runCatching { fetch() }
            host.runOnUiThread {
                if (!isShowing || request != id || host.isDestroyed) return@runOnUiThread
                body.removeView(loading)
                val items = result.getOrNull().orEmpty()
                if (items.isNotEmpty()) render(items)
                else {
                    val message = when {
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
        selected: Boolean = false, playable: Boolean = false, click: () -> Unit
    ) {
        val row = LinearLayout(host).apply {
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
            name.setTextColor(if (focused) ink else if (selected) lime else Color.WHITE)
            mark.setTextColor(if (focused) ink else if (selected || timed) lime else muted)
            sub.setTextColor(if (focused) ink else muted)
            end.setTextColor(if (focused) ink else muted)
        }
        row.setOnClickListener { click() }
        body.addView(row)
    }

    private fun manual() {
        reset(-1)
        val input = EditText(host).apply {
            hint = "https://"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            background = host.surface(0xff20242d.toInt(), 0xff344054.toInt())
            pad(this, 14, 14)
            if (channelFor(current) == null && !current.contains("#")) setText(current)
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
        input.requestFocus()
    }

    // A long guide should never trap a remote user dozens of rows from the tabs.
    private var lastRow: View? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && section >= 0) {
            val row = currentFocus
            val key = event.keyCode
            if (row != null && row.parent === body && row !is EditText) {
                lastRow = row
                val first = (0 until body.childCount).firstOrNull { body.getChildAt(it).isFocusable }
                if (key == KeyEvent.KEYCODE_DPAD_LEFT ||
                    (key == KeyEvent.KEYCODE_DPAD_UP && body.indexOfChild(row) == first)) {
                    return tabs.getChildAt(section).requestFocus()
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
            section < 0 -> channelList()
            section == 1 && page != null && activeSport != null -> fixtures(activeSport, true)
            section == 1 && (page != null || activeSport != null) -> sports(true)
            else -> dismiss()
        }
    }

    @Deprecated("Dialog back navigation")
    override fun onBackPressed() {
        backToList()
    }
}
