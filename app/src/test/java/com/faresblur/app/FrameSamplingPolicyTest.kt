package com.faresblur.app

import com.faresblur.app.ai.video.DeviceProfile
import com.faresblur.app.ai.video.FrameSamplingPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameSamplingPolicyTest {

    @Test
    fun `low ram devices sample slower than flagships`() {
        val low = FrameSamplingPolicy.plan(DeviceProfile(isLowRamDevice = true, cpuCores = 8))
        val high = FrameSamplingPolicy.plan(DeviceProfile(isLowRamDevice = false, cpuCores = 8))
        assertTrue(low.intervalMillis > high.intervalMillis)
    }

    @Test
    fun `thermal throttling increases the interval`() {
        val cool = FrameSamplingPolicy.plan(DeviceProfile(thermalStatus = 0))
        val hot = FrameSamplingPolicy.plan(DeviceProfile(thermalStatus = 4))
        assertTrue(hot.intervalMillis > cool.intervalMillis)
    }

    @Test
    fun `emergency thermal state pauses inference`() {
        val plan = FrameSamplingPolicy.plan(DeviceProfile(thermalStatus = 6))
        assertTrue(plan.pauseInference)
        assertEquals(FrameSamplingPolicy.MAX_INTERVAL_MS, plan.intervalMillis)
    }

    @Test
    fun `critical battery pauses inference when unplugged`() {
        val plan = FrameSamplingPolicy.plan(DeviceProfile(batteryPercent = 3, charging = false))
        assertTrue(plan.pauseInference)
    }

    @Test
    fun `plugged in device keeps sampling with low battery`() {
        val plan = FrameSamplingPolicy.plan(DeviceProfile(batteryPercent = 12, charging = true))
        assertFalse(plan.pauseInference)
    }

    @Test
    fun `intervals stay inside the documented bounds`() {
        val scenarios = listOf(
            DeviceProfile(isLowRamDevice = true, cpuCores = 2, batteryPercent = 4, thermalStatus = 6),
            DeviceProfile(cpuCores = 16, batteryPercent = 100, thermalStatus = 0, charging = true),
        )
        scenarios.forEach { profile ->
            val plan = FrameSamplingPolicy.plan(profile)
            assertTrue(plan.intervalMillis in FrameSamplingPolicy.MIN_INTERVAL_MS..FrameSamplingPolicy.MAX_INTERVAL_MS)
        }
    }

    @Test
    fun `screen off backs off completely`() {
        val plan = FrameSamplingPolicy.plan(DeviceProfile(screenOn = false))
        assertEquals(FrameSamplingPolicy.MAX_INTERVAL_MS, plan.intervalMillis)
    }
}
