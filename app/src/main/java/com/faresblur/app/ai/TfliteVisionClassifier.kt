package com.faresblur.app.ai

import android.graphics.Bitmap
import com.faresblur.app.core.FLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.exp
import kotlin.math.ln

/**
 * Real TensorFlow Lite inference backend.
 *
 * The interpreter is created from a memory-mapped model file (required for the
 * TFLite `File`/`ByteBuffer` constructor contract and kindest to low-end RAM),
 * tensor shapes and dtypes are read at runtime, and quantized or float outputs
 * are both supported. If the model or the runtime is unusable this class is
 * never constructed: [FaresVisionAi] keeps the heuristic engine and reports the
 * degradation instead of pretending a model is running.
 */
class TfliteVisionClassifier private constructor(
    private val interpreter: Interpreter,
    private val mappedModel: MappedByteBufferHolder,
    private val spec: VisionModelSpec,
    override val status: VisionEngineStatus,
    private val inputDataType: DataType,
    private val outputDataType: DataType,
    private val labelCount: Int,
    private val outputScale: Float,
    private val outputZeroPoint: Int,
) : VisionClassifier {

    private val inputSize = spec.inputWidth * spec.inputHeight * 3
    private val inputBuffer: ByteBuffer = when (inputDataType) {
        DataType.FLOAT32 -> ByteBuffer.allocateDirect(inputSize * 4).order(ByteOrder.nativeOrder())
        DataType.UINT8 -> ByteBuffer.allocateDirect(inputSize).order(ByteOrder.nativeOrder())
        else -> ByteBuffer.allocateDirect(inputSize).order(ByteOrder.nativeOrder())
    }
    private val floatOutput = Array(1) { FloatArray(labelCount) }
    private val byteOutput = Array(1) { ByteArray(labelCount) }

    private val scaled: Bitmap = Bitmap.createBitmap(spec.inputWidth, spec.inputHeight, Bitmap.Config.ARGB_8888)
    private val pixels = IntArray(spec.inputWidth * spec.inputHeight)

    override suspend fun classify(bitmap: Bitmap): VisionResult = withContext(Dispatchers.Default) {
        val started = System.nanoTime()
        val canvasBitmap = scaled
        val canvas = android.graphics.Canvas(canvasBitmap)
        canvas.drawBitmap(
            bitmap,
            android.graphics.Rect(0, 0, bitmap.width, bitmap.height),
            android.graphics.Rect(0, 0, spec.inputWidth, spec.inputHeight),
            null,
        )
        canvasBitmap.getPixels(pixels, 0, spec.inputWidth, 0, 0, spec.inputWidth, spec.inputHeight)
        inputBuffer.rewind()

        when (inputDataType) {
            DataType.FLOAT32 -> {
                for (color in pixels) {
                    val r = (color shr 16) and 0xFF
                    val g = (color shr 8) and 0xFF
                    val b = color and 0xFF
                    inputBuffer.putFloat(normalize(r))
                    inputBuffer.putFloat(normalize(g))
                    inputBuffer.putFloat(normalize(b))
                }
            }
            else -> {
                for (color in pixels) {
                    inputBuffer.put(((color shr 16) and 0xFF).toByte())
                    inputBuffer.put(((color shr 8) and 0xFF).toByte())
                    inputBuffer.put((color and 0xFF).toByte())
                }
            }
        }
        inputBuffer.rewind()

        val probabilities: FloatArray = if (outputDataType == DataType.FLOAT32) {
            interpreter.run(inputBuffer, floatOutput)
            toProbabilities(floatOutput[0])
        } else {
            interpreter.run(inputBuffer, byteOutput)
            val dequantized = FloatArray(labelCount) { index ->
                val raw = (byteOutput[0][index].toInt() and 0xFF).toFloat()
                (raw - outputZeroPoint) * outputScale
            }
            toProbabilities(dequantized)
        }

        val result = mapProbabilities(probabilities, (System.nanoTime() - started) / 1_000_000)
        FLog.d("Vision/TFLite", "category=${result.category} conf=${result.confidence} ${result.latencyMillis}ms")
        result
    }

    override fun close() {
        runCatching { interpreter.close() }
        runCatching { scaled.recycle() }
        mappedModel.release()
    }

    private fun normalize(channel: Int): Float = when (spec.normalization) {
        VisionModelSpec.Normalization.ZERO_ONE -> channel / 255f
        VisionModelSpec.Normalization.MINUS_ONE_ONE -> channel / 127.5f - 1f
        VisionModelSpec.Normalization.RAW -> channel.toFloat()
    }

    private fun toProbabilities(values: FloatArray): FloatArray {
        val alreadyProbabilities = !spec.outputIsSoftmax &&
            values.all { it in 0f..1f } &&
            kotlin.math.abs(values.sum() - 1f) < 0.02f
        if (alreadyProbabilities) return values

        val logits = values.copyOf()
        val maxLogit = logits.max()
        var sum = 0.0
        for (index in logits.indices) {
            val value = exp((logits[index] - maxLogit).toDouble())
            logits[index] = value.toFloat()
            sum += value
        }
        if (sum <= 0.0) return FloatArray(values.size) { 1f / values.size }
        for (index in logits.indices) logits[index] = (logits[index] / sum).toFloat()
        return logits
    }

    private fun mapProbabilities(probabilities: FloatArray, latency: Long): VisionResult {
        val labels = spec.labels
        if (labels.isEmpty()) {
            return VisionResult(
                category = VisionCategory.SAFE,
                confidence = 0f,
                engine = VisionEngine.TFLITE_MODEL,
                latencyMillis = latency,
                uncertain = true,
            )
        }

        val categoryScores = mutableMapOf<VisionCategory, Float>()
        VisionCategory.entries.forEach { categoryScores[it] = 0f }

        var bestIndex = 0
        var bestProbability = 0f
        labels.forEach { label ->
            val probability = probabilities.getOrElse(label.index) { 0f }
            categoryScores[label.visionCategory] = (categoryScores[label.visionCategory] ?: 0f) + probability
            if (probability > bestProbability) {
                bestProbability = probability
                bestIndex = label.index
            }
        }

        val bestLabel = labels.firstOrNull { it.index == bestIndex } ?: labels.first()
        val category = bestLabel.visionCategory
        // Recall bias: explicit classes are aggregated across their labels,
        // which is how the model family was trained to be consumed.
        val aggregated = categoryScores[category] ?: bestProbability
        val confidence = when {
            category == VisionCategory.SAFE -> bestProbability
            else -> kotlin.math.max(bestProbability, aggregated).coerceIn(0f, 1f)
        }
        val ordered = categoryScores.values.sortedDescending()
        val margin = ordered[0] - ordered.getOrElse(1) { 0f }

        return VisionResult(
            category = category,
            confidence = confidence,
            scores = categoryScores,
            engine = VisionEngine.TFLITE_MODEL,
            latencyMillis = latency,
            uncertain = confidence < 0.34f || margin < 0.05f,
        )
    }

    /** Keeps the mapped buffer reachable for GC; TFLite requires a live mapping. */
    class MappedByteBufferHolder(private val buffer: ByteBuffer) {
        fun release() = Unit
    }

    companion object {
        private const val TAG = "Vision/TFLite"

        fun create(
            modelFile: File,
            spec: VisionModelSpec,
            threads: Int,
            engineLabel: String,
        ): TfliteVisionClassifier? = runCatching {
            val options = Interpreter.Options().apply {
                setNumThreads(threads.coerceIn(1, 4))
                setUseXNNPACK(true)
            }
            val buffer = mapModel(modelFile)
            val interpreter = Interpreter(buffer, options)
            val inputTensor = interpreter.getInputTensor(0)
            val outputTensor = interpreter.getOutputTensor(0)
            val inputShape = inputTensor.shape()
            val outputShape = outputTensor.shape()

            val width = when {
                inputShape.size == 4 -> inputShape[2]
                inputShape.size == 3 -> inputShape[1]
                else -> 0
            }
            val height = when {
                inputShape.size == 4 -> inputShape[1]
                inputShape.size == 3 -> inputShape[0]
                else -> 0
            }
            require(width > 0 && height > 0) { "unsupported input shape ${inputShape.toList()}" }
            require(outputShape.isNotEmpty()) { "missing output tensor" }

            val labelCount = outputShape.last()
            val effectiveSpec = spec.copy(
                inputWidth = width,
                inputHeight = height,
                labels = spec.labels.ifEmpty { VisionModelSpec.DEFAULT_NSFW_LABELS.take(labelCount) },
            )
            val quantization = outputTensor.quantizationParams()
            val scale = quantization.scale.ifZeroOne()
            val zeroPoint = quantization.zeroPoint

            val status = VisionEngineStatus(
                engine = VisionEngine.TFLITE_MODEL,
                modelLoaded = true,
                modelName = engineLabel,
                inputWidth = width,
                inputHeight = height,
                labels = effectiveSpec.labels.map { it.label },
                degradedReason = null,
            )
            FLog.i(TAG, "model loaded: $engineLabel ${width}x$height labels=${labelCount} dtype=${inputTensor.dataType()}")
            TfliteVisionClassifier(
                interpreter = interpreter,
                mappedModel = MappedByteBufferHolder(buffer),
                spec = effectiveSpec,
                status = status,
                inputDataType = inputTensor.dataType(),
                outputDataType = outputTensor.dataType(),
                labelCount = labelCount,
                outputScale = scale,
                outputZeroPoint = zeroPoint,
            )
        }.onFailure { error ->
            FLog.e(TAG, "model load failed: ${error.message}")
        }.getOrNull()

        private fun Float.ifZeroOne(): Float = if (this > 0f) this else 1f / 255f

        private fun mapModel(file: File): ByteBuffer {
            RandomAccessFile(file, "r").use { access ->
                val channel = access.channel
                return channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size())
            }
        }

        @Suppress("unused")
        private fun log(value: Double) = ln(value)
    }
}
