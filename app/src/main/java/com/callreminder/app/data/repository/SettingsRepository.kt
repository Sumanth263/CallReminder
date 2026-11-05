package com.callreminder.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.callreminder.app.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SettingsRepository(private val context: Context) {

    private val KEY_MASTER_ENABLED = booleanPreferencesKey("pref_master_enabled")
    private val KEY_SHOW_NOTIFICATIONS = booleanPreferencesKey("pref_show_notifications")
    private val KEY_DEFAULT_SIM = intPreferencesKey("pref_default_sim")
    private val KEY_DEDUPLICATE_SECONDS = intPreferencesKey("pref_dedup_seconds")

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { preferences ->
        AppSettings(
            isMasterEnabled = preferences[KEY_MASTER_ENABLED] ?: true,
            showNotificationsOnReply = preferences[KEY_SHOW_NOTIFICATIONS] ?: true,
            defaultSimSlot = preferences[KEY_DEFAULT_SIM] ?: -1,
            deduplicateWindowSeconds = preferences[KEY_DEDUPLICATE_SECONDS] ?: 5
        )
    }

    suspend fun getSettings(): AppSettings {
        return settingsFlow.first()
    }

    suspend fun setMasterEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_MASTER_ENABLED] = enabled
        }
    }

    suspend fun setShowNotifications(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SHOW_NOTIFICATIONS] = enabled
        }
    }

    suspend fun setDefaultSimSlot(slot: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_DEFAULT_SIM] = slot
        }
    }
}
