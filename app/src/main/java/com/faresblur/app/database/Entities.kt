package com.faresblur.app.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Which protection module produced an event. */
enum class EventKind { IMAGE, VIDEO, TEXT, WEBSITE, SEARCH, SYSTEM }

/** What the protection stack actually did. */
enum class ProtectionAction { BLURRED, BLOCKED, NOTIFIED, ALLOWED, DEGRADED, STARTED, STOPPED }

/**
 * Privacy-safe protection event: metadata only.
 *
 * FARES BLUR never persists frames, screenshots, page content or message text —
 * [detail] carries a bounded reason code such as `skin=0.31 blob=0.22`.
 */
@Entity(
    tableName = "protection_events",
    indices = [Index("timestamp"), Index("kind"), Index("appPackage")],
)
data class ProtectionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val kind: EventKind,
    val action: ProtectionAction,
    val appPackage: String? = null,
    val category: String? = null,
    val confidence: Float = 0f,
    val detail: String? = null,
)

/** A domain rule stored locally (seed list, user entry or downloaded blocklist). */
@Entity(tableName = "blocked_domains", indices = [Index(value = ["domain"], unique = true)])
data class BlockedDomainEntity(
    @PrimaryKey val domain: String,
    val source: String,
    val addedAt: Long,
    var hits: Long = 0,
)

/** Aggregate row returned by the "count by kind" query. */
data class KindCount(
    val kind: String,
    val total: Long,
)

/** Aggregate row used by the "top protected apps" panel. */
data class AppCount(
    val appPackage: String?,
    val total: Long,
)
