package com.callreminder.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.callreminder.app.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SettingsRepository(private val context: Context) {

    private val KEY_MASTER_ENABLED = booleanPreferencesKey("pref_master_enabled")
    private val KEY_SHOW_NOTIFICATIONS = booleanPreferencesKey("pref_show_notifications")
    private val KEY_DEFAULT_SIM = intPreferencesKey("pref_default_sim")
    private val KEY_DEDUPLICATE_SECONDS = intPreferencesKey("pref_dedup_seconds")
    private val KEY_BACKEND_URL = stringPreferencesKey("pref_backend_url")
    private val KEY_VOBIZ_NUMBER = stringPreferencesKey("pref_vobiz_number")
    private val KEY_SELECTED_CARRIER = stringPreferencesKey("pref_selected_carrier")
    private val KEY_BACKEND_ACTIVATED = booleanPreferencesKey("pref_backend_activated")
    private val KEY_FORWARDING_CONFIRMED = booleanPreferencesKey("pref_forwarding_confirmed")
    private val KEY_VOICE_LANGUAGE = stringPreferencesKey("pref_voice_language")

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { preferences ->
        AppSettings(
            isMasterEnabled = preferences[KEY_MASTER_ENABLED] ?: true,
            showNotificationsOnReply = preferences[KEY_SHOW_NOTIFICATIONS] ?: true,
            defaultSimSlot = preferences[KEY_DEFAULT_SIM] ?: -1,
            deduplicateWindowSeconds = preferences[KEY_DEDUPLICATE_SECONDS] ?: 5,
            backendUrl = preferences[KEY_BACKEND_URL] ?: "https://troy-architecture-bryant-qty.trycloudflare.com",
            vobizNumber = preferences[KEY_VOBIZ_NUMBER] ?: "+917965862626",
            selectedCarrier = preferences[KEY_SELECTED_CARRIER] ?: "Airtel",
            isBackendActivated = preferences[KEY_BACKEND_ACTIVATED] ?: false,
            isForwardingConfirmed = preferences[KEY_FORWARDING_CONFIRMED] ?: false,
            defaultVoiceLanguage = preferences[KEY_VOICE_LANGUAGE] ?: "English (India)"
        )
    }

    suspend fun getSettings(): AppSettings {
        return settingsFlow.first()
    }

    suspend fun setMasterEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_MASTER_ENABLED] = enabled }
    }

    suspend fun setShowNotifications(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SHOW_NOTIFICATIONS] = enabled }
    }

    suspend fun setDefaultSimSlot(slot: Int) {
        context.dataStore.edit { it[KEY_DEFAULT_SIM] = slot }
    }

    suspend fun setBackendUrl(url: String) {
        context.dataStore.edit { it[KEY_BACKEND_URL] = url.trim() }
    }

    suspend fun setVobizNumber(number: String) {
        context.dataStore.edit { it[KEY_VOBIZ_NUMBER] = number.trim() }
    }

    suspend fun setSelectedCarrier(carrier: String) {
        context.dataStore.edit { it[KEY_SELECTED_CARRIER] = carrier }
    }

    suspend fun setBackendActivated(activated: Boolean) {
        context.dataStore.edit { it[KEY_BACKEND_ACTIVATED] = activated }
    }

    suspend fun setForwardingConfirmed(confirmed: Boolean) {
        context.dataStore.edit { it[KEY_FORWARDING_CONFIRMED] = confirmed }
    }

    suspend fun setDefaultVoiceLanguage(language: String) {
        context.dataStore.edit { it[KEY_VOICE_LANGUAGE] = language }
    }
}
