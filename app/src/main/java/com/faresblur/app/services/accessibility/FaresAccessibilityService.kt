package com.faresblur.app.services.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.faresblur.app.FaresApplication
import com.faresblur.app.blur.BlurIntensity
import com.faresblur.app.blur.BlurOverlayManager
import com.faresblur.app.core.FLog
import com.faresblur.app.database.EventKind
import com.faresblur.app.database.ProtectionAction
import com.faresblur.app.monitoring.ForegroundAppTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Foreground awareness + explicit text detection.
 *
 * What it does:
 *  - reports the foreground package so the capture pipeline can apply per-app
 *    rules (this is event-driven; there is no polling loop);
 *  - optionally walks the accessibility tree (bounded: 80 nodes, 3 levels) and
 *    runs the on-device Arabic/English text classifier;
 *  - on a strong match it covers the screen with the protective layer and
 *    records a metadata-only event.
 *
 * What it explicitly cannot do: modify another app's content, read passwords,
 * or see anything when the app marks the view as password/secure. Those limits
 * are stated in the UI rather than papered over.
 */
class FaresAccessibilityService : AccessibilityService() {

    companion object {
        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected.asStateFlow()

        @Volatile
        var isConnected: Boolean = false
            private set

        private const val SCOPE = "Accessibility"
        private const val SCAN_INTERVAL_MS = 1_200L
        private const val MIN_TEXT_LENGTH = 8
        private const val MAX_NODES = 80
        private const val MAX_DEPTH = 4
        private const val MAX_TEXT_CHARS = 2_000
        private const val TEXT_OVERLAY_SECONDS = 8
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val container by lazy { (application as FaresApplication).container }

    @Volatile
    private var lastScanAt = 0L

    @Volatile
    private var lastForegroundPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
        _connected.value = true
        FLog.i(SCOPE, "accessibility connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val packageName = event.packageName?.toString()
                if (!packageName.isNullOrBlank() && packageName != "com.android.systemui") {
                    if (packageName != lastForegroundPackage) {
                        lastForegroundPackage = packageName
                        ForegroundAppTracker.update(packageName)
                    }
                }
            }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> scanTextIfDue()
        }
    }

    private fun scanTextIfDue() {
        val now = System.currentTimeMillis()
        if (now - lastScanAt < SCAN_INTERVAL_MS) return
        lastScanAt = now

        scope.launch {
            val settings = runCatching { container.settingsRepository.current() }.getOrNull() ?: return@launch
            if (!settings.protectionEnabled || !settings.textProtectionEnabled) return@launch
            val packageName = lastForegroundPackage ?: return@launch
            if (packageName == this@FaresAccessibilityService.packageName) return@launch
            if (!settings.isPackageMonitored(packageName)) return@launch

            val text = runCatching { collectVisibleText() }.getOrElse { "" }
            if (text.isBlank() || text.length < MIN_TEXT_LENGTH) return@launch

            val assessment = container.textClassifier.assess(text)
            if (!assessment.isExplicit) return@launch

            FLog.i(SCOPE, "explicit text detected in $packageName (score=${assessment.score})")
            container.overlayManager.show(
                snapshot = null,
                intensity = BlurIntensity.of(settings.blurIntensity),
                reason = BlurOverlayManager.OverlayReason.EXPLICIT_TEXT,
                packageName = packageName,
                blockPage = true,
                autoHideSeconds = TEXT_OVERLAY_SECONDS,
            )
            container.historyRepository.record(
                kind = EventKind.TEXT,
                action = ProtectionAction.BLURRED,
                appPackage = packageName,
                category = assessment.category,
                confidence = assessment.score,
                detail = "matches=${assessment.matchedTokens} safetyContext=${assessment.safetyContextDetected}",
            )
        }
    }

    /** Bounded, allocation-aware walk of the accessibility tree. */
    private fun collectVisibleText(): String {
        val root = rootInActiveWindow ?: return ""
        val builder = StringBuilder()
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(root to 0)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++
            if (depth <= MAX_DEPTH) {
                node.text?.let { if (it.isNotBlank()) builder.append(it).append('\n') }
                node.contentDescription?.let { if (it.isNotBlank()) builder.append(it).append('\n') }
                for (index in 0 until node.childCount) {
                    node.getChild(index)?.let { child -> queue.addLast(child to depth + 1) }
                }
            }
        }
        return builder.toString().take(MAX_TEXT_CHARS)
    }

    override fun onInterrupt() {
        FLog.w(SCOPE, "accessibility interrupted")
    }

    override fun onDestroy() {
        isConnected = false
        _connected.value = false
        scope.cancel()
        FLog.i(SCOPE, "accessibility disconnected")
        super.onDestroy()
    }

}
