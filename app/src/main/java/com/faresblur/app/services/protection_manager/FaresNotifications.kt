package com.faresblur.app.services.protection_manager

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.faresblur.app.MainActivity
import com.faresblur.app.R
import com.faresblur.app.services.screen_capture.ScreenCaptureService
import com.faresblur.app.services.vpn.FaresVpnService
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.i18n.stringsFor
import com.faresblur.app.settings.AppLanguage

/**
 * Central notification factory. Android 13+ requires the POST_NOTIFICATIONS
 * permission for anything to appear, so callers treat "no notifications" as a
 * reported degradation rather than a silent no-op.
 */
object FaresNotifications {

    const val CHANNEL_PROTECTION = "fares_protection"
    const val CHANNEL_ALERTS = "fares_alerts"

    const val ID_PROTECTION = 1001
    const val ID_CAPTURE = 1002
    const val ID_VPN = 1003
    const val ID_ALERT = 1004

    fun ensureChannels(context: Context, strings: FaresStrings) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val protection = NotificationChannel(
            CHANNEL_PROTECTION,
            strings.notifChannelProtection,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = strings.notifProtectionActive
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        val alerts = NotificationChannel(
            CHANNEL_ALERTS,
            "FARES BLUR alerts",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = strings.notifCaptureStopped
            setShowBadge(true)
        }
        manager.createNotificationChannel(protection)
        manager.createNotificationChannel(alerts)
    }

    fun protectionNotification(
        context: Context,
        strings: FaresStrings,
        active: Boolean,
        detail: String?,
        actionsEnabled: Boolean = true,
    ): Notification {
        val content = Intent(context, MainActivity::class.java)
        val contentPending = PendingIntent.getActivity(
            context,
            0,
            content,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_PROTECTION)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(strings.appName)
            .setContentText(if (active) strings.notifProtectionActive else strings.notifProtectionPaused)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail ?: if (active) strings.notifProtectionActive else strings.notifProtectionPaused))
            .setContentIntent(contentPending)
            .setOngoing(active)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        if (actionsEnabled) {
            val toggle = Intent(context, ProtectionForegroundService::class.java).apply {
                action = if (active) ProtectionForegroundService.ACTION_PAUSE else ProtectionForegroundService.ACTION_RESUME
            }
            val togglePending = PendingIntent.getService(
                context,
                1,
                toggle,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, strings.notifActionStop, togglePending)
        }
        return builder.build()
    }

    fun captureNotification(context: Context, strings: FaresStrings): Notification {
        val content = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_REQUEST_CAPTURE, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_PROTECTION)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(strings.appName)
            .setContentText(strings.healthCapture)
            .setContentIntent(content)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun vpnNotification(context: Context, strings: FaresStrings, rulesCount: Int): Notification {
        val stop = Intent(context, FaresVpnService::class.java).apply { action = FaresVpnService.ACTION_STOP }
        val stopPending = PendingIntent.getService(
            context,
            3,
            stop,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_PROTECTION)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(strings.appName)
            .setContentText(strings.webRules.replace("%1\$d", rulesCount.toString()))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, strings.notifActionStop, stopPending)
            .build()
    }

    fun alertNotification(context: Context, strings: FaresStrings, title: String, body: String): Notification =
        NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

    fun stringsFor(context: Context, language: AppLanguage): FaresStrings = stringsFor(language)

    fun cancel(context: Context, id: Int) {
        runCatching {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(id)
        }
    }

    fun screenCaptureStoppedAlert(context: Context, strings: FaresStrings) =
        alertNotification(context, strings, strings.appName, strings.notifCaptureStopped)

    fun vpnStoppedAlert(context: Context, strings: FaresStrings) =
        alertNotification(context, strings, strings.appName, strings.notifVpnStopped)

    @Suppress("unused")
    private fun captureIntent(context: Context) = Intent(context, ScreenCaptureService::class.java)
}
