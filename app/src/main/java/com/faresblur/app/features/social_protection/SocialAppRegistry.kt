package com.faresblur.app.features.social_protection

/**
 * CROSS-APP SOCIAL MEDIA PROTECTION ENGINE — compatibility registry.
 *
 * This registry describes what FARES BLUR can *actually* do per application,
 * based on how each app renders content and whether it opts out of screen
 * capture (FLAG_SECURE). It deliberately contains no "fully supported" claims:
 *
 *  - Every third-party app is protected through the same public APIs, so the
 *    ceiling is "screen-capture based blur with MediaProjection consent".
 *  - Applications that mark surfaces secure cannot be captured at all; for them
 *    only DNS-level website filtering and the advisory notice apply.
 *  - Nothing here injects code into, hooks, or modifies another application.
 *
 * The list is a *declaration*; runtime checks (installed? capturable?) refine it
 * further in [SocialProtectionRepository].
 */
enum class AppCategory { SOCIAL, MESSAGING, VIDEO, BROWSER }

enum class ProtectionFeature {
    SCREEN_CAPTURE_BLUR,
    ADAPTIVE_VIDEO_BLUR,
    TEXT_SCAN,
    DNS_FILTER,
    SAFE_SEARCH,
}

enum class Compatibility {
    /** Surface is documented as capturable; frames reach FARES VISION AI. */
    CAPTURE_SUPPORTED,

    /** Capture works for most screens, but some surfaces are protected by the app. */
    PARTIAL,

    /** App sets FLAG_SECURE: no frames available, protection is advisory only. */
    CAPTURE_BLOCKED,

    /** Browser: in-page images are not capturable reliably; DNS is the strong layer. */
    DNS_PRIMARY,
}

data class SupportedApp(
    val packageName: String,
    val displayName: String,
    val category: AppCategory,
    val compatibility: Compatibility,
    val features: Set<ProtectionFeature>,
    val limitationNote: String,
)

object SocialAppRegistry {

    val apps: List<SupportedApp> = listOf(
        // ---------------- social ----------------
        SupportedApp(
            "com.facebook.katana", "Facebook", AppCategory.SOCIAL, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR, ProtectionFeature.TEXT_SCAN),
            "Feeds and Reels are captured; video ads and some in-app browsers can composite frames above the capture stream.",
        ),
        SupportedApp(
            "com.instagram.android", "Instagram", AppCategory.SOCIAL, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR, ProtectionFeature.TEXT_SCAN),
            "Reels and feed are captured; Stories with copy-protected media may render blank in the capture stream.",
        ),
        SupportedApp(
            "com.zhiliaoapp.musically", "TikTok", AppCategory.SOCIAL, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR),
            "Hardware-composited video may appear as a black frame to MediaProjection on some GPUs; DNS and text layers still apply.",
        ),
        SupportedApp(
            "com.snapchat.android", "Snapchat", AppCategory.SOCIAL, Compatibility.CAPTURE_BLOCKED,
            setOf(ProtectionFeature.DNS_FILTER),
            "Snapchat marks large parts of its UI as secure, so frames are unavailable. Only DNS filtering and advisory notices apply.",
        ),
        SupportedApp(
            "com.twitter.android", "X", AppCategory.SOCIAL, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR, ProtectionFeature.TEXT_SCAN),
            "Timeline and media viewer are captured; the in-app browser can swallow frames.",
        ),
        SupportedApp(
            "com.reddit.frontpage", "Reddit", AppCategory.SOCIAL, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR, ProtectionFeature.TEXT_SCAN),
            "NSFW-tagged galleries are the main target; some players fall back to surface composition.",
        ),
        SupportedApp(
            "com.pinterest", "Pinterest", AppCategory.SOCIAL, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.TEXT_SCAN),
            "Image grid is captured reliably; full-screen pin viewer uses transitions that can delay a frame.",
        ),
        SupportedApp(
            "com.instagram.barcelona", "Threads", AppCategory.SOCIAL, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.TEXT_SCAN),
            "Shares Instagram's rendering stack; same capture behaviour as Instagram.",
        ),

        // ---------------- messaging ----------------
        SupportedApp(
            "org.telegram.messenger", "Telegram", AppCategory.MESSAGING, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR, ProtectionFeature.TEXT_SCAN),
            "Secret chats and self-destructing media are FLAG_SECURE by design and cannot be screened.",
        ),
        SupportedApp(
            "org.telegram.plus", "Telegram Plus", AppCategory.MESSAGING, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR),
            "Third-party client: capture behaviour depends on the fork.",
        ),
        SupportedApp(
            "com.whatsapp", "WhatsApp", AppCategory.MESSAGING, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR),
            "View-once media is secure by design. Chat content is only scanned if text scanning is enabled — FARES BLUR never stores it.",
        ),
        SupportedApp(
            "com.facebook.orca", "Messenger", AppCategory.MESSAGING, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR),
            "Secret conversations and disappearing media are secure surfaces.",
        ),
        SupportedApp(
            "com.discord", "Discord", AppCategory.MESSAGING, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR, ProtectionFeature.TEXT_SCAN),
            "Spoiler tags and NSFW channels are handled by Discord itself; capture works for normal channels.",
        ),
        SupportedApp(
            "com.instagram.android.direct", "Instagram Direct", AppCategory.MESSAGING, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR),
            "Ephemeral media is secure; regular DMs are capturable.",
        ),

        // ---------------- video ----------------
        SupportedApp(
            "com.google.android.youtube", "YouTube", AppCategory.VIDEO, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.ADAPTIVE_VIDEO_BLUR, ProtectionFeature.SAFE_SEARCH),
            "Shorts and watch pages are captured; DRM-protected movies are secure surfaces. Restricted Mode is enforced at DNS level.",
        ),
        SupportedApp(
            "com.google.android.apps.youtube.music", "YouTube Music", AppCategory.VIDEO, Compatibility.PARTIAL,
            setOf(ProtectionFeature.SCREEN_CAPTURE_BLUR, ProtectionFeature.SAFE_SEARCH),
            "Music video thumbnails are the main surface; DRM streams are secure.",
        ),
        SupportedApp(
            "com.netflix.mediaclient", "Netflix", AppCategory.VIDEO, Compatibility.CAPTURE_BLOCKED,
            setOf(ProtectionFeature.DNS_FILTER),
            "DRM playback is FLAG_SECURE — no frames reach the engine by design.",
        ),

        // ---------------- browsers ----------------
        SupportedApp(
            "com.android.chrome", "Chrome", AppCategory.BROWSER, Compatibility.DNS_PRIMARY,
            setOf(ProtectionFeature.DNS_FILTER, ProtectionFeature.SAFE_SEARCH, ProtectionFeature.SCREEN_CAPTURE_BLUR),
            "Page content is captured as a bitmap (thumbnails/images get blurred), but in-page video and Incognito surfaces are unreliable. DNS filtering is the primary layer.",
        ),
        SupportedApp(
            "com.chrome.beta", "Chrome Beta", AppCategory.BROWSER, Compatibility.DNS_PRIMARY,
            setOf(ProtectionFeature.DNS_FILTER, ProtectionFeature.SAFE_SEARCH),
            "Same stack as Chrome; DNS is the reliable layer.",
        ),
        SupportedApp(
            "org.mozilla.firefox", "Firefox", AppCategory.BROWSER, Compatibility.DNS_PRIMARY,
            setOf(ProtectionFeature.DNS_FILTER, ProtectionFeature.SAFE_SEARCH, ProtectionFeature.SCREEN_CAPTURE_BLUR),
            "Firefox enables DNS-over-HTTPS by default in some regions — that bypasses DNS filtering. Disable DoH in Firefox for full protection.",
        ),
        SupportedApp(
            "com.microsoft.emmx", "Microsoft Edge", AppCategory.BROWSER, Compatibility.DNS_PRIMARY,
            setOf(ProtectionFeature.DNS_FILTER, ProtectionFeature.SAFE_SEARCH),
            "Secure DNS (DoH) in Edge bypasses DNS-level filtering unless disabled.",
        ),
        SupportedApp(
            "com.opera.browser", "Opera", AppCategory.BROWSER, Compatibility.DNS_PRIMARY,
            setOf(ProtectionFeature.DNS_FILTER, ProtectionFeature.SAFE_SEARCH),
            "Opera routes traffic through its own proxy, which hides the real destination from DNS filtering.",
        ),
        SupportedApp(
            "com.brave.browser", "Brave", AppCategory.BROWSER, Compatibility.DNS_PRIMARY,
            setOf(ProtectionFeature.DNS_FILTER, ProtectionFeature.SAFE_SEARCH),
            "DoH and its own ad-blocking stack can bypass DNS rules; capture is still available for page bitmaps.",
        ),
        SupportedApp(
            "com.sec.android.app.sbrowser", "Samsung Internet", AppCategory.BROWSER, Compatibility.DNS_PRIMARY,
            setOf(ProtectionFeature.DNS_FILTER, ProtectionFeature.SAFE_SEARCH, ProtectionFeature.SCREEN_CAPTURE_BLUR),
            "Private mode is a secure surface; normal tabs are capturable.",
        ),
    )

    private val byPackage: Map<String, SupportedApp> = apps.associateBy { it.packageName }

    fun find(packageName: String?): SupportedApp? = packageName?.let { byPackage[it] }

    fun byCategory(category: AppCategory): List<SupportedApp> = apps.filter { it.category == category }

    /** Package names used by the manifest `<queries>` block and by the UI. */
    val packageNames: List<String> get() = apps.map { it.packageName }
}
