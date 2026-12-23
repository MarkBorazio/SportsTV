package com.example.sportstv

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.view.ViewGroup

/** Keep tiles as direct children so the menu can restore focus by stable tag. */
internal class TvShelf(context: Context) : ViewGroup(context) {
    private val gap = context.dp(10)
    private val positions = mutableListOf<Pair<Int, Int>>()

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val width = MeasureSpec.getSize(widthSpec)
        val columns = if (width >= context.dp(500)) 3 else 2
        val tileWidth = (width - gap * (columns - 1)).coerceAtLeast(0) / columns
        positions.clear()
        var top = 0
        var col = 0
        var height = 0
        fun advance() {
            top += height + gap
            height = 0
            col = 0
        }
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            val tile = child.tag is String
            if (!tile && col > 0) advance()
            positions.add(col * (tileWidth + gap) to top)
            val h = child.layoutParams.height
            child.measure(MeasureSpec.makeMeasureSpec(if (tile) tileWidth else width, MeasureSpec.EXACTLY),
                if (h > 0) MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
                else MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            height = maxOf(height, child.measuredHeight)
            if (!tile || ++col == columns) advance()
        }
        setMeasuredDimension(width, top + height)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        positions.forEachIndexed { index, (x, y) ->
            val v = getChildAt(index)
            v.layout(x, y, x + v.measuredWidth, y + v.measuredHeight)
        }
    }

    fun tileBackground(selected: Boolean): StateListDrawable {
        fun fill(start: Int, end: Int, border: Int) =
            GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(start, end)).apply {
                cornerRadius = context.dp(10).toFloat()
                setStroke(context.dp(2), border)
            }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), fill(0xffdbff9d.toInt(), lime, Color.WHITE))
            addState(intArrayOf(), fill(if (selected) 0xff294933.toInt() else 0xff283042.toInt(),
                0xff171c27.toInt(), if (selected) lime else Color.TRANSPARENT))
        }
    }
}
