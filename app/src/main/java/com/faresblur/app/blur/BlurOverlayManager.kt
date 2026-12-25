package com.faresblur.app.blur

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import com.faresblur.app.core.FLog
import com.faresblur.app.core.FaresDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Single-owner manager of the protective layer.
 *
 * Resource discipline (spec §4 "prevent repeated overlay creation and
 * resource leaks"):
 *  - exactly one [ProtectiveOverlayView] instance lives for the process;
 *  - it is added to the WindowManager once and then only re-bound;
 *  - every snapshot bitmap is recycled when replaced or when the overlay hides;
 *  - blur work happens on Dispatchers.Default, never on the main thread;
 *  - `BadTokenException`/`IllegalStateException` are caught and surfaced as a
 *    health degradation instead of crashing a background service.
 */
class BlurOverlayManager(
    private val context: Context,
    private val dispatchers: FaresDispatchers,
    private val textProvider: (OverlayReason) -> OverlayCopy,
) {

    data class OverlayCopy(val title: String, val body: String, val action: String)

    enum class OverlayReason { EXPLICIT_IMAGE, EXPLICIT_VIDEO, EXPLICIT_TEXT, UNCERTAIN, BLOCKED_SITE, MANUAL }

    data class OverlayState(
        val visible: Boolean = false,
        val reason: OverlayReason? = null,
        val since: Long = 0L,
        val blockedPackage: String? = null,
        val error: String? = null,
    )

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.main)
    private val _state = MutableStateFlow(OverlayState())
    val state: StateFlow<OverlayState> = _state.asStateFlow()

    private var windowManager: WindowManager? = null
    private var overlayView: ProtectiveOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val attached = AtomicBoolean(false)
    private var hideJob: Job? = null
    private var autoHideJob: Job? = null
    private var lastRenderAt = 0L
    private var renderCount = 0

    val isVisible: Boolean get() = _state.value.visible
    val renders: Int get() = renderCount

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    /**
     * Shows (or refreshes) the protective layer.
     *
     * @param snapshot raw frame that triggered protection; blurred here, off the
     *   main thread. Pass `null` for a block page.
     */
    fun show(
        snapshot: Bitmap?,
        intensity: BlurIntensity,
        reason: OverlayReason,
        packageName: String?,
        blockPage: Boolean = false,
        autoHideSeconds: Int = 0,
        onDismiss: (() -> Unit)? = null,
    ) {
        if (!canDrawOverlays()) {
            _state.value = _state.value.copy(error = "Overlay permission missing")
            FLog.w(SCOPE, "cannot show overlay: SYSTEM_ALERT_WINDOW not granted")
            return
        }
        val copy = textProvider(reason)
        // The caller owns the frame and recycles it as soon as we return, so the
        // overlay takes its own copy before any async work happens.
        val ownedSnapshot = snapshot?.takeIf { !it.isRecycled }?.let { frame ->
            runCatching { frame.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        }
        scope.launch {
            val blurred = if (ownedSnapshot == null || intensity.isOff) {
                ownedSnapshot?.recycle()
                null
            } else {
                withContext(dispatchers.default) {
                    runCatching { BitmapBlur.apply(ownedSnapshot, intensity) }.getOrNull()
                }.also { ownedSnapshot.recycle() }
            }
            ensureAttached()
            overlayView?.bind(
                blurredSnapshot = blurred,
                intensity = intensity,
                title = copy.title,
                body = copy.body,
                actionLabel = copy.action,
                blockPage = blockPage,
                onAction = { dismissTemporarily(onDismiss) },
            )
            overlayView?.alpha = 0f
            overlayView?.animate()?.alpha(1f)?.setDuration(160)?.start()
            renderCount++
            lastRenderAt = System.currentTimeMillis()
            _state.value = OverlayState(
                visible = true,
                reason = reason,
                since = lastRenderAt,
                blockedPackage = packageName,
                error = null,
            )
            if (autoHideSeconds > 0) {
                autoHideJob?.cancel()
                autoHideJob = scope.launch {
                    delay(autoHideSeconds * 1_000L)
                    hide()
                }
            }
        }
    }

    fun hide(animate: Boolean = true, notifyDismiss: Boolean = false) {
        autoHideJob?.cancel()
        if (!attached.get()) {
            _state.value = OverlayState()
            return
        }
        hideJob?.cancel()
        val view = overlayView ?: return
        hideJob = scope.launch {
            if (animate && attached.get()) {
                runCatching {
                    view.animate().alpha(0f).setDuration(120).start()
                }
                delay(130)
            }
            detach()
            view.releaseSnapshot()
            if (notifyDismiss) FLog.i(SCOPE, "overlay dismissed by user")
            _state.value = OverlayState()
        }
    }

    private fun dismissTemporarily(onDismiss: (() -> Unit)?) {
        onDismiss?.invoke()
        hide(animate = true, notifyDismiss = true)
    }

    @Synchronized
    private fun ensureAttached() {
        if (attached.get()) return
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = manager
        val view = overlayView ?: ProtectiveOverlayView(context).also {
            it.systemUiVisibility = 0
            overlayView = it
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        layoutParams = params
        try {
            manager.addView(view, params)
            attached.set(true)
            FLog.i(SCOPE, "overlay attached")
        } catch (error: Exception) {
            attached.set(false)
            _state.value = _state.value.copy(error = error.message)
            FLog.e(SCOPE, "overlay attach failed: ${error.message}")
        }
    }

    @Synchronized
    private fun detach() {
        if (!attached.get()) return
        val manager = windowManager
        val view = overlayView
        try {
            if (manager != null && view != null) manager.removeViewImmediate(view)
            FLog.i(SCOPE, "overlay detached")
        } catch (error: Exception) {
            FLog.w(SCOPE, "overlay detach issue: ${error.message}")
        } finally {
            attached.set(false)
        }
    }

    /** Called when the process is going away or protection is turned off. */
    fun release() {
        hide(animate = false)
        overlayView?.releaseSnapshot()
        overlayView = null
        windowManager = null
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private companion object {
        const val SCOPE = "BlurOverlay"
    }
}
