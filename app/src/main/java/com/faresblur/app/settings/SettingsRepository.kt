package com.faresblur.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.toMutablePreferences
import androidx.datastore.preferences.core.toPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.faresblur.app.core.FLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.faresDataStore: DataStore<Preferences> by preferencesDataStore(name = "fares_settings")

/**
 * Single-source-of-truth settings store.
 *
 * The whole settings object is serialised to one preference entry: it keeps
 * migrations trivial (unknown keys are ignored) and makes every write atomic,
 * which matters because the protection services read settings from several
 * threads.
 */
class SettingsRepository(private val context: Context) {

    private val key = stringPreferencesKey(FaresSettings.JSON_KEY)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    val settings: Flow<FaresSettings> = context.faresDataStore.data.map { preferences ->
        decode(preferences[key])
    }

    suspend fun current(): FaresSettings = settings.first()

    /**
     * Atomic read-transform-write. The previous implementation read the
     * current value first (`current()`) and wrote it back in a separate
     * transaction, so two overlapping updates (e.g. rapid toggle taps from
     * two screens) silently lost one of the writes. [updateData] runs the
     * transform inside the store's own lock instead.
     */
    suspend fun update(transform: (FaresSettings) -> FaresSettings): FaresSettings {
        var updated: FaresSettings? = null
        context.faresDataStore.updateData { preferences ->
            val next = transform(decode(preferences[key]))
            updated = next
            preferences.toMutablePreferences().apply {
                this[key] = json.encodeToString(FaresSettings.serializer(), next)
            }.toPreferences()
        }
        return updated ?: current()
    }

    suspend fun replace(settings: FaresSettings) {
        context.faresDataStore.edit { preferences ->
            preferences[key] = json.encodeToString(FaresSettings.serializer(), settings)
        }
    }

    private fun decode(raw: String?): FaresSettings {
        if (raw.isNullOrBlank()) return FaresSettings()
        return runCatching { json.decodeFromString<FaresSettings>(raw) }.getOrElse { error ->
            FLog.e(SCOPE, "settings decode failed: ${error.message}")
            FaresSettings()
        }
    }

    private companion object {
        const val SCOPE = "Settings"
    }
}
