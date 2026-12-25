package com.faresblur.app.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProtectionEventDao {

    @Insert
    suspend fun insert(event: ProtectionEventEntity): Long

    @Query("SELECT * FROM protection_events ORDER BY timestamp DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<ProtectionEventEntity>>

    @Query("SELECT COUNT(*) FROM protection_events")
    fun totalCount(): Flow<Long>

    @Query("SELECT kind, COUNT(*) AS total FROM protection_events GROUP BY kind")
    fun countsByKind(): Flow<List<KindCount>>

    @Query(
        "SELECT appPackage, COUNT(*) AS total FROM protection_events " +
            "WHERE appPackage IS NOT NULL GROUP BY appPackage ORDER BY total DESC LIMIT :limit",
    )
    fun topApps(limit: Int): Flow<List<AppCount>>

    @Query("SELECT COUNT(*) FROM protection_events WHERE timestamp >= :sinceMillis AND kind = :kind")
    suspend fun countSince(sinceMillis: Long, kind: EventKind): Int

    @Query("SELECT COUNT(*) FROM protection_events WHERE timestamp >= :sinceMillis")
    fun countSinceFlow(sinceMillis: Long): Flow<Long>

    @Query("DELETE FROM protection_events")
    suspend fun deleteAll()

    @Query("DELETE FROM protection_events WHERE timestamp < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("SELECT * FROM protection_events ORDER BY timestamp DESC LIMIT :limit")
    suspend fun recentOnce(limit: Int): List<ProtectionEventEntity>
}

@Dao
interface BlockedDomainDao {

    @Query("SELECT * FROM blocked_domains")
    suspend fun all(): List<BlockedDomainEntity>

    @Query("SELECT domain FROM blocked_domains")
    suspend fun allDomains(): List<String>

    @Query("SELECT COUNT(*) FROM blocked_domains")
    fun count(): Flow<Long>

    @Query("SELECT * FROM blocked_domains ORDER BY addedAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<BlockedDomainEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(domains: List<BlockedDomainEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(domain: BlockedDomainEntity)

    @Query("DELETE FROM blocked_domains WHERE domain = :domain")
    suspend fun delete(domain: String): Int

    @Query("DELETE FROM blocked_domains WHERE source = :source")
    suspend fun deleteBySource(source: String): Int

    @Query("UPDATE blocked_domains SET hits = hits + 1 WHERE domain = :domain")
    suspend fun incrementHit(domain: String)

    @Query("SELECT * FROM blocked_domains WHERE domain = :domain LIMIT 1")
    suspend fun find(domain: String): BlockedDomainEntity?
}
