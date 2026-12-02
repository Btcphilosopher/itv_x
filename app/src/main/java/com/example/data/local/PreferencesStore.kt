package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appPrefsDataStore by preferencesDataStore(name = "vistax_preferences")

data class AppPreferences(
    val selectedProfileId: String = "p1",
    val captionsDefault: Boolean = false,
    val reducedMotion: Boolean = false,
    val simulateOffline: Boolean = false,
    val serverBaseUrl: String = BuildConfig.API_BASE_URL,
    val wordmarkPrefix: String = "vista",
    val timezoneOverride: String? = null
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val SELECTED_PROFILE_ID = stringPreferencesKey("selected_profile_id")
        val CAPTIONS_DEFAULT = booleanPreferencesKey("captions_default")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val SIMULATE_OFFLINE = booleanPreferencesKey("simulate_offline")
        val SERVER_BASE_URL = stringPreferencesKey("server_base_url")
        val WORDMARK_PREFIX = stringPreferencesKey("wordmark_prefix")
        val TIMEZONE_OVERRIDE = stringPreferencesKey("timezone_override")
    }

    val preferences: Flow<AppPreferences> = context.appPrefsDataStore.data.map { prefs ->
        AppPreferences(
            selectedProfileId = prefs[Keys.SELECTED_PROFILE_ID] ?: "p1",
            captionsDefault = prefs[Keys.CAPTIONS_DEFAULT] ?: false,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            simulateOffline = prefs[Keys.SIMULATE_OFFLINE] ?: false,
            serverBaseUrl = prefs[Keys.SERVER_BASE_URL] ?: BuildConfig.API_BASE_URL,
            wordmarkPrefix = prefs[Keys.WORDMARK_PREFIX] ?: "vista",
            timezoneOverride = prefs[Keys.TIMEZONE_OVERRIDE]
        )
    }

    suspend fun setSelectedProfileId(profileId: String) {
        context.appPrefsDataStore.edit { it[Keys.SELECTED_PROFILE_ID] = profileId }
    }

    suspend fun setCaptionsDefault(enabled: Boolean) {
        context.appPrefsDataStore.edit { it[Keys.CAPTIONS_DEFAULT] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.appPrefsDataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setSimulateOffline(offline: Boolean) {
        context.appPrefsDataStore.edit { it[Keys.SIMULATE_OFFLINE] = offline }
    }

    suspend fun setWordmarkPrefix(prefix: String) {
        context.appPrefsDataStore.edit {
            it[Keys.WORDMARK_PREFIX] = prefix.ifBlank { "vista" }.take(14)
        }
    }

    suspend fun setTimezoneOverride(zoneId: String) {
        context.appPrefsDataStore.edit { it[Keys.TIMEZONE_OVERRIDE] = zoneId }
    }
}
