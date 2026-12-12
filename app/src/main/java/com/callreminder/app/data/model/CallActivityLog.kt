package com.callreminder.app.data.model

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@Serializable
enum class DeliveryMethod {
    VOBIZ_VOICE,
    SMS,
    MMS,
    AUDIO_LINK
}

@Serializable
enum class ReplyStatus {
    SENT_SUCCESS,
    SENDING_PENDING,
    SKIPPED_CALL_ANSWERED,
    SKIPPED_OUTSIDE_SCHEDULE,
    SKIPPED_PRIVATE_NUMBER,
    SKIPPED_DUPLICATE_CALL,
    SKIPPED_NO_PERMISSION,
    SKIPPED_UNVERIFIED_CALL,
    FAILED_SMS_ERROR,
    FAILED_MMS_ERROR,
    FAILED_VOICE_FILE_MISSING,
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
    val simSlot: Int = -1,
    val deliveryMethod: DeliveryMethod = DeliveryMethod.SMS,
    val voiceFilePath: String? = null,
    val voiceFileName: String? = null,
    val voiceDurationSeconds: Int = 0
) {
    val isSuccess: Boolean
        get() = status == ReplyStatus.SENT_SUCCESS

    val isSkipped: Boolean
        get() = status in listOf(
            ReplyStatus.SKIPPED_CALL_ANSWERED,
            ReplyStatus.SKIPPED_OUTSIDE_SCHEDULE,
            ReplyStatus.SKIPPED_PRIVATE_NUMBER,
            ReplyStatus.SKIPPED_DUPLICATE_CALL,
            ReplyStatus.SKIPPED_NO_PERMISSION,
            ReplyStatus.SKIPPED_UNVERIFIED_CALL,
            ReplyStatus.SERVICE_DISABLED
        )

    val isPending: Boolean
        get() = status == ReplyStatus.SENDING_PENDING

    val isFailed: Boolean
        get() = status == ReplyStatus.FAILED_SMS_ERROR ||
                status == ReplyStatus.FAILED_MMS_ERROR ||
                status == ReplyStatus.FAILED_VOICE_FILE_MISSING

    val isVoice: Boolean
        get() = deliveryMethod == DeliveryMethod.VOBIZ_VOICE || deliveryMethod == DeliveryMethod.MMS || deliveryMethod == DeliveryMethod.AUDIO_LINK

    fun formattedDateTime(): String {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
        return dt.format(DateTimeFormatter.ofPattern("MMM dd, yyyy • hh:mm:ss a"))
    }

    fun formattedTimeOnly(): String {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
        return dt.format(DateTimeFormatter.ofPattern("hh:mm a"))
    }

    fun formattedRelativeDate(): String {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault())
        val today = LocalDateTime.now().toLocalDate()
        val logDate = dt.toLocalDate()
        return when {
            logDate.isEqual(today) -> "Today, ${formattedTimeOnly()}"
            logDate.isEqual(today.minusDays(1)) -> "Yesterday, ${formattedTimeOnly()}"
            else -> dt.format(DateTimeFormatter.ofPattern("MMM dd, hh:mm a"))
        }
    }

    fun formattedDuration(): String {
        val m = voiceDurationSeconds / 60
        val s = voiceDurationSeconds % 60
        return String.format("%d:%02d", m, s)
    }
}
