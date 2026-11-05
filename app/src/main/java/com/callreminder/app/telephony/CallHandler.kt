package com.callreminder.app.telephony

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import androidx.core.app.NotificationCompat
import com.callreminder.app.CallReminderApp
import com.callreminder.app.data.model.CallActivityLog
import com.callreminder.app.data.model.ReplyStatus
import com.callreminder.app.data.repository.LogRepository
import com.callreminder.app.data.repository.ScheduleRepository
import com.callreminder.app.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

object CallHandler {

    private const val TAG = "CallHandler"

    // In-memory cache to deduplicate rapid multiple broadcasts of the exact same ring event
    private val recentCallTimes = ConcurrentHashMap<String, Long>()

    /**
     * Checks if a phone number string represents a private / restricted / anonymous caller.
     */
    fun isPrivateOrInvalidNumber(number: String?): Boolean {
        if (number.isNullOrBlank()) return true
        val clean = number.trim().lowercase()
        return clean in listOf(
            "unknown",
            "private",
            "private number",
            "restricted",
            "unavailable",
            "withheld",
            "anonymous",
            "-1",
            "-2"
        ) || clean.length < 3
    }

    /**
     * Evaluates an incoming call event and sends the scheduled SMS reply if criteria are met.
     */
    fun handleIncomingCall(
        context: Context,
        rawNumber: String?,
        coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.IO)
    ) {
        coroutineScope.launch {
            val settingsRepo = SettingsRepository(context)
            val scheduleRepo = ScheduleRepository(context)
            val logRepo = LogRepository(context)

            val settings = settingsRepo.getSettings()

            // 1. Check if Master Auto-Reply switch is turned on
            if (!settings.isMasterEnabled) {
                Log.d(TAG, "Incoming call received but Auto-Reply master toggle is disabled")
                return@launch
            }

            val phoneNumber = rawNumber?.trim() ?: ""

            // 2. Check for Private / Unknown Caller IDs
            if (isPrivateOrInvalidNumber(phoneNumber)) {
                Log.i(TAG, "Incoming call from Private/Unknown ID ($phoneNumber), cannot send SMS")
                logRepo.addLog(
                    CallActivityLog(
                        callerNumber = if (phoneNumber.isBlank()) "Private / Unknown" else phoneNumber,
                        scheduleTitle = null,
                        messageSent = null,
                        status = ReplyStatus.SKIPPED_PRIVATE_NUMBER,
                        detailMessage = "Caller ID is hidden, private or restricted. Cannot send SMS."
                    )
                )
                return@launch
            }

            // 3. Deduplication Check
            // OEM telephony stacks often trigger multiple ACTION_PHONE_STATE broadcasts within 1-3 seconds for 1 call.
            val nowMillis = System.currentTimeMillis()
            val lastRing = recentCallTimes[phoneNumber] ?: 0L
            val windowMillis = settings.deduplicateWindowSeconds * 1000L

            if (nowMillis - lastRing < windowMillis) {
                Log.d(TAG, "Duplicate broadcast detected for $phoneNumber within ${windowMillis}ms, skipping")
                return@launch
            }
            recentCallTimes[phoneNumber] = nowMillis

            // 4. Evaluate Schedules
            val nowDateTime = LocalDateTime.now()
            val schedules = scheduleRepo.getSchedulesList()
            val matchingSchedule = schedules.firstOrNull { it.matches(nowDateTime) }

            if (matchingSchedule == null) {
                Log.i(TAG, "Incoming call from $phoneNumber, but no schedule matches current time ($nowDateTime)")
                logRepo.addLog(
                    CallActivityLog(
                        callerNumber = phoneNumber,
                        scheduleTitle = null,
                        messageSent = null,
                        status = ReplyStatus.SKIPPED_OUTSIDE_SCHEDULE,
                        detailMessage = "No active schedule configured for this time window."
                    )
                )
                return@launch
            }

            // 5. Send Scheduled SMS Reply
            val targetSimSlot = if (matchingSchedule.simSlotIndex >= 0) {
                matchingSchedule.simSlotIndex
            } else {
                settings.defaultSimSlot
            }

            val newLog = CallActivityLog(
                callerNumber = phoneNumber,
                scheduleTitle = matchingSchedule.title,
                messageSent = matchingSchedule.smsMessage,
                status = ReplyStatus.SENT_SUCCESS,
                detailMessage = "SMS sent automatically via ${matchingSchedule.title}",
                simSlot = targetSimSlot
            )

            val sendOk = SmsSender.sendSms(
                context = context,
                destinationAddress = phoneNumber,
                messageText = matchingSchedule.smsMessage,
                simSlotIndex = targetSimSlot,
                logId = newLog.id
            )

            val finalLog = if (sendOk) {
                newLog
            } else {
                newLog.copy(
                    status = ReplyStatus.FAILED_SMS_ERROR,
                    detailMessage = "Failed to dispatch SMS through telephony stack (check SIM balance / permissions)."
                )
            }

            logRepo.addLog(finalLog)

            // 6. Post User Notification if enabled
            if (sendOk && settings.showNotificationsOnReply) {
                notifyUser(context, phoneNumber, matchingSchedule.smsMessage, matchingSchedule.title)
            }
        }
    }

    private fun notifyUser(
        context: Context,
        phoneNumber: String,
        message: String,
        scheduleTitle: String
    ) {
        try {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

            val notification = NotificationCompat.Builder(context, CallReminderApp.CHANNEL_ALERTS_ID)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle("Auto-Replied to $phoneNumber")
                .setContentText("[$scheduleTitle] $message")
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("Schedule: $scheduleTitle\nCaller: $phoneNumber\nMessage: \"$message\"")
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()

            notificationManager.notify((System.currentTimeMillis() % 10000).toInt(), notification)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to display reply notification", e)
        }
    }
}
