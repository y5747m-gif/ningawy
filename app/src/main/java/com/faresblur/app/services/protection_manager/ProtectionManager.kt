package com.faresblur.app.services.protection_manager

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.faresblur.app.AppContainer
import com.faresblur.app.ai.VisionEngineStatus
import com.faresblur.app.core.FLog
import com.faresblur.app.database.EventKind
import com.faresblur.app.database.ProtectionAction
import com.faresblur.app.monitoring.ForegroundAppTracker
import com.faresblur.app.monitoring.ScreenScreeningPipeline
import com.faresblur.app.permissions.CapabilitySnapshot
import com.faresblur.app.services.accessibility.FaresAccessibilityService
import com.faresblur.app.services.screen_capture.ScreenCaptureService
import com.faresblur.app.services.vpn.FaresVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * PROTECTION SERVICE MANAGER.
 *
 * Owns the lifecycle of every layer, publishes a single honest snapshot to the
 * UI, and — crucially — reports what is *not* working instead of showing a green
 * light regardless. It also performs the safe recoveries Android allows
 * (restarting our own foreground service, re-establishing the DNS tunnel when
 * consent is still valid) and refuses the ones it cannot do (MediaProjection
 * always needs fresh user consent).
 */
class ProtectionManager(private val container: AppContainer) {

    enum class LayerStatus { HEALTHY, DEGRADED, STOPPED }

    data class LayerHealth(
        val layer: Layer,
        val status: LayerStatus,
        val detail: String? = null,
    )

    enum class Layer { OVERLAY, ACCESSIBILITY, VPN, CAPTURE, ENGINE, DATABASE }

    data class ProtectionSnapshot(
        val enabled: Boolean = false,
        val capabilities: CapabilitySnapshot = CapabilitySnapshot(),
        val layers: List<LayerHealth> = emptyList(),
        val engine: VisionEngineStatus? = null,
        val captureRunning: Boolean = false,
        val vpnRunning: Boolean = false,
        val accessibilityConnected: Boolean = false,
        val overlayVisible: Boolean = false,
        val needsCaptureConsent: Boolean = false,
        val needsVpnConsent: Boolean = false,
        val stats: ScreenScreeningPipeline.Stats = ScreenScreeningPipeline.Stats(),
        val domainRules: Long = 0,
        val blockedDomains: Long = 0,
        val activePackage: String? = null,
    ) {
        fun layer(layer: Layer): LayerHealth =
            layers.firstOrNull { it.layer == layer } ?: LayerHealth(layer, LayerStatus.STOPPED)

        val healthyLayers: Int get() = layers.count { it.status == LayerStatus.HEALTHY }
        val isFullyOperational: Boolean
            get() = enabled && layers.all { it.status == LayerStatus.HEALTHY }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val context: Context get() = container.context

    private val _snapshot = MutableStateFlow(ProtectionSnapshot())
    val snapshot: StateFlow<ProtectionSnapshot> = _snapshot.asStateFlow()

    init {
        scope.launch {
            // React to subsystem state changes without polling the UI.
            FaresVpnService.running.collect { refresh() }
        }
        scope.launch {
            ScreenCaptureService.running.collect { refresh() }
        }
        scope.launch {
            FaresAccessibilityService.connected.collect { refresh() }
        }
        scope.launch {
            container.overlayManager.state.collect { refresh() }
        }
        scope.launch {
            FaresVpnService.blockedCount.collect { refresh() }
        }
        scope.launch {
            container.blocklistRepository.ruleCount.collect { refresh() }
        }
        scope.launch { refresh() }
    }

    suspend fun setEnabled(enabled: Boolean) {
        val settings = container.settingsRepository.update { it.copy(protectionEnabled = enabled) }
        if (enabled) {
            startForegroundHost()
            if (settings.websiteFilterEnabled && canStartVpn()) {
                FaresVpnService.start(context)
            }
            container.historyRepository.record(
                kind = EventKind.SYSTEM,
                action = ProtectionAction.STARTED,
                category = "PROTECTION",
                detail = "user enabled protection",
                throttleMillis = 0,
            )
            container.blocklistRepository.ensureSeedLoaded()
        } else {
            stopAll()
            container.historyRepository.record(
                kind = EventKind.SYSTEM,
                action = ProtectionAction.STOPPED,
                category = "PROTECTION",
                detail = "user paused protection",
                throttleMillis = 0,
            )
        }
        refresh()
    }

    fun startForegroundHost() {
        val intent = Intent(context, ProtectionForegroundService::class.java)
        runCatching { context.startForegroundService(intent) }
            .onFailure { FLog.e(SCOPE, "foreground host start failed: ${it.message}") }
    }

    fun stopAll() {
        container.overlayManager.hide(animate = false)
        runCatching { context.stopService(Intent(context, ProtectionForegroundService::class.java)) }
        runCatching { FaresVpnService.stop(context) }
        runCatching { ScreenCaptureService.stop(context) }
        ForegroundAppTracker.clear()
    }

    fun canStartVpn(): Boolean = VpnService.prepare(context) == null

    /** Called by [ScreenCaptureService] when the OS revokes the session. */
    fun onCaptureStopped(reason: String) {
        FLog.w(SCOPE, "capture stopped: $reason")
        scope.launch {
            container.historyRepository.record(
                kind = EventKind.SYSTEM,
                action = ProtectionAction.DEGRADED,
                category = "CAPTURE",
                detail = reason.take(80),
            )
            val strings = FaresNotifications.stringsFor(context, container.currentLanguage())
            val manager = context.getSystemService(android.app.NotificationManager::class.java)
            if (container.settingsRepository.current().notificationsEnabled) {
                runCatching {
                    manager?.notify(
                        FaresNotifications.ID_ALERT + 1,
                        FaresNotifications.screenCaptureStoppedAlert(context, strings),
                    )
                }
            }
            refresh()
        }
    }

    /** Attempts the recoveries Android permits, without user interaction. */
    fun recoverIfPossible() {
        scope.launch {
            val settings = container.settingsRepository.current()
            if (!settings.protectionEnabled) return@launch
            if (!isForegroundHostRunning()) startForegroundHost()
            if (settings.websiteFilterEnabled && !FaresVpnService.isRunning && canStartVpn()) {
                FLog.i(SCOPE, "recovery: restarting DNS tunnel")
                FaresVpnService.start(context)
            }
            refresh()
        }
    }

    private fun isForegroundHostRunning(): Boolean = ProtectionForegroundService.isRunning

    suspend fun refresh() {
        val settings = container.settingsRepository.current()
        val capabilities = container.permissionInspector.snapshot()
        val engine = container.visionAi.status.value
        val overlayVisible = container.overlayManager.isVisible
        val captureRunning = ScreenCaptureService.isRunning
        val vpnRunning = FaresVpnService.isRunning
        val accessibility = FaresAccessibilityService.isConnected

        val layers = buildList {
            add(
                LayerHealth(
                    Layer.OVERLAY,
                    if (capabilities.granted(com.faresblur.app.permissions.CapabilityKind.OVERLAY)) LayerStatus.HEALTHY else LayerStatus.STOPPED,
                    if (capabilities.granted(com.faresblur.app.permissions.CapabilityKind.OVERLAY)) null else "overlay permission missing",
                ),
            )
            add(
                LayerHealth(
                    Layer.ACCESSIBILITY,
                    if (accessibility) LayerStatus.HEALTHY else LayerStatus.STOPPED,
                    if (accessibility) null else "accessibility service disabled",
                ),
            )
            add(
                LayerHealth(
                    Layer.VPN,
                    when {
                        !settings.websiteFilterEnabled -> LayerStatus.STOPPED
                        vpnRunning -> LayerStatus.HEALTHY
                        canStartVpn() -> LayerStatus.DEGRADED
                        else -> LayerStatus.STOPPED
                    },
                    when {
                        !settings.websiteFilterEnabled -> "website filter disabled"
                        vpnRunning -> null
                        canStartVpn() -> "consent granted, tunnel not running"
                        else -> "VPN consent required"
                    },
                ),
            )
            add(
                LayerHealth(
                    Layer.CAPTURE,
                    when {
                        !settings.screenScreeningEnabled -> LayerStatus.STOPPED
                        captureRunning -> LayerStatus.HEALTHY
                        else -> LayerStatus.DEGRADED
                    },
                    when {
                        !settings.screenScreeningEnabled -> "screen screening disabled"
                        captureRunning -> null
                        else -> "capture session not authorised"
                    },
                ),
            )
            add(
                LayerHealth(
                    Layer.ENGINE,
                    if (engine.modelLoaded) LayerStatus.HEALTHY else LayerStatus.DEGRADED,
                    engine.degradedReason ?: if (engine.modelLoaded) null else "heuristic engine active",
                ),
            )
            // A live read is the only honest way to call the database healthy.
            val databaseProbe = runCatching { container.database.protectionEventDao().recentOnce(1) }
            add(
                LayerHealth(
                    Layer.DATABASE,
                    if (databaseProbe.isSuccess) LayerStatus.HEALTHY else LayerStatus.DEGRADED,
                    databaseProbe.exceptionOrNull()?.message?.take(60),
                ),
            )
        }

        val domainRules = runCatching { container.blocklistRepository.matcher().size.toLong() }.getOrDefault(0L)

        _snapshot.value = ProtectionSnapshot(
            enabled = settings.protectionEnabled,
            capabilities = capabilities,
            layers = layers,
            engine = engine,
            captureRunning = captureRunning,
            vpnRunning = vpnRunning,
            accessibilityConnected = accessibility,
            overlayVisible = overlayVisible,
            needsCaptureConsent = settings.protectionEnabled && settings.screenScreeningEnabled && !captureRunning,
            needsVpnConsent = settings.protectionEnabled && settings.websiteFilterEnabled && !vpnRunning && !canStartVpn(),
            stats = container.screenPipeline.stats.value,
            domainRules = domainRules,
            blockedDomains = FaresVpnService.blockedCount.value,
            activePackage = ForegroundAppTracker.snapshot(),
        )
    }

    private companion object {
        const val SCOPE = "ProtectionManager"
    }
}
