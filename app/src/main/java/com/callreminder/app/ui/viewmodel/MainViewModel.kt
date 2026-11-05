package com.callreminder.app.ui.viewmodel

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.callreminder.app.data.model.AppSettings
import com.callreminder.app.data.model.CallActivityLog
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.data.model.ReplyStatus
import com.callreminder.app.data.model.SimInfo
import com.callreminder.app.data.repository.LogRepository
import com.callreminder.app.data.repository.ScheduleRepository
import com.callreminder.app.data.repository.SettingsRepository
import com.callreminder.app.service.CallMonitorService
import com.callreminder.app.telephony.SmsSender
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class MainViewModel(
    private val context: Context,
    private val scheduleRepo: ScheduleRepository,
    private val logRepo: LogRepository,
    private val settingsRepo: SettingsRepository
) : ViewModel() {

    val schedules: StateFlow<List<ReminderSchedule>> = scheduleRepo.schedulesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<CallActivityLog>> = logRepo.logsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _availableSims = MutableStateFlow<List<SimInfo>>(emptyList())
    val availableSims: StateFlow<List<SimInfo>> = _availableSims.asStateFlow()

    private val _currentTime = MutableStateFlow(LocalDateTime.now())
    val currentTime: StateFlow<LocalDateTime> = _currentTime.asStateFlow()

    private val _missingPermissions = MutableStateFlow<List<String>>(emptyList())
    val missingPermissions: StateFlow<List<String>> = _missingPermissions.asStateFlow()

    val activeScheduleNow: StateFlow<ReminderSchedule?> = combine(
        schedules,
        _currentTime,
        settings
    ) { scheduleList, time, currentSettings ->
        if (!currentSettings.isMasterEnabled) null
        else scheduleList.firstOrNull { it.matches(time) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val todayRepliesCount: StateFlow<Int> = logs.combine(_currentTime) { logList, _ ->
        val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        logList.count { it.timestamp >= todayStart && it.status == ReplyStatus.SENT_SUCCESS }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        refreshSims()
        checkPermissions()
        startTimeTicker()
    }

    private fun startTimeTicker() {
        viewModelScope.launch {
            while (isActive) {
                _currentTime.value = LocalDateTime.now()
                delay(30_000) // Update clock every 30 seconds
            }
        }
    }

    fun refreshSims() {
        _availableSims.value = SmsSender.getAvailableSims(context)
    }

    fun checkPermissions() {
        val required = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.SEND_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            required.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = required.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        _missingPermissions.value = missing
    }

    fun toggleSchedule(scheduleId: String, isEnabled: Boolean) {
        viewModelScope.launch {
            scheduleRepo.toggleSchedule(scheduleId, isEnabled)
        }
    }

    fun saveSchedule(schedule: ReminderSchedule) {
        viewModelScope.launch {
            scheduleRepo.saveSchedule(schedule)
        }
    }

    fun deleteSchedule(scheduleId: String) {
        viewModelScope.launch {
            scheduleRepo.deleteSchedule(scheduleId)
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setMasterEnabled(enabled)
            if (enabled) {
                CallMonitorService.startMonitoringService(context)
            } else {
                CallMonitorService.stopMonitoringService(context)
            }
        }
    }

    fun setDefaultSimSlot(slot: Int) {
        viewModelScope.launch {
            settingsRepo.setDefaultSimSlot(slot)
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            logRepo.clearLogs()
        }
    }
}
