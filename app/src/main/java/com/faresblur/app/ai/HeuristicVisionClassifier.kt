package com.faresblur.app.ai

import android.graphics.Bitmap
import com.faresblur.app.core.FLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Built-in on-device classifier used when no TFLite model is bundled/imported.
 *
 * It is a *real* algorithm, not a placeholder and not random: it converts the
 * frame to YCbCr, builds a skin-probability mask from two published rules,
 * extracts the largest connected region, measures edge energy (to reject flat
 * walls, sand, wood and skin-toned backgrounds) and maps the combined signal to
 * the FARES VISION AI taxonomy with an explicit confidence value.
 *
 * Honest limits (documented in docs/LIMITATIONS.md): this is a low-precision
 * screen, not a semantic nude detector. It over-flags large skin-toned areas
 * (beaches, close-up portraits, some artwork) and can miss explicit content
 * with unusual lighting or strong colour grading. Confidence is deliberately
 * reported low for ambiguous frames so the "uncertain" path (cautious blur or
 * pass-through, per user setting) is chosen instead of a false verdict.
 */
class HeuristicVisionClassifier(
    private val downscale: Int = 96,
) : VisionClassifier {

    override val status: VisionEngineStatus = VisionEngineStatus.heuristic()

    override fun close() = Unit

    override suspend fun classify(bitmap: Bitmap): VisionResult = withContext(Dispatchers.Default) {
        val started = System.nanoTime()
        val scaled = if (bitmap.width == downscale && bitmap.height == downscale) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, downscale, downscale, true)
        }
        val pixels = IntArray(downscale * downscale)
        scaled.getPixels(pixels, 0, downscale, 0, 0, downscale, downscale)
        if (scaled !== bitmap) scaled.recycle()

        val total = pixels.size
        val mask = BooleanArray(total)
        var skinCount = 0
        var lumaSum = 0.0
        for (index in 0 until total) {
            val color = pixels[index]
            val r: Int = (color shr 16) and 0xFF
            val g: Int = (color shr 8) and 0xFF
            val b: Int = color and 0xFF
            lumaSum += 0.299 * r + 0.587 * g + 0.114 * b
            if (isSkinRgb(r, g, b) && isSkinCbCr(r, g, b)) {
                mask[index] = true
                skinCount++
            }
        }

        val meanLuma = lumaSum / total
        if (skinCount == 0 || meanLuma < 12.0) {
            return@withContext finish(
                started = started,
                category = VisionCategory.SAFE,
                confidence = 0.92f,
                scores = mapOf(
                    VisionCategory.SAFE to 0.92f,
                    VisionCategory.SUGGESTIVE to 0.03f,
                    VisionCategory.PARTIAL_NUDITY to 0.02f,
                    VisionCategory.EXPLICIT_NUDITY to 0.02f,
                    VisionCategory.SEXUAL_CONTENT to 0.01f,
                ),
                uncertain = false,
                reason = "no skin-tone mass",
            )
        }

        val skinRatio = skinCount.toDouble() / total.toDouble()
        val blobRatio = largestComponent(mask, downscale, downscale).toDouble() / total.toDouble()
        val edgeEnergy = skinEdgeEnergy(pixels, mask, downscale, downscale)

        // --- signal fusion -------------------------------------------------
        val coverage = clamp01((skinRatio - 0.14) / 0.55)      // how much of the frame is plausible skin
        val mass = clamp01((blobRatio - 0.09) / 0.45)          // single contiguous body-scale region
        val detail = clamp01((edgeEnergy - 0.020) / 0.100)     // real skin has texture, flat fields do not
        val centric = centreWeight(mask, downscale, downscale)  // subject-like composition

        val raw = 0.40 * mass + 0.26 * coverage + 0.14 * detail + 0.20 * centric
        val adjusted = raw * (0.72 + 0.28 * detail)

        val explicit = clamp01((adjusted - 0.42) / 0.42)
        val partial = clamp01((adjusted - 0.26) / 0.40)
        val suggestive = clamp01((adjusted - 0.16) / 0.34)

        val safeScore = clamp01(1.0 - max(suggestive, coverage * 0.60))
        val scores = mapOf(
            VisionCategory.SAFE to safeScore,
            VisionCategory.SUGGESTIVE to suggestive * 0.90,
            VisionCategory.PARTIAL_NUDITY to partial,
            VisionCategory.EXPLICIT_NUDITY to explicit,
            VisionCategory.SEXUAL_CONTENT to explicit * 0.85,
        )

        val best = scores.entries.maxByOrNull { it.value } ?: scores.entries.first()
        val ordered = scores.values.sortedDescending()
        val margin = ordered[0] - ordered.getOrElse(1) { 0.0 }

        val confidence = clamp01(best.value * (0.60 + 0.40 * margin * 2.0))
        val uncertain = confidence < 0.34 || margin < 0.06
        val category = if (uncertain && best.key.isProtective) VisionCategory.SUGGESTIVE else best.key

        finish(
            started = started,
            category = category,
            confidence = confidence.toFloat(),
            scores = scores.mapValues { it.value.toFloat() },
            uncertain = uncertain,
            reason = "skin=" + fmt(skinRatio) + " blob=" + fmt(blobRatio) + " detail=" + fmt(edgeEnergy),
        )
    }

    private fun finish(
        started: Long,
        category: VisionCategory,
        confidence: Float,
        scores: Map<VisionCategory, Float>,
        uncertain: Boolean,
        reason: String,
    ): VisionResult {
        val latency = (System.nanoTime() - started) / 1_000_000
        FLog.d("Vision/Heuristic", "category=$category conf=$confidence $reason ${latency}ms")
        return VisionResult(
            category = category,
            confidence = confidence,
            scores = scores,
            engine = VisionEngine.HEURISTIC,
            latencyMillis = latency,
            uncertain = uncertain,
        )
    }

    private fun isSkinRgb(r: Int, g: Int, b: Int): Boolean {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        return r > 95 && g > 40 && b > 20 && (maxC - minC) > 15 &&
            abs(r - g) > 15 && r > g && r > b
    }

    private fun isSkinCbCr(r: Int, g: Int, b: Int): Boolean {
        val cb = 128.0 - 0.168736 * r - 0.331264 * g + 0.5 * b
        val cr = 128.0 + 0.5 * r - 0.418688 * g - 0.081312 * b
        return cb in 77.0..127.0 && cr in 133.0..173.0
    }

    private fun skinEdgeEnergy(pixels: IntArray, mask: BooleanArray, width: Int, height: Int): Double {
        var sum = 0.0
        var count = 0
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val index = y * width + x
                if (!mask[index]) continue
                val centre = luma(pixels[index])
                val right = luma(pixels[index + 1])
                val down = luma(pixels[index + width])
                sum += (abs(centre - right) + abs(centre - down)) / 255.0
                count++
            }
        }
        return if (count == 0) 0.0 else sum / count
    }

    private fun luma(color: Int): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return (0.299 * r + 0.587 * g + 0.114 * b).toInt().coerceIn(0, 255)
    }

    /** Iterative 4-connected flood fill; returns the pixel size of the largest blob. */
    private fun largestComponent(mask: BooleanArray, width: Int, height: Int): Int {
        val visited = BooleanArray(mask.size)
        val stack = IntArray(mask.size)
        var largest = 0
        for (start in mask.indices) {
            if (!mask[start] || visited[start]) continue
            var top = 0
            stack[top++] = start
            visited[start] = true
            var size = 0
            while (top > 0) {
                val index = stack[--top]
                size++
                val x = index % width
                val y = index / width
                if (x > 0) top = push(stack, top, index - 1, mask, visited)
                if (x < width - 1) top = push(stack, top, index + 1, mask, visited)
                if (y > 0) top = push(stack, top, index - width, mask, visited)
                if (y < height - 1) top = push(stack, top, index + width, mask, visited)
            }
            if (size > largest) largest = size
        }
        return largest
    }

    private fun push(stack: IntArray, top: Int, index: Int, mask: BooleanArray, visited: BooleanArray): Int {
        if (index < 0 || index >= mask.size) return top
        if (!mask[index] || visited[index]) return top
        visited[index] = true
        if (top >= stack.size) return top
        stack[top] = index
        return top + 1
    }

    private fun centreWeight(mask: BooleanArray, width: Int, height: Int): Double {
        val x0 = (width * 0.25).toInt()
        val x1 = (width * 0.75).toInt()
        val y0 = (height * 0.20).toInt()
        val y1 = (height * 0.85).toInt()
        var skin = 0
        var total = 0
        for (y in y0 until y1) {
            for (x in x0 until x1) {
                total++
                if (mask[y * width + x]) skin++
            }
        }
        if (total == 0) return 0.0
        return clamp01((skin.toDouble() / total.toDouble() - 0.10) / 0.40)
    }

    private fun clamp01(value: Double): Double = value.coerceIn(0.0, 1.0)

    private fun fmt(value: Double): String = String.format(java.util.Locale.US, "%.3f", value)
}
