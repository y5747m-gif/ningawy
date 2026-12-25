package com.faresblur.app.permissions

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.faresblur.app.services.accessibility.FaresAccessibilityService
import com.faresblur.app.services.screen_capture.ScreenCaptureService

/**
 * Real capability checks. Nothing here is cached or assumed: every call reads
 * the live OS state, which is what makes the dashboard trustworthy after the
 * user revokes a permission in system settings.
 */
class PermissionInspector(private val context: Context) {

    fun snapshot(): CapabilitySnapshot = CapabilitySnapshot(
        capabilities = CapabilityKind.entries.map { kind ->
            CapabilityStatus(kind, isGranted(kind), detailFor(kind))
        },
    )

    fun isGranted(kind: CapabilityKind): Boolean = when (kind) {
        CapabilityKind.NOTIFICATIONS -> NotificationManagerCompat.from(context).areNotificationsEnabled()
        CapabilityKind.OVERLAY -> Settings.canDrawOverlays(context)
        CapabilityKind.ACCESSIBILITY -> isAccessibilityServiceEnabled()
        CapabilityKind.VPN_CONSENT -> VpnService.prepare(context) == null
        CapabilityKind.SCREEN_CAPTURE -> ScreenCaptureService.isRunning
        CapabilityKind.BATTERY_UNRESTRICTED -> isIgnoringBatteryOptimizations()
        CapabilityKind.USAGE_ACCESS -> hasUsageStatsAccess()
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(context, FaresAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return enabled.split(':').any { entry ->
            ComponentName.unflattenFromString(entry)?.let { component ->
                component.packageName == expected.packageName && component.className == expected.className
            } ?: false
        }
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun hasUsageStatsAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Intents the wizard uses for the capabilities that can be granted directly. */
    fun settingsIntent(kind: CapabilityKind): Intent? = when (kind) {
        CapabilityKind.OVERLAY -> Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )

        CapabilityKind.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

        CapabilityKind.USAGE_ACCESS -> Intent(
            Settings.ACTION_USAGE_ACCESS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        )

        CapabilityKind.BATTERY_UNRESTRICTED -> Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        )

        CapabilityKind.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }

        CapabilityKind.VPN_CONSENT, CapabilityKind.SCREEN_CAPTURE -> null
    }

    private fun detailFor(kind: CapabilityKind): String? = when (kind) {
        CapabilityKind.ACCESSIBILITY -> if (isAccessibilityServiceEnabled()) {
            "Foreground app tracking active"
        } else {
            "Not enabled in Accessibility settings"
        }

        CapabilityKind.SCREEN_CAPTURE -> if (ScreenCaptureService.isRunning) {
            "Capture session running"
        } else {
            "Session not running (Android requires per-session consent)"
        }

        CapabilityKind.VPN_CONSENT -> if (VpnService.prepare(context) == null) {
            "Consent previously granted"
        } else {
            "Consent required for DNS filtering"
        }

        else -> null
    }
}
