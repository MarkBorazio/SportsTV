package com.example.sportstv

import android.app.Dialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.*
import androidx.core.content.pm.PackageInfoCompat
import java.util.Locale

/** Shared, remote- and touch-friendly appearance settings. */
@androidx.media3.common.util.UnstableApi
internal class SettingsScreen(private val host: MainActivity) : Dialog(host,
    if (host.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)) 0 else R.style.PhoneSettings) {
    private val initial = accent
    val changed get() = accent != initial
    private val tv = host.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    private lateinit var scroll: ScrollView
    private val presets = listOf(
        "Blue" to AccentTheme.DEFAULT, "Lime" to 0xffc3fa66.toInt(),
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
            if (!tv) enablePhoneEdgeToEdge()
            setBackgroundDrawableResource(android.R.color.black)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            if (!tv) setPlayerSystemBarsVisible(false) else {
                @Suppress("DEPRECATION")
                decorView.systemUiVisibility = host.window.decorView.systemUiVisibility
            }
        }
    }

    private fun render() {
        val oldScroll = if (::scroll.isInitialized) scroll.scrollY else 0
        val outer = FrameLayout(host).apply {
            setBackgroundColor(0xff101319.toInt())
            if (!tv) applyPhoneSafeArea()
        }
        scroll = ScrollView(host).apply { isFillViewport = true }
        val content = LinearLayout(host).apply {
            orientation = LinearLayout.VERTICAL
            val sidePadding = host.dp(if (tv) 48 else 20)
            setPadding(sidePadding, host.dp(20), sidePadding, host.dp(28))
        }
        scroll.addView(content)
        val width = if (tv) -1 else minOf(host.resources.displayMetrics.widthPixels, host.dp(600))
        outer.addView(scroll, FrameLayout.LayoutParams(width, -1, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        val header = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(ImageButton(host).apply {
            contentDescription = "Back"
            setImageResource(R.drawable.player_back)
            imageTintList = accentButtonColors(Color.BLACK)
            background = if (tv) host.surface(Color.WHITE, radius = 24) else host.surface(Color.TRANSPARENT, radius = 8)
            if (!tv) imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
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
                val tile = LinearLayout(host).apply {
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
                tile.addView(host.caption(label + if (selected) " ✓" else "", if (tv) 17 else 15,
                    Color.WHITE, true).apply {
                    gravity = Gravity.CENTER
                    isDuplicateParentStateEnabled = true
                    setTextColor(accentButtonColors(if (selected) accentText else Color.WHITE))
                    setPadding(0, host.dp(4), 0, 0)
                }, -1, -2)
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
        setContentView(outer)
        val target = selectedView
        scroll.post {
            scroll.scrollTo(0, oldScroll)
            if (tv) target?.requestFocus()
        }
    }

    private fun choose(color: Int) {
        AccentTheme.save(host, color)
        render()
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
