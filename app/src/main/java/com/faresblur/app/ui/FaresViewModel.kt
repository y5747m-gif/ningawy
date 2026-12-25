package com.faresblur.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.faresblur.app.AppContainer
import com.faresblur.app.ai.VisionEngineStatus
import com.faresblur.app.core.FLog
import com.faresblur.app.core.Outcome
import com.faresblur.app.features.social_protection.InstalledApp
import com.faresblur.app.history.HistorySnapshot
import com.faresblur.app.permissions.CapabilitySnapshot
import com.faresblur.app.services.protection_manager.ProtectionManager
import com.faresblur.app.settings.AppLanguage
import com.faresblur.app.settings.FaresSettings
import com.faresblur.app.settings.Sensitivity
import com.faresblur.app.settings.ThemeVariant
import com.faresblur.app.settings.UncertainBehavior
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The presentation layer for the whole protection session.
 *
 * A single view model is used on purpose: the dashboard, the module screens and
 * the settings all observe one protection state machine, and splitting it would
 * create several sources of truth for something that must be consistent (e.g.
 * "is protection enabled"). Screen-specific view state stays inside each screen.
 */
class FaresViewModel(private val container: AppContainer) : ViewModel() {

    data class SelfTestLine(val label: String, val passed: Boolean, val detail: String)

    data class SelfTestReport(
        val lines: List<SelfTestLine> = emptyList(),
        val finishedAt: Long = 0,
    )

    val settings: StateFlow<FaresSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, FaresSettings())

    val snapshot: StateFlow<ProtectionManager.ProtectionSnapshot> = container.protectionManager.snapshot

    val engineStatus: StateFlow<VisionEngineStatus> = container.visionAi.status

    val history: StateFlow<HistorySnapshot> = container.historyRepository.snapshot(40)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistorySnapshot())

    val installedApps: StateFlow<List<InstalledApp>> = container.socialRepository.installedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val domainRules: StateFlow<Long> = container.blocklistRepository.ruleCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _customDomains = MutableStateFlow<List<String>>(emptyList())
    val customDomains: StateFlow<List<String>> = _customDomains.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val _selfTest = MutableStateFlow(SelfTestReport())
    val selfTest: StateFlow<SelfTestReport> = _selfTest.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _capabilities = MutableStateFlow(CapabilitySnapshot())
    val capabilities: StateFlow<CapabilitySnapshot> = _capabilities.asStateFlow()

    private val _exportedStats = MutableStateFlow<String?>(null)
    val exportedStats: StateFlow<String?> = _exportedStats.asStateFlow()

    init {
        refreshExternalState()
        container.permissionInspector.let { inspector ->
            _capabilities.value = inspector.snapshot()
        }
        viewModelScope.launch {
            settings.collect { loaded ->
                refreshCustomDomains()
                if (loaded.verboseDiagnostics) refreshLogs()
            }
        }
    }

    // ---------------------------------------------------------------- actions

    fun refreshExternalState() {
        viewModelScope.launch {
            container.protectionManager.refresh()
            _capabilities.value = container.permissionInspector.snapshot()
            runCatching { container.socialRepository.refresh() }
            refreshCustomDomains()
        }
    }

    fun setProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.protectionManager.setEnabled(enabled)
            container.protectionManager.refresh()
            _capabilities.value = container.permissionInspector.snapshot()
        }
    }

    fun startVpnTunnel() {
        viewModelScope.launch {
            val started = com.faresblur.app.services.vpn.FaresVpnService.start(container.context)
            if (started) {
                container.settingsRepository.update { it.copy(vpnConsentGranted = true) }
            } else {
                _message.value = "VPN consent required"
            }
            container.protectionManager.refresh()
        }
    }

    fun stopVpnTunnel() {
        com.faresblur.app.services.vpn.FaresVpnService.stop(container.context)
        viewModelScope.launch { container.protectionManager.refresh() }
    }

    fun update(transform: (FaresSettings) -> FaresSettings) {
        viewModelScope.launch {
            container.settingsRepository.update(transform)
            container.protectionManager.refresh()
        }
    }

    fun setLanguage(language: AppLanguage) = update { it.copy(language = language) }

    fun setTheme(theme: ThemeVariant) = update { it.copy(theme = theme) }

    fun setSensitivity(sensitivity: Sensitivity) = update { it.copy(sensitivity = sensitivity) }

    fun setThresholds(explicit: Float, suggestive: Float) = update {
        it.copy(
            sensitivity = Sensitivity.CUSTOM,
            customExplicitThreshold = explicit,
            customSuggestiveThreshold = suggestive,
        )
    }

    fun setBlurIntensity(level: Int) = update { it.copy(blurIntensity = level.coerceIn(0, 100)) }

    fun setUncertainBehavior(behavior: UncertainBehavior) = update { it.copy(uncertainBehavior = behavior) }

    fun toggleApp(packageName: String, enabled: Boolean) {
        viewModelScope.launch { container.socialRepository.setEnabled(packageName, enabled) }
    }

    fun addDomain(raw: String) {
        viewModelScope.launch {
            when (val outcome = container.blocklistRepository.addCustomDomain(raw)) {
                is Outcome.Success -> refreshCustomDomains()
                is Outcome.Failure -> _message.value = outcome.reason
            }
        }
    }

    fun removeDomain(raw: String) {
        viewModelScope.launch {
            container.blocklistRepository.removeCustomDomain(raw)
            refreshCustomDomains()
        }
    }

    fun saveRemoteListUrl(url: String) {
        container.blocklistRepository.setBlocklistSourceUrl(url.ifBlank { null })
        _message.value = "Saved"
    }

    fun currentRemoteUrl(): String? = container.blocklistRepository.blocklistSourceUrl()

    fun importRemoteList() {
        viewModelScope.launch {
            val url = container.blocklistRepository.blocklistSourceUrl()
            if (url.isNullOrBlank()) {
                _message.value = "No list URL configured"
                return@launch
            }
            when (val outcome = container.blocklistRepository.importFromUrl(url)) {
                is Outcome.Success -> {
                    _message.value = "${outcome.value} domains imported"
                    container.protectionManager.refresh()
                }

                is Outcome.Failure -> _message.value = outcome.reason
            }
        }
    }

    fun clearRemoteList() {
        viewModelScope.launch {
            val removed = container.blocklistRepository.clearRemote()
            _message.value = "$removed rules removed"
        }
    }

    fun clearHistory() {
        viewModelScope.launch { container.historyRepository.clearAll() }
    }

    fun exportStats() {
        viewModelScope.launch {
            val stats = container.historyRepository.exportStats()
            _exportedStats.value = container.historyRepository.exportJson(stats)
        }
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch {
            when (val outcome = container.visionAi.importModel(uri)) {
                is Outcome.Success -> _message.value = "Model imported"
                is Outcome.Failure -> _message.value = outcome.reason
            }
        }
    }

    fun importSidecar(uri: Uri) {
        viewModelScope.launch {
            when (val outcome = container.visionAi.importSidecar(uri)) {
                is Outcome.Success -> _message.value = "Label map imported"
                is Outcome.Failure -> _message.value = outcome.reason
            }
        }
    }

    fun clearModel() {
        viewModelScope.launch {
            container.visionAi.clearImportedModel()
            _message.value = "Imported model removed"
        }
    }

    fun refreshLogs() {
        _logs.value = FLog.snapshot(140)
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun clearExportedStats() {
        _exportedStats.value = null
    }

    /**
     * Real self-test: every line comes from a live check, none are hardcoded.
     */
    fun runSelfTest() {
        viewModelScope.launch {
            val lines = mutableListOf<SelfTestLine>()
            val inspector = container.permissionInspector
            val caps = inspector.snapshot()
            lines += SelfTestLine(
                "Overlay permission",
                caps.granted(com.faresblur.app.permissions.CapabilityKind.OVERLAY),
                if (caps.granted(com.faresblur.app.permissions.CapabilityKind.OVERLAY)) "granted" else "missing",
            )
            lines += SelfTestLine(
                "Accessibility service",
                caps.granted(com.faresblur.app.permissions.CapabilityKind.ACCESSIBILITY),
                if (caps.granted(com.faresblur.app.permissions.CapabilityKind.ACCESSIBILITY)) "connected" else "disabled",
            )
            lines += SelfTestLine(
                "DNS tunnel",
                com.faresblur.app.services.vpn.FaresVpnService.isRunning,
                if (com.faresblur.app.services.vpn.FaresVpnService.isRunning) "running" else "stopped",
            )
            lines += SelfTestLine(
                "Capture session",
                com.faresblur.app.services.screen_capture.ScreenCaptureService.isRunning,
                if (com.faresblur.app.services.screen_capture.ScreenCaptureService.isRunning) "running" else "needs consent",
            )
            val engine = container.visionAi.status.value
            lines += SelfTestLine(
                "Vision engine",
                engine.degradedReason == null,
                if (engine.modelLoaded) "TFLite model '${engine.modelName}'" else "heuristic engine (no model file)",
            )
            val rules = runCatching { container.blocklistRepository.matcher().size }.getOrDefault(0)
            lines += SelfTestLine("Domain rules", rules > 0, "$rules loaded")
            val dbOk = runCatching { container.database.protectionEventDao().recentOnce(1) }.isSuccess
            lines += SelfTestLine("Database", dbOk, if (dbOk) "readable" else "read failed")
            val overlayOk = container.overlayManager.canDrawOverlays()
            lines += SelfTestLine("Overlay manager", overlayOk, if (overlayOk) "ready" else "permission missing")

            _selfTest.value = SelfTestReport(lines, System.currentTimeMillis())
            refreshLogs()
            container.historyRepository.record(
                kind = com.faresblur.app.database.EventKind.SYSTEM,
                action = com.faresblur.app.database.ProtectionAction.NOTIFIED,
                category = "SELF_TEST",
                detail = lines.count { it.passed }.toString() + "/" + lines.size + " passed",
            )
        }
    }

    private fun refreshCustomDomains() {
        viewModelScope.launch {
            _customDomains.value = container.blocklistRepository.customDomains()
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { FaresViewModel(container) }
        }
    }
}
