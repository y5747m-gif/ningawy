package com.faresblur.app.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [ProtectionEventEntity::class, BlockedDomainEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(FaresConverters::class)
abstract class FaresDatabase : RoomDatabase() {

    abstract fun protectionEventDao(): ProtectionEventDao
    abstract fun blockedDomainDao(): BlockedDomainDao

    companion object {
        private const val NAME = "fares_blur.db"

        @Volatile
        private var instance: FaresDatabase? = null

        fun get(context: Context): FaresDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                FaresDatabase::class.java,
                NAME,
            )
                // Local-only analytics: no cloud backup is configured in the manifest,
                // and destructive migration is acceptable for a v1 local history.
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
