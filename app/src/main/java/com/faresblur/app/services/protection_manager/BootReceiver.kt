package com.faresblur.app.services.protection_manager

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.faresblur.app.FaresApplication
import com.faresblur.app.core.FLog
import com.faresblur.app.services.vpn.FaresVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Restores user-enabled protection after a reboot or an app update.
 *
 * What can be restored silently: the foreground host and the DNS tunnel (VPN
 * consent survives reboots). What cannot: MediaProjection — Android always
 * requires a fresh, visible consent, so the dashboard asks the user instead of
 * pretending capture resumed.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pending = goAsync()
        val app = context.applicationContext as? FaresApplication ?: run {
            pending.finish()
            return
        }
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val settings = app.container.settingsRepository.current()
                if (!settings.protectionEnabled) {
                    FLog.i(SCOPE, "boot: protection disabled by user, nothing to restore")
                    return@launch
                }
                app.container.protectionManager.startForegroundHost()
                if (settings.websiteFilterEnabled && VpnService.prepare(context) == null) {
                    FaresVpnService.start(context)
                    FLog.i(SCOPE, "boot: DNS tunnel restored")
                } else if (settings.websiteFilterEnabled) {
                    FLog.w(SCOPE, "boot: VPN consent no longer valid, user action required")
                }
                FLog.i(SCOPE, "boot: protection restore attempted")
            } catch (error: Exception) {
                FLog.e(SCOPE, "boot restore failed: ${error.message}")
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val SCOPE = "BootReceiver"
    }
}
