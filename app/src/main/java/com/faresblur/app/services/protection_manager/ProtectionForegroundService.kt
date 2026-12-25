package com.faresblur.app.services.protection_manager

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.faresblur.app.FaresApplication
import com.faresblur.app.core.FLog
import com.faresblur.app.monitoring.ForegroundAppTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The always-on host of the protection stack.
 *
 * It owns nothing heavy itself (capture lives in [ScreenCaptureService](/ keeps
 * the process alive, publishes the status notification, runs a 30 s health check
 * so a silently dead layer becomes visible, and offers the safe recoveries.
 */
class ProtectionForegroundService : Service() {

    companion object {
        const val ACTION_PAUSE = "com.faresblur.app.action.PAUSE"
        const val ACTION_RESUME = "com.faresblur.app.action.RESUME"

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var healthJob: Job? = null
    private val container by lazy { (application as FaresApplication).container }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        FaresNotifications.ensureChannels(this, FaresNotifications.stringsFor(this, container.currentLanguage()))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                scope.launch {
                    container.protectionManager.setEnabled(false)
                    updateNotification(active = false)
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_RESUME -> {
                scope.launch {
                    container.protectionManager.setEnabled(true)
                    updateNotification(active = true)
                }
                return START_STICKY
            }
        }

        isRunning = true
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            FaresNotifications.ID_PROTECTION,
            FaresNotifications.protectionNotification(
                this,
                FaresNotifications.stringsFor(this, container.currentLanguage()),
                active = true,
                detail = null,
            ),
            type,
        )
        startHealthLoop()
        FLog.i(SCOPE, "protection host started")
        return START_STICKY
    }

    private fun startHealthLoop() {
        healthJob?.cancel()
        healthJob = scope.launch {
            while (isActive) {
                runCatching {
                    container.protectionManager.refresh()
                    container.protectionManager.recoverIfPossible()
                }.onFailure { FLog.w(SCOPE, "health tick failed: ${it.message}") }
                delay(30_000L)
            }
        }
    }

    private suspend fun updateNotification(active: Boolean) {
        if (!container.settingsRepository.current().notificationsEnabled) return
        val strings = FaresNotifications.stringsFor(this, container.currentLanguage())
        val snapshot = container.protectionManager.snapshot.value
        val broken = snapshot.layers.filter { it.status != ProtectionManager.LayerStatus.HEALTHY }
        val detail = if (broken.isEmpty()) {
            strings.notifProtectionActive
        } else {
            broken.joinToString(" · ") { "${it.layer.name.lowercase()}: ${it.detail ?: "?"}" }
        }
        runCatching {
            val manager = getSystemService(android.app.NotificationManager::class.java)
            manager?.notify(
                FaresNotifications.ID_PROTECTION,
                FaresNotifications.protectionNotification(this, strings, active, detail),
            )
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep protection alive when the user swipes the app away, as long as the
        // user enabled it deliberately.
        scope.launch {
            if (container.settingsRepository.current().protectionEnabled) {
                container.protectionManager.recoverIfPossible()
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isRunning = false
        ForegroundAppTracker.clear()
        healthJob?.cancel()
        scope.cancel()
        FLog.i(SCOPE, "protection host stopped")
        super.onDestroy()
    }

    private companion object {
        const val SCOPE = "ProtectionService"
    }
}
