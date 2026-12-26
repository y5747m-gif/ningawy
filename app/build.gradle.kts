import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

/**
 * FARES BLUR — native Android content protection.
 *
 * Release signing is intentionally kept out of the repository.
 * Provide either:
 *   - env vars FARES_KEYSTORE_FILE / FARES_KEYSTORE_PASSWORD / FARES_KEY_ALIAS / FARES_KEY_PASSWORD
 *   - or a keystore.properties file in the repository root (git-ignored)
 * Without them a release build falls back to the debug certificate so CI can
 * still produce an installable artifact.
 */
val signingPropertiesFile = rootProject.file("keystore.properties")
val signingProperties = Properties().apply {
    if (signingPropertiesFile.exists()) signingPropertiesFile.inputStream().use { load(it) }
}

fun signingValue(env: String, key: String): String? =
    (System.getenv(env) ?: signingProperties.getProperty(key))?.takeIf { it.isNotBlank() }

val releaseKeystore = signingValue("FARES_KEYSTORE_FILE", "storeFile")?.let { rootProject.file(it) }

android {
    namespace = "com.faresblur.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.faresblur.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        resourceConfigurations += listOf("en", "ar")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseKeystore != null && releaseKeystore.exists()) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = signingValue("FARES_KEYSTORE_PASSWORD", "storePassword")
                keyAlias = signingValue("FARES_KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("FARES_KEY_PASSWORD", "keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (signingConfigs.findByName("release") != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-Xjvm-default=all")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        // Keep TFLite models uncompressed so the runtime can memory-map them.
        noCompress += listOf("tflite", "onnx")
    }

    packaging {
        jniLibs {
            // TensorFlow Lite ships prebuilt .so files inside its AAR. Legacy
            // packaging (extractNativeLibs=true) makes the installer extract
            // them at install time, so the APK also installs on 16 KB
            // page-size devices (Android 15+) regardless of how the .so
            // files happen to be aligned inside the AAR.
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "META-INF/versions/9/previous-compilation-data.bin",
            )
        }
    }

    lint {
        // Lint findings must never block shipping an installable artifact in CI;
        // the report is still produced for review.
        abortOnError = false
        checkReleaseBuilds = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

/**
 * Optional build-time model bundling.
 * Set -PfaresVisionModelUrl=<url> (or gradle.properties) to drop a real
 * TFLite classifier into assets/models/fares_vision_model.tflite.
 * Failure is non-fatal: the app detects a missing model and uses its
 * built-in on-device heuristic engine instead of pretending to run AI.
 */
val faresVisionModelUrl: String = (findProperty("faresVisionModelUrl") as String?).orEmpty()

val fetchFaresVisionModel by tasks.registering {
    description = "Downloads the optional TFLite NSFW classifier into app assets."
    onlyIf { faresVisionModelUrl.isNotBlank() }
    doLast {
        val target = file("src/main/assets/models/fares_vision_model.tflite")
        target.parentFile.mkdirs()
        try {
            uri(faresVisionModelUrl).toURL().openStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            logger.lifecycle("FARES VISION AI: model bundled (${target.length()} bytes)")
        } catch (error: Exception) {
            logger.warn("FARES VISION AI: model download failed (${error.message}); building without bundled model.")
        }
    }
}

tasks.named("preBuild").configure { dependsOn(fetchFaresVisionModel) }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.tensorflow.lite)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
