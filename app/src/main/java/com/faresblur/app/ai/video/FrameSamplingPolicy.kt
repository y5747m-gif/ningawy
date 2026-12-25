package com.faresblur.app.ai.video

/**
 * FARES VIDEO GUARD adaptive sampling policy.
 *
 * Screening every frame is impossible on a phone (battery, heat, battery
 * drain, TOCTOU exposure). Instead the pipeline samples at an interval derived
 * from the device class, battery state and thermal pressure, and keeps the blur
 * latched while the last classification was protective — so the interval only
 * controls *detection latency*, never the time content stays exposed.
 *
 * Pure data in / data out: fully unit-tested (see FrameSamplingPolicyTest).
 */
data class DeviceProfile(
    val isLowRamDevice: Boolean = false,
    val cpuCores: Int = 8,
    val batteryPercent: Int = 100,
    val charging: Boolean = false,
    val thermalStatus: Int = 0, // PowerManager.THERMAL_STATUS_*
    val screenOn: Boolean = true,
)

data class SamplingPlan(
    val intervalMillis: Long,
    val reason: String,
    val pauseInference: Boolean = false,
)

object FrameSamplingPolicy {

    const val MIN_INTERVAL_MS = 220L
    const val MAX_INTERVAL_MS = 2_600L

    /** Thermal status values mirror PowerManager.THERMAL_STATUS_* (doze with them as Int). */
    private const val THERMAL_SEVERE = 4
    private const val THERMAL_CRITICAL = 5
    private const val THERMAL_EMERGENCY = 6

    fun plan(profile: DeviceProfile): SamplingPlan {
        if (!profile.screenOn) {
            return SamplingPlan(MAX_INTERVAL_MS, "screen off")
        }
        if (profile.thermalStatus >= THERMAL_EMERGENCY) {
            return SamplingPlan(MAX_INTERVAL_MS, "thermal emergency", pauseInference = true)
        }
        if (profile.batteryPercent <= 5 && !profile.charging) {
            return SamplingPlan(MAX_INTERVAL_MS, "battery critical", pauseInference = true)
        }

        var interval = baseInterval(profile.isLowRamDevice, profile.cpuCores)

        // Battery awareness: below 20% and unplugged we halve the sampling rate.
        if (!profile.charging && profile.batteryPercent <= 20) interval *= 2
        if (!profile.charging && profile.batteryPercent <= 10) interval *= 2

        // Thermal awareness: throttling protection is a hard requirement (§13).
        when {
            profile.thermalStatus >= THERMAL_CRITICAL -> interval *= 3
            profile.thermalStatus >= THERMAL_SEVERE -> interval *= 2
            profile.thermalStatus >= 3 -> interval = (interval * 1.5).toLong() // THROTTLING
        }

        // Continuous video needs the tightest cadence the device can sustain.
        if (profile.charging && profile.thermalStatus < 3) interval = (interval * 0.75).toLong()

        val clamped = interval.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)
        val reason = buildString {
            append(if (profile.isLowRamDevice) "low-ram" else "cores=" + profile.cpuCores)
            append(", battery=").append(profile.batteryPercent)
            append(if (profile.charging) "%+charger" else "%")
            append(", thermal=").append(profile.thermalStatus)
        }
        return SamplingPlan(clamped, reason)
    }

    /** Number of frames to skip after a protective verdict (hold-off window). */
    fun protectiveHoldMillis(plan: SamplingPlan): Long = plan.intervalMillis * 3

    private fun baseInterval(isLowRam: Boolean, cores: Int): Long = when {
        isLowRam -> 1_400L
        cores <= 4 -> 900L
        cores <= 6 -> 650L
        else -> 420L
    }
}
