package com.faresblur.app.core

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Small logging facade with an in-memory ring buffer.
 *
 * The buffer powers the in-app diagnostics screen ("what actually happened"),
 * which is how FARES BLUR reports failures instead of showing hardcoded
 * success indicators. Nothing is written to disk and no content description is
 * ever logged: only subsystem names, counters and reason codes.
 */
object FLog {

    private const val TAG = "FaresBlur"
    private const val CAPACITY = 250

    private val ring = ArrayDeque<Entry>(CAPACITY)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    data class Entry(val timestamp: Long, val level: Level, val scope: String, val message: String) {
        fun format(): String = "${timeFormat.format(Date(timestamp))} ${level.tag}/$scope: $message"
    }

    enum class Level(val tag: String) { DEBUG("D"), INFO("I"), WARN("W"), ERROR("E") }

    fun d(scope: String, message: String) = record(Level.DEBUG, scope, message)
    fun i(scope: String, message: String) = record(Level.INFO, scope, message)
    fun w(scope: String, message: String) = record(Level.WARN, scope, message)
    fun e(scope: String, message: String) = record(Level.ERROR, scope, message)

    @Synchronized
    private fun record(level: Level, scope: String, message: String) {
        val entry = Entry(System.currentTimeMillis(), level, scope, message)
        if (ring.size >= CAPACITY) ring.removeFirst()
        ring.addLast(entry)
        when (level) {
            Level.DEBUG -> Log.d(TAG, "[$scope] $message")
            Level.INFO -> Log.i(TAG, "[$scope] $message")
            Level.WARN -> Log.w(TAG, "[$scope] $message")
            Level.ERROR -> Log.e(TAG, "[$scope] $message")
        }
    }

    @Synchronized
    fun snapshot(limit: Int = 120): List<String> =
        ring.takeLast(limit).map { it.format() }

    @Synchronized
    fun clear() = ring.clear()
}
