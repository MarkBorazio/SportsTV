package com.example.sportstv

import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.graphics.Insets

/** Keep phone content clear of display cutouts and visible system bars. */
internal fun Window.enablePhoneEdgeToEdge() {
    WindowCompat.setDecorFitsSystemWindows(this, false)
    if (Build.VERSION.SDK_INT >= 28) {
        attributes = attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
}

/** Show both system bars with portrait Browse or player controls. */
@Suppress("DEPRECATION")
internal fun Window.setPlayerSystemBarsVisible(visible: Boolean) {
    clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
    val flags = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
        (if (visible) 0 else View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION)
    if (decorView.systemUiVisibility != flags) decorView.systemUiVisibility = flags
    statusBarColor = Color.BLACK
    navigationBarColor = Color.BLACK
    if (Build.VERSION.SDK_INT >= 28) navigationBarDividerColor = Color.BLACK
    WindowCompat.getInsetsController(this, decorView).apply {
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = false
    }
    if (Build.VERSION.SDK_INT >= 29) {
        isNavigationBarContrastEnforced = false
        isStatusBarContrastEnforced = false
    }
}

internal fun View.observePhoneSafeArea(onChanged: (Insets) -> Unit) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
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
