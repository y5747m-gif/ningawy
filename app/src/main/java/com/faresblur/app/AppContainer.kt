package com.faresblur.app

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.faresblur.app.ai.FaresVisionAi
import com.faresblur.app.ai.VisionModelStore
import com.faresblur.app.ai.text.ExplicitTextClassifier
import com.faresblur.app.blur.BlurOverlayManager
import com.faresblur.app.core.Clock
import com.faresblur.app.core.DefaultFaresDispatchers
import com.faresblur.app.core.FLog
import com.faresblur.app.core.FaresDispatchers
import com.faresblur.app.database.FaresDatabase
import com.faresblur.app.features.social_protection.SocialProtectionRepository
import com.faresblur.app.history.HistoryRepository
import com.faresblur.app.monitoring.DeviceProfiler
import com.faresblur.app.monitoring.ScreenScreeningPipeline
import com.faresblur.app.network.BlocklistRepository
import com.faresblur.app.permissions.PermissionInspector
import com.faresblur.app.security.SecureConfigStore
import com.faresblur.app.services.protection_manager.FaresNotifications
import com.faresblur.app.services.protection_manager.MaintenanceWorker
import com.faresblur.app.services.protection_manager.BlocklistUpdateWorker
import com.faresblur.app.settings.AppLanguage
import com.faresblur.app.settings.SettingsRepository
import com.faresblur.app.ui.i18n.FaresStrings
import com.faresblur.app.ui.i18n.stringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Manual dependency graph (no Hilt): small, explicit, and easy to reason about on
 * a security-sensitive app where every component must be traceable.
 */
class AppContainer(val context: Context) {

    val dispatchers: FaresDispatchers = DefaultFaresDispatchers
    val clock: Clock = Clock.SYSTEM

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: FaresDatabase by lazy { FaresDatabase.get(context) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }
    val secureConfigStore: SecureConfigStore by lazy { SecureConfigStore(context) }
    val modelStore: VisionModelStore by lazy { VisionModelStore(context) }
    val visionAi: FaresVisionAi by lazy { FaresVisionAi(context, modelStore, dispatchers, clock) }
    val textClassifier: ExplicitTextClassifier by lazy { ExplicitTextClassifier() }
    val historyRepository: HistoryRepository by lazy { HistoryRepository(database, dispatchers, clock) }
    val blocklistRepository: BlocklistRepository by lazy {
        BlocklistRepository(context, database, secureConfigStore, dispatchers, clock)
    }

    val permissionInspector: PermissionInspector by lazy { PermissionInspector(context) }
    val deviceProfiler: DeviceProfiler by lazy { DeviceProfiler(context) }

    val overlayManager: BlurOverlayManager by lazy {
        BlurOverlayManager(context, dispatchers) { reason -> strings().overlayCopy(reason) }
    }

    val socialRepository: SocialProtectionRepository by lazy {
        SocialProtectionRepository(context, settingsRepository, dispatchers)
    }

    val screenPipeline: ScreenScreeningPipeline by lazy {
        ScreenScreeningPipeline(
            context = context,
            visionAi = visionAi,
            overlayManager = overlayManager,
            history = historyRepository,
            settingsRepository = settingsRepository,
            profiler = deviceProfiler,
            dispatchers = dispatchers,
        )
    }

    val protectionManager: com.faresblur.app.services.protection_manager.ProtectionManager by lazy {
        com.faresblur.app.services.protection_manager.ProtectionManager(this)
    }

    private val _language = MutableStateFlow(AppLanguage.ARABIC)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun currentLanguage(): AppLanguage = _language.value

    fun strings(): FaresStrings = stringsFor(_language.value)

    fun start() {
        FLog.i("App", "container starting")
        FaresNotifications.ensureChannels(context, strings())
        appScope.launch {
            settingsRepository.settings.collect { settings ->
                _language.value = settings.language
                FaresNotifications.ensureChannels(context, stringsFor(settings.language))
            }
        }
        appScope.launch {
            runCatching { blocklistRepository.ensureSeedLoaded() }
            runCatching { blocklistRepository.rebuildMatcher() }
            runCatching { historyRepository.prune(settingsRepository.current().historyRetentionDays) }
        }
        scheduleWorkers()
    }

    private fun scheduleWorkers() {
        runCatching {
            val manager = WorkManager.getInstance(context)
            val maintenance = PeriodicWorkRequestBuilder<MaintenanceWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            manager.enqueueUniquePeriodicWork(
                MaintenanceWorker.UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                maintenance,
            )
            val blocklist = PeriodicWorkRequestBuilder<BlocklistUpdateWorker>(24, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.UNMETERED)
                        .setRequiresBatteryNotLow(true)
                        .build(),
                )
                .build()
            manager.enqueueUniquePeriodicWork(
                BlocklistUpdateWorker.UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                blocklist,
            )
        }.onFailure { FLog.w("App", "worker scheduling failed: ${it.message}") }
    }

    fun shutdown() {
        runCatching { visionAi.close() }
        runCatching { overlayManager.release() }
        runCatching { screenPipeline.release() }
        appScope.cancel()
    }
}
