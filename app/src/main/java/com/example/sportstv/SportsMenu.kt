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
import android.view.*
import android.widget.*
import java.util.concurrent.ExecutorService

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
    private val select: (String, String?) -> Unit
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
    private var nested = false
    private var previousScroll = 0
    private var previousIndex = 0
    private var cached = emptyList<Channel>()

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
        browse(index, page)
    }

    private fun reset() {
        request++
        lastRow = null
        body.removeAllViews()
        scroll.scrollTo(0, 0)
        footer.visibility = if (section < 0) View.GONE else View.VISIBLE
        tabs.removeAllViews()
        listOf("Channels", "Cricket", "Football").forEachIndexed { index, text ->
            tabs.addView(chip(text, section == index) { browse(index) },
                LinearLayout.LayoutParams(0, -1, 1f))
        }
    }

    private fun browse(index: Int, page: Channel? = null, restore: Boolean = false) {
        section = index
        nested = page != null
        reset()
        if (index == 0) return rows(channels, false)
        if (restore && cached.isNotEmpty()) return rows(cached, false, true)
        if (page == null) cached = emptyList()
        val football = index == 2
        val id = request
        body.addView(host.caption("Loading…", 16, muted).apply { pad(this, 12, 22) })
        tabs.getChildAt(index).requestFocus()
        worker.execute {
            val result = runCatching {
                val html = Sources.readPage(page?.url ?: if (football) Football.schedule else Guide.home)
                when {
                    football && page == null -> Football.listings(html)
                    football -> Football.feeds(page!!.url, html).map { it.first }
                    page == null -> Guide.listings(html)
                    else -> Guide.streams(html)
                }
            }
            host.runOnUiThread {
                if (!isShowing || request != id || host.isDestroyed) return@runOnUiThread
                body.removeAllViews()
                if (page != null) {
                    body.addView(chip("‹   All fixtures") { backToList() }, -1, 48.px())
                    body.addView(host.caption(page.name.substringBefore('\n'), 20, Color.WHITE, true)
                        .apply { pad(this, 12, 12) })
                }
                val items = result.getOrNull().orEmpty()
                if (items.isEmpty()) {
                    val message = when {
                        result.isFailure -> "Couldn’t load the guide. Check your connection."
                        page == null -> "No fixtures available."
                        else -> "No feeds available yet. Check again closer to the start."
                    }
                    body.addView(host.caption(message, 16, muted).apply { pad(this, 12, 16) })
                    val retry = chip("Try again", true) { browse(index, page) }
                    body.addView(retry, -1, 48.px())
                    retry.requestFocus()
                } else {
                    if (page == null) cached = items
                    rows(items, page != null)
                }
            }
        }
    }

    private fun rows(items: List<Channel>, feeds: Boolean, restore: Boolean = false) {
        if (section == 2 && !feeds) {
            body.addView(host.caption("LOCAL TIME", 11, muted, true).apply {
                letterSpacing = .12f
                pad(this, 12, 6)
            })
        }
        val offset = body.childCount
        val active = items.indexOfFirst { it.url == current }
        items.forEachIndexed { index, entry ->
            val selected = index == active
            val row = LinearLayout(host).apply {
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = 58.px()
                pad(this, 12, 10)
                background = host.surface(if (selected) 0xff222f26.toInt() else Color.TRANSPARENT)
                isFocusable = true
            }
            val details = entry.name.substringAfter('\n', "")
            val matchTime = if (!feeds && section == 2) details.substringAfterLast(", ", "") else ""
            val marker = host.caption(if (matchTime.isNotEmpty()) matchTime else if (selected) "●" else (index + 1).toString().padStart(2, '0'),
                13, if (selected) lime else muted, true)
            val name = host.caption(entry.name.substringBefore('\n'), 17, if (selected) lime else Color.WHITE, true)
            val sub = host.caption(if (matchTime.isEmpty()) details else details.substringBeforeLast(", "), 14, muted)
            val end = host.caption(if (section == 0 || feeds) "▶" else "›", if (section == 0 || feeds) 12 else 24, muted)
            if (matchTime.isNotEmpty()) {
                marker.setTextColor(lime)
                marker.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            row.addView(marker, (if (matchTime.isEmpty()) 36 else 54).px(), -2)
            end.setPadding(8.px(), 0, 0, 0)
            val labels = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                addView(name)
                if (sub.text.isNotEmpty()) addView(sub)
            }
            row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(end)
            row.setOnFocusChangeListener { _, focused ->
                name.setTextColor(if (focused) ink else if (selected) lime else Color.WHITE)
                marker.setTextColor(if (focused) ink else if (selected || matchTime.isNotEmpty()) lime else muted)
                sub.setTextColor(if (focused) ink else muted)
                end.setTextColor(if (focused) ink else muted)
            }
            row.setOnClickListener {
                if (section == 0 || feeds) {
                    dismiss()
                    select(entry.url, entry.name)
                } else {
                    previousScroll = scroll.scrollY
                    previousIndex = index
                    browse(section, entry)
                }
            }
            body.addView(row)
        }
        val target = body.getChildAt(offset + if (restore) previousIndex else maxOf(0, active))
        val id = request
        scroll.post {
            if (request == id && isShowing) {
                scroll.scrollTo(0, if (restore) previousScroll else if (feeds || active <= 0) 0 else target.top)
                target.requestFocus()
            }
        }
    }

    private fun manual() {
        section = -1
        nested = true
        reset()
        val input = EditText(host).apply {
            hint = "https://"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            background = host.surface(0xff20242d.toInt(), 0xff344054.toInt())
            pad(this, 14, 14)
            if (channelFor(current) == null && !current.startsWith(Football.matches)) setText(current)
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
                select(value, null)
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
            if (row != null && row.parent === body) {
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

    private fun backToList() = browse(maxOf(0, section), restore = true)

    @Deprecated("Dialog back navigation")
    override fun onBackPressed() {
        if (nested) backToList() else dismiss()
    }
}
