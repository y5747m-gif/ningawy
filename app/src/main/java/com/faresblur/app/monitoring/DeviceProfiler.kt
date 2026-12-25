package com.faresblur.app.monitoring

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.faresblur.app.ai.video.DeviceProfile

/**
 * Reads live device conditions that drive the adaptive sampling policy
 * (battery, charging, thermal headroom, RAM class, cores, screen state).
 */
class DeviceProfiler(private val context: Context) {

    fun profile(screenOn: Boolean = true): DeviceProfile {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val battery = readBattery()

        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            runCatching { powerManager.currentThermalStatus }.getOrDefault(0)
        } else {
            0
        }

        return DeviceProfile(
            isLowRamDevice = activityManager?.isLowRamDevice ?: false,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            batteryPercent = battery.first,
            charging = battery.second,
            thermalStatus = thermal,
            screenOn = screenOn,
        )
    }

    private fun readBattery(): Pair<Int, Boolean> {
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val level = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
        val charging = runCatching {
            val intent: Intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: return@runCatching false
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        }.getOrDefault(false)
        return level.coerceIn(0, 100) to charging
    }
}
