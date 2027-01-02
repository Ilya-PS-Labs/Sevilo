package com.wuvilo.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wuvilo.core.model.WuviloSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.wuviloDataStore by preferencesDataStore(name = "wuvilo_settings")

/**
 * Local-only DataStore persistence for Wuvilo UI & browser settings.
 * Supports local JSON export/import backup (no cloud account sync in v1.0).
 */
class WuviloPreferencesDataStore(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val settingsKey = stringPreferencesKey("settings_json_v1")

    val settingsFlow: Flow<WuviloSettings> = context.wuviloDataStore.data.map { prefs ->
        val raw = prefs[settingsKey]
        if (raw.isNullOrBlank()) {
            WuviloSettings()
        } else {
            try {
                json.decodeFromString<WuviloSettings>(raw)
            } catch (_: Exception) {
                WuviloSettings()
            }
        }
    }

    suspend fun update(transform: (WuviloSettings) -> WuviloSettings) {
        context.wuviloDataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let {
                try {
                    json.decodeFromString<WuviloSettings>(it)
                } catch (_: Exception) {
                    WuviloSettings()
                }
            } ?: WuviloSettings()
            val updated = transform(current)
            prefs[settingsKey] = json.encodeToString(updated)
        }
    }

    fun exportToJson(settings: WuviloSettings): String = json.encodeToString(settings)

    suspend fun importFromJson(rawJson: String): Result<WuviloSettings> = runCatching {
        val decoded = json.decodeFromString<WuviloSettings>(rawJson)
        update { decoded }
        decoded
    }
}
