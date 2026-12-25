package com.faresblur.app.blur

import kotlin.math.roundToInt

/**
 * Maps the user-visible 0..100 intensity scale onto concrete rendering values.
 *
 * Pure maths, unit tested: the overlay, the blur kernel and the scrim opacity all
 * derive from this single object so the whole protection layer stays coherent.
 */
@JvmInline
value class BlurIntensity(val level: Int) {

    init {
        require(level in 0..100) { "blur level must be 0..100" }
    }

    val isOff: Boolean get() = level <= 0

    /** Downscale factor for the protective snapshot: smaller = blurrier + faster. */
    val downscaleFactor: Int
        get() = when {
            level <= 20 -> 8
            level <= 40 -> 6
            level <= 60 -> 5
            level <= 80 -> 4
            else -> 3
        }

    /** Box-blur radius in pixels applied after the downscale. */
    val radius: Int get() = ((level / 100f) * 24f).roundToInt().coerceIn(1, 24)

    /** Scrim opacity (0..255) drawn on top of the blurred snapshot. */
    val scrimAlpha: Int get() = (140 + (level / 100f) * 100f).roundToInt().coerceIn(0, 255)

    /**
     * When the engine is running on low-end hardware we may only get a heavily
     * downscaled snapshot; this keeps the perceived protection acceptable.
     */
    val minimumTilePixels: Int get() = if (level >= 80) 2 else 1

    companion object {
        fun of(level: Int): BlurIntensity = BlurIntensity(level.coerceIn(0, 100))
    }
}
