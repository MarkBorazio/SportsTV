package com.example.sportstv

import android.content.Context
import android.view.KeyEvent
import android.view.View
import androidx.appcompat.widget.AppCompatSeekBar

/** Single RGB increments on taps, with faster repeats during a sustained D-pad hold. */
internal class ColorSeekBar(context: Context) : AppCompatSeekBar(context) {
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val direction = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> -1
            KeyEvent.KEYCODE_DPAD_RIGHT -> 1
            else -> return super.onKeyDown(keyCode, event)
        }
        if (!isEnabled) return super.onKeyDown(keyCode, event)
        val step = if (event.repeatCount == 0) 1 else rgbStepForHold(event.eventTime - event.downTime)
        val sign = if (layoutDirection == View.LAYOUT_DIRECTION_RTL) -direction else direction
        progress = (progress + sign * step).coerceIn(0, max)
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) true
        else super.onKeyUp(keyCode, event)
}

internal fun rgbStepForHold(elapsedMillis: Long) = when {
    elapsedMillis >= 2400 -> 16
    elapsedMillis >= 1600 -> 8
    elapsedMillis >= 900 -> 4
    else -> 1
}
