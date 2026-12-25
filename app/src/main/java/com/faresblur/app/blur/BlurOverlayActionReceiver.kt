package com.faresblur.app.blur

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.faresblur.app.FaresApplication
import com.faresblur.app.core.FLog

/**
 * Handles "show for 10 seconds" / "hide" actions coming from the protective
 * overlay's notification action or a hardware-free dismissal path.
 */
class BlurOverlayActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? FaresApplication ?: return
        when (intent.action) {
            ACTION_HIDE_OVERLAY -> app.container.overlayManager.hide()
            ACTION_SHOW_TEST_OVERLAY -> app.container.overlayManager.show(
                snapshot = null,
                intensity = BlurIntensity.of(app.container.settingsRepository.let { 72 }),
                reason = BlurOverlayManager.OverlayReason.MANUAL,
                packageName = null,
                blockPage = true,
                autoHideSeconds = 10,
            )
        }
        FLog.i("OverlayReceiver", "action=${intent.action}")
    }

    companion object {
        const val ACTION_HIDE_OVERLAY = "com.faresblur.app.action.HIDE_OVERLAY"
        const val ACTION_SHOW_TEST_OVERLAY = "com.faresblur.app.action.SHOW_TEST_OVERLAY"
    }
}
