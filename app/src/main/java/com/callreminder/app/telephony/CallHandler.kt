package com.callreminder.app.telephony

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import androidx.core.app.NotificationCompat
import com.callreminder.app.CallReminderApp
import com.callreminder.app.data.repository.LogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object CallHandler {

    private const val TAG = "CallHandler"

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
     * Posts a high-priority user notification after an SMS reply has been confirmed sent.
     */
    fun notifyUser(
        context: Context,
        phoneNumber: String,
        logId: String
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val logRepo = LogRepository(context)
                val log = logRepo.getLog(logId)
                val scheduleTitle = log?.scheduleTitle ?: "Auto-Reply"
                val messageText = log?.messageSent ?: "Configured auto-reply message"

                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return@launch

                val notification = NotificationCompat.Builder(context, CallReminderApp.CHANNEL_ALERTS_ID)
                    .setSmallIcon(android.R.drawable.stat_notify_chat)
                    .setContentTitle("Auto-Replied to $phoneNumber")
                    .setContentText("[$scheduleTitle] $messageText")
                    .setStyle(
                        NotificationCompat.BigTextStyle()
                            .bigText("Schedule: $scheduleTitle\nCaller: $phoneNumber\nMessage: \"$messageText\"")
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
}
