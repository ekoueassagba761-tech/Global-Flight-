package com.example.ui

import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.Collections
import java.util.WeakHashMap

object ImmersiveFullscreenHelper {

    private val decorConfiguredWindows: MutableSet<Window> =
        Collections.newSetFromMap(WeakHashMap())

    fun apply(
        window: Window,
        enabled: Boolean = true,
        darkTheme: Boolean = true
    ) {
        if (decorConfiguredWindows.add(window)) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
        }

        // Clear legacy FLAG_FULLSCREEN if present so it cannot fight WindowInsetsControllerCompat
        @Suppress("DEPRECATION")
        if ((window.attributes.flags and WindowManager.LayoutParams.FLAG_FULLSCREEN) != 0) {
            @Suppress("DEPRECATION")
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val targetCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            val layoutParams = window.attributes
            if (layoutParams.layoutInDisplayCutoutMode != targetCutoutMode) {
                layoutParams.layoutInDisplayCutoutMode = targetCutoutMode
                window.attributes = layoutParams
            }
        }

        val decorView = window.decorView
        val controller = WindowCompat.getInsetsController(window, decorView)
        val wantLightBars = !darkTheme
        if (controller.isAppearanceLightStatusBars != wantLightBars) {
            controller.isAppearanceLightStatusBars = wantLightBars
        }
        if (controller.isAppearanceLightNavigationBars != wantLightBars) {
            controller.isAppearanceLightNavigationBars = wantLightBars
        }

        val targetBehavior = if (enabled) {
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        }
        if (controller.systemBarsBehavior != targetBehavior) {
            controller.systemBarsBehavior = targetBehavior
        }

        val applyVisibility: () -> Unit = {
            val rootInsets = ViewCompat.getRootWindowInsets(decorView)
            val statusVisible = rootInsets?.isVisible(WindowInsetsCompat.Type.statusBars())
            val navVisible = rootInsets?.isVisible(WindowInsetsCompat.Type.navigationBars())
            if (enabled) {
                if (rootInsets == null || statusVisible == true || navVisible == true) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }
            } else {
                if (rootInsets == null || statusVisible == false || navVisible == false) {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }

        if (decorView.isAttachedToWindow) {
            applyVisibility()
        } else {
            decorView.post {
                if (decorView.isAttachedToWindow) {
                    applyVisibility()
                }
            }
        }
    }
}
