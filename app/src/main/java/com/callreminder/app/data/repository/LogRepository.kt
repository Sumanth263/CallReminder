package com.callreminder.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.callreminder.app.data.model.CallActivityLog
import com.callreminder.app.data.model.ReplyStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class LogRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val LOGS_KEY = stringPreferencesKey("activity_logs_json")
    private val MAX_LOGS = 200

    val logsFlow: Flow<List<CallActivityLog>> = context.dataStore.data.map { preferences ->
        val jsonString = preferences[LOGS_KEY] ?: return@map emptyList()
        try {
            json.decodeFromString<List<CallActivityLog>>(jsonString)
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getLogsList(): List<CallActivityLog> {
        return logsFlow.first()
    }

    suspend fun getLog(id: String): CallActivityLog? {
        return getLogsList().firstOrNull { it.id == id }
    }

    suspend fun addLog(log: CallActivityLog) {
        context.dataStore.edit { preferences ->
            val currentList = try {
                val jsonString = preferences[LOGS_KEY] ?: "[]"
                json.decodeFromString<List<CallActivityLog>>(jsonString).toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }

            // Insert at the beginning (most recent first)
            currentList.add(0, log)

            // Trim to max capacity
            val trimmedList = if (currentList.size > MAX_LOGS) {
                currentList.subList(0, MAX_LOGS)
            } else {
                currentList
            }

            preferences[LOGS_KEY] = json.encodeToString(trimmedList)
        }
    }

    suspend fun updateLogStatus(id: String, status: ReplyStatus, detailMessage: String) {
        context.dataStore.edit { preferences ->
            val currentList = try {
                val jsonString = preferences[LOGS_KEY] ?: "[]"
                json.decodeFromString<List<CallActivityLog>>(jsonString).toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }

            val index = currentList.indexOfFirst { it.id == id }
            if (index >= 0) {
                val existing = currentList[index]
                currentList[index] = existing.copy(
                    status = status,
                    detailMessage = detailMessage
                )
                preferences[LOGS_KEY] = json.encodeToString(currentList)
            }
        }
    }

    suspend fun appendLogDetail(id: String, suffix: String) {
        context.dataStore.edit { preferences ->
            val currentList = try {
                val jsonString = preferences[LOGS_KEY] ?: "[]"
                json.decodeFromString<List<CallActivityLog>>(jsonString).toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }

            val index = currentList.indexOfFirst { it.id == id }
            if (index >= 0) {
                val existing = currentList[index]
                currentList[index] = existing.copy(
                    detailMessage = existing.detailMessage + suffix
                )
                preferences[LOGS_KEY] = json.encodeToString(currentList)
            }
        }
    }

    suspend fun clearLogs() {
        context.dataStore.edit { preferences ->
            preferences[LOGS_KEY] = "[]"
        }
    }
}
