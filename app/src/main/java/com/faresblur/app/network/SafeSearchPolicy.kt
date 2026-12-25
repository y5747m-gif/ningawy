package com.faresblur.app.network

/**
 * SafeSearch enforcement at the DNS layer.
 *
 * How it works: for a known search/video host we answer the A query with the
 * provider's own "safe" edge address instead of the resolved one. That is the
 * same technique Pi-hole and router-level filters use, and it works because the
 * providers publish dedicated safe endpoints.
 *
 * Honest limits (reported in-app, not hidden):
 *  - HTTPS + DNS-over-HTTPS inside a browser bypasses DNS answers entirely.
 *  - Only providers publishing a safe endpoint can be forced (Google, YouTube,
 *    Bing). DuckDuckGo/Yandex cannot be forced at DNS level.
 *  - Forcing IPs can break unrelated Google services on some networks; this is
 *    why the feature is opt-in and individually toggleable.
 */
data class SafeSearchDirective(
    val provider: String,
    val hostSuffixes: List<String>,
    val forcedIpv4: String,
    val note: String,
)

object SafeSearchPolicy {

    val directives: List<SafeSearchDirective> = listOf(
        SafeSearchDirective(
            provider = "Google",
            hostSuffixes = listOf("google.com", "google.co", "google.com.eg", "google.com.sa", "google.ae"),
            forcedIpv4 = "216.239.38.120", // forcesafesearch.google.com
            note = "Answers www.google.* with the forced-SafeSearch edge.",
        ),
        SafeSearchDirective(
            provider = "YouTube",
            hostSuffixes = listOf("youtube.com", "youtube-nocookie.com", "youtu.be", "googlevideo.com"),
            forcedIpv4 = "216.239.38.120", // restrict.youtube.com
            note = "Applies YouTube Restricted Mode at the DNS level.",
        ),
        SafeSearchDirective(
            provider = "Bing",
            hostSuffixes = listOf("bing.com"),
            forcedIpv4 = "204.79.197.220", // strict.bing.com
            note = "Answers bing.com with the Strict SafeSearch edge.",
        ),
    )

    /** Providers that cannot be enforced by DNS alone — surfaced in the UI. */
    val unsupportedProviders: List<String> = listOf("DuckDuckGo", "Yandex", "Brave Search", "Startpage")

    fun directiveFor(host: String): SafeSearchDirective? {
        val normalized = DomainMatcher.normalize(host)
        if (normalized.isBlank()) return null
        for (directive in directives) {
            for (suffix in directive.hostSuffixes) {
                // Match the suffix itself plus any subdomain of it, but never a
                // lookalike such as "notgoogle.com".
                if (normalized == suffix || normalized.endsWith(".$suffix")) return directive
            }
        }
        return null
    }
}
