package com.example.sportstv

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.KeyEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout

/** Each rail owns its horizontal position. Vertical navigation remembers the last card per rail. */
internal class TvShelf(context: Context) : LinearLayout(context) {
    init { orientation = VERTICAL }
    private val rails = mutableListOf<LinearLayout>()
    private val remembered = mutableMapOf<LinearLayout, View>()

    fun pack() {
        rails.clear()
        remembered.clear()
        val children = (0 until childCount).map { getChildAt(it) }
        removeAllViews()
        var line: LinearLayout? = null
        for (child in children) {
            if (child.tag !is String) {
                line = null
                addView(child)
                continue
            }
            if (line == null) {
                line = LinearLayout(context)
                rails.add(line)
                val viewport = HorizontalScrollView(context).apply {
                    isHorizontalScrollBarEnabled = false
                    isFocusable = false
                    addView(line)
                }
                addView(viewport, LayoutParams(-1, -2).apply { bottomMargin = context.dp(14) })
            }
            line.addView(child, LayoutParams(context.dp(194), -1).apply { marginEnd = context.dp(12) })
        }
    }

    fun move(card: View, key: Int, sidebar: View): Boolean {
        val line = card.parent as? LinearLayout ?: return false
        val y = rails.indexOf(line)
        if (y < 0) return false
        val x = line.indexOfChild(card)
        remembered[line] = card
        val target = when (key) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (x == 0) sidebar else line.getChildAt(x - 1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> line.getChildAt(x + 1)
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                val step = if (key == KeyEvent.KEYCODE_DPAD_UP) -1 else 1
                val next = rails.getOrNull(y + step) ?: return true
                remembered[next] ?: next.getChildAt(x.coerceAtMost(next.childCount - 1))
            }
            else -> return false
        }
        target?.requestFocus()
        return true
    }

    fun tileBackground(title: String, selected: Boolean): StateListDrawable {
        val colors = intArrayOf(0xff184c61.toInt(), 0xff413770.toInt(), 0xff763440.toInt(),
            0xff195649.toInt(), 0xff263f73.toInt(), 0xff6c412b.toInt())
        fun fill(focused: Boolean) = GradientDrawable(GradientDrawable.Orientation.TR_BL,
            if (focused) intArrayOf(0xffe1ffac.toInt(), lime)
            else intArrayOf(colors[title.hashCode().ushr(1) % colors.size], 0xff151923.toInt())).apply {
            cornerRadius = context.dp(9).toFloat()
            setStroke(context.dp(2), if (focused) Color.WHITE else if (selected) lime else Color.TRANSPARENT)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), fill(true))
            addState(intArrayOf(), fill(false))
        }
    }
}

/** Scalable pitch markings behind the selected title. */
internal class Pitch(context: Context) : View(context) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x457cffbd
        strokeWidth = context.dp(2).toFloat()
    }
    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        canvas.translate(width - h * 1.2f, h * .55f)
        canvas.rotate(-23f)
        canvas.drawCircle(0f, 0f, h * .38f, pen)
        canvas.drawLine(0f, -2*h, 0f, 2*h, pen)
        canvas.drawRect(-1.32f*h, -.83f*h, 1.32f*h, .83f*h, pen)
        canvas.drawRect(.93f*h, -.46f*h, 1.32f*h, .46f*h, pen)
        canvas.drawCircle(0f, 0f, h * .025f, pen)
    }
}
