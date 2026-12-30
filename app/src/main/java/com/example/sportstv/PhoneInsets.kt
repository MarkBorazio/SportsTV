package com.example.sportstv

import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.graphics.Insets

/** Keep phone content clear of cutouts, system bars and gesture areas in immersive mode. */
internal fun Window.enablePhoneEdgeToEdge() {
    WindowCompat.setDecorFitsSystemWindows(this, false)
    if (Build.VERSION.SDK_INT >= 28) {
        attributes = attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
}

internal fun View.observePhoneSafeArea(onChanged: (Insets) -> Unit) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
            WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.mandatorySystemGestures())
        onChanged(safe)
        insets
    }
    ViewCompat.requestApplyInsets(this)
}

internal fun View.applyPhoneSafeArea(onChanged: () -> Unit = {}) {
    observePhoneSafeArea { safe ->
        val view = this
        if (view.paddingLeft != safe.left || view.paddingTop != safe.top ||
            view.paddingRight != safe.right || view.paddingBottom != safe.bottom) {
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            view.post(onChanged)
        }
    }
}
