package com.faresblur.app

import android.Manifest
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.faresblur.app.core.FLog
import com.faresblur.app.security.ScreenGuard
import com.faresblur.app.services.screen_capture.ScreenCaptureService
import com.faresblur.app.services.vpn.FaresVpnService
import com.faresblur.app.settings.FaresSettings
import com.faresblur.app.ui.FaresActions
import com.faresblur.app.ui.FaresApp
import com.faresblur.app.ui.theme.FaresTheme

/**
 * Single activity host.
 *
 * It owns the two OS consent flows that *must* be user-visible (MediaProjection
 * and VPN), plus the notification permission. Everything else lives behind the
 * Compose navigation graph and the protection services.
 */
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_REQUEST_CAPTURE = "com.faresblur.app.extra.REQUEST_CAPTURE"
    }

    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // FARES BLUR's own screens may contain sensitive summaries.
        ScreenGuard.enable(this)
        container = (application as FaresApplication).container

        setContent {
            val language by container.language.collectAsState()
            val settings by container.settingsRepository.settings.collectAsState(initial = FaresSettings())
            FaresTheme(variant = settings.theme, rtl = language.isRtl) {
                FaresRoot(container)
            }
        }
    }

    @Composable
    private fun FaresRoot(container: AppContainer) {
        val captureLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            val data = result.data
            if (result.resultCode == RESULT_OK && data != null) {
                container.settingsRepository
                ScreenCaptureService.start(this, result.resultCode, data)
                FLog.i("MainActivity", "capture consent granted")
            } else {
                FLog.w("MainActivity", "capture consent denied")
            }
        }

        val vpnLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            if (result.resultCode == RESULT_OK) {
                FaresVpnService.start(this)
            } else {
                FLog.w("MainActivity", "VPN consent denied")
            }
        }

        val notificationLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted -> FLog.i("MainActivity", "notification permission granted=$granted") }

        val settingsLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { }

        val actions = FaresActions(
            requestCapture = {
                val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as android.media.projection.MediaProjectionManager
                runCatching { captureLauncher.launch(manager.createScreenCaptureIntent()) }
                    .onFailure { FLog.e("MainActivity", "capture intent failed: ${it.message}") }
            },
            requestVpn = {
                val prepare = VpnService.prepare(this)
                if (prepare == null) {
                    FaresVpnService.start(this)
                } else {
                    runCatching { vpnLauncher.launch(prepare) }
                        .onFailure { FLog.e("MainActivity", "vpn intent failed: ${it.message}") }
                }
            },
            requestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            openSystemScreen = { intent ->
                runCatching { settingsLauncher.launch(intent) }
                    .onFailure { FLog.e("MainActivity", "cannot open ${intent.action}: ${it.message}") }
            },
        )

        FaresApp(container = container, actions = actions)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_REQUEST_CAPTURE, false)) {
            FLog.i("MainActivity", "capture re-authorisation requested from notification")
        }
    }
}
