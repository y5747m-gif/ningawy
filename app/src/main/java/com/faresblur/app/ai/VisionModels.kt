package com.faresblur.app.ai

/**
 * FARES VISION AI classification taxonomy.
 *
 * [severity] is used by the smart-protection logic to decide between "allow",
 * "cautious blur" and "hard block" once a confidence value is available.
 */
enum class VisionCategory(val severity: Int) {
    SAFE(0),
    SUGGESTIVE(1),
    PARTIAL_NUDITY(2),
    EXPLICIT_NUDITY(3),
    SEXUAL_CONTENT(4);

    val isProtective: Boolean get() = this != SAFE

    companion object {
        fun fromNameOrNull(name: String?): VisionCategory? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

/** Which engine produced a classification. Never claims more than it is. */
enum class VisionEngine {
    /** A real TFLite model is loaded (bundled asset or user import). */
    TFLITE_MODEL,

    /** Built-in, fully on-device colour/geometry classifier (no model file). */
    HEURISTIC;

    val isModel: Boolean get() = this == TFLITE_MODEL
}

data class VisionResult(
    val category: VisionCategory,
    val confidence: Float,
    val scores: Map<VisionCategory, Float> = emptyMap(),
    val engine: VisionEngine = VisionEngine.HEURISTIC,
    val latencyMillis: Long = 0L,
    /** True when the engine could not decide reliably. Drives cautious behaviour. */
    val uncertain: Boolean = false,
) {
    companion object {
        val SAFE_FALLBACK = VisionResult(
            category = VisionCategory.SAFE,
            confidence = 0f,
            engine = VisionEngine.HEURISTIC,
            uncertain = true,
        )
    }
}

data class VisionEngineStatus(
    val engine: VisionEngine,
    val modelLoaded: Boolean,
    val modelName: String?,
    val inputWidth: Int,
    val inputHeight: Int,
    val labels: List<String> = emptyList(),
    val degradedReason: String? = null,
) {
    companion object {
        fun heuristic(reason: String? = null) = VisionEngineStatus(
            engine = VisionEngine.HEURISTIC,
            modelLoaded = false,
            modelName = null,
            inputWidth = 96,
            inputHeight = 96,
            labels = VisionCategory.entries.map { it.name },
            degradedReason = reason,
        )
    }
}
