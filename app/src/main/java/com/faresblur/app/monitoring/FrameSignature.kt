package com.faresblur.app.monitoring

import android.graphics.Bitmap

/**
 * Cheap 64-bit average-hash used to skip frames that did not change.
 *
 * Two identical-looking frames (static feed, paused video, open menu) do not need
 * a second inference pass: that is how FARES VIDEO GUARD avoids the "continuous
 * screenshot capture" anti-pattern the specification forbids.
 */
object FrameSignature {

    fun of(bitmap: Bitmap): Long {
        val size = 8
        val scaled = Bitmap.createScaledBitmap(bitmap, size, size, true)
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        if (scaled !== bitmap) scaled.recycle()

        var total = 0L
        val luma = IntArray(pixels.size)
        for (index in pixels.indices) {
            val color = pixels[index]
            val r = (color shr 16) and 0xFF
            val g = (color shr 8) and 0xFF
            val b = color and 0xFF
            val value = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
            luma[index] = value
            total += value
        }
        val average = total / pixels.size
        var hash = 0L
        for (index in luma.indices) {
            if (luma[index] >= average) hash = hash or (1L shl index)
        }
        return hash
    }

    /** Number of differing bits; 0 means identical, 64 means opposite. */
    fun distance(first: Long, second: Long): Int = java.lang.Long.bitCount(first xor second)
}
