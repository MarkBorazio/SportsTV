package com.example.sportstv

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.OrientationEventListener

/** Hand rotation back to Android once the requested physical orientation is stable. */
internal class PlayerOrientationController(private val activity: Activity) {
    private val handler = Handler(Looper.getMainLooper())
    private var target: Int? = null
    private var physical = Configuration.ORIENTATION_UNDEFINED
    private var started = false
    private var observing = false
    private val resumeSystemRotation = Runnable {
        val desired = target ?: return@Runnable
        if (started && physical == desired && activity.resources.configuration.orientation == desired &&
            autoRotateEnabled()) {
            target = null
            stopObserving()
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_USER
        }
    }
    private val sensor = object : OrientationEventListener(activity) {
        override fun onOrientationChanged(angle: Int) {
            // Only hand off near a cardinal orientation. Diagonal and flat
            // positions can fluctuate while the phone is being turned.
            val orientation = when (angle) {
                in 65..115, in 245..295 -> Configuration.ORIENTATION_LANDSCAPE
                in 0..25, in 155..205, in 335..359 -> Configuration.ORIENTATION_PORTRAIT
                else -> Configuration.ORIENTATION_UNDEFINED
            }
            if (orientation != physical) {
                physical = orientation
                reconcile()
            }
        }
    }
    private val rotationSetting = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) = reconcile()
    }

    fun toggle() {
        val next = if (activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
            Configuration.ORIENTATION_PORTRAIT else Configuration.ORIENTATION_LANDSCAPE
        target = next
        activity.requestedOrientation = if (next == Configuration.ORIENTATION_LANDSCAPE)
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        observe()
        reconcile()
    }

    fun start() {
        started = true
        observe()
        reconcile()
    }

    fun stop() {
        started = false
        stopObserving()
    }

    fun configurationChanged() = reconcile()

    private fun autoRotateEnabled() = Settings.System.getInt(
        activity.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0
    ) == 1

    private fun observe() {
        if (!started || target == null || observing) return
        observing = true
        if (sensor.canDetectOrientation()) sensor.enable()
        activity.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, rotationSetting
        )
    }

    private fun stopObserving() {
        handler.removeCallbacks(resumeSystemRotation)
        if (!observing) return
        observing = false
        sensor.disable()
        activity.contentResolver.unregisterContentObserver(rotationSetting)
        physical = Configuration.ORIENTATION_UNDEFINED
    }

    private fun reconcile() {
        handler.removeCallbacks(resumeSystemRotation)
        val desired = target ?: return
        if (started && physical == desired && activity.resources.configuration.orientation == desired &&
            autoRotateEnabled()) {
            // Let Android settle before replacing the temporary orientation.
            handler.postDelayed(resumeSystemRotation, 500)
        }
    }
}
