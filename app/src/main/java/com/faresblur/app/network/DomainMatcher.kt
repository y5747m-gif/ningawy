package com.faresblur.app.network

import java.net.IDN

/**
 * Host matcher for the FARES SAFE WEB ENGINE.
 *
 * Semantics:
 *  - `example.com` blocks `example.com` and every subdomain.
 *  - `*.example.com` is treated identically (wildcards normalised away).
 *  - `www.` is stripped on both sides, trailing dots are removed and IDN hosts
 *    are converted to punycode so Arabic/IDN domains cannot slip through.
 *  - Matching is suffix-aware with a label boundary check, so
 *    `notexample.com` is *not* matched by `example.com`.
 */
class DomainMatcher(domains: Collection<String> = emptyList()) {

    private val rules: MutableSet<String> = mutableSetOf()

    init {
        addAll(domains)
    }

    val size: Int get() = rules.size

    fun addAll(domains: Collection<String>) {
        domains.forEach { add(it) }
    }

    fun add(domain: String) {
        val normalized = normalize(domain)
        if (normalized.isNotBlank() && normalized.contains('.')) rules.add(normalized)
    }

    fun matches(host: String): Boolean {
        val normalized = normalize(host)
        if (normalized.isBlank()) return false
        if (rules.contains(normalized)) return true

        var index = normalized.indexOf('.')
        while (index > 0 && index < normalized.length - 1) {
            val parent = normalized.substring(index + 1)
            if (rules.contains(parent)) return true
            index = normalized.indexOf('.', index + 1)
        }
        return false
    }

    /** Returns the rule that matched, useful for history/diagnostics. */
    fun matchRule(host: String): String? {
        val normalized = normalize(host)
        if (normalized.isBlank()) return null
        if (rules.contains(normalized)) return normalized
        var index = normalized.indexOf('.')
        while (index > 0 && index < normalized.length - 1) {
            val parent = normalized.substring(index + 1)
            if (rules.contains(parent)) return parent
            index = normalized.indexOf('.', index + 1)
        }
        return null
    }

    fun snapshot(): Set<String> = rules.toSet()

    companion object {
        fun normalize(raw: String): String {
            var host = raw.trim().lowercase()
            host = host.removePrefix("https://").removePrefix("http://")
            if (host.startsWith("*.")) host = host.removePrefix("*.")
            if (host.startsWith(".")) host = host.removePrefix(".")
            host = host.substringBefore('/')
            host = host.substringBefore(':')
            host = host.trimEnd('.')
            host = host.removePrefix("www.")
            if (host.equals("www", ignoreCase = true)) host = ""
            // Punycode for non-ASCII hosts; leave invalid input untouched so it
            // simply never matches instead of throwing at DNS time.
            if (host.any { it.code > 127 }) {
                host = runCatching { IDN.toASCII(host, IDN.ALLOW_UNASSIGNED).lowercase() }.getOrDefault(host)
            }
            return host
        }
    }
}
