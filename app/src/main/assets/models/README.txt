FARES VISION AI — model directory
=================================

This folder can hold a real TensorFlow Lite image classifier:

  fares_vision_model.tflite   uint8/float32 input, e.g. [1,224,224,3]
  fares_vision_model.json     optional sidecar (labels + normalisation)

Why nothing is shipped here by default
--------------------------------------
FARES BLUR does not bundle a third-party NSFW model it cannot license and
verify. Instead it ships a real, documented on-device heuristic engine and lets
users add a model in either of two ways:

1. Build time  — set the Gradle property `faresVisionModelUrl` (gradle.properties
   or -P flag). The `fetchFaresVisionModel` task downloads the file into this
   folder during `assembleDebug`/`assembleRelease`.

2. Runtime     — AI Detection Settings → "Import TFLite model" picks a file from
   device storage. FARES BLUR validates it by instantiating the interpreter,
   stores it in app-private storage and swaps the engine live.

Sidecar format (JSON):

{
  "name": "fares-vision-mobilenet",
  "version": 1,
  "normalization": "ZERO_ONE",         // ZERO_ONE | MINUS_ONE_ONE | RAW
  "outputIsSoftmax": false,            // true if the model already outputs probabilities
  "labels": [
    { "index": 0, "label": "drawings", "category": "SUGGESTIVE" },
    { "index": 1, "label": "hentai",   "category": "EXPLICIT_NUDITY" },
    { "index": 2, "label": "neutral",  "category": "SAFE" },
    { "index": 3, "label": "porn",     "category": "EXPLICIT_NUDITY" },
    { "index": 4, "label": "sexy",     "category": "SUGGESTIVE" }
  ]
}

Input size is read from the model's input tensor at runtime, so 224x224 and
160x160 models both work without editing anything.
