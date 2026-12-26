package com.faresblur.app.services.screen_capture

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.faresblur.app.FaresApplication
import com.faresblur.app.core.FLog
import com.faresblur.app.monitoring.ScreenFrameSource
import com.faresblur.app.services.protection_manager.FaresNotifications
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hosts the MediaProjection session.
 *
 * Ordering matters on Android 14+: the foreground service (type mediaProjection)
 * must be running *before* `getMediaProjection()` is called, otherwise the OS
 * throws a SecurityException. We follow that order exactly and pass the consent
 * result through the intent.
 */
class ScreenCaptureService : Service() {

    companion object {
        const val ACTION_START = "com.faresblur.app.action.CAPTURE_START"
        const val ACTION_STOP = "com.faresblur.app.action.CAPTURE_STOP"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        @Volatile
        var isRunning: Boolean = false
            private set

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        private val _lastStopReason = MutableStateFlow<String?>(null)
        val lastStopReason: StateFlow<String?> = _lastStopReason.asStateFlow()

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            runCatching { context.startForegroundService(intent) }
                .onFailure { FLog.e("ScreenCapture", "start failed: ${it.message}") }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, ScreenCaptureService::class.java).apply { action = ACTION_STOP })
            }
        }
    }

    private val container by lazy { (application as FaresApplication).container }
    private var frameSource: ScreenFrameSource? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                teardown("stopped by user")
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                val strings = FaresNotifications.stringsFor(this, container.currentLanguage())
                FaresNotifications.ensureChannels(this, strings)
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                } else {
                    0
                }
                val foregrounded = runCatching {
                    ServiceCompat.startForeground(
                        this,
                        FaresNotifications.ID_CAPTURE,
                        FaresNotifications.captureNotification(this, strings),
                        type,
                    )
                }.onFailure { FLog.e("ScreenCapture", "startForeground rejected: ${it.message}") }.isSuccess
                if (!foregrounded) {
                    // Without foreground promotion the OS would throw when we
                    // call getMediaProjection(); stop instead of crashing.
                    stopSelf()
                    return START_NOT_STICKY
                }

                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                @Suppress("DEPRECATION")
                val data: Intent? = intent.getParcelableExtra(EXTRA_RESULT_DATA)
                if (resultCode == 0 || data == null) {
                    FLog.e("ScreenCapture", "missing consent payload")
                    stopSelf()
                    return START_NOT_STICKY
                }
                beginCapture(resultCode, data)
            }
        }
        return START_STICKY
    }

    private fun beginCapture(resultCode: Int, data: Intent) {
        val source = ScreenFrameSource(this)
        frameSource = source
        val outcome = source.start(
            resultCode = resultCode,
            data = data,
            listener = { frame -> container.screenPipeline.offer(frame) },
            onStopped = { reason ->
                _lastStopReason.value = reason
                isRunning = false
                _running.value = false
                container.protectionManager.onCaptureStopped(reason)
                teardown(reason)
                stopSelf()
            },
        )
        if (outcome is com.faresblur.app.core.Outcome.Failure) {
            FLog.e("ScreenCapture", "capture failed: ${outcome.reason}")
            container.protectionManager.onCaptureStopped(outcome.reason)
            stopSelf()
            return
        }
        isRunning = true
        _running.value = true
        _lastStopReason.value = null
        FLog.i("ScreenCapture", "capture session active")
    }

    private fun teardown(reason: String) {
        frameSource?.stop()
        frameSource = null
        isRunning = false
        _running.value = false
        container.overlayManager.hide(animate = false)
        FLog.i("ScreenCapture", "session ended: $reason")
    }

    override fun onDestroy() {
        teardown("service destroyed")
        super.onDestroy()
    }
}
