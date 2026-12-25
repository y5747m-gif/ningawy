package com.faresblur.app.ai

import android.graphics.Bitmap

/**
 * Contract implemented by every vision backend.
 *
 * Implementations must be safe to call from a background dispatcher, must not
 * retain the supplied [Bitmap] and must report honest degradation instead of
 * guessing (see [VisionEngineStatus.degradedReason]).
 */
interface VisionClassifier {

    val status: VisionEngineStatus

    /**
     * Classifies a frame.
     *
     * @param bitmap frame owned by the caller; implementations must not recycle it.
     */
    suspend fun classify(bitmap: Bitmap): VisionResult

    /** Called when the engine is replaced or the app shuts down. */
    fun close()
}

/**
 * Decision helper shared by the image and video pipelines. Kept pure so the
 * threshold logic is unit-testable without Android.
 */
object ProtectionDecision {

    /**
     * @param explicitThreshold minimum confidence to hard-protect explicit classes
     * @param suggestiveThreshold minimum confidence to protect suggestive content
     */
    fun evaluate(
        result: VisionResult,
        explicitThreshold: Float,
        suggestiveThreshold: Float,
        uncertainCategory: VisionCategory = VisionCategory.SUGGESTIVE,
    ): VisionResult {
        if (result.engine == VisionEngine.HEURISTIC && result.uncertain) return result
        return when (result.category.severity) {
            VisionCategory.SAFE.severity -> result
            VisionCategory.SUGGESTIVE.severity ->
                if (result.confidence >= suggestiveThreshold) result
                else result.copy(
                    category = uncertainCategory,
                    uncertain = true,
                )
            else ->
                if (result.confidence >= explicitThreshold) result
                else result.copy(uncertain = true, category = uncertainCategory)
        }
    }

    /** True when the blur layer must be shown for this result + configuration. */
    fun shouldProtect(
        result: VisionResult,
        explicitThreshold: Float,
        suggestiveThreshold: Float,
        protectUncertain: Boolean,
    ): Boolean {
        if (result.uncertain) return protectUncertain
        val threshold = when (result.category.severity) {
            VisionCategory.SAFE.severity -> return false
            VisionCategory.SUGGESTIVE.severity -> suggestiveThreshold
            else -> explicitThreshold
        }
        return result.confidence >= threshold
    }
}
