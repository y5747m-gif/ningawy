package com.faresblur.app.history

import com.faresblur.app.core.Clock
import com.faresblur.app.core.FLog
import com.faresblur.app.core.FaresDispatchers
import com.faresblur.app.database.AppCount
import com.faresblur.app.database.EventKind
import com.faresblur.app.database.FaresDatabase
import com.faresblur.app.database.ProtectionAction
import com.faresblur.app.database.ProtectionEventEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class HistorySnapshot(
    val totalEvents: Long = 0,
    val counts: Map<EventKind, Long> = emptyMap(),
    val topApps: List<AppCount> = emptyList(),
    val recent: List<ProtectionEventEntity> = emptyList(),
    val domainRules: Long = 0,
) {
    fun count(kind: EventKind): Long = counts[kind] ?: 0L
}

@Serializable
data class ExportedStats(
    val generatedAt: Long,
    val totalEvents: Long,
    val counts: Map<String, Long>,
    val topApps: Map<String, Long>,
    val domainRules: Long,
)

/**
 * Privacy-preserving history.
 *
 * Only metadata is stored (kind, action, package, category, confidence, bounded
 * reason code). No frames, no page text, no message content — this is enforced
 * by the entity shape in `database/Entities.kt`, not by convention.
 */
class HistoryRepository(
    private val database: FaresDatabase,
    private val dispatchers: FaresDispatchers,
    private val clock: Clock = Clock.SYSTEM,
) {

    private val eventDao = database.protectionEventDao()
    private val domainDao = database.blockedDomainDao()

    private val lastSignature = AtomicLong(0)
    private var lastSignatureValue: String = ""

    fun snapshot(limit: Int = 80): Flow<HistorySnapshot> = combine(
        eventDao.totalCount(),
        eventDao.countsByKind(),
        eventDao.topApps(5),
        eventDao.recent(limit),
        domainDao.count(),
    ) { total, counts, topApps, recent, domains ->
        HistorySnapshot(
            totalEvents = total,
            counts = counts.associate { it.kind.toEventKind() to it.total },
            topApps = topApps,
            recent = recent,
            domainRules = domains,
        )
    }

    /** Live counter for the dashboard hero card (rolling 24h window). */
    fun rollingDayCount(): Flow<Long> {
        val since = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        return eventDao.countSinceFlow(since)
    }

    suspend fun record(
        kind: EventKind,
        action: ProtectionAction,
        appPackage: String? = null,
        category: String? = null,
        confidence: Float = 0f,
        detail: String? = null,
        throttleMillis: Long = 6_000L,
    ) {
        withContext(dispatchers.io) {
            val now = clock.nowMillis()
            val signature = "$kind|$action|$appPackage|$category"
            if (signature == lastSignatureValue && now - lastSignature.get() < throttleMillis) return@withContext
            lastSignatureValue = signature
            lastSignature.set(now)
            runCatching {
                eventDao.insert(
                    ProtectionEventEntity(
                        timestamp = now,
                        kind = kind,
                        action = action,
                        appPackage = appPackage,
                        category = category,
                        confidence = confidence,
                        detail = detail?.take(160),
                    ),
                )
            }.onFailure { error ->
                FLog.e(SCOPE, "event insert failed: ${error.message}")
            }
        }
    }

    suspend fun incrementDomainHit(domain: String) = withContext(dispatchers.io) {
        runCatching { domainDao.incrementHit(domain) }
    }

    suspend fun clearAll() = withContext(dispatchers.io) {
        eventDao.deleteAll()
        FLog.i(SCOPE, "history cleared by user")
    }

    suspend fun prune(retentionDays: Int): Int = withContext(dispatchers.io) {
        if (retentionDays <= 0) return@withContext 0
        val cutoff = clock.nowMillis() - retentionDays.toLong() * 24 * 60 * 60 * 1000
        val removed = eventDao.deleteOlderThan(cutoff)
        if (removed > 0) FLog.i(SCOPE, "pruned $removed events older than ${retentionDays}d")
        removed
    }

    suspend fun exportStats(): ExportedStats = withContext(dispatchers.io) {
        val counts = mutableMapOf<String, Long>()
        EventKind.entries.forEach { counts[it.name] = 0 }
        val top = mutableMapOf<String, Long>()
        val (total, domainCount) = runCatching {
            val recent = eventDao.recentOnce(5_000)
            recent.forEach { event ->
                counts[event.kind.name] = (counts[event.kind.name] ?: 0) + 1
                event.appPackage?.let { top[it] = (top[it] ?: 0) + 1 }
            }
            recent.size.toLong() to domainDao.allDomains().size.toLong()
        }.getOrElse { 0L to 0L }
        ExportedStats(
            generatedAt = clock.nowMillis(),
            totalEvents = total,
            counts = counts,
            topApps = top,
            domainRules = domainCount,
        )
    }

    fun exportJson(stats: ExportedStats): String =
        Json { prettyPrint = true }.encodeToString(ExportedStats.serializer(), stats)

    private fun String.toEventKind(): EventKind =
        runCatching { EventKind.valueOf(this) }.getOrDefault(EventKind.SYSTEM)

    private companion object {
        const val SCOPE = "History"
    }
}
