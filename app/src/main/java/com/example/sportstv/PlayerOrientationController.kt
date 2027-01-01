package com.example.sportstv

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.OrientationEventListener

/** A manual rotation lasts until the phone reaches that orientation, then follows Android again. */
internal class PlayerOrientationController(private val activity: Activity) {
    private var target: Int? = null
    private var physical = Configuration.ORIENTATION_UNDEFINED
    private var started = false
    private var observing = false
    private val sensor = object : OrientationEventListener(activity) {
        override fun onOrientationChanged(angle: Int) {
            if (angle == ORIENTATION_UNKNOWN) return
            physical = when (angle) {
                in 60..120, in 240..300 -> Configuration.ORIENTATION_LANDSCAPE
                in 0..30, in 150..210, in 330..359 -> Configuration.ORIENTATION_PORTRAIT
                else -> Configuration.ORIENTATION_UNDEFINED
            }
            releaseWhenAligned()
        }
    }
    private val rotationSetting = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = releaseWhenAligned()
    }

    fun toggle() {
        val next = if (activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
            Configuration.ORIENTATION_PORTRAIT else Configuration.ORIENTATION_LANDSCAPE
        target = next
        physical = Configuration.ORIENTATION_UNDEFINED
        observe()
        activity.requestedOrientation = if (next == Configuration.ORIENTATION_LANDSCAPE)
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }

    fun start() {
        started = true
        observe()
        releaseWhenAligned()
    }

    fun stop() {
        started = false
        unobserve()
    }

    fun configurationChanged() = releaseWhenAligned()

    private fun observe() {
        if (!started || target == null || observing) return
        observing = true
        if (sensor.canDetectOrientation()) sensor.enable()
        activity.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, rotationSetting
        )
    }

    private fun unobserve() {
        if (!observing) return
        observing = false
        sensor.disable()
        activity.contentResolver.unregisterContentObserver(rotationSetting)
    }

    private fun releaseWhenAligned() {
        val desired = target ?: return
        val autoRotate = Settings.System.getInt(
            activity.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0
        ) == 1
        if (!started || !autoRotate || physical != desired ||
            activity.resources.configuration.orientation != desired) return
        target = null
        unobserve()
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}
