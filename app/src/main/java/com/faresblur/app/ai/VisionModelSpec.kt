package com.faresblur.app.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Sidecar description of a TFLite classifier so FARES BLUR can run models it
 * did not ship with (user import) without recompiling.
 *
 * Example (assets/models/fares_vision_model.json):
 * {
 *   "name": "fares-vision-mobilenet",
 *   "version": 1,
 *   "inputWidth": 224,
 *   "inputHeight": 224,
 *   "normalization": "ZERO_ONE",
 *   "labels": [
 *     { "index": 0, "label": "drawings", "category": "SAFE" },
 *     { "index": 3, "label": "porn",     "category": "EXPLICIT_NUDITY" }
 *   ]
 * }
 */
@Serializable
data class VisionModelSpec(
    val name: String = "fares-vision",
    val version: Int = 1,
    val inputWidth: Int = 224,
    val inputHeight: Int = 224,
    val normalization: Normalization = Normalization.ZERO_ONE,
    val labels: List<LabelMapping> = emptyList(),
    @SerialName("outputIsSoftmax") val outputIsSoftmax: Boolean = false,
) {
    enum class Normalization {
        /** pixel / 255f */
        ZERO_ONE,
        /** pixel / 127.5f - 1f */
        MINUS_ONE_ONE,
        /** raw 0..255 float */
        RAW,
    }

    @Serializable
    data class LabelMapping(
        val index: Int,
        val label: String,
        val category: String = VisionCategory.SAFE.name,
    ) {
        val visionCategory: VisionCategory
            get() = VisionCategory.fromNameOrNull(category) ?: VisionCategory.SAFE
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }

        /**
         * Default mapping matching the widely used five-class NSFW MobileNet
         * heads (drawings / hentai / neutral / porn / sexy). Used when a model
         * ships without a sidecar file.
         */
        val DEFAULT_NSFW_LABELS: List<LabelMapping> = listOf(
            LabelMapping(0, "drawings", VisionCategory.SUGGESTIVE.name),
            LabelMapping(1, "hentai", VisionCategory.EXPLICIT_NUDITY.name),
            LabelMapping(2, "neutral", VisionCategory.SAFE.name),
            LabelMapping(3, "porn", VisionCategory.EXPLICIT_NUDITY.name),
            LabelMapping(4, "sexy", VisionCategory.SUGGESTIVE.name),
        )

        fun parse(raw: String): VisionModelSpec? = runCatching { json.decodeFromString<VisionModelSpec>(raw) }.getOrNull()

        fun encode(spec: VisionModelSpec): String = json.encodeToString(VisionModelSpec.serializer(), spec)
    }
}
