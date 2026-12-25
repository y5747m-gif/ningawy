package com.faresblur.app.security

import android.app.Activity
import android.view.WindowManager

/**
 * FARES BLUR protects its own surfaces too: the dashboard, the history and the
 * diagnostics can contain sensitive summaries, so the app window is marked
 * FLAG_SECURE (no screenshots, no screen recording, hidden from Recents
 * thumbnails on supported OEMs).
 */
object ScreenGuard {

    fun enable(activity: Activity) {
        activity.window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
    }

    fun isEnabled(activity: Activity): Boolean =
        (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
}
