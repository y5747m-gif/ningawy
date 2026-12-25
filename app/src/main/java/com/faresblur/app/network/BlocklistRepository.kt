package com.faresblur.app.network

import android.content.Context
import com.faresblur.app.core.Clock
import com.faresblur.app.core.FLog
import com.faresblur.app.core.FaresDispatchers
import com.faresblur.app.core.Outcome
import com.faresblur.app.database.BlockedDomainEntity
import com.faresblur.app.database.FaresDatabase
import com.faresblur.app.security.SecureConfigStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference

/**
 * FARES SAFE WEB ENGINE data layer.
 *
 * Sources, in priority order:
 *  1. the curated seed list shipped in assets (works offline, first launch),
 *  2. user-added custom domains (stored encrypted when they contain hints about
 *     the user's private life),
 *  3. an optional remote list the user explicitly configures.
 *
 * The in-memory [DomainMatcher] is rebuilt lazily and swapped atomically, so the
 * VPN thread never blocks on the database.
 */
class BlocklistRepository(
    private val context: Context,
    private val database: FaresDatabase,
    private val secureStore: SecureConfigStore,
    private val dispatchers: FaresDispatchers,
    private val clock: Clock = Clock.SYSTEM,
) {

    private val domainDao = database.blockedDomainDao()
    private val matcherRef = AtomicReference(DomainMatcher())

    val ruleCount: Flow<Long> = domainDao.count()

    suspend fun ensureSeedLoaded(): Outcome<Unit> = withContext(dispatchers.io) {
        runCatching {
            val existing = domainDao.allDomains().size
            if (existing > 0) return@runCatching Outcome.Success(Unit)
            val seeds = readSeedAsset() + readCustomDomains()
            val now = clock.nowMillis()
            domainDao.insertAll(seeds.map { BlockedDomainEntity(it, SOURCE_SEED, now) })
            rebuildMatcher()
            FLog.i(SCOPE, "seed blocklist loaded (${seeds.size} rules)")
            Outcome.Success(Unit)
        }.getOrElse { error ->
            FLog.e(SCOPE, "seed load failed: ${error.message}")
            Outcome.Failure(error.message ?: "seed load failed", error)
        }
    }

    suspend fun rebuildMatcher(): DomainMatcher = withContext(dispatchers.io) {
        val fromDb = runCatching { domainDao.allDomains() }.getOrDefault(emptyList())
        val matcher = DomainMatcher(fromDb + readCustomDomains())
        matcherRef.set(matcher)
        FLog.d(SCOPE, "matcher rebuilt with ${matcher.size} rules")
        matcher
    }

    fun matcher(): DomainMatcher = matcherRef.get()

    /** Domain check used by the DNS thread — no database, no blocking I/O. */
    fun isBlocked(host: String): Boolean {
        if (matcherRef.get().size == 0) return false
        return matcherRef.get().matches(host)
    }

    suspend fun recordHit(host: String) = withContext(dispatchers.io) {
        val rule = matcherRef.get().matchRule(host) ?: return@withContext
        runCatching { domainDao.incrementHit(rule) }
    }

    suspend fun addCustomDomain(rawDomain: String): Outcome<Unit> = withContext(dispatchers.io) {
        val normalized = DomainMatcher.normalize(rawDomain)
        if (normalized.isBlank() || !normalized.contains('.')) {
            return@withContext Outcome.Failure("Enter a valid domain, e.g. example.com")
        }
        domainDao.upsert(BlockedDomainEntity(normalized, SOURCE_CUSTOM, clock.nowMillis()))
        persistCustomDomains()
        rebuildMatcher()
        Outcome.Success(Unit)
    }

    suspend fun removeCustomDomain(rawDomain: String): Outcome<Unit> = withContext(dispatchers.io) {
        val normalized = DomainMatcher.normalize(rawDomain)
        domainDao.delete(normalized)
        persistCustomDomains()
        rebuildMatcher()
        Outcome.Success(Unit)
    }

    suspend fun customDomains(): List<String> = withContext(dispatchers.io) {
        runCatching { domainDao.allDomains() }.getOrDefault(emptyList())
            .filter { domain ->
                // Custom entries are also mirrored in the encrypted store; the
                // database row is the render source, the secure copy is the backup.
                secureCustom().contains(domain)
            }
            .sorted()
    }

    suspend fun allRules(limit: Int = 500): List<BlockedDomainEntity> = withContext(dispatchers.io) {
        runCatching { domainDao.all() }.getOrDefault(emptyList())
            .sortedByDescending { it.addedAt }
            .take(limit)
    }

    suspend fun importFromUrl(url: String): Outcome<Int> = withContext(dispatchers.io) {
        val downloaded = downloadList(url)
        when (downloaded) {
            is Outcome.Failure -> downloaded
            is Outcome.Success -> {
                val now = clock.nowMillis()
                domainDao.deleteBySource(SOURCE_REMOTE)
                val inserted = domainDao.insertAll(
                    downloaded.value.map { BlockedDomainEntity(it, SOURCE_REMOTE, now) },
                )
                rebuildMatcher()
                FLog.i(SCOPE, "remote blocklist imported: ${downloaded.value.size} domains")
                Outcome.Success(downloaded.value.size)
            }
        }
    }

    suspend fun clearRemote(): Int = withContext(dispatchers.io) {
        val removed = domainDao.deleteBySource(SOURCE_REMOTE)
        rebuildMatcher()
        removed
    }

    fun blocklistSourceUrl(): String? = secureStore.getString(SecureConfigStore.KEY_BLOCKLIST_URL)

    fun setBlocklistSourceUrl(url: String?): Boolean =
        secureStore.putString(SecureConfigStore.KEY_BLOCKLIST_URL, url)

    private fun downloadList(url: String): Outcome<List<String>> {
        if (url.isBlank() || !url.startsWith("http")) return Outcome.Failure("Enter an https:// list URL")
        return runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 20_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "FaresBlur/1.0 (blocklist updater)")
                instanceFollowRedirects = true
            }
            connection.useConnection { stream ->
                stream.bufferedReader().useLines { lines ->
                    lines.mapNotNull { parseListLine(it) }
                        .take(MAX_REMOTE_RULES)
                        .toList()
                }
            }
        }.fold(
            onSuccess = { domains ->
                if (domains.isEmpty()) Outcome.Failure("The list contained no usable domains.") else Outcome.Success(domains)
            },
            onFailure = { error -> Outcome.Failure(error.message ?: "download failed", error) },
        )
    }

    private inline fun <T> HttpURLConnection.useConnection(block: (java.io.InputStream) -> T): T {
        try {
            if (responseCode !in 200..299) error("HTTP $responseCode")
            return inputStream.use(block)
        } finally {
            disconnect()
        }
    }

    @Suppress("unused")
    private fun sanity() = Unit

    private suspend fun readSeedAsset(): List<String> = runCatching {
        context.assets.open(SEED_ASSET).bufferedReader().useLines { lines ->
            lines.mapNotNull { parseListLine(it) }.toList()
        }
    }.getOrDefault(emptyList())

    private fun readCustomDomains(): List<String> = secureCustom()

    private fun secureCustom(): List<String> =
        secureStore.getString(SecureConfigStore.KEY_CUSTOM_DOMAINS)
            ?.split('\n')
            ?.map { DomainMatcher.normalize(it) }
            ?.filter { it.isNotBlank() && it.contains('.') }
            .orEmpty()

    private suspend fun persistCustomDomains() {
        val customs = runCatching { domainDao.all() }.getOrDefault(emptyList())
            .filter { it.source == SOURCE_CUSTOM }
            .map { it.domain }
        secureStore.putString(SecureConfigStore.KEY_CUSTOM_DOMAINS, customs.joinToString("\n"))
    }

    companion object {
        private const val SCOPE = "Blocklist"
        private const val SEED_ASSET = "blocklist/seed_domains.txt"
        private const val MAX_REMOTE_RULES = 400_000

        const val SOURCE_SEED = "seed"
        const val SOURCE_CUSTOM = "custom"
        const val SOURCE_REMOTE = "remote"

        /** Parses hosts-file / plain-domain / CSV list formats. */
        fun parseListLine(line: String): String? {
            var value = line.trim()
            if (value.isEmpty() || value.startsWith("#") || value.startsWith("!")) return null
            if (value.startsWith("//")) return null
            // hosts file: "0.0.0.0 ads.example.com"
            if (value.startsWith("0.0.0.0") || value.startsWith("127.0.0.1")) {
                value = value.substringAfter(' ').trim().substringBefore(' ')
            }
            value = value.substringBefore('#').substringBefore(',')
            val normalized = DomainMatcher.normalize(value)
            if (normalized.isBlank() || !normalized.contains('.')) return null
            if (normalized.startsWith("localhost")) return null
            return normalized
        }
    }
}
