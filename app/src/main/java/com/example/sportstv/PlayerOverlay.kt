package com.example.sportstv

import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView

/** Animates the top and bottom controls without changing the video surface. */
@androidx.media3.common.util.UnstableApi
internal class PlayerOverlay(
    private val video: PlayerView,
    private val top: View,
    private val tv: Boolean,
    private val casting: () -> Boolean
) {
    private val bottom = video.findViewById<View>(androidx.media3.ui.R.id.exo_bottom_bar)
    private val distance = 48 * video.resources.displayMetrics.density
    private var visible = false
    private var hiding = false
    private var held = false
    private var visibleOnDown = false
    private val timeout = Runnable { hide() }

    init {
        // Media3 owns visibility; this controller owns the timeout and edge motion.
        video.controllerShowTimeoutMs = 0
        video.setControllerHideOnTouch(false)
        if (!tv) {
            video.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) visibleOnDown = visible
                false
            }
            video.setOnClickListener {
                if (hiding) reveal()
                else if (visibleOnDown && !casting() && !held) hide()
                else {
                    if (!video.isControllerFullyVisible) video.showController()
                    refreshTimeout()
                }
            }
        }
    }

    fun onVisibilityChanged(isVisible: Boolean) {
        if (isVisible) {
            if (!visible) {
                visible = true
                top.alpha = 0f
                top.translationY = -distance
                bottom.alpha = 0f
                bottom.translationY = distance
            }
            reveal()
        } else {
            visible = false
            hiding = false
            video.removeCallbacks(timeout)
            reset()
        }
    }

    private fun reset() {
        for (view in listOf(top, bottom)) {
            view.animate().cancel()
            view.alpha = 1f
            view.translationY = 0f
        }
    }

    private fun reveal() {
        hiding = false
        for (view in listOf(top, bottom)) {
            view.animate().cancel()
            view.animate().alpha(1f).translationY(0f).setDuration(220)
                .setInterpolator(DecelerateInterpolator()).start()
        }
        refreshTimeout()
    }

    fun refreshTimeout() {
        video.removeCallbacks(timeout)
        val player = video.player
        if (visible && !hiding && !held && !(tv && top.hasFocus()) && !casting() &&
            player?.playWhenReady == true && player.playbackState == Player.STATE_READY) {
            video.postDelayed(timeout, 5000)
        }
    }

    fun keepVisible() {
        if (hiding) reveal() else refreshTimeout()
    }

    fun setHeld(value: Boolean) {
        held = value
        keepVisible()
    }

    fun hide() {
        video.removeCallbacks(timeout)
        if (!visible || hiding || held || casting()) return
        hiding = true
        top.animate().cancel()
        bottom.animate().cancel()
        top.animate().alpha(0f).translationY(-distance).setDuration(180)
            .setInterpolator(AccelerateInterpolator()).start()
        bottom.animate().alpha(0f).translationY(distance).setDuration(180)
            .setInterpolator(AccelerateInterpolator()).withEndAction {
                if (hiding) {
                    video.hideController()
                    if (tv) video.requestFocus()
                }
            }.start()
    }

    fun close() {
        video.removeCallbacks(timeout)
        reset()
        if (!tv) {
            video.setOnTouchListener(null)
            video.setOnClickListener(null)
        }
    }
}
