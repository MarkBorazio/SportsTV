package com.example.sportstv

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable

/** Extends the player gradients into the unsafe strips around the safe video surface. */
internal class PhoneEdgeScrim(private val size: (Int) -> Int, private val insets: () -> Pair<Int, Int>) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var top = false
    var bottom = false

    fun setVisibleEdges(top: Boolean, bottom: Boolean) {
        if (this.top == top && this.bottom == bottom) return
        this.top = top
        this.bottom = bottom
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val (upper, lower) = insets()
        val height = bounds.height().toFloat()
        if (height <= 0) return
        fun gradient(start: Float, end: Float, colors: IntArray, positions: FloatArray) {
            if (end <= start) return
            paint.shader = LinearGradient(0f, start, 0f, end, colors, positions, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, start, bounds.width().toFloat(), end, paint)
            paint.shader = null
        }
        val shade = 0xef0c1015.toInt()
        val clear = 0x000c1015
        if (top) {
            val end = minOf(height, (upper + size(116)).toFloat())
            gradient(0f, end, intArrayOf(shade, shade, clear),
                floatArrayOf(0f, (upper / end).coerceIn(0f, .99f), 1f))
        }
        if (bottom) {
            val start = maxOf(0f, height - lower - size(100))
            val flat = ((height - lower - start) / (height - start)).coerceIn(0f, 1f)
            gradient(start, height, intArrayOf(clear, shade, shade), floatArrayOf(0f, flat, 1f))
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Android")
    override fun getOpacity() = PixelFormat.OPAQUE
}
