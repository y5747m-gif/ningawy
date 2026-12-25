package com.faresblur.app.ui.i18n

import com.faresblur.app.blur.BlurOverlayManager
import com.faresblur.app.features.social_protection.Compatibility
import com.faresblur.app.features.social_protection.ProtectionFeature
import com.faresblur.app.permissions.CapabilityKind
import com.faresblur.app.settings.AppLanguage

/**
 * Full interface parity between Arabic (RTL) and English (LTR).
 *
 * A compiler-enforced interface is used instead of duplicated resource lookups so
 * that a missing translation becomes a build error rather than an English string
 * leaking into the Arabic UI.
 */
interface FaresStrings {

    // ---- identity ----
    val appName: String
    val tagline: String
    val navDashboard: String
    val navSocial: String
    val navWeb: String
    val navHistory: String
    val navSettings: String

    // ---- onboarding ----
    val onboardSkip: String
    val onboardNext: String
    val onboardStart: String
    val ob1Title: String
    val ob1Body: String
    val ob2Title: String
    val ob2Body: String
    val ob3Title: String
    val ob3Body: String

    // ---- permission wizard ----
    val permTitle: String
    val permSubtitle: String
    val permGrant: String
    val permGranted: String
    val permDenied: String
    val permContinue: String
    val permCoreWarning: String
    val permRevokeNote: String

    // ---- dashboard ----
    val dashTitle: String
    val dashProtectionOn: String
    val dashProtectionOff: String
    val dashEnable: String
    val dashDisable: String
    val dashHeroHint: String
    val dashLayersTitle: String
    val dashRecentTitle: String
    val dashNoRecent: String
    val dashHealthTitle: String
    val dashHealthy: String
    val dashDegraded: String
    val dashFailed: String
    val dashEngine: String
    val dashImage: String
    val dashVideo: String
    val dashSocial: String
    val dashWeb: String
    val dashSearch: String
    val dashSamples: String
    val dashLatency: String
    val dashPermissionWarning: String
    val dashOpenSettings: String

    // ---- services health ----
    val healthOverlay: String
    val healthAccessibility: String
    val healthVpn: String
    val healthCapture: String
    val healthEngine: String
    val healthDatabase: String

    // ---- social module ----
    val socialTitle: String
    val socialSubtitle: String
    val socialInstalled: String
    val socialNotInstalled: String
    val socialNoApps: String
    val socialFeatures: String
    val socialLimits: String
    val socialProtectToggle: String
    val socialDnsOnlyNotice: String
    val socialCatSocial: String
    val socialCatMessaging: String
    val socialCatVideo: String
    val socialCatBrowser: String

    // ---- AI settings ----
    val aiTitle: String
    val aiSubtitle: String
    val aiSensitivity: String
    val sensLow: String
    val sensBalanced: String
    val sensHigh: String
    val sensCustom: String
    val aiExplicitThreshold: String
    val aiSuggestiveThreshold: String
    val aiBlurIntensity: String
    val aiUncertainBehavior: String
    val uncertainBlur: String
    val uncertainAllow: String
    val uncertainBlock: String
    val aiEngineTitle: String
    val aiEngineModel: String
    val aiEngineHeuristic: String
    val aiModelImport: String
    val aiModelClear: String
    val aiModelNone: String
    val aiModelDegraded: String
    val aiImportFailed: String
    val aiModelHint: String
    val aiInferences: String

    // ---- image / video modules ----
    val imageTitle: String
    val imageSubtitle: String
    val imageEnable: String
    val imageNote: String
    val videoTitle: String
    val videoSubtitle: String
    val videoEnable: String
    val videoSampling: String
    val videoSamplingHint: String
    val videoHold: String

    // ---- website module ----
    val webTitle: String
    val webSubtitle: String
    val webToggle: String
    val webAddDomain: String
    val webDomainHint: String
    val webRemoteUrl: String
    val webUpdateNow: String
    val webRules: String
    val webSafeSearch: String
    val webSafeSearchNote: String
    val webClearRemote: String
    val webLimitations: String
    val webBlockedTotal: String
    val webCustomTitle: String

    // ---- search module ----
    val searchTitle: String
    val searchSubtitle: String
    val searchPlaceholder: String
    val searchTest: String
    val searchResultSafe: String
    val searchResultSuggestive: String
    val searchResultExplicit: String
    val searchNote: String
    val searchEnable: String

    // ---- history ----
    val historyTitle: String
    val historySubtitle: String
    val historyTotal: String
    val historyImages: String
    val historyVideos: String
    val historyWebsites: String
    val historySearches: String
    val historyText: String
    val historySystem: String
    val historyClear: String
    val historyRetention: String
    val historyEmpty: String
    val historyPrivacy: String
    val historyExport: String
    val historyTopApps: String

    // ---- privacy center ----
    val privacyTitle: String
    val privacySubtitle: String
    val privacyDataTitle: String
    val privacyDataBody: String
    val privacyPermsTitle: String
    val privacyNetworkTitle: String
    val privacyNetworkBody: String
    val privacyStoreTitle: String
    val privacyStoreBody: String
    val privacyDeleteAll: String
    val privacyNoImages: String

    // ---- settings ----
    val settingsTitle: String
    val settingsLanguage: String
    val settingsTheme: String
    val themeOled: String
    val themeMidnight: String
    val settingsNotifications: String
    val settingsDiagnostics: String
    val settingsRunSelfTest: String
    val settingsLogs: String
    val settingsAbout: String
    val settingsVersion: String
    val settingsReset: String
    val settingsRetentionDays: String
    val settingsVpnNote: String
    val settingsDeviceProfile: String

    // ---- overlay ----
    val overlayTitleExplicit: String
    val overlayBodyExplicit: String
    val overlayTitleUncertain: String
    val overlayBodyUncertain: String
    val overlayTitleSite: String
    val overlayBodySite: String
    val overlayTitleText: String
    val overlayBodyText: String
    val overlayTitleManual: String
    val overlayBodyManual: String
    val overlayAction: String

    // ---- services / notifications ----
    val notifChannelProtection: String
    val notifProtectionActive: String
    val notifProtectionPaused: String
    val notifCaptureStopped: String
    val notifVpnStopped: String
    val notifActionStop: String
    val toastThrottled: String

    // ---- common ----
    val commonOn: String
    val commonOff: String
    val commonBack: String
    val commonCancel: String
    val commonAdd: String
    val commonRemove: String
    val commonSave: String
    val commonDone: String
    val commonRefresh: String
    val commonOk: String
    val commonUnknown: String
    val commonEnabled: String
    val commonDisabled: String

    // ---- helpers ----
    fun capabilityTitle(kind: CapabilityKind): String
    fun capabilityWhy(kind: CapabilityKind): String
    fun compatibilityLabel(compatibility: Compatibility): String
    fun featureLabel(feature: ProtectionFeature): String
    fun overlayCopy(reason: BlurOverlayManager.OverlayReason): BlurOverlayManager.OverlayCopy
}

fun stringsFor(language: AppLanguage): FaresStrings = when (language) {
    AppLanguage.ARABIC -> StringsAr
    AppLanguage.ENGLISH -> StringsEn
}
