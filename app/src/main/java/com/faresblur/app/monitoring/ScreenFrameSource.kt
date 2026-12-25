package com.faresblur.app.monitoring

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.DisplayMetrics
import android.view.WindowManager
import com.faresblur.app.core.FLog
import com.faresblur.app.core.Outcome
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/**
 * MediaProjection frame source.
 *
 * Everything here is deliberately conservative:
 *  - the virtual display is created at a reduced resolution (long edge ≤ 720 px),
 *    which is plenty for classification and drains far less battery;
 *  - `ImageReader` keeps at most 2 buffers and we always `acquireLatestImage()`,
 *    so slow inference can never stall the display server;
 *  - frames are copied, downscaled and recycled before the callback returns;
 *  - a [MediaProjection.Callback] is always registered (mandatory on Android 14+)
 *    so a revocation by the system is reported instead of silently ignored.
 */
class ScreenFrameSource(private val context: Context) {

    class Frame(
        val bitmap: Bitmap,
        val width: Int,
        val height: Int,
        val capturedAt: Long,
    )

    fun interface Listener {
        fun onFrame(frame: Frame)
    }

    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var handlerThread: HandlerThread? = null
    private var handler: Handler? = null
    private val running = AtomicBoolean(false)
    private var onStopped: ((String) -> Unit)? = null

    val isRunning: Boolean get() = running.get()

    fun start(
        resultCode: Int,
        data: Intent,
        listener: Listener,
        onStopped: (reason: String) -> Unit,
    ): Outcome<Unit> {
        if (running.get()) return Outcome.Success(Unit)
        this.onStopped = onStopped

        return runCatching {
            val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mediaProjection = manager.getMediaProjection(resultCode, data)
                ?: error("MediaProjection consent was not granted")

            mediaProjection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    FLog.w(SCOPE, "MediaProjection stopped by the system")
                    stopInternal("capture revoked")
                    onStopped("capture revoked")
                }
            }, null)

            val metrics = displayMetrics()
            val longEdge = max(metrics.widthPixels, metrics.heightPixels)
            val scale = if (longEdge > TARGET_LONG_EDGE) TARGET_LONG_EDGE.toFloat() / longEdge else 1f
            val width = (metrics.widthPixels * scale).toInt().coerceAtLeast(240)
            val height = (metrics.heightPixels * scale).toInt().coerceAtLeast(240)
            val density = metrics.densityDpi

            val thread = HandlerThread("fares-capture").also { it.start() }
            handlerThread = thread
            val frameHandler = Handler(thread.looper)
            handler = frameHandler

            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader
            reader.setOnImageAvailableListener({ source ->
                val image = runCatching { source.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                try {
                    val bitmap = imageToBitmap(image) ?: return@setOnImageAvailableListener
                    val downscaled = if (longestEdge(bitmap) > CLASSIFY_LONG_EDGE) {
                        val ratio = CLASSIFY_LONG_EDGE.toFloat() / longestEdge(bitmap)
                        Bitmap.createScaledBitmap(
                            bitmap,
                            (bitmap.width * ratio).toInt().coerceAtLeast(1),
                            (bitmap.height * ratio).toInt().coerceAtLeast(1),
                            true,
                        ).also { bitmap.recycle() }
                    } else {
                        bitmap
                    }
                    listener.onFrame(Frame(downscaled, width, height, System.currentTimeMillis()))
                } catch (error: Exception) {
                    FLog.e(SCOPE, "frame conversion failed: ${error.message}")
                } finally {
                    image.close()
                }
            }, frameHandler)

            val display = mediaProjection.createVirtualDisplay(
                "FaresBlurCapture",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                frameHandler,
            )

            projection = mediaProjection
            virtualDisplay = display
            running.set(true)
            FLog.i(SCOPE, "capture started ${width}x$height @${density}dpi")
            Outcome.Success(Unit)
        }.getOrElse { error ->
            FLog.e(SCOPE, "capture start failed: ${error.message}")
            stopInternal("start failed")
            Outcome.Failure(error.message ?: "capture start failed", error)
        }
    }

    fun stop() {
        stopInternal("stopped by app")
    }

    private fun stopInternal(reason: String) {
        if (!running.getAndSet(false)) {
            releaseResources()
            return
        }
        FLog.i(SCOPE, "capture stopping: $reason")
        releaseResources()
    }

    private fun releaseResources() {
        runCatching { virtualDisplay?.release() }
        runCatching { imageReader?.close() }
        runCatching { projection?.stop() }
        runCatching { handlerThread?.quitSafely() }
        virtualDisplay = null
        imageReader = null
        projection = null
        handlerThread = null
        handler = null
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val paddedWidth = image.width + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(buffer)
        if (paddedWidth == image.width) return padded
        val cropped = Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
        padded.recycle()
        return cropped
    }

    private fun displayMetrics(): DisplayMetrics {
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        manager.defaultDisplay.getRealMetrics(metrics)
        return metrics
    }

    private fun longestEdge(bitmap: Bitmap): Int = max(bitmap.width, bitmap.height)

    private companion object {
        const val SCOPE = "ScreenCapture"
        const val TARGET_LONG_EDGE = 720
        const val CLASSIFY_LONG_EDGE = 640
    }
}
