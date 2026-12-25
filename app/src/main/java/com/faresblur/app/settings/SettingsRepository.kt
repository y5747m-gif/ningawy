package com.faresblur.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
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
        val raw = preferences[key]
        if (raw.isNullOrBlank()) {
            FaresSettings()
        } else {
            runCatching { json.decodeFromString<FaresSettings>(raw) }.getOrElse { error ->
                FLog.e(SCOPE, "settings decode failed: ${error.message}")
                FaresSettings()
            }
        }
    }

    suspend fun current(): FaresSettings = settings.first()

    suspend fun update(transform: (FaresSettings) -> FaresSettings): FaresSettings {
        var updated = current()
        context.faresDataStore.edit { preferences ->
            updated = transform(updated)
            preferences[key] = json.encodeToString(FaresSettings.serializer(), updated)
        }
        return updated
    }

    suspend fun replace(settings: FaresSettings) {
        context.faresDataStore.edit { preferences ->
            preferences[key] = json.encodeToString(FaresSettings.serializer(), settings)
        }
    }

    private companion object {
        const val SCOPE = "Settings"
    }
}
