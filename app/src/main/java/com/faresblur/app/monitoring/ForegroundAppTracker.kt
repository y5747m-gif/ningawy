package com.faresblur.app.monitoring

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground application awareness.
 *
 * Primary source: the accessibility service (event-driven, no polling).
 * Fallback: UsageStatsManager snapshot, only if the user granted usage access.
 * If neither is available the pipeline keeps running with `null` — protection is
 * then "every app", which is the safe default, and the dashboard reports that
 * per-app attribution is unavailable instead of faking it.
 */
object ForegroundAppTracker {

    private val _current = MutableStateFlow<String?>(null)
    val current: StateFlow<String?> = _current.asStateFlow()

    @Volatile
    private var lastUpdateAt: Long = 0L

    fun update(packageName: String?) {
        if (packageName.isNullOrBlank()) return
        if (_current.value == packageName) {
            lastUpdateAt = System.currentTimeMillis()
            return
        }
        _current.value = packageName
        lastUpdateAt = System.currentTimeMillis()
    }

    fun clear() {
        _current.value = null
        lastUpdateAt = 0L
    }

    fun isFresh(maxAgeMillis: Long = 90_000L): Boolean =
        _current.value != null && System.currentTimeMillis() - lastUpdateAt <= maxAgeMillis

    fun snapshot(): String? = _current.value
}
