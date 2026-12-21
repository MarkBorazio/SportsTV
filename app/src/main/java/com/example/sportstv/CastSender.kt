package com.example.sportstv

import android.content.pm.PackageManager
import androidx.fragment.app.FragmentActivity
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability

/** The Cast receiver requests the media itself. Keep local playback independent of Play Services. */
@androidx.media3.common.util.UnstableApi
class CastSender(private val host: FragmentActivity, private val changed: () -> Unit) {
    private var remote: CastPlayer? = null
    val connected get() = remote?.takeIf { it.isCastSessionAvailable }

    @Suppress("DEPRECATION")
    fun button(): MediaRouteButton? {
        if (host.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(host) != ConnectionResult.SUCCESS
        ) return null
        return try {
            val context = CastContext.getSharedInstance(host)
            val button = MediaRouteButton(host)
            CastButtonFactory.setUpMediaRouteButton(host, button)
            button.setAlwaysVisible(true)
            button.contentDescription = "Cast"
            remote = CastPlayer(context).apply {
                setSessionAvailabilityListener(object : SessionAvailabilityListener {
                    override fun onCastSessionAvailable() = changed()
                    override fun onCastSessionUnavailable() = changed()
                })
            }
            button
        } catch (_: RuntimeException) {
            // Google Cast modules can be absent on otherwise compatible devices.
            null
        }
    }

    fun release() {
        remote?.setSessionAvailabilityListener(null)
        remote?.release()
        remote = null
    }
}
