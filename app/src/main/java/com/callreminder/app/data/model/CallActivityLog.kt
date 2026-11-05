package com.callreminder.app.data.model

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@Serializable
enum class ReplyStatus {
    SENT_SUCCESS,
    SKIPPED_OUTSIDE_SCHEDULE,
    SKIPPED_PRIVATE_NUMBER,
    SKIPPED_DUPLICATE_CALL,
    FAILED_SMS_ERROR,
    SERVICE_DISABLED
}

@Serializable
data class CallActivityLog(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val callerNumber: String,
    val scheduleTitle: String?,
    val messageSent: String?,
    val status: ReplyStatus,
    val detailMessage: String = "",
    val simSlot: Int = -1
) {
    fun formattedDateTime(): String {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
        return dt.format(DateTimeFormatter.ofPattern("MMM dd, yyyy • hh:mm:ss a"))
    }

    fun formattedTimeOnly(): String {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
        return dt.format(DateTimeFormatter.ofPattern("hh:mm:ss a"))
    }
}
