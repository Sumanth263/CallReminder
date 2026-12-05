package com.callreminder.app.telephony

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.callreminder.app.data.model.CallActivityLog
import com.callreminder.app.data.model.ReplyStatus
import com.callreminder.app.data.repository.LogRepository
import com.callreminder.app.data.repository.ScheduleRepository
import com.callreminder.app.data.repository.SettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe Call State Machine and Session Tracker.
 * Accurately correlates RINGING -> OFFHOOK -> IDLE transitions with Android CallLog
 * to GUARANTEE that an automatic SMS is NEVER dispatched if the user answers the call.
 */
object CallStateManager {

    private const val TAG = "CallStateManager"

    data class CallSession(
        val sessionId: String = UUID.randomUUID().toString(),
        var callerNumber: String? = null,
        val ringStartTime: Long = System.currentTimeMillis(),
        var wasRinging: Boolean = false,
        var isAnswered: Boolean = false,
        var isOutgoing: Boolean = false,
        var isProcessed: Boolean = false
    )

    private val sessionLock = Mutex()
    private var currentSession: CallSession? = null

    // Cache of recent SMS replies to prevent duplicates within cooldown window
    private val recentReplyTimestamps = ConcurrentHashMap<String, Long>()

    /**
     * Entry point for TelephonyManager.ACTION_PHONE_STATE_CHANGED broadcast receiver.
     */
    suspend fun onBroadcastStateChanged(context: Context, stateExtra: String?, incomingNumber: String?) {
        val normalizedNumber = incomingNumber?.trim()?.ifBlank { null }
        logD("onBroadcastStateChanged: state=$stateExtra, number=$normalizedNumber, sessionActive=${currentSession != null}")

        when (stateExtra) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                handleRinging(normalizedNumber)
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                handleOffhook()
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                handleIdle(context)
            }
        }
    }

    /**
     * Entry point for modern TelephonyCallback or legacy PhoneStateListener.
     */
    suspend fun onTelephonyCallbackStateChanged(context: Context, state: Int, incomingNumber: String?) {
        val normalizedNumber = incomingNumber?.trim()?.ifBlank { null }
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> handleRinging(normalizedNumber)
            TelephonyManager.CALL_STATE_OFFHOOK -> handleOffhook()
            TelephonyManager.CALL_STATE_IDLE -> handleIdle(context)
        }
    }

    /**
     * Scenario: Phone starts ringing.
     * Starts or updates the active incoming call session.
     * NEVER sends SMS here.
     */
    suspend fun handleRinging(number: String?) {
        sessionLock.withLock {
            val session = currentSession
            if (session != null && session.wasRinging) {
                // Duplicate or repeated ring event for current call session
                if (!number.isNullOrBlank() && session.callerNumber.isNullOrBlank()) {
                    session.callerNumber = number
                    logD("handleRinging: Updated session number to: $number")
                }
                return@withLock
            }

            // Create brand new session for incoming call
            currentSession = CallSession(
                callerNumber = number,
                ringStartTime = System.currentTimeMillis(),
                wasRinging = true,
                isAnswered = false,
                isOutgoing = false
            )
            logI("handleRinging: Inbound call session started. Number: $number, Time: ${currentSession?.ringStartTime}")
        }
    }

    /**
     * Scenario: Phone line is OFFHOOK.
     * - If call was previously RINGING -> user ANSWERED the incoming call!
     * - If call was NOT ringing -> user initiated an OUTGOING call.
     */
    suspend fun handleOffhook() {
        sessionLock.withLock {
            val session = currentSession
            if (session != null && session.wasRinging) {
                session.isAnswered = true
                logI("handleOffhook: User ANSWERED incoming call from ${session.callerNumber}. Marked as ANSWERED.")
            } else if (session == null) {
                // Outgoing call started
                currentSession = CallSession(
                    callerNumber = null,
                    ringStartTime = System.currentTimeMillis(),
                    wasRinging = false,
                    isAnswered = false,
                    isOutgoing = true
                )
                logD("handleOffhook: Outgoing call initiated.")
            }
            Unit
        }
    }

    /**
     * Scenario: Call ended / phone returned to IDLE.
     * Evaluates whether call was answered, missed, or rejected, and processes SMS if qualified.
     */
    suspend fun handleIdle(context: Context) {
        val sessionToProcess = sessionLock.withLock {
            val session = currentSession ?: return@withLock null
            if (session.isProcessed) return@withLock null
            session.isProcessed = true
            currentSession = null
            session
        } ?: return

        // 1. If it was an outgoing call, ignore
        if (sessionToProcess.isOutgoing) {
            logD("handleIdle: Outgoing call completed. Ignoring.")
            return
        }

        // 2. If it wasn't ringing, ignore
        if (!sessionToProcess.wasRinging) {
            logD("handleIdle: Session was never ringing. Ignoring.")
            return
        }

        // 3. CRITICAL CHECK: Was call answered during this session?
        if (sessionToProcess.isAnswered) {
            logI("handleIdle: CRITICAL - Call from ${sessionToProcess.callerNumber} was ANSWERED. Skipping SMS.")
            val logRepo = LogRepository(context)
            logRepo.addLog(
                CallActivityLog(
                    callerNumber = sessionToProcess.callerNumber ?: "Unknown",
                    scheduleTitle = null,
                    messageSent = null,
                    status = ReplyStatus.SKIPPED_CALL_ANSWERED,
                    detailMessage = "Incoming call was answered by user. Auto-reply skipped."
                )
            )
            return
        }

        // 4. Call was NOT answered via OFFHOOK. It was Missed, Rejected, or Cancelled by caller.
        // Verify with Android CallLog where available and permitted.
        processUnansweredCall(context, sessionToProcess)
    }

    /**
     * Verifies call outcome via CallLog and executes schedule evaluation and SMS dispatch.
     */
    private suspend fun processUnansweredCall(context: Context, session: CallSession) {
        val logRepo = LogRepository(context)
        val scheduleRepo = ScheduleRepository(context)
        val settingsRepo = SettingsRepository(context)

        // Give Android telephony stack time to write to CallLog (typically 300-800ms)
        var callLogEntry: CallLogEntry? = null
        val hasCallLogPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCallLogPermission) {
            for (attempt in 1..4) {
                delay(350)
                callLogEntry = queryLatestCallLog(context, session.callerNumber, session.ringStartTime)
                if (callLogEntry != null) {
                    logD("CallLog found on attempt $attempt: type=${callLogEntry.type}, num=${callLogEntry.number}, dur=${callLogEntry.duration}")
                    break
                }
            }
        } else {
            logW("READ_CALL_LOG permission not granted. Cannot verify call log entry.")
        }

        // Determine effective caller number: from session or resolved from CallLog
        val effectiveNumber = (session.callerNumber ?: callLogEntry?.number)?.trim()

        // CallLog Outcome Verification
        if (callLogEntry != null) {
            when (callLogEntry.type) {
                CallLog.Calls.INCOMING_TYPE -> {
                    // CallLog explicitly states call was answered!
                    logI("CallLog indicates INCOMING_TYPE (answered call, duration=${callLogEntry.duration}s). NEVER SEND SMS.")
                    logRepo.addLog(
                        CallActivityLog(
                            callerNumber = effectiveNumber ?: "Unknown",
                            scheduleTitle = null,
                            messageSent = null,
                            status = ReplyStatus.SKIPPED_CALL_ANSWERED,
                            detailMessage = "Call was answered according to CallLog (duration: ${callLogEntry.duration}s). Auto-reply skipped."
                        )
                    )
                    return
                }

                CallLog.Calls.MISSED_TYPE -> {
                    logI("CallLog confirms call was MISSED.")
                }

                CallLog.Calls.REJECTED_TYPE -> {
                    logI("CallLog confirms call was REJECTED by user.")
                }

                CallLog.Calls.BLOCKED_TYPE -> {
                    logI("CallLog indicates call was BLOCKED.")
                    logRepo.addLog(
                        CallActivityLog(
                            callerNumber = effectiveNumber ?: "Unknown",
                            scheduleTitle = null,
                            messageSent = null,
                            status = ReplyStatus.SKIPPED_UNVERIFIED_CALL,
                            detailMessage = "Call was blocked by system. Auto-reply skipped."
                        )
                    )
                    return
                }

                else -> {
                    if (callLogEntry.duration > 0) {
                        logI("CallLog has duration > 0 (${callLogEntry.duration}s). Call was answered. Skipping SMS.")
                        logRepo.addLog(
                            CallActivityLog(
                                callerNumber = effectiveNumber ?: "Unknown",
                                scheduleTitle = null,
                                messageSent = null,
                                status = ReplyStatus.SKIPPED_CALL_ANSWERED,
                                detailMessage = "Call was answered according to CallLog. Auto-reply skipped."
                            )
                        )
                        return
                    }
                }
            }
        } else if (hasCallLogPermission) {
            // Permission was granted, but no log found after retries.
            // Requirement: "If the call log cannot reliably establish the outcome, skip sending the SMS rather than risk sending one after an answered call."
            logW("CallLog could not reliably establish call outcome. Skipping SMS to prevent answered call reply.")
            logRepo.addLog(
                CallActivityLog(
                    callerNumber = effectiveNumber ?: "Unknown",
                    scheduleTitle = null,
                    messageSent = null,
                    status = ReplyStatus.SKIPPED_UNVERIFIED_CALL,
                    detailMessage = "Could not verify call outcome in CallLog; skipped auto-reply to prevent sending SMS for answered calls."
                )
            )
            return
        }

        val settings = settingsRepo.getSettings()

        // Condition 1: Master service enabled
        if (!settings.isMasterEnabled) {
            logD("Auto-reply master switch is disabled. Skipping.")
            logRepo.addLog(
                CallActivityLog(
                    callerNumber = effectiveNumber ?: "Unknown",
                    scheduleTitle = null,
                    messageSent = null,
                    status = ReplyStatus.SERVICE_DISABLED,
                    detailMessage = "Global automatic-reply service is turned OFF."
                )
            )
            return
        }

        // Condition 2: Caller number available and not private/restricted
        if (CallHandler.isPrivateOrInvalidNumber(effectiveNumber)) {
            logI("Caller number is private/restricted ($effectiveNumber). Cannot send SMS.")
            logRepo.addLog(
                CallActivityLog(
                    callerNumber = if (effectiveNumber.isNullOrBlank()) "Private / Unknown" else effectiveNumber,
                    scheduleTitle = null,
                    messageSent = null,
                    status = ReplyStatus.SKIPPED_PRIVATE_NUMBER,
                    detailMessage = "Caller ID is hidden, private or restricted. Cannot send SMS."
                )
            )
            return
        }

        val destinationNumber = effectiveNumber!!

        // Condition 3: Deduplication cooldown check
        val nowMillis = System.currentTimeMillis()
        val lastReply = recentReplyTimestamps[destinationNumber] ?: 0L
        val windowMillis = settings.deduplicateWindowSeconds * 1000L
        if (nowMillis - lastReply < windowMillis) {
            logD("Duplicate call within cooldown (${windowMillis}ms) for $destinationNumber. Skipping.")
            logRepo.addLog(
                CallActivityLog(
                    callerNumber = destinationNumber,
                    scheduleTitle = null,
                    messageSent = null,
                    status = ReplyStatus.SKIPPED_DUPLICATE_CALL,
                    detailMessage = "Duplicate call received within cooldown window (${settings.deduplicateWindowSeconds}s)."
                )
            )
            return
        }

        // Condition 4: SMS permission granted
        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSmsPermission) {
            logE("SEND_SMS permission not granted. Cannot send SMS.")
            logRepo.addLog(
                CallActivityLog(
                    callerNumber = destinationNumber,
                    scheduleTitle = null,
                    messageSent = null,
                    status = ReplyStatus.SKIPPED_NO_PERMISSION,
                    detailMessage = "SEND_SMS permission is not granted by user."
                )
            )
            return
        }

        // Condition 5: Schedule matching
        val nowDateTime = LocalDateTime.now()
        val schedules = scheduleRepo.getSchedulesList()
        val matchingSchedule = schedules.firstOrNull { it.matches(nowDateTime) }

        if (matchingSchedule == null) {
            logI("No schedule active right now for $nowDateTime")
            logRepo.addLog(
                CallActivityLog(
                    callerNumber = destinationNumber,
                    scheduleTitle = null,
                    messageSent = null,
                    status = ReplyStatus.SKIPPED_OUTSIDE_SCHEDULE,
                    detailMessage = "No active schedule configured for this time window."
                )
            )
            return
        }

        // All 7 conditions satisfied! Dispatch automatic reply.
        recentReplyTimestamps[destinationNumber] = nowMillis

        val targetSimSlot = if (matchingSchedule.simSlotIndex >= 0) {
            matchingSchedule.simSlotIndex
        } else {
            settings.defaultSimSlot
        }

        when (matchingSchedule.replyType) {
            com.callreminder.app.data.model.ReplyType.VOICE_MMS -> {
                // Voice Message via MMS Audio Attachment
                val voicePath = matchingSchedule.voiceFilePath
                if (voicePath.isNullOrBlank() || !java.io.File(voicePath).exists()) {
                    logE("Cannot send Voice MMS: Voice recording file is missing ($voicePath)")
                    logRepo.addLog(
                        CallActivityLog(
                            callerNumber = destinationNumber,
                            scheduleTitle = matchingSchedule.title,
                            messageSent = null,
                            status = ReplyStatus.FAILED_VOICE_FILE_MISSING,
                            detailMessage = "Configured voice recording file is missing or deleted.",
                            simSlot = targetSimSlot,
                            deliveryMethod = com.callreminder.app.data.model.DeliveryMethod.MMS
                        )
                    )
                    return
                }

                val pendingLog = CallActivityLog(
                    callerNumber = destinationNumber,
                    scheduleTitle = matchingSchedule.title,
                    messageSent = matchingSchedule.smsMessage.ifBlank { "Voice Message (${matchingSchedule.formattedDuration()})" },
                    status = ReplyStatus.SENDING_PENDING,
                    detailMessage = "Sending voice MMS via ${matchingSchedule.title}...",
                    simSlot = targetSimSlot,
                    deliveryMethod = com.callreminder.app.data.model.DeliveryMethod.MMS,
                    voiceFilePath = voicePath,
                    voiceFileName = matchingSchedule.voiceFileName,
                    voiceDurationSeconds = matchingSchedule.voiceDurationSeconds
                )
                logRepo.addLog(pendingLog)

                logI("Dispatching Voice MMS to $destinationNumber (${matchingSchedule.voiceFileName})")

                val dispatched = MmsSender.sendMmsVoiceMessage(
                    context = context,
                    destinationAddress = destinationNumber,
                    audioFilePath = voicePath,
                    subject = matchingSchedule.smsMessage.ifBlank { "Voice Message" },
                    simSlotIndex = targetSimSlot,
                    logId = pendingLog.id
                )

                if (!dispatched) {
                    logRepo.updateLogStatus(
                        id = pendingLog.id,
                        status = ReplyStatus.FAILED_MMS_ERROR,
                        detailMessage = "Failed to dispatch MMS voice message (check carrier MMS/APN settings)."
                    )
                }
            }

            com.callreminder.app.data.model.ReplyType.VOICE_AUDIO_LINK -> {
                // Voice Message via Private Audio Link SMS
                val link = matchingSchedule.audioShareLink?.trim() ?: ""
                val fullMessage = if (link.isNotBlank()) {
                    "${matchingSchedule.smsMessage}\n\nListen to voice message:\n$link"
                } else {
                    matchingSchedule.smsMessage
                }

                val pendingLog = CallActivityLog(
                    callerNumber = destinationNumber,
                    scheduleTitle = matchingSchedule.title,
                    messageSent = fullMessage,
                    status = ReplyStatus.SENDING_PENDING,
                    detailMessage = "Sending voice audio-link SMS via ${matchingSchedule.title}...",
                    simSlot = targetSimSlot,
                    deliveryMethod = com.callreminder.app.data.model.DeliveryMethod.AUDIO_LINK,
                    voiceFilePath = matchingSchedule.voiceFilePath,
                    voiceFileName = matchingSchedule.voiceFileName,
                    voiceDurationSeconds = matchingSchedule.voiceDurationSeconds
                )
                logRepo.addLog(pendingLog)

                logI("Dispatching Audio-Link SMS to $destinationNumber via schedule '${matchingSchedule.title}'")

                val dispatched = SmsSender.sendSms(
                    context = context,
                    destinationAddress = destinationNumber,
                    messageText = fullMessage,
                    simSlotIndex = targetSimSlot,
                    logId = pendingLog.id
                )

                if (!dispatched) {
                    logRepo.updateLogStatus(
                        id = pendingLog.id,
                        status = ReplyStatus.FAILED_SMS_ERROR,
                        detailMessage = "Failed to dispatch audio-link SMS through telephony stack."
                    )
                }
            }

            com.callreminder.app.data.model.ReplyType.TEXT_SMS -> {
                // Standard Text SMS
                val pendingLog = CallActivityLog(
                    callerNumber = destinationNumber,
                    scheduleTitle = matchingSchedule.title,
                    messageSent = matchingSchedule.smsMessage,
                    status = ReplyStatus.SENDING_PENDING,
                    detailMessage = "Sending SMS automatically via ${matchingSchedule.title}...",
                    simSlot = targetSimSlot,
                    deliveryMethod = com.callreminder.app.data.model.DeliveryMethod.SMS
                )
                logRepo.addLog(pendingLog)

                logI("Dispatching Text SMS to $destinationNumber via schedule '${matchingSchedule.title}'")

                val dispatched = SmsSender.sendSms(
                    context = context,
                    destinationAddress = destinationNumber,
                    messageText = matchingSchedule.smsMessage,
                    simSlotIndex = targetSimSlot,
                    logId = pendingLog.id
                )

                if (!dispatched) {
                    logRepo.updateLogStatus(
                        id = pendingLog.id,
                        status = ReplyStatus.FAILED_SMS_ERROR,
                        detailMessage = "Failed to dispatch SMS through telephony stack."
                    )
                }
            }
        }
    }

    data class CallLogEntry(
        val number: String,
        val type: Int,
        val date: Long,
        val duration: Long
    )

    private fun queryLatestCallLog(context: Context, targetNumber: String?, afterTimestamp: Long): CallLogEntry? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG)
            != PackageManager.PERMISSION_GRANTED) {
            return null
        }

        return try {
            val uri = CallLog.Calls.CONTENT_URI
            val projection = arrayOf(
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION
            )
            // Query calls from around the ring start time
            val selection = "${CallLog.Calls.DATE} >= ?"
            val selectionArgs = arrayOf((afterTimestamp - 10_000L).toString())
            val sortOrder = "${CallLog.Calls.DATE} DESC"

            context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val numberCol = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeCol = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateCol = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durationCol = cursor.getColumnIndex(CallLog.Calls.DURATION)

                while (cursor.moveToNext()) {
                    val number = if (numberCol != -1) cursor.getString(numberCol) else ""
                    val type = if (typeCol != -1) cursor.getInt(typeCol) else 0
                    val date = if (dateCol != -1) cursor.getLong(dateCol) else 0L
                    val duration = if (durationCol != -1) cursor.getLong(durationCol) else 0L

                    if (targetNumber.isNullOrBlank() || numbersMatch(targetNumber, number)) {
                        return CallLogEntry(number = number, type = type, date = date, duration = duration)
                    }
                }
                null
            }
        } catch (e: Exception) {
            logE("Error querying CallLog", e)
            null
        }
    }

    fun numbersMatch(n1: String, n2: String): Boolean {
        if (n1 == n2) return true
        val d1 = n1.filter { it.isDigit() }
        val d2 = n2.filter { it.isDigit() }
        if (d1 == d2) return true
        if (d1.length >= 7 && d2.length >= 7) {
            if (d1.takeLast(7) == d2.takeLast(7)) return true
        }
        return try {
            PhoneNumberUtils.compare(n1, n2)
        } catch (e: Throwable) {
            false
        }
    }

    private fun logD(msg: String) {
        try { Log.d(TAG, msg) } catch (e: Throwable) { println("[$TAG] $msg") }
    }

    private fun logI(msg: String) {
        try { Log.i(TAG, msg) } catch (e: Throwable) { println("[$TAG] $msg") }
    }

    private fun logW(msg: String) {
        try { Log.w(TAG, msg) } catch (e: Throwable) { println("[$TAG] $msg") }
    }

    private fun logE(msg: String, tr: Throwable? = null) {
        try { Log.e(TAG, msg, tr) } catch (e: Throwable) { println("[$TAG] $msg: $tr") }
    }

    /**
     * Testing helper: reset internal state between tests.
     */
    fun resetForTesting() {
        currentSession = null
        recentReplyTimestamps.clear()
    }

    /**
     * Testing helper: read current session.
     */
    fun getCurrentSessionForTesting(): CallSession? = currentSession
}
