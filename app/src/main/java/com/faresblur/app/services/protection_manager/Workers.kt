package com.faresblur.app.services.protection_manager

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.faresblur.app.FaresApplication
import com.faresblur.app.core.FLog
import com.faresblur.app.core.Outcome

/**
 * Periodic housekeeping: prune the local history to the user's retention window,
 * rebuild the domain matcher, re-check service health and attempt the safe
 * recoveries. Runs with a battery-not-low constraint.
 */
class MaintenanceWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FaresApplication ?: return Result.success()
        val container = app.container
        return try {
            val settings = container.settingsRepository.current()
            val removed = container.historyRepository.prune(settings.historyRetentionDays)
            container.blocklistRepository.rebuildMatcher()
            container.protectionManager.refresh()
            container.protectionManager.recoverIfPossible()
            FLog.i(SCOPE, "maintenance done (pruned=$removed)")
            Result.success()
        } catch (error: Exception) {
            FLog.e(SCOPE, "maintenance failed: ${error.message}")
            Result.retry()
        }
    }

    companion object {
        const val UNIQUE_NAME = "fares_maintenance"
        private const val SCOPE = "MaintenanceWorker"
    }
}

/**
 * Downloads the user-configured blocklist. Disabled unless the user turned on
 * "auto update" *and* supplied a source URL — FARES BLUR never phones home on its
 * own.
 */
class BlocklistUpdateWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FaresApplication ?: return Result.success()
        val container = app.container
        val settings = container.settingsRepository.current()
        if (!settings.autoUpdateBlocklists) {
            FLog.d(SCOPE, "skipped: auto update disabled")
            return Result.success()
        }
        val url = container.blocklistRepository.blocklistSourceUrl()
        if (url.isNullOrBlank()) {
            FLog.d(SCOPE, "skipped: no source URL configured")
            return Result.success()
        }
        return when (val outcome = container.blocklistRepository.importFromUrl(url)) {
            is Outcome.Success -> {
                container.protectionManager.refresh()
                Result.success()
            }

            is Outcome.Failure -> {
                FLog.w(SCOPE, "update failed: ${outcome.reason}")
                Result.retry()
            }
        }
    }

    companion object {
        const val UNIQUE_NAME = "fares_blocklist_update"
        private const val SCOPE = "BlocklistWorker"
    }
}
