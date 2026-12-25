package com.faresblur.app.settings

import kotlinx.serialization.Serializable

enum class AppLanguage(val tag: String) {
    ARABIC("ar"),
    ENGLISH("en");

    val isRtl: Boolean get() = this == ARABIC
    val next: AppLanguage get() = if (this == ARABIC) ENGLISH else ARABIC
}

enum class ThemeVariant {
    /** Pure #080A0E background — the specification's primary identity. */
    OLED,

    /** Slightly lifted #10141D background for users who dislike pure black. */
    MIDNIGHT,
}

/** Presets map onto explicit thresholds so the UI never hides the numbers. */
enum class Sensitivity(val explicitThreshold: Float, val suggestiveThreshold: Float) {
    LOW(0.78f, 0.62f),
    BALANCED(0.62f, 0.42f),
    HIGH(0.46f, 0.28f),

    /** User-tuned pair of thresholds; see [FaresSettings.customExplicitThreshold]. */
    CUSTOM(0.62f, 0.42f),
}

/** What to do when the engine cannot decide (spec §11, step 8). */
enum class UncertainBehavior {
    CAUTIOUS_BLUR,
    ALLOW,
    BLOCK,
}

@Serializable
data class FaresSettings(
    val language: AppLanguage = AppLanguage.ARABIC,
    val theme: ThemeVariant = ThemeVariant.OLED,

    val onboardingCompleted: Boolean = false,
    val permissionWizardCompleted: Boolean = false,

    val protectionEnabled: Boolean = false,
    val screenScreeningEnabled: Boolean = true,
    val imageProtectionEnabled: Boolean = true,
    val videoProtectionEnabled: Boolean = true,
    val socialProtectionEnabled: Boolean = true,
    val textProtectionEnabled: Boolean = true,
    val websiteFilterEnabled: Boolean = true,
    val searchProtectionEnabled: Boolean = true,

    val sensitivity: Sensitivity = Sensitivity.BALANCED,
    val customExplicitThreshold: Float = 0.62f,
    val customSuggestiveThreshold: Float = 0.42f,
    val uncertainBehavior: UncertainBehavior = UncertainBehavior.CAUTIOUS_BLUR,

    val blurIntensity: Int = 72,
    val blurFullScreen: Boolean = true,
    val showBlockPage: Boolean = true,
    val blurAutoHideSeconds: Int = 0,

    val safeSearchEnabled: Boolean = true,
    val autoUpdateBlocklists: Boolean = false,
    val blockAdsTrackers: Boolean = false,

    val notificationsEnabled: Boolean = true,
    val historyRetentionDays: Int = 30,
    val verboseDiagnostics: Boolean = false,

    /** Empty set = every recognised application is protected. */
    val protectedPackages: Set<String> = emptySet(),
    val pausedPackages: Set<String> = emptySet(),

    /** Consent bookkeeping — the OS remains the source of truth and is re-checked. */
    val vpnConsentGranted: Boolean = false,
    val screenCaptureConsentGranted: Boolean = false,
) {
    val explicitThreshold: Float
        get() = if (sensitivity == Sensitivity.CUSTOM) customExplicitThreshold else sensitivity.explicitThreshold

    val suggestiveThreshold: Float
        get() = if (sensitivity == Sensitivity.CUSTOM) customSuggestiveThreshold else sensitivity.suggestiveThreshold

    fun isPackageMonitored(packageName: String?): Boolean {
        if (packageName == null) return false
        if (pausedPackages.contains(packageName)) return false
        if (protectedPackages.isEmpty()) return true
        return protectedPackages.contains(packageName)
    }

    companion object {
        /** Preferences key used by the DataStore repository. */
        const val JSON_KEY = "fares_settings_json"
    }
}
