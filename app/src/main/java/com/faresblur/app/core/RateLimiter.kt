package com.faresblur.app.core

import java.util.concurrent.atomic.AtomicLong

/**
 * Token-bucket / interval gate used to throttle expensive work (inference,
 * database writes, notification updates) without dropping the *latest* signal.
 */
class RateLimiter(private val minIntervalMillis: Long) {

    private val last = AtomicLong(Long.MIN_VALUE / 2)

    fun tryAcquire(now: Long = System.currentTimeMillis()): Boolean {
        val previous = last.get()
        if (now - previous < minIntervalMillis) return false
        return last.compareAndSet(previous, now)
    }

    fun reset() {
        last.set(Long.MIN_VALUE / 2)
    }

    fun remainingMillis(now: Long = System.currentTimeMillis()): Long =
        (minIntervalMillis - (now - last.get())).coerceAtLeast(0)
}
