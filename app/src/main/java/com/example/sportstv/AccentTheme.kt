package com.example.sportstv

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import kotlin.math.pow
import kotlin.math.roundToInt

/** Shared accent colors and contrast calculations for the phone and TV interfaces. */
internal object AccentTheme {
    const val DEFAULT = 0xff2364ff.toInt()
    private const val DARK = 0xff101319.toInt()
    private const val BLACK = 0xff000000.toInt()
    private const val WHITE = -1
    private const val PREFS = "appearance"
    private const val KEY = "accent"
    private const val DEFAULT_VERSION = "default_version"
    private const val CURRENT_DEFAULT_VERSION = 1
    var color by mutableIntStateOf(DEFAULT)
        private set

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Apply the new default once to existing installations, then retain future choices.
        val version = prefs.getInt(DEFAULT_VERSION, 0)
        color = migratedColor(prefs.getInt(KEY, DEFAULT), version)
        if (version < CURRENT_DEFAULT_VERSION) {
            prefs.edit().putInt(KEY, color).putInt(DEFAULT_VERSION, CURRENT_DEFAULT_VERSION).apply()
        }
    }

    internal fun migratedColor(saved: Int, version: Int) =
        if (version < CURRENT_DEFAULT_VERSION) DEFAULT else saved or 0xff000000.toInt()

    fun save(context: Context, value: Int) {
        color = value or 0xff000000.toInt()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY, color).apply()
    }

    fun mix(from: Int, to: Int, amount: Double): Int {
        fun channel(shift: Int): Int {
            val a = (from ushr shift) and 255
            val b = (to ushr shift) and 255
            return (a + (b - a) * amount).roundToInt().coerceIn(0, 255)
        }
        return (0xff shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    private fun luminance(color: Int): Double {
        fun linear(shift: Int): Double {
            val v = ((color ushr shift) and 255) / 255.0
            return if (v <= .04045) v / 12.92 else ((v + .055) / 1.055).pow(2.4)
        }
        return .2126 * linear(16) + .7152 * linear(8) + .0722 * linear(0)
    }

    fun contrast(a: Int, b: Int): Double {
        val x = luminance(a) + .05
        val y = luminance(b) + .05
        return maxOf(x, y) / minOf(x, y)
    }

    fun foreground(background: Int) = if (contrast(BLACK, background) >= contrast(WHITE, background)) BLACK else WHITE
    val onColor: Int get() = foreground(color)
    val gradient: IntArray get() {
        val foreground = onColor
        val first = mix(color, if (foreground == WHITE) BLACK else WHITE, .40)
        val second = mix(color, BLACK, .04)
        return intArrayOf(first, if (contrast(second, foreground) >= 4.5) second else color)
    }

    // Accent-colored labels need contrast against the dark cards as well.
    val text: Int get() {
        val background = 0xff292e37.toInt()
        var result = color
        for (step in 1..20) {
            if (contrast(result, background) >= 4.5) break
            result = mix(color, WHITE, step / 20.0)
        }
        return result
    }

    fun tintedBackground(amount: Double) = mix(DARK, color, amount)
    fun hex(value: Int) = "#%06X".format(java.util.Locale.ROOT, value and 0xffffff)
    fun parseHex(input: String): Int? {
        val hex = input.trim().removePrefix("#")
        if (!hex.matches(Regex("[0-9a-fA-F]{6}"))) return null
        return (hex.toInt(16) or 0xff000000.toInt())
    }
}

internal val accent get() = AccentTheme.color
internal val accentText get() = AccentTheme.text
internal val onAccent get() = AccentTheme.onColor

/** Foreground for controls whose focused, pressed or activated fill uses the accent. */
internal fun accentButtonColors(default: Int) = ColorStateList(
    arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf(android.R.attr.state_focused),
        intArrayOf(android.R.attr.state_activated), intArrayOf()),
    intArrayOf(onAccent, onAccent, onAccent, default)
)

/** Explicitly update nested labels when the surface itself gains focus or is pressed. */
internal class AccentFrameLayout(context: Context) : FrameLayout(context) {
    var onHighlightChanged: ((Boolean) -> Unit)? = null
    private var highlighted = false

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        val next = isFocused || isPressed
        if (next != highlighted) {
            highlighted = next
            onHighlightChanged?.invoke(next)
        }
    }

    fun refreshForeground() = onHighlightChanged?.invoke(isFocused || isPressed)
}

internal class AccentLinearLayout(context: Context) : LinearLayout(context) {
    var onHighlightChanged: ((Boolean) -> Unit)? = null
    private var highlighted = false

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        val next = isFocused || isPressed
        if (next != highlighted) {
            highlighted = next
            onHighlightChanged?.invoke(next)
        }
    }
}
