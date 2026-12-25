package com.faresblur.app.database

import androidx.room.TypeConverter

/** Explicit enum <-> string conversion; keeps the schema readable and stable. */
class FaresConverters {

    @TypeConverter
    fun fromEventKind(kind: EventKind): String = kind.name

    @TypeConverter
    fun toEventKind(value: String): EventKind =
        runCatching { EventKind.valueOf(value) }.getOrDefault(EventKind.SYSTEM)

    @TypeConverter
    fun fromAction(action: ProtectionAction): String = action.name

    @TypeConverter
    fun toAction(value: String): ProtectionAction =
        runCatching { ProtectionAction.valueOf(value) }.getOrDefault(ProtectionAction.NOTIFIED)
}
