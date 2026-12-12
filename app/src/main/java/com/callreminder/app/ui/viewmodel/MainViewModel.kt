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
import com.callreminder.app.data.model.SimInfo
import com.callreminder.app.data.remote.BackendApiClient
import com.callreminder.app.data.remote.BackendCallRecord
import com.callreminder.app.data.remote.BackendHealthResponse
import com.callreminder.app.data.remote.BackendSchedulePayload
import com.callreminder.app.data.repository.LogRepository
import com.callreminder.app.data.repository.ScheduleRepository
import com.callreminder.app.data.repository.SettingsRepository
import com.callreminder.app.service.CallMonitorService
import com.callreminder.app.telephony.SmsSender
import com.callreminder.app.telephony.VoiceStorageManager
import com.callreminder.app.telephony.VoiceTtsGenerator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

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

    private val _userStatusMessage = MutableStateFlow<String?>(null)
    val backendStatusMessage: StateFlow<String?> = _userStatusMessage.asStateFlow()

    private val _diagnosticMessage = MutableStateFlow<String?>(null)
    val diagnosticMessage: StateFlow<String?> = _diagnosticMessage.asStateFlow()

    private val _isSyncingBackend = MutableStateFlow(false)
    val isSyncingBackend: StateFlow<Boolean> = _isSyncingBackend.asStateFlow()

    private val _isBackendReachable = MutableStateFlow<Boolean?>(null)
    val isBackendReachable: StateFlow<Boolean?> = _isBackendReachable.asStateFlow()

    private val _backendHealth = MutableStateFlow<BackendHealthResponse?>(null)
    val backendHealth: StateFlow<BackendHealthResponse?> = _backendHealth.asStateFlow()

    private val _vobizCalls = MutableStateFlow<List<BackendCallRecord>>(emptyList())
    val vobizCalls: StateFlow<List<BackendCallRecord>> = _vobizCalls.asStateFlow()

    private val _showEndSessionForwardingReminder = MutableStateFlow(false)
    val showEndSessionForwardingReminder: StateFlow<Boolean> = _showEndSessionForwardingReminder.asStateFlow()

    val activeScheduleNow: StateFlow<ReminderSchedule?> = combine(
        schedules,
        _currentTime,
        settings
    ) { scheduleList, time, currentSettings ->
        if (!currentSettings.isMasterEnabled) null
        else scheduleList.firstOrNull { it.matches(time) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val todayCallsHandledCount: StateFlow<Int> = combine(_vobizCalls, _currentTime) { remoteCalls, _ ->
        val todayPrefix = LocalDate.now().toString()
        remoteCalls.count { it.timestamp.startsWith(todayPrefix) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        refreshSims()
        checkPermissions()
        startTimeTicker()
        refreshCallActivity()
    }

    private fun startTimeTicker() {
        viewModelScope.launch {
            while (isActive) {
                _currentTime.value = LocalDateTime.now()
                delay(30_000)
            }
        }
    }

    fun refreshSims() {
        _availableSims.value = SmsSender.getAvailableSims(context)
    }

    fun checkPermissions() {
        val required = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            required.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        _missingPermissions.value = required.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
    }

    fun toggleSchedule(scheduleId: String, isEnabled: Boolean) {
        viewModelScope.launch {
            scheduleRepo.toggleSchedule(scheduleId, isEnabled)
            val backendUrl = settings.value.backendUrl.trim()
            if (!isEnabled) {
                BackendApiClient.deactivate(backendUrl).onSuccess {
                    _isBackendReachable.value = true
                    settingsRepo.setBackendActivated(false)
                    _userStatusMessage.value = "You're available again."
                    if (settings.value.isForwardingConfirmed) {
                        _showEndSessionForwardingReminder.value = true
                    }
                }
            } else {
                val schedule = scheduleRepo.getSchedulesList().firstOrNull { it.id == scheduleId }
                if (schedule != null) {
                    saveAndSyncSchedule(schedule.copy(isEnabled = true), activateImmediately = true)
                }
            }
        }
    }

    fun duplicateSchedule(schedule: ReminderSchedule) {
        viewModelScope.launch {
            val copy = schedule.copy(
                id = UUID.randomUUID().toString(),
                title = "${schedule.title} (Copy)",
                isEnabled = false
            )
            scheduleRepo.saveSchedule(copy)
            _userStatusMessage.value = "Schedule duplicated."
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
            _userStatusMessage.value = "Schedule deleted."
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

    fun setShowNotifications(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setShowNotifications(enabled)
        }
    }

    fun setForwardingConfirmed(confirmed: Boolean) {
        viewModelScope.launch {
            settingsRepo.setForwardingConfirmed(confirmed)
        }
    }

    fun setSelectedCarrier(carrier: String) {
        viewModelScope.launch {
            settingsRepo.setSelectedCarrier(carrier)
        }
    }

    fun setDefaultVoiceLanguage(language: String) {
        viewModelScope.launch {
            settingsRepo.setDefaultVoiceLanguage(language)
        }
    }

    fun updateDeveloperConfig(backendUrl: String, vobizNumber: String, carrier: String) {
        viewModelScope.launch {
            settingsRepo.setBackendUrl(backendUrl)
            settingsRepo.setVobizNumber(vobizNumber)
            settingsRepo.setSelectedCarrier(carrier)
        }
    }

    fun clearStatusMessage() {
        _userStatusMessage.value = null
    }

    fun dismissEndSessionReminder() {
        _showEndSessionForwardingReminder.value = false
    }

    fun testBackendConnection(customUrl: String? = null) {
        viewModelScope.launch {
            val url = (customUrl ?: settings.value.backendUrl).trim()
            _isSyncingBackend.value = true
            val result = BackendApiClient.checkHealth(url)
            result.onSuccess { health ->
                _isBackendReachable.value = true
                _backendHealth.value = health
                settingsRepo.setBackendActivated(health.isActivated)
                _diagnosticMessage.value = "Connected (${health.status}) • Audio ready: ${health.hasAudio} • Activated: ${health.isActivated}"
            }.onFailure { err ->
                _isBackendReachable.value = false
                _backendHealth.value = null
                _diagnosticMessage.value = "Connection failed ($url): ${err.message}"
            }
            _isSyncingBackend.value = false
        }
    }

    fun refreshVobizCalls() = refreshCallActivity()

    fun refreshCallActivity() {
        viewModelScope.launch {
            val url = settings.value.backendUrl.trim()
            BackendApiClient.getCalls(url).onSuccess { calls ->
                _isBackendReachable.value = true
                _vobizCalls.value = calls
            }.onFailure {
                _isBackendReachable.value = false
            }
        }
    }

    suspend fun generateTtsVoiceFile(text: String, scheduleId: String? = null): Result<File> {
        return VoiceTtsGenerator.synthesizeToWavFile(context, text, scheduleId)
    }

    fun saveAndSyncSchedule(
        schedule: ReminderSchedule,
        activateImmediately: Boolean = true,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSyncingBackend.value = true
            val backendUrl = settings.value.backendUrl.trim()
            var synced = false
            try {
                var updatedSchedule = schedule
                val localPath = schedule.voiceFilePath
                if (!localPath.isNullOrBlank()) {
                    val file = File(localPath)
                    if (file.exists()) {
                        BackendApiClient.uploadAudio(backendUrl, file).onSuccess { uploaded ->
                            updatedSchedule = updatedSchedule.copy(
                                remoteAudioFilename = uploaded.filename,
                                audioShareLink = uploaded.url
                            )
                        }
                    }
                }

                scheduleRepo.saveSchedule(updatedSchedule)

                val payload = buildBackendPayload(updatedSchedule, isActivated = activateImmediately)
                val response = if (activateImmediately) {
                    BackendApiClient.activate(backendUrl, payload)
                } else {
                    BackendApiClient.saveSchedule(backendUrl, payload)
                }

                response.onSuccess { res ->
                    _isBackendReachable.value = true
                    settingsRepo.setBackendActivated(res.isActivated)
                    synced = true
                    _userStatusMessage.value = if (activateImmediately) {
                        "Your voice message is ready."
                    } else {
                        "Schedule saved."
                    }
                }.onFailure {
                    _isBackendReachable.value = false
                    _userStatusMessage.value = "Schedule saved on your phone. Unable to connect to call assistant right now."
                }
            } finally {
                _isSyncingBackend.value = false
                onComplete(synced)
            }
        }
    }

    fun endActiveSession(scheduleId: String? = null) {
        viewModelScope.launch {
            _isSyncingBackend.value = true
            val backendUrl = settings.value.backendUrl.trim()
            try {
                if (scheduleId != null) {
                    scheduleRepo.toggleSchedule(scheduleId, false)
                }
                BackendApiClient.deactivate(backendUrl).onSuccess {
                    _isBackendReachable.value = true
                    settingsRepo.setBackendActivated(false)
                    _userStatusMessage.value = "You're available again."
                    if (settings.value.isForwardingConfirmed) {
                        _showEndSessionForwardingReminder.value = true
                    }
                }.onFailure {
                    _isBackendReachable.value = false
                    _userStatusMessage.value = "Unable to connect. Please try again."
                }
            } finally {
                _isSyncingBackend.value = false
            }
        }
    }

    private fun buildBackendPayload(schedule: ReminderSchedule, isActivated: Boolean?): BackendSchedulePayload {
        val today = LocalDate.now()
        val startDate = runCatching { LocalDate.parse(schedule.startDate) }.getOrDefault(today)
        val endDate = runCatching { LocalDate.parse(schedule.endDate) }.getOrDefault(today)
        val offset = ZoneId.systemDefault().rules.getOffset(Instant.now())
        val startIso = OffsetDateTime.of(startDate, LocalTime.of(schedule.startHour, schedule.startMinute), offset)
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        val endIso = OffsetDateTime.of(endDate, LocalTime.of(schedule.endHour, schedule.endMinute), offset)
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

        return BackendSchedulePayload(
            activityName = schedule.title,
            startDateTime = startIso,
            endDateTime = endIso,
            messageText = schedule.smsMessage,
            simCarrier = settings.value.selectedCarrier,
            vobizNumber = settings.value.vobizNumber,
            audioFilename = schedule.remoteAudioFilename,
            isActivated = isActivated
        )
    }

    fun clearLogs() {
        viewModelScope.launch {
            logRepo.clearLogs()
        }
    }

    fun getVoiceDuration(path: String): Int = VoiceStorageManager.getAudioDurationSeconds(context, path)
}
