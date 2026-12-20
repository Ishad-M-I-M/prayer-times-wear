package com.prayertimes.core.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prayertimes.core.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.prayerDataStore by preferencesDataStore(name = "prayer_times_prefs")

class SettingsStore(private val context: Context) {
    private val settingsKey = stringPreferencesKey("app_settings_json")
    private val dismissedPrayerKey = stringPreferencesKey("dismissed_prayer_token")
    private val snoozedUntilKey = stringPreferencesKey("snoozed_until_epoch_ms")
    private val lastSyncEpochKey = stringPreferencesKey("last_sync_epoch_ms")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val settingsFlow: Flow<AppSettings> = context.prayerDataStore.data.map { prefs ->
        val raw = prefs[settingsKey]
        if (raw.isNullOrBlank()) {
            AppSettings()
        } else {
            runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
        }
    }

    val dismissedPrayerTokenFlow: Flow<String?> = context.prayerDataStore.data.map { it[dismissedPrayerKey] }
    val snoozedUntilEpochMsFlow: Flow<Long> = context.prayerDataStore.data.map { it[snoozedUntilKey]?.toLongOrNull() ?: 0L }
    val lastSyncEpochMsFlow: Flow<Long> = context.prayerDataStore.data.map { it[lastSyncEpochKey]?.toLongOrNull() ?: 0L }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun saveSettings(settings: AppSettings) {
        val stamped = if (settings.updatedAtEpochMs == 0L) {
            settings.copy(updatedAtEpochMs = System.currentTimeMillis())
        } else {
            settings
        }
        context.prayerDataStore.edit { prefs ->
            prefs[settingsKey] = json.encodeToString(stamped)
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings {
        var updated = AppSettings()
        context.prayerDataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let {
                runCatching { json.decodeFromString<AppSettings>(it) }.getOrDefault(AppSettings())
            } ?: AppSettings()
            updated = transform(current).copy(updatedAtEpochMs = System.currentTimeMillis())
            prefs[settingsKey] = json.encodeToString(updated)
        }
        return updated
    }

    suspend fun setDismissedPrayerToken(token: String?) {
        context.prayerDataStore.edit { prefs ->
            if (token == null) prefs.remove(dismissedPrayerKey) else prefs[dismissedPrayerKey] = token
        }
    }

    suspend fun getDismissedPrayerToken(): String? = dismissedPrayerTokenFlow.first()

    suspend fun setSnoozedUntilEpochMs(epochMs: Long) {
        context.prayerDataStore.edit { prefs ->
            if (epochMs <= 0L) prefs.remove(snoozedUntilKey) else prefs[snoozedUntilKey] = epochMs.toString()
        }
    }

    suspend fun getSnoozedUntilEpochMs(): Long = snoozedUntilEpochMsFlow.first()

    suspend fun setLastSyncEpochMs(epochMs: Long) {
        context.prayerDataStore.edit { prefs ->
            prefs[lastSyncEpochKey] = epochMs.toString()
        }
    }
}
