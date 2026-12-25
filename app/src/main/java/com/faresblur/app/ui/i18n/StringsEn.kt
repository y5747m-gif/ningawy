package com.faresblur.app.ui.i18n

import com.faresblur.app.blur.BlurOverlayManager
import com.faresblur.app.features.social_protection.Compatibility
import com.faresblur.app.features.social_protection.ProtectionFeature
import com.faresblur.app.permissions.CapabilityKind

object StringsEn : FaresStrings {

    override val appName = "FARES BLUR"
    override val tagline = "Protect your eyes. Control what you see."
    override val navDashboard = "Dashboard"
    override val navSocial = "Apps"
    override val navWeb = "Web"
    override val navHistory = "History"
    override val navSettings = "Settings"

    override val onboardSkip = "Skip"
    override val onboardNext = "Continue"
    override val onboardStart = "Set up permissions"
    override val ob1Title = "Protection that follows you"
    override val ob1Body =
        "FARES BLUR screens the apps you already use — social feeds, video, messaging and browsers — and hides explicit content the moment it appears."
    override val ob2Title = "One engine, five verdicts"
    override val ob2Body =
        "FARES VISION AI classifies every frame as safe, suggestive, partial nudity, explicit nudity or sexual content, with a confidence score you can tune."
    override val ob3Title = "Nothing leaves your phone"
    override val ob3Body =
        "Inference runs on-device. Frames are never uploaded, never saved, and the history stores reasons only — never images."

    override val permTitle = "Permission setup"
    override val permSubtitle =
        "FARES BLUR can only protect what Android lets it see. Each item below lists exactly why it is needed — and what stops working without it."
    override val permGrant = "Grant"
    override val permGranted = "Granted"
    override val permDenied = "Not granted"
    override val permContinue = "Continue to dashboard"
    override val permCoreWarning = "Core protection is incomplete until the overlay, accessibility, capture and DNS items are granted."
    override val permRevokeNote = "Android can revoke any of these at any time. Come back here to re-check — the dashboard always shows live status."

    override val dashTitle = "Protection"
    override val dashProtectionOn = "Protection active"
    override val dashProtectionOff = "Protection paused"
    override val dashEnable = "Activate protection"
    override val dashDisable = "Pause protection"
    override val dashHeroHint = "Blur, filtering and screening run in the background once you activate."
    override val dashLayersTitle = "Protection layers"
    override val dashRecentTitle = "Recent protection events"
    override val dashNoRecent = "No events recorded yet. That is a good sign — or protection is not active."
    override val dashHealthTitle = "Service health"
    override val dashHealthy = "Healthy"
    override val dashDegraded = "Degraded"
    override val dashFailed = "Stopped"
    override val dashEngine = "AI engine"
    override val dashImage = "Image protection"
    override val dashVideo = "Video protection"
    override val dashSocial = "Social media protection"
    override val dashWeb = "Website filtering"
    override val dashSearch = "Search protection"
    override val dashSamples = "%1\$d frames analysed"
    override val dashLatency = "%1\$d ms average inference"
    override val dashPermissionWarning = "Missing capabilities limit protection right now."
    override val dashOpenSettings = "Open setup"

    override val healthOverlay = "Blur overlay"
    override val healthAccessibility = "Accessibility service"
    override val healthVpn = "DNS filter (VPN)"
    override val healthCapture = "Screen capture"
    override val healthEngine = "Vision engine"
    override val healthDatabase = "Local database"

    override val socialTitle = "Cross-app protection"
    override val socialSubtitle =
        "Honest per-app capability report. Compatibility reflects how each app exposes its screen to Android — not a marketing claim."
    override val socialInstalled = "Installed"
    override val socialNotInstalled = "Not installed"
    override val socialNoApps = "No supported apps detected on this device."
    override val socialFeatures = "Active layers"
    override val socialLimits = "Limitations"
    override val socialProtectToggle = "Monitor this app"
    override val socialDnsOnlyNotice = "This app blocks screen capture. DNS filtering and notices only."
    override val socialCatSocial = "Social"
    override val socialCatMessaging = "Messaging"
    override val socialCatVideo = "Video"
    override val socialCatBrowser = "Browsers"

    override val aiTitle = "FARES VISION AI"
    override val aiSubtitle = "Detection sensitivity, decision thresholds and the on-device engine."
    override val aiSensitivity = "Sensitivity"
    override val sensLow = "Low"
    override val sensBalanced = "Balanced"
    override val sensHigh = "High"
    override val sensCustom = "Custom"
    override val aiExplicitThreshold = "Explicit threshold"
    override val aiSuggestiveThreshold = "Suggestive threshold"
    override val aiBlurIntensity = "Blur intensity"
    override val aiUncertainBehavior = "When unsure"
    override val uncertainBlur = "Cautious blur"
    override val uncertainAllow = "Allow"
    override val uncertainBlock = "Block"
    override val aiEngineTitle = "Engine"
    override val aiEngineModel = "TFLite model"
    override val aiEngineHeuristic = "Built-in heuristic"
    override val aiModelImport = "Import TFLite model"
    override val aiModelClear = "Remove imported model"
    override val aiModelNone = "No model file present"
    override val aiModelDegraded = "A model failed to load"
    override val aiImportFailed = "Import failed"
    override val aiModelHint =
        "Import any 224×224 (or any square) image classifier in .tflite format. FARES BLUR reads tensor shapes itself and validates the file before switching engines."
    override val aiInferences = "Inferences"

    override val imageTitle = "Image protection"
    override val imageSubtitle = "Static frames: feed thumbnails, photos, galleries."
    override val imageEnable = "Blur explicit images"
    override val imageNote =
        "Detection happens after the frame reaches the capture pipeline, so a fraction of a second of content can be visible. FARES BLUR never claims pre-exposure detection."

    override val videoTitle = "Video protection"
    override val videoSubtitle = "Adaptive frame sampling with blur held while content stays explicit."
    override val videoEnable = "Blur explicit video"
    override val videoSampling = "Sampling interval"
    override val videoSamplingHint =
        "The interval adapts to the device class, battery level and thermal state. Blur stays latched between samples, so longer intervals cost detection latency, not exposure."
    override val videoHold = "Hold time after a hit"

    override val webTitle = "Website protection"
    override val webSubtitle = "DNS-level filtering through Android's VpnService, on-device."
    override val webToggle = "Block adult websites"
    override val webAddDomain = "Add a domain"
    override val webDomainHint = "example.com"
    override val webRemoteUrl = "Remote blocklist URL"
    override val webUpdateNow = "Update list now"
    override val webRules = "%1\$d domain rules loaded"
    override val webSafeSearch = "Force SafeSearch"
    override val webSafeSearchNote =
        "Forces Google, YouTube and Bing safe endpoints by DNS answer rewriting. Browsers with DNS-over-HTTPS enabled bypass it — disable DoH for full protection."
    override val webClearRemote = "Remove downloaded list"
    override val webLimitations =
        "DNS filtering blocks domains, not pages inside a domain. Private VPNs and proxies can bypass it entirely."
    override val webBlockedTotal = "Blocked today"
    override val webCustomTitle = "Your domains"

    override val searchTitle = "Search protection"
    override val searchSubtitle = "Contextual Arabic + English query classification, on-device."
    override val searchPlaceholder = "Type a query to classify…"
    override val searchTest = "Classify"
    override val searchResultSafe = "Safe"
    override val searchResultSuggestive = "Suggestive"
    override val searchResultExplicit = "Explicit"
    override val searchNote =
        "Search classification is used for queries typed inside FARES BLUR and for text captured by the accessibility service. It never sends queries anywhere."
    override val searchEnable = "Classify search queries"

    override val historyTitle = "Protection history"
    override val historySubtitle = "Aggregated, privacy-safe counts. No images, no page content."
    override val historyTotal = "Total events"
    override val historyImages = "Images"
    override val historyVideos = "Video"
    override val historyWebsites = "Websites"
    override val historySearches = "Search"
    override val historyText = "Text"
    override val historySystem = "System"
    override val historyClear = "Delete all history"
    override val historyRetention = "Keep history for"
    override val historyEmpty = "Nothing recorded yet."
    override val historyPrivacy = "FARES BLUR stores reasons and counters only — never frames, screenshots or message text."
    override val historyExport = "Export statistics (JSON)"
    override val historyTopApps = "Most protected apps"

    override val privacyTitle = "Privacy center"
    override val privacySubtitle = "Everything FARES BLUR does with data, in plain language."
    override val privacyDataTitle = "What is processed"
    override val privacyDataBody =
        "Screen frames (only while you have an active capture session), foreground app names, domains resolved by the DNS filter, and text you choose to scan."
    override val privacyPermsTitle = "Permissions in use"
    override val privacyNetworkTitle = "Network"
    override val privacyNetworkBody =
        "No screen data is ever uploaded. The only network requests are blocklist downloads you explicitly trigger and the DNS lookups your own device already makes."
    override val privacyStoreTitle = "What is stored locally"
    override val privacyStoreBody =
        "Settings, an event log of reasons and counters, blocklist rules, and — if you imported one — a TFLite model. Sensitive configuration is encrypted with a hardware-backed key."
    override val privacyDeleteAll = "Erase all local data"
    override val privacyNoImages = "No images or screenshots are ever written to storage."

    override val settingsTitle = "Settings"
    override val settingsLanguage = "Language"
    override val settingsTheme = "Theme"
    override val themeOled = "AMOLED black"
    override val themeMidnight = "Midnight"
    override val settingsNotifications = "Notifications"
    override val settingsDiagnostics = "Diagnostics"
    override val settingsRunSelfTest = "Run self-test"
    override val settingsLogs = "Recent engine log"
    override val settingsAbout = "About"
    override val settingsVersion = "Version"
    override val settingsReset = "Reset all settings"
    override val settingsRetentionDays = "History retention (days)"
    override val settingsVpnNote =
        "Android requires you to approve the VPN each time it is turned on. Toggle it from the dashboard; FARES BLUR will remind you if it drops."
    override val settingsDeviceProfile = "Device profile"

    override val overlayTitleExplicit = "Explicit content hidden"
    override val overlayBodyExplicit =
        "FARES VISION AI detected explicit content and applied the protective blur. Nothing was saved."
    override val overlayTitleUncertain = "Content hidden — verification pending"
    override val overlayBodyUncertain =
        "The engine could not decide confidently, so the cautious behaviour you configured was applied."
    override val overlayTitleSite = "Website blocked"
    override val overlayBodySite = "This domain is on your protection list."
    override val overlayTitleText = "Sensitive text detected"
    override val overlayBodyText = "The text scan matched explicit terms. The screen was covered to protect you."
    override val overlayTitleManual = "Protection layer active"
    override val overlayBodyManual = "You triggered the protective layer manually."
    override val overlayAction = "Show for 10 seconds"

    override val notifChannelProtection = "Protection status"
    override val notifProtectionActive = "Protection active — screening supported apps"
    override val notifProtectionPaused = "Protection paused"
    override val notifCaptureStopped = "Screen capture stopped by the system. Tap to re-authorise."
    override val notifVpnStopped = "DNS filter stopped. Tap to restart."
    override val notifActionStop = "Pause"
    override val toastThrottled = "Please wait a moment"

    override val commonOn = "On"
    override val commonOff = "Off"
    override val commonBack = "Back"
    override val commonCancel = "Cancel"
    override val commonAdd = "Add"
    override val commonRemove = "Remove"
    override val commonSave = "Save"
    override val commonDone = "Done"
    override val commonRefresh = "Refresh"
    override val commonOk = "OK"
    override val commonUnknown = "Unknown"
    override val commonEnabled = "Enabled"
    override val commonDisabled = "Disabled"

    override fun capabilityTitle(kind: CapabilityKind): String = when (kind) {
        CapabilityKind.NOTIFICATIONS -> "Notifications"
        CapabilityKind.OVERLAY -> "Display over other apps"
        CapabilityKind.ACCESSIBILITY -> "Accessibility service"
        CapabilityKind.VPN_CONSENT -> "DNS filter (VPN consent)"
        CapabilityKind.SCREEN_CAPTURE -> "Screen capture consent"
        CapabilityKind.BATTERY_UNRESTRICTED -> "Battery optimisation exemption"
        CapabilityKind.USAGE_ACCESS -> "Usage access (optional)"
    }

    override fun capabilityWhy(kind: CapabilityKind): String = when (kind) {
        CapabilityKind.NOTIFICATIONS ->
            "Shows the always-on protection status and warns you the moment a layer stops working."
        CapabilityKind.OVERLAY ->
            "The protective blur is a system overlay. Without it FARES BLUR can detect content but cannot hide it."
        CapabilityKind.ACCESSIBILITY ->
            "Tells FARES BLUR which app is in the foreground and lets it detect explicit text in supported apps. It cannot read passwords, and you can exclude any app."
        CapabilityKind.VPN_CONSENT ->
            "The VpnService is used only to intercept DNS queries so adult domains can be answered locally. Traffic is not routed anywhere else and nothing is uploaded."
        CapabilityKind.SCREEN_CAPTURE ->
            "MediaProjection is the only legitimate way to see another app's screen. Android requires you to approve each session — FARES BLUR surfaces that honestly."
        CapabilityKind.BATTERY_UNRESTRICTED ->
            "Optional. Without it some manufacturers kill the screening service in the background."
        CapabilityKind.USAGE_ACCESS ->
            "Optional fallback for foreground-app detection when accessibility is off."
    }

    override fun compatibilityLabel(compatibility: Compatibility): String = when (compatibility) {
        Compatibility.CAPTURE_SUPPORTED -> "Capture supported"
        Compatibility.PARTIAL -> "Partially supported"
        Compatibility.CAPTURE_BLOCKED -> "Capture blocked by app"
        Compatibility.DNS_PRIMARY -> "DNS protection primary"
    }

    override fun featureLabel(feature: ProtectionFeature): String = when (feature) {
        ProtectionFeature.SCREEN_CAPTURE_BLUR -> "Screen blur"
        ProtectionFeature.ADAPTIVE_VIDEO_BLUR -> "Video guard"
        ProtectionFeature.TEXT_SCAN -> "Text scan"
        ProtectionFeature.DNS_FILTER -> "DNS filter"
        ProtectionFeature.SAFE_SEARCH -> "SafeSearch"
    }

    override fun overlayCopy(reason: BlurOverlayManager.OverlayReason): BlurOverlayManager.OverlayCopy =
        when (reason) {
            BlurOverlayManager.OverlayReason.EXPLICIT_IMAGE,
            BlurOverlayManager.OverlayReason.EXPLICIT_VIDEO,
            -> BlurOverlayManager.OverlayCopy(overlayTitleExplicit, overlayBodyExplicit, overlayAction)

            BlurOverlayManager.OverlayReason.UNCERTAIN ->
                BlurOverlayManager.OverlayCopy(overlayTitleUncertain, overlayBodyUncertain, overlayAction)

            BlurOverlayManager.OverlayReason.BLOCKED_SITE ->
                BlurOverlayManager.OverlayCopy(overlayTitleSite, overlayBodySite, overlayAction)

            BlurOverlayManager.OverlayReason.EXPLICIT_TEXT ->
                BlurOverlayManager.OverlayCopy(overlayTitleText, overlayBodyText, overlayAction)

            BlurOverlayManager.OverlayReason.MANUAL ->
                BlurOverlayManager.OverlayCopy(overlayTitleManual, overlayBodyManual, overlayAction)
        }
}
