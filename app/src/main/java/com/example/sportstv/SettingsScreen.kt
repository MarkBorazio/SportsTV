package com.example.sportstv

import android.app.Dialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.*
import androidx.core.content.pm.PackageInfoCompat

/** Shared, remote- and touch-friendly appearance settings. */
@androidx.media3.common.util.UnstableApi
internal class SettingsScreen(private val host: MainActivity) : Dialog(host) {
    private val initial = accent
    val changed get() = accent != initial
    private val tv = host.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    private lateinit var scroll: ScrollView
    private val presets = listOf(
        "Lime" to AccentTheme.DEFAULT, "Blue" to 0xff64a5ff.toInt(),
        "Cyan" to 0xff42d9d0.toInt(), "Violet" to 0xffb39aff.toInt(),
        "Pink" to 0xffff87bc.toInt(), "Coral" to 0xffff806e.toInt(),
        "Amber" to 0xffffc857.toInt(), "White" to Color.WHITE, "Black" to Color.BLACK
    )

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        render()
    }

    override fun onStart() {
        super.onStart()
        window?.apply {
            setBackgroundDrawableResource(android.R.color.black)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            @Suppress("DEPRECATION")
            decorView.systemUiVisibility = host.window.decorView.systemUiVisibility
        }
    }

    private fun render(focusColor: Int? = null) {
        val oldScroll = if (::scroll.isInitialized) scroll.scrollY else 0
        val outer = FrameLayout(host).apply { setBackgroundColor(0xff101319.toInt()) }
        scroll = ScrollView(host).apply { isFillViewport = true }
        val content = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(host.dp(20), host.dp(20), host.dp(20), host.dp(28))
        }
        scroll.addView(content)
        val width = minOf(host.resources.displayMetrics.widthPixels, host.dp(if (tv) 680 else 600))
        outer.addView(scroll, FrameLayout.LayoutParams(width, -1, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        val header = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(ImageButton(host).apply {
            contentDescription = "Back"
            setImageResource(R.drawable.player_back)
            imageTintList = accentButtonColors(Color.BLACK)
            background = host.surface(Color.WHITE, radius = 24)
            setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12))
            setOnClickListener { dismiss() }
        }, host.dp(48), host.dp(48))
        header.addView(host.caption("Settings", 26, Color.WHITE, true).apply {
            setPadding(host.dp(14), 0, 0, 0)
        })
        content.addView(header, -1, host.dp(52))
        val info = host.packageManager.getPackageInfo(host.packageName, 0)
        content.addView(host.caption("Version ${info.versionName} · Build ${PackageInfoCompat.getLongVersionCode(info)}",
            15, 0xffa5adbb.toInt()).apply { setPadding(0, host.dp(12), 0, host.dp(20)) })
        content.addView(host.caption("Accent color", 21, Color.WHITE, true))
        content.addView(host.caption("Choose a preset or enter a custom RGB color.", 15, 0xffa5adbb.toInt()).apply {
            setPadding(0, host.dp(4), 0, host.dp(12))
        })
        var focusTarget: View? = null
        fun addChoice(label: String, value: Int, custom: Boolean = false) {
            val selected = value == accent && (!custom || presets.none { it.second == accent })
            val row = LinearLayout(host).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isFocusable = true
                background = host.surface(0xff252c35.toInt(), radius = 12)
                setPadding(host.dp(12), 0, host.dp(12), 0)
            }
            val swatch = View(host).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(value)
                    setStroke(host.dp(2), 0xffa5adbb.toInt())
                }
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            row.addView(swatch, host.dp(30), host.dp(30))
            val text = host.caption(label + if (selected) "  ✓" else "", 17, Color.WHITE, true).apply {
                isDuplicateParentStateEnabled = true
                setTextColor(accentButtonColors(if (selected) accentText else Color.WHITE))
                setPadding(host.dp(14), 0, 0, 0)
            }
            row.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
            row.contentDescription = if (selected) "$label, selected" else label
            row.setOnClickListener {
                if (custom) customDialog()
                else choose(value)
            }
            content.addView(row, LinearLayout.LayoutParams(-1, host.dp(48)).apply { bottomMargin = host.dp(5) })
            if (selected) focusTarget = row
        }
        presets.forEach { (name, value) -> addChoice(name, value) }
        addChoice("Custom · ${AccentTheme.hex(accent)}", accent, custom = true)
        setContentView(outer)
        val target = focusTarget
        scroll.post {
            if (focusColor != null) {
                scroll.scrollTo(0, oldScroll)
                if (tv) target?.requestFocus()
            } else if (tv) target?.requestFocus()
        }
    }

    private fun choose(color: Int) {
        AccentTheme.save(host, color)
        render(focusColor = color)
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
        val preview = host.caption("", 16, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
        }
        content.addView(preview, LinearLayout.LayoutParams(-1, host.dp(44)).apply {
            topMargin = host.dp(12); bottomMargin = host.dp(8)
        })
        val hex = EditText(host).apply {
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            filters = arrayOf(InputFilter.LengthFilter(7))
            hint = "#RRGGBB"
            setTextColor(Color.WHITE)
            setHintTextColor(0xffa5adbb.toInt())
            backgroundTintList = android.content.res.ColorStateList.valueOf(accentText)
            contentDescription = "Hex RGB color"
            setText(AccentTheme.hex(accent))
            setSelection(length())
        }
        content.addView(hex, -1, -2)
        var value = accent
        var syncing = false
        val sliders = mutableListOf<SeekBar>()
        val labels = mutableListOf<TextView>()
        val names = listOf("Red", "Green", "Blue")
        fun updatePreview() {
            preview.text = AccentTheme.hex(value)
            preview.background = host.rounded(value, 10).apply { setStroke(host.dp(1), 0xffa5adbb.toInt()) }
            preview.setTextColor(AccentTheme.foreground(value))
        }
        fun fromSliders() {
            value = (0xff shl 24) or (sliders[0].progress shl 16) or
                (sliders[1].progress shl 8) or sliders[2].progress
            syncing = true
            hex.setText(AccentTheme.hex(value))
            hex.setSelection(hex.length())
            syncing = false
            labels.forEachIndexed { i, label -> label.text = "${names[i]}  ${sliders[i].progress}" }
            updatePreview()
        }
        names.forEachIndexed { i, name ->
            val component = (value ushr (16 - i * 8)) and 255
            val label = host.caption("$name  $component", 15, Color.WHITE)
            labels.add(label)
            content.addView(label)
            val slider = SeekBar(host).apply {
                max = 255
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
                        if (fromUser && !syncing) fromSliders()
                    }
                    override fun onStartTrackingTouch(bar: SeekBar?) {}
                    override fun onStopTrackingTouch(bar: SeekBar?) {}
                })
            }
            sliders.add(slider)
            content.addView(slider, -1, host.dp(44))
        }
        hex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (syncing) return
                val parsed = AccentTheme.parseHex(s?.toString().orEmpty()) ?: return
                value = parsed
                syncing = true
                sliders.forEachIndexed { i, slider ->
                    slider.progress = (value ushr (16 - i * 8)) and 255
                    labels[i].text = "${names[i]}  ${slider.progress}"
                }
                syncing = false
                updatePreview()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        updatePreview()
        content.addView(TextView(host).apply { visibility = View.GONE })
        val apply = host.caption("Apply color", 17, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            isFocusable = true
            background = host.surface(0xff252c35.toInt(), radius = 12)
            setTextColor(accentButtonColors(Color.WHITE))
            setOnClickListener {
                val parsed = AccentTheme.parseHex(hex.text.toString())
                if (parsed == null) hex.error = "Enter six hexadecimal digits"
                else {
                    dialog.dismiss()
                    choose(parsed)
                }
            }
        }
        content.addView(apply, LinearLayout.LayoutParams(-1, host.dp(46)).apply { topMargin = host.dp(8) })
        val scroller = ScrollView(host).apply { addView(content) }
        dialog.setContentView(scroller)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setLayout(minOf(host.dp(440), host.resources.displayMetrics.widthPixels - host.dp(28)), -2)
        }
    }
}
