package com.faresblur.app.ai

import android.content.Context
import android.net.Uri
import com.faresblur.app.core.FLog
import com.faresblur.app.core.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Owns model files: the optional bundled asset, plus a user-imported model.
 * Import validates the file by actually instantiating a TFLite interpreter.
 */
class VisionModelStore(private val context: Context) {

    private val modelDir: File get() = File(context.filesDir, "vision").apply { mkdirs() }

    val importedModelFile: File get() = File(modelDir, "imported_model.tflite")
    val importedSpecFile: File get() = File(modelDir, "imported_model.json")

    fun bundledModelFile(): File? {
        val cached = File(modelDir, "bundled_model.tflite")
        if (cached.exists() && cached.length() > 0) return cached
        val assetName = "models/fares_vision_model.tflite"
        return runCatching {
            context.assets.open(assetName).use { input ->
                cached.outputStream().use { output -> input.copyTo(output) }
            }
            if (cached.length() > 0) cached else null
        }.getOrNull()
    }

    fun bundledSpec(): VisionModelSpec? = runCatching {
        context.assets.open("models/fares_vision_model.json").bufferedReader().use { it.readText() }
    }.getOrNull()?.let(VisionModelSpec::parse)

    fun importedSpec(): VisionModelSpec? =
        if (importedSpecFile.exists()) VisionModelSpec.parse(importedSpecFile.readText()) else null

    fun preferredModel(): Pair<File, VisionModelSpec?>? {
        val imported = importedModelFile
        if (imported.exists() && imported.length() > 0) return imported to importedSpec()
        val bundled = bundledModelFile() ?: return null
        return bundled to bundledSpec()
    }

    suspend fun import(uri: Uri): Outcome<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val target = importedModelFile
            context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "unable to open selected file" }
                target.outputStream().use { output -> input.copyTo(output) }
            }
            require(target.length() > 0) { "selected file is empty" }

            // Validate: instantiate the interpreter once with the shape we detect.
            val probe = TfliteVisionClassifier.create(
                modelFile = target,
                spec = VisionModelSpec(),
                threads = 2,
                engineLabel = "import-probe",
            )
            if (probe == null) {
                target.delete()
                return@runCatching Outcome.Failure("The selected file is not a usable TFLite image classifier.")
            }
            probe.close()

            // Persist a sidecar so the labels survive the next launch. If the
            // user imported a sidecar with the same base name, we keep it.
            val spec = importedSpec() ?: VisionModelSpec.DEFAULT_NSFW_LABELS.let {
                VisionModelSpec(name = "imported-model", labels = it)
            }
            importedSpecFile.writeText(VisionModelSpec.encode(spec))
            FLog.i("Vision/Store", "imported model ${target.length()} bytes")
            Outcome.Success(Unit)
        }.getOrElse { error ->
            FLog.e("Vision/Store", "import failed: ${error.message}")
            Outcome.Failure(error.message ?: "import failed", error)
        }
    }

    suspend fun importSpec(uri: Uri): Outcome<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("unable to read sidecar")
            val parsed = VisionModelSpec.parse(raw) ?: error("sidecar JSON is not a valid FARES model spec")
            importedSpecFile.writeText(VisionModelSpec.encode(parsed))
            Outcome.Success(Unit)
        }.getOrElse { error -> Outcome.Failure(error.message ?: "sidecar import failed", error) }
    }

    fun clearImported(): Boolean {
        val removed = importedModelFile.delete() or true
        importedSpecFile.delete()
        FLog.i("Vision/Store", "imported model cleared")
        return removed
    }

    fun hasImportedModel(): Boolean = importedModelFile.exists() && importedModelFile.length() > 0
}
