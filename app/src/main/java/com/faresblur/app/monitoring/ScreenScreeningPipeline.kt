package com.faresblur.app.monitoring

import android.content.Context
import com.faresblur.app.ai.FaresVisionAi
import com.faresblur.app.ai.ProtectionDecision
import com.faresblur.app.ai.VisionCategory
import com.faresblur.app.ai.VisionResult
import com.faresblur.app.ai.video.FrameSamplingPolicy
import com.faresblur.app.blur.BlurIntensity
import com.faresblur.app.blur.BlurOverlayManager
import com.faresblur.app.core.FLog
import com.faresblur.app.core.FaresDispatchers
import com.faresblur.app.database.EventKind
import com.faresblur.app.database.ProtectionAction
import com.faresblur.app.features.social_protection.SocialAppRegistry
import com.faresblur.app.history.HistoryRepository
import com.faresblur.app.settings.FaresSettings
import com.faresblur.app.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * The smart-protection pipeline (spec §11), made concrete:
 *
 *   frame → per-app gate → frame signature dedupe → FARES VISION AI →
 *   threshold decision → blur overlay (latch) → privacy-safe event.
 *
 * Frames are processed one at a time; if a new frame arrives while inference is
 * running it is dropped (with a counter) instead of queued, which keeps memory
 * flat on low-end devices and guarantees the *newest* content wins.
 */
class ScreenScreeningPipeline(
    private val context: Context,
    private val visionAi: FaresVisionAi,
    private val overlayManager: BlurOverlayManager,
    private val history: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val profiler: DeviceProfiler,
    private val dispatchers: FaresDispatchers,
) {

    data class Stats(
        val framesSeen: Long = 0,
        val inferences: Long = 0,
        val protections: Long = 0,
        val duplicatesSkipped: Long = 0,
        val droppedWhileBusy: Long = 0,
        val lastCategory: String? = null,
        val lastConfidence: Float = 0f,
        val lastInferenceAt: Long = 0,
        val samplingIntervalMs: Long = 0,
    )

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)
    private val busy = AtomicBoolean(false)
    private val _stats = MutableStateFlow(Stats())

    val stats: StateFlow<Stats> = _stats.asStateFlow()

    private val framesSeen = AtomicLong()
    private val dropped = AtomicLong()
    private val duplicates = AtomicLong()
    private val protections = AtomicLong()

    @Volatile
    private var lastSignature: Long = 0L

    @Volatile
    private var lastInferenceAt: Long = 0L

    @Volatile
    private var protectionLatchedUntil: Long = 0L

    @Volatile
    private var protectedPackage: String? = null

    /** Called from the capture thread; never blocks it. */
    fun offer(frame: ScreenFrameSource.Frame) {
        framesSeen.incrementAndGet()
        if (!busy.compareAndSet(false, true)) {
            dropped.incrementAndGet()
            frame.bitmap.recycle()
            publish()
            return
        }
        scope.launch {
            try {
                processFrame(frame)
            } catch (error: Exception) {
                FLog.e(SCOPE, "pipeline error: ${error.message}")
            } finally {
                if (!frame.bitmap.isRecycled) frame.bitmap.recycle()
                busy.set(false)
                publish()
            }
        }
    }

    private suspend fun processFrame(frame: ScreenFrameSource.Frame) {
        val settings = settingsRepository.current()
        if (!settings.protectionEnabled || !settings.screenScreeningEnabled) {
            dismissProtection("protection disabled")
            return
        }

        val packageName = ForegroundAppTracker.snapshot()
        if (packageName == context.packageName) return // never screen ourselves

        if (packageName != null && !settings.isPackageMonitored(packageName)) {
            dismissProtection("app excluded: $packageName")
            return
        }

        val now = System.currentTimeMillis()
        val plan = FrameSamplingPolicy.plan(profiler.profile())
        val signature = runCatching { FrameSignature.of(frame.bitmap) }.getOrDefault(0L)
        val similar = FrameSignature.distance(signature, lastSignature) <= DUPLICATE_TOLERANCE

        if (similar && now - lastInferenceAt < DUPLICATE_WINDOW_MS) {
            duplicates.incrementAndGet()
            // Static screen: keep whatever state we had, refresh the latch.
            if (now < protectionLatchedUntil) protectedPackage = packageName
            return
        }

        if (plan.pauseInference) {
            FLog.d(SCOPE, "inference paused: ${plan.reason}")
            return
        }

        lastSignature = signature
        lastInferenceAt = now

        val raw = visionAi.classify(frame.bitmap)
        val evaluated = ProtectionDecision.evaluate(
            result = raw,
            explicitThreshold = settings.explicitThreshold,
            suggestiveThreshold = settings.suggestiveThreshold,
        )

        val protect = ProtectionDecision.shouldProtect(
            result = evaluated,
            explicitThreshold = settings.explicitThreshold,
            suggestiveThreshold = settings.suggestiveThreshold,
            protectUncertain = settings.uncertainBehavior == com.faresblur.app.settings.UncertainBehavior.CAUTIOUS_BLUR,
        )

        if (protect) {
            applyProtection(
                settings = settings,
                frame = frame,
                result = evaluated,
                packageName = packageName,
            )
        } else {
            dismissProtectionIfExpired(now, settings)
        }

        _stats.value = _stats.value.copy(
            framesSeen = framesSeen.get(),
            inferences = visionAi.totalInferences,
            protections = protections.get(),
            duplicatesSkipped = duplicates.get(),
            droppedWhileBusy = dropped.get(),
            lastCategory = evaluated.category.name,
            lastConfidence = evaluated.confidence,
            lastInferenceAt = System.currentTimeMillis(),
            samplingIntervalMs = plan.intervalMillis,
        )
    }

    private suspend fun applyProtection(
        settings: FaresSettings,
        frame: ScreenFrameSource.Frame,
        result: VisionResult,
        packageName: String?,
    ) {
        val app = SocialAppRegistry.find(packageName)
        val isVideoContext = app?.category == com.faresblur.app.features.social_protection.AppCategory.VIDEO ||
            app?.category == com.faresblur.app.features.social_protection.AppCategory.SOCIAL

        val reason = when {
            result.uncertain -> BlurOverlayManager.OverlayReason.UNCERTAIN
            isVideoContext && settings.videoProtectionEnabled -> BlurOverlayManager.OverlayReason.EXPLICIT_VIDEO
            else -> BlurOverlayManager.OverlayReason.EXPLICIT_IMAGE
        }

        val blurEnabled = if (isVideoContext) settings.videoProtectionEnabled else settings.imageProtectionEnabled
        if (!blurEnabled) return

        overlayManager.show(
            snapshot = frame.bitmap,
            intensity = BlurIntensity.of(settings.blurIntensity),
            reason = reason,
            packageName = packageName,
            blockPage = !settings.blurFullScreen,
            autoHideSeconds = settings.blurAutoHideSeconds,
        )

        protectionLatchedUntil = System.currentTimeMillis() + FrameSamplingPolicy.protectiveHoldMillis(
            FrameSamplingPolicy.plan(profiler.profile()),
        )
        protectedPackage = packageName
        protections.incrementAndGet()

        history.record(
            kind = if (isVideoContext) EventKind.VIDEO else EventKind.IMAGE,
            action = ProtectionAction.BLURRED,
            appPackage = packageName,
            category = result.category.name,
            confidence = result.confidence,
            detail = "engine=${result.engine.name} uncertain=${result.uncertain} latency=${result.latencyMillis}ms",
        )
    }

    private fun dismissProtectionIfExpired(now: Long, settings: FaresSettings) {
        if (!overlayManager.isVisible) return
        val reason = overlayManager.state.value.reason
        val imageReasons = reason == BlurOverlayManager.OverlayReason.EXPLICIT_IMAGE ||
            reason == BlurOverlayManager.OverlayReason.EXPLICIT_VIDEO ||
            reason == BlurOverlayManager.OverlayReason.UNCERTAIN
        if (!imageReasons) return
        if (now >= protectionLatchedUntil) {
            overlayManager.hide()
            protectedPackage = null
            FLog.d(SCOPE, "content considered safe again; overlay removed")
        }
    }

    private fun dismissProtection(reason: String) {
        if (overlayManager.isVisible) {
            val currentReason = overlayManager.state.value.reason
            if (currentReason != BlurOverlayManager.OverlayReason.BLOCKED_SITE) {
                overlayManager.hide()
                FLog.d(SCOPE, "overlay dismissed: $reason")
            }
        }
        protectionLatchedUntil = 0L
        protectedPackage = null
    }

    private fun publish() {
        _stats.value = _stats.value.copy(
            framesSeen = framesSeen.get(),
            droppedWhileBusy = dropped.get(),
            duplicatesSkipped = duplicates.get(),
            protections = protections.get(),
        )
    }

    fun release() {
        scope.cancel()
        busy.set(false)
    }

    private companion object {
        const val SCOPE = "ScreeningPipeline"
        const val DUPLICATE_TOLERANCE = 3
        const val DUPLICATE_WINDOW_MS = 700L
    }
}
