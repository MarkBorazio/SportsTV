package com.example.sportstv

import android.content.Context
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.KeyEvent
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import kotlin.math.abs

/** Each rail owns its horizontal position. Vertical navigation follows the visible column. */
internal class TvShelf(context: Context) : LinearLayout(context) {
    private val inset = context.dp(28)
    init { orientation = VERTICAL }

    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        if (child !is HorizontalScrollView) {
            val params = child.layoutParams as LayoutParams
            params.setMargins(inset, params.topMargin, inset, params.bottomMargin)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = (MeasureSpec.getSize(widthMeasureSpec) - 2 * inset).coerceAtLeast(1)
        val gap = context.dp(12)
        val columns = (width / context.dp(180)).coerceIn(1, 6)
        val cardWidth = (width - (columns - 1) * gap) / columns
        rails.forEach { line ->
            for (i in 0 until line.childCount) {
                val params = line.getChildAt(i).layoutParams as LayoutParams
                params.width = cardWidth
                params.marginEnd = if (i == line.childCount - 1) 0 else gap
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }
    private val rails = mutableListOf<LinearLayout>()

    private var horizontal: ObjectAnimator? = null
    private var vertical: ObjectAnimator? = null

    fun pack() {
        horizontal?.cancel()
        vertical?.cancel()
        rails.clear()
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
                    setPadding(inset, 0, inset, 0)
                    clipToPadding = false
                    overScrollMode = OVER_SCROLL_NEVER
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
        val target = when (key) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (x == 0) sidebar else line.getChildAt(x - 1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> line.getChildAt(x + 1)
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                val step = if (key == KeyEvent.KEYCODE_DPAD_UP) -1 else 1
                val next = rails.getOrNull(y + step) ?: return true
                // Compare positions on screen because each row can scroll independently.
                horizontal?.end()
                val currentViewport = line.parent as? HorizontalScrollView ?: return false
                val nextViewport = next.parent as? HorizontalScrollView ?: return false
                val center = line.left + card.left + card.width / 2 - currentViewport.scrollX
                val visibleLeft = nextViewport.paddingLeft
                val visibleRight = nextViewport.width - nextViewport.paddingRight
                (0 until next.childCount).asSequence().map(next::getChildAt).filter { child ->
                    val left = next.left + child.left - nextViewport.scrollX
                    val right = left + child.width
                    right > visibleLeft && left < visibleRight
                }.minByOrNull { child ->
                    abs(next.left + child.left + child.width / 2 - nextViewport.scrollX - center)
                } ?: next.getChildAt(x.coerceAtMost(next.childCount - 1))
            }
            else -> return false
        }
        if (target === sidebar) sidebar.requestFocus()
        else if (target != null) reveal(target, true)
        return true
    }

    fun reveal(card: View, animate: Boolean) {
        val line = card.parent as? LinearLayout ?: return
        val viewport = line.parent as? HorizontalScrollView ?: return
        val column = parent as? android.widget.ScrollView ?: return
        horizontal?.end()
        vertical?.cancel()
        val oldX = viewport.scrollX
        val oldY = column.scrollY
        if (animate) card.requestFocus()
        val gap = context.dp(12)
        // The inset affects snap positions, never the drawing bounds during motion.
        val visibleWidth = viewport.width - viewport.paddingLeft - viewport.paddingRight
        val visibleHeight = column.height - column.paddingTop - column.paddingBottom
        val maxX = (line.width - visibleWidth).coerceAtLeast(0)
        val stride = card.width + gap
        val columns = ((visibleWidth + gap) / stride).coerceAtLeast(1)
        val first = ((oldX + stride / 2) / stride).coerceIn(
            line.indexOfChild(card) - columns + 1, line.indexOfChild(card))
        val x = (first * stride).coerceIn(0, maxX)
        val maxY = (height - visibleHeight).coerceAtLeast(0)
        val y = when (line) {
            rails.firstOrNull() -> 0
            rails.lastOrNull() -> maxY
            else -> {
                val heading = getChildAt(indexOfChild(viewport) - 1)
                val top = heading?.top ?: viewport.top
                oldY.coerceIn((viewport.bottom + gap - visibleHeight).coerceAtMost(top), top).coerceIn(0, maxY)
            }
        }
        viewport.scrollTo(x, 0)
        column.scrollTo(0, y)
        if (animate) {
            if (oldX != x) horizontal = slide(viewport, "scrollX", oldX, x)
            if (oldY != y) vertical = slide(column, "scrollY", oldY, y)
        }
    }

    private fun slide(view: View, property: String, from: Int, to: Int) =
        ObjectAnimator.ofInt(view, property, from, to).apply {
            duration = 145
            interpolator = android.view.animation.DecelerateInterpolator()
            start()
        }

    fun tileBackground(selected: Boolean): StateListDrawable {
        fun fill(focused: Boolean) = GradientDrawable(GradientDrawable.Orientation.TR_BL,
            if (focused) intArrayOf(0xffecffc1.toInt(), 0xffb8f461.toInt())
            else intArrayOf(0xff292e37.toInt(), 0xff191d24.toInt())).apply {
            cornerRadius = context.dp(9).toFloat()
            setStroke(context.dp(2), if (focused) Color.WHITE else if (selected) lime else 0x18ffffff)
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

internal class LiveDot(context: Context) : View(context) {
    private val pulse = ObjectAnimator.ofFloat(this, "alpha", 1f, .35f).apply {
        duration = 750
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
    }

    init {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xffff343e.toInt())
        }
        contentDescription = "Now playing"
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        pulse.start()
    }

    override fun onDetachedFromWindow() {
        pulse.cancel()
        super.onDetachedFromWindow()
    }
}
