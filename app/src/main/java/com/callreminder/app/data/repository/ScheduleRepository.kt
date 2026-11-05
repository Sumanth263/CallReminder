package com.callreminder.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.callreminder.app.data.model.ReminderSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "call_reminder_prefs")

class ScheduleRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val SCHEDULES_KEY = stringPreferencesKey("schedules_list_json")

    val schedulesFlow: Flow<List<ReminderSchedule>> = context.dataStore.data.map { preferences ->
        val jsonString = preferences[SCHEDULES_KEY] ?: return@map defaultSchedules()
        try {
            val list = json.decodeFromString<List<ReminderSchedule>>(jsonString)
            if (list.isEmpty()) defaultSchedules() else list
        } catch (e: Exception) {
            defaultSchedules()
        }
    }

    suspend fun getSchedulesList(): List<ReminderSchedule> {
        return schedulesFlow.first()
    }

    suspend fun saveSchedule(schedule: ReminderSchedule) {
        context.dataStore.edit { preferences ->
            val currentList = try {
                val jsonString = preferences[SCHEDULES_KEY] ?: "[]"
                json.decodeFromString<List<ReminderSchedule>>(jsonString).toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }

            val index = currentList.indexOfFirst { it.id == schedule.id }
            if (index >= 0) {
                currentList[index] = schedule
            } else {
                currentList.add(schedule)
            }

            preferences[SCHEDULES_KEY] = json.encodeToString(currentList)
        }
    }

    suspend fun deleteSchedule(scheduleId: String) {
        context.dataStore.edit { preferences ->
            val currentList = try {
                val jsonString = preferences[SCHEDULES_KEY] ?: "[]"
                json.decodeFromString<List<ReminderSchedule>>(jsonString).toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }

            currentList.removeAll { it.id == scheduleId }
            preferences[SCHEDULES_KEY] = json.encodeToString(currentList)
        }
    }

    suspend fun toggleSchedule(scheduleId: String, isEnabled: Boolean) {
        context.dataStore.edit { preferences ->
            val currentList = try {
                val jsonString = preferences[SCHEDULES_KEY] ?: "[]"
                json.decodeFromString<List<ReminderSchedule>>(jsonString).toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }

            val index = currentList.indexOfFirst { it.id == scheduleId }
            if (index >= 0) {
                currentList[index] = currentList[index].copy(isEnabled = isEnabled)
                preferences[SCHEDULES_KEY] = json.encodeToString(currentList)
            }
        }
    }

    private fun defaultSchedules(): List<ReminderSchedule> {
        return listOf(
            ReminderSchedule(
                id = "default_work_schedule",
                title = "Office & Meetings",
                smsMessage = "Hi! I am currently in a meeting and unable to take your call. I will get back to you as soon as possible.",
                startHour = 9,
                startMinute = 0,
                endHour = 17,
                endMinute = 0,
                activeDays = listOf(1, 2, 3, 4, 5), // Mon-Fri
                isEnabled = true
            ),
            ReminderSchedule(
                id = "default_night_schedule",
                title = "Night Rest / Do Not Disturb",
                smsMessage = "Hello, I am currently resting. If this is an urgent emergency, please reply URGENT or call again shortly.",
                startHour = 22,
                startMinute = 0,
                endHour = 7,
                endMinute = 0,
                activeDays = listOf(1, 2, 3, 4, 5, 6, 7), // Every day (overnight)
                isEnabled = false
            )
        )
    }
}
