package com.example.sportstv

import android.app.Dialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.*
import androidx.core.content.pm.PackageInfoCompat
import java.util.Locale

/** Shared, remote- and touch-friendly appearance settings. */
@androidx.media3.common.util.UnstableApi
internal class SettingsScreen(private val host: MainActivity) {
    private val container = FrameLayout(host).apply { isClickable = true }
    private var activeDialog: Dialog? = null
    fun dismissDialog() { activeDialog?.dismiss() }
    private val initial = accent
    val changed get() = accent != initial
    private val tv = host.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    private lateinit var scroll: ScrollView
    private var updatesButton: TextView? = null
    private var firstColor: View? = null
    var onBackFromFirstAction: (() -> Boolean)? = null
    fun focusFirstAction(): Boolean = updatesButton?.requestFocus() == true
    private val presets = listOf(
        "Blue" to AccentTheme.DEFAULT, "Lime" to 0xffc3fa66.toInt(),
        "Cyan" to 0xff42d9d0.toInt(), "Violet" to 0xffb39aff.toInt(),
        "Pink" to 0xffff87bc.toInt(), "Coral" to 0xffff806e.toInt(),
        "Amber" to 0xffffc857.toInt(), "White" to Color.WHITE, "Black" to Color.BLACK
    )

    fun createView(): View {
        render()
        return container
    }

    private fun render(focusSelection: Boolean = false) {
        val oldScroll = if (::scroll.isInitialized) scroll.scrollY else 0
        val outer = FrameLayout(host).apply {
            setBackgroundColor(0xff101319.toInt())
        }
        scroll = ScrollView(host).apply { isFillViewport = true }
        val content = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            val sidePadding = host.dp(if (tv) 48 else 20)
            setPadding(sidePadding, host.dp(20), sidePadding, host.dp(28))
        }
        scroll.addView(content)
        outer.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        val info = host.packageManager.getPackageInfo(host.packageName, 0)
        content.addView(host.caption("Version ${info.versionName} · Build ${BuildNumbers.display(PackageInfoCompat.getLongVersionCode(info))}",
            15, 0xffa5adbb.toInt()).apply { setPadding(0, 0, 0, host.dp(20)) })
        content.addView(host.caption("App updates", 21, Color.WHITE, true).apply {
            setPadding(0, 0, 0, host.dp(10))
        })
        val check = host.caption("Check for updates", 17, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            isFocusable = true
            background = host.surface(0xff252c35.toInt(), radius = 12)
            setTextColor(accentButtonColors(Color.WHITE))
            if (tv) setOnKeyListener { _, key, event ->
                when (key) {
                    android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                            when (key) {
                                android.view.KeyEvent.KEYCODE_DPAD_UP -> onBackFromFirstAction?.invoke()
                                android.view.KeyEvent.KEYCODE_DPAD_DOWN -> firstColor?.requestFocus()
                                else -> Unit
                            }
                        }
                        true
                    }
                    else -> false
                }
            }
            setOnClickListener { host.checkForUpdates() }
        }
        updatesButton = check
        content.addView(check, -1, host.dp(48))
        content.addView(View(host), -1, host.dp(20))
        content.addView(host.caption("Accent color", 21, Color.WHITE, true).apply {
            setPadding(0, 0, 0, host.dp(10))
        })

        val choices = presets + ("Custom" to accent)
        val customSelected = presets.none { it.second == accent }
        val columns = if (tv) 4 else 3
        var selectedView: View? = null
        choices.chunked(columns).forEachIndexed { rowIndex, items ->
            val row = LinearLayout(host).apply { orientation = LinearLayout.HORIZONTAL }
            items.forEachIndexed { column, (label, value) ->
                val custom = rowIndex * columns + column == presets.size
                val selected = if (custom) customSelected else value == accent
                val tile = AccentLinearLayout(host).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    isFocusable = true
                    background = host.surface(0xff252c35.toInt(), radius = 12)
                    contentDescription = if (selected) "$label, selected" else label
                }
                tile.addView(View(host).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(value)
                        setStroke(host.dp(2), 0xffa5adbb.toInt())
                    }
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, host.dp(26), host.dp(26))
                if (rowIndex == 0 && column == 0) firstColor = tile
                if (tv && rowIndex == 0) tile.setOnKeyListener { _, key, event ->
                    if (key != android.view.KeyEvent.KEYCODE_DPAD_UP) false
                    else {
                        if (event.action == android.view.KeyEvent.ACTION_DOWN) check.requestFocus()
                        true
                    }
                }
                val labelView = host.caption(label + if (selected) " ✓" else "", if (tv) 17 else 15,
                    if (selected) accentText else Color.WHITE, true).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, host.dp(4), 0, 0)
                }
                tile.addView(labelView, -1, -2)
                tile.onHighlightChanged = { highlighted ->
                    labelView.setTextColor(if (highlighted) onAccent else if (selected) accentText else Color.WHITE)
                }
                tile.setOnClickListener {
                    if (custom) customDialog()
                    else choose(value)
                }
                row.addView(tile, LinearLayout.LayoutParams(0, host.dp(if (tv) 84 else 74), 1f).apply {
                    setMargins(host.dp(3), host.dp(3), host.dp(3), host.dp(3))
                })
                if (selected) selectedView = tile
            }
            repeat(columns - items.size) {
                row.addView(Space(host), LinearLayout.LayoutParams(0, 1, 1f).apply {
                    setMargins(host.dp(3), 0, host.dp(3), 0)
                })
            }
            content.addView(row, -1, -2)
        }
        container.removeAllViews()
        container.addView(outer, FrameLayout.LayoutParams(-1, -1))
        val target = selectedView
        scroll.post {
            scroll.scrollTo(0, oldScroll)
            if (tv && focusSelection) target?.requestFocus()
        }
    }

    private fun choose(color: Int) {
        AccentTheme.save(host, color)
        render(focusSelection = true)
    }

    private fun customDialog() {
        val dialog = Dialog(host)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val content = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            background = host.rounded(0xff151a21.toInt(), 20)
            setPadding(host.dp(20), host.dp(16), host.dp(20), host.dp(18))
        }
        val header = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(ImageButton(host).apply {
            contentDescription = "Back"
            setImageResource(R.drawable.player_back)
            imageTintList = accentButtonColors(Color.BLACK)
            background = host.surface(Color.WHITE, radius = 24)
            setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12))
            setOnClickListener { dialog.dismiss() }
        }, host.dp(44), host.dp(44))
        header.addView(host.caption("Custom color", 21, Color.WHITE, true).apply {
            setPadding(host.dp(12), 0, 0, 0)
        })
        content.addView(header)
        val preview = host.caption("", 16, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        content.addView(preview, LinearLayout.LayoutParams(-1, host.dp(44)).apply {
            topMargin = host.dp(12); bottomMargin = host.dp(8)
        })
        var value = accent
        val sliders = mutableListOf<SeekBar>()
        val labels = mutableListOf<TextView>()
        val names = listOf("Red", "Green", "Blue")
        fun componentLabel(name: String, component: Int) =
            "$name  $component (#${String.format(Locale.ROOT, "%02X", component)})"
        fun updatePreview() {
            preview.text = AccentTheme.hex(value)
            preview.background = host.rounded(value, 10).apply { setStroke(host.dp(1), 0xffa5adbb.toInt()) }
            preview.setTextColor(AccentTheme.foreground(value))
        }
        fun fromSliders() {
            value = (0xff shl 24) or (sliders[0].progress shl 16) or
                (sliders[1].progress shl 8) or sliders[2].progress
            labels.forEachIndexed { i, label -> label.text = componentLabel(names[i], sliders[i].progress) }
            updatePreview()
        }
        names.forEachIndexed { i, name ->
            val component = (value ushr (16 - i * 8)) and 255
            val label = host.caption(componentLabel(name, component), 15, Color.WHITE)
            labels.add(label)
            content.addView(label)
            val slider = ColorSeekBar(host).apply {
                max = 255
                keyProgressIncrement = 1
                progress = component
                contentDescription = name
                progressTintList = android.content.res.ColorStateList.valueOf(accentText)
                thumbTintList = android.content.res.ColorStateList.valueOf(accentText)
                background = StateListDrawable().apply {
                    addState(intArrayOf(android.R.attr.state_focused), host.rounded(0xff252c35.toInt(), 8)
                        .apply { setStroke(host.dp(2), Color.WHITE) })
                    addState(intArrayOf(), host.rounded(Color.TRANSPARENT, 8))
                }
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                        fromSliders()
                    }
                    override fun onStartTrackingTouch(bar: SeekBar?) {}
                    override fun onStopTrackingTouch(bar: SeekBar?) {}
                })
            }
            sliders.add(slider)
            content.addView(slider, -1, host.dp(44))
        }
        updatePreview()
        val apply = host.caption("Apply color", 17, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            isFocusable = true
            background = host.surface(0xff252c35.toInt(), radius = 12)
            setTextColor(accentButtonColors(Color.WHITE))
            setOnClickListener { dialog.dismiss(); choose(value) }
        }
        content.addView(apply, LinearLayout.LayoutParams(-1, host.dp(46)).apply { topMargin = host.dp(8) })
        dialog.setContentView(ScrollView(host).apply { addView(content) })
        activeDialog = dialog
        dialog.setOnDismissListener { if (activeDialog === dialog) activeDialog = null }
        dialog.setOnShowListener { if (tv) sliders.first().requestFocus() }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.75f)
            setLayout(minOf(host.dp(440), host.resources.displayMetrics.widthPixels - host.dp(28)), -2)
        }
    }
}
