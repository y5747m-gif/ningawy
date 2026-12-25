package com.faresblur.app.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import com.faresblur.app.core.Clock
import com.faresblur.app.core.FLog
import com.faresblur.app.core.FaresDispatchers
import com.faresblur.app.core.Outcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

/**
 * FARES VISION AI — the single entry point for visual classification.
 *
 * Responsibilities:
 *  - choose the best available engine (TFLite model when present, otherwise the
 *    built-in heuristic engine) and never lie about which one is running;
 *  - serialise inference so several capture sources cannot thrash the CPU;
 *  - expose honest health statistics for the dashboard and diagnostics.
 */
class FaresVisionAi(
    private val context: Context,
    private val modelStore: VisionModelStore,
    private val dispatchers: FaresDispatchers,
    private val clock: Clock = Clock.SYSTEM,
) {

    private val engineLock = Any()
    private val inferenceMutex = Mutex()

    private var classifier: VisionClassifier = HeuristicVisionClassifier()
    private val _status = MutableStateFlow(classifier.status)
    val status: StateFlow<VisionEngineStatus> = _status.asStateFlow()

    private val inferenceCount = AtomicLong()
    private val latencyTotal = AtomicLong()
    private val failureCount = AtomicLong()

    val totalInferences: Long get() = inferenceCount.get()
    val failures: Long get() = failureCount.get()
    val averageLatencyMillis: Long
        get() {
            val count = inferenceCount.get()
            return if (count == 0L) 0L else latencyTotal.get() / count
        }

    init {
        rebuildEngine()
    }

    /** Re-reads model files and swaps the engine. Safe to call at any time. */
    fun rebuildEngine() {
        synchronized(engineLock) {
            val previous = classifier
            val available = modelStore.preferredModel()
            if (available == null) {
                classifier = HeuristicVisionClassifier()
                _status.value = VisionEngineStatus.heuristic(
                    reason = "No TFLite model bundled or imported; using the built-in on-device engine.",
                )
                FLog.i(SCOPE, "engine=HEURISTIC (no model file)")
            } else {
                val (file, spec) = available
                val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
                val loaded = TfliteVisionClassifier.create(
                    modelFile = file,
                    spec = spec ?: VisionModelSpec.labelsForDefault(),
                    threads = threads,
                    engineLabel = file.nameWithoutExtension,
                )
                if (loaded != null) {
                    classifier = loaded
                    _status.value = loaded.status
                    FLog.i(SCOPE, "engine=TFLITE model=${file.name} ${loaded.status.inputWidth}x${loaded.status.inputHeight}")
                } else {
                    classifier = HeuristicVisionClassifier()
                    _status.value = VisionEngineStatus.heuristic(
                        reason = "Model file '${file.name}' could not be interpreted; heuristic engine active.",
                    )
                    FLog.w(SCOPE, "model load failed, heuristic active")
                }
            }
            if (previous !== classifier) runCatching { previous.close() }
        }
    }

    /**
     * Classifies one frame. Never throws: a broken engine degrades to an
     * explicitly *uncertain* result so the cautious path can decide.
     */
    suspend fun classify(bitmap: Bitmap): VisionResult = inferenceMutex.withLock {
        val started = clock.nowMillis()
        val engine = synchronized(engineLock) { classifier }
        val result = runCatching { engine.classify(bitmap) }.getOrElse { error ->
            failureCount.incrementAndGet()
            FLog.e(SCOPE, "inference failed: ${error.message}")
            VisionResult.SAFE_FALLBACK.copy(engine = engine.status.engine, latencyMillis = clock.nowMillis() - started)
        }
        inferenceCount.incrementAndGet()
        latencyTotal.addAndGet(result.latencyMillis)
        result
    }

    suspend fun importModel(uri: Uri): Outcome<Unit> {
        val outcome = modelStore.import(uri)
        if (outcome is Outcome.Success) rebuildEngine()
        return outcome
    }

    suspend fun importSidecar(uri: Uri): Outcome<Unit> {
        val outcome = modelStore.importSpec(uri)
        if (outcome is Outcome.Success) rebuildEngine()
        return outcome
    }

    suspend fun clearImportedModel(): Outcome<Unit> = withContext(dispatchers.io) {
        modelStore.clearImported()
        rebuildEngine()
        Outcome.Success(Unit)
    }

    fun deviceProfile(): String = buildString {
        append("cores=").append(Runtime.getRuntime().availableProcessors())
        append(" ram=").append(Runtime.getRuntime().maxMemory() / (1024 * 1024)).append("MB")
        append(" sdk=").append(Build.VERSION.SDK_INT)
        append(" abi=").append(Build.SUPPORTED_ABIS.firstOrNull() ?: "?")
    }

    fun close() {
        synchronized(engineLock) {
            runCatching { classifier.close() }
            classifier = HeuristicVisionClassifier()
            _status.value = classifier.status
        }
    }

    private companion object {
        const val SCOPE = "Vision"
    }
}

/** Convenience factory keeping model-spec defaults in one place. */
fun VisionModelSpec.Companion.labelsForDefault(): VisionModelSpec =
    VisionModelSpec(name = "fares-vision-default", labels = DEFAULT_NSFW_LABELS)
