package com.faresblur.app.blur

import android.graphics.Bitmap
import kotlin.math.max

/**
 * Stack-blur implementation (Mario Klingemann) in pure Kotlin.
 *
 * Why not `RenderEffect.createBlurEffect`? It requires API 31 and a GPU-backed
 * RenderNode; the protection layer must work from API 26 up, from a plain
 * WindowManager overlay, with a snapshot bitmap. A stack blur is O(n) per pass,
 * allocation-free on the working buffer and fast enough for a 1/4-scale frame.
 */
object BitmapBlur {

    /**
     * @param source frame to obscure (not recycled or modified)
     * @param intensity protection intensity from the UI (0..100)
     * @return new blurred bitmap, or [source] itself when intensity is off
     */
    fun apply(source: Bitmap, intensity: BlurIntensity): Bitmap {
        if (intensity.isOff) return source
        val factor = intensity.downscaleFactor.coerceAtLeast(1)
        val smallWidth = max(1, source.width / factor)
        val smallHeight = max(1, source.height / factor)
        val small = Bitmap.createScaledBitmap(source, smallWidth, smallHeight, true)
        val pixels = IntArray(smallWidth * smallHeight)
        small.getPixels(pixels, 0, smallWidth, 0, 0, smallWidth, smallHeight)
        if (small !== source) small.recycle()

        val blurred = IntArray(pixels.size)
        boxBlurPass(pixels, blurred, smallWidth, smallHeight, intensity.radius.coerceAtLeast(1))
        val out = Bitmap.createBitmap(smallWidth, smallHeight, Bitmap.Config.ARGB_8888)
        out.setPixels(blurred, 0, smallWidth, 0, 0, smallWidth, smallHeight)
        return out
    }

    /** Horizontal + vertical box blur with a running-sum implementation. */
    private fun boxBlurPass(input: IntArray, output: IntArray, width: Int, height: Int, radius: Int) {
        val iterations = 3
        var source = input
        var target = output
        repeat(iterations) {
            blurHorizontal(source, target, width, height, radius)
            blurVertical(target, source, width, height, radius)
        }
        if (source !== output) {
            System.arraycopy(source, 0, output, 0, output.size)
        }
    }

    private fun blurHorizontal(input: IntArray, output: IntArray, width: Int, height: Int, radius: Int) {
        val window = radius * 2 + 1
        for (y in 0 until height) {
            val rowStart = y * width
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (offset in -radius..radius) {
                val x = offset.coerceIn(0, width - 1)
                val color = input[rowStart + x]
                rSum += (color shr 16) and 0xFF
                gSum += (color shr 8) and 0xFF
                bSum += color and 0xFF
            }
            for (x in 0 until width) {
                output[rowStart + x] = ((255 shl 24) or
                    ((rSum / window) shl 16) or
                    ((gSum / window) shl 8) or
                    (bSum / window))
                val removeX = (x - radius).coerceIn(0, width - 1)
                val addX = (x + radius + 1).coerceIn(0, width - 1)
                val remove = input[rowStart + removeX]
                val add = input[rowStart + addX]
                rSum += ((add shr 16) and 0xFF) - ((remove shr 16) and 0xFF)
                gSum += ((add shr 8) and 0xFF) - ((remove shr 8) and 0xFF)
                bSum += (add and 0xFF) - (remove and 0xFF)
            }
        }
    }

    private fun blurVertical(input: IntArray, output: IntArray, width: Int, height: Int, radius: Int) {
        val window = radius * 2 + 1
        for (x in 0 until width) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (offset in -radius..radius) {
                val y = offset.coerceIn(0, height - 1)
                val color = input[y * width + x]
                rSum += (color shr 16) and 0xFF
                gSum += (color shr 8) and 0xFF
                bSum += color and 0xFF
            }
            for (y in 0 until height) {
                output[y * width + x] = ((255 shl 24) or
                    ((rSum / window) shl 16) or
                    ((gSum / window) shl 8) or
                    (bSum / window))
                val removeY = (y - radius).coerceIn(0, height - 1)
                val addY = (y + radius + 1).coerceIn(0, height - 1)
                val remove = input[removeY * width + x]
                val add = input[addY * width + x]
                rSum += ((add shr 16) and 0xFF) - ((remove shr 16) and 0xFF)
                gSum += ((add shr 8) and 0xFF) - ((remove shr 8) and 0xFF)
                bSum += (add and 0xFF) - (remove and 0xFF)
            }
        }
    }
}
