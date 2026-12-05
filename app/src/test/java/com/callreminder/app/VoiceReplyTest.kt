package com.callreminder.app

import com.callreminder.app.data.model.CallActivityLog
import com.callreminder.app.data.model.DeliveryMethod
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.data.model.ReplyStatus
import com.callreminder.app.data.model.ReplyType
import com.callreminder.app.telephony.MmsPduBuilder
import com.callreminder.app.telephony.VoiceStorageManager
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class VoiceReplyTest {

    @Test
    fun testMmsPduBuilderGeneratesValidHeaders() {
        val sampleAudioBytes = "RIFF....WAVEfmt ....data....".toByteArray()
        val tempAudio = File.createTempFile("sample_voice", ".wav")
        tempAudio.writeBytes(sampleAudioBytes)

        val recipientNumber = "+15551234567"
        val mimeType = "audio/wav"
        val subject = "Voice Message"

        try {
            val pdu = MmsPduBuilder.createPduBytes(
                recipient = recipientNumber,
                subject = subject,
                audioFile = tempAudio,
                mimeType = mimeType
            )

            assertNotNull("Generated MMS PDU must not be null", pdu)
            assertTrue("MMS PDU must not be empty", pdu.isNotEmpty())

            // Header check: X-Mms-Message-Type header (0x8C) followed by M-Send.req (0x80)
            assertEquals(0x8C.toByte(), pdu[0])
            assertEquals(0x80.toByte(), pdu[1])

            // Recipient header check: Should contain recipient phone number
            val pduString = String(pdu, Charsets.ISO_8859_1)
            assertTrue("PDU should contain recipient phone number", pduString.contains(recipientNumber))
            assertTrue("PDU should contain audio mime type", pduString.contains(mimeType))
            assertTrue("PDU should contain temp file name", pduString.contains(tempAudio.name))
        } finally {
            tempAudio.delete()
        }
    }

    @Test
    fun testMimeTypeResolution() {
        assertEquals("audio/mp4", VoiceStorageManager.getMimeTypeForFile(File("voice.m4a")))
        assertEquals("audio/aac", VoiceStorageManager.getMimeTypeForFile(File("recording.aac")))
        assertEquals("audio/mpeg", VoiceStorageManager.getMimeTypeForFile(File("music.mp3")))
        assertEquals("audio/wav", VoiceStorageManager.getMimeTypeForFile(File("audio.wav")))
        assertEquals("audio/mp4", VoiceStorageManager.getMimeTypeForFile(File("unknown.bin")))
    }

    @Test
    fun testVoiceScheduleDurationFormatting() {
        val schedule = ReminderSchedule(
            title = "Voice Reminder",
            replyType = ReplyType.VOICE_MMS,
            voiceDurationSeconds = 75,
            voiceFileName = "test.m4a"
        )

        assertEquals("1:15", schedule.formattedDuration())

        val zeroDuration = ReminderSchedule(
            title = "Zero Voice",
            replyType = ReplyType.VOICE_MMS,
            voiceDurationSeconds = 0
        )
        assertEquals("0:00", zeroDuration.formattedDuration())
    }

    @Test
    fun testCallActivityLogVoiceClassification() {
        val mmsLog = CallActivityLog(
            callerNumber = "+15559876543",
            scheduleTitle = "After Hours Voice",
            messageSent = null,
            status = ReplyStatus.SENT_SUCCESS,
            deliveryMethod = DeliveryMethod.MMS,
            voiceFileName = "out_of_office.m4a",
            voiceDurationSeconds = 30
        )

        assertTrue("MMS log must be classified as isVoice", mmsLog.isVoice)
        assertTrue("Log should be successful", mmsLog.isSuccess)
        assertFalse("Log is not failed", mmsLog.isFailed)
        assertEquals("0:30", mmsLog.formattedDuration())

        val linkLog = CallActivityLog(
            callerNumber = "+15559876543",
            scheduleTitle = "Link Reminder",
            messageSent = "https://myserver.com/audio/123",
            status = ReplyStatus.SENT_SUCCESS,
            deliveryMethod = DeliveryMethod.AUDIO_LINK,
            voiceFileName = "link.m4a",
            voiceDurationSeconds = 45
        )

        assertTrue("Audio link log must be classified as isVoice", linkLog.isVoice)
        assertEquals(DeliveryMethod.AUDIO_LINK, linkLog.deliveryMethod)

        val smsLog = CallActivityLog(
            callerNumber = "+15559876543",
            scheduleTitle = "Text Rule",
            messageSent = "I am busy",
            status = ReplyStatus.SENT_SUCCESS,
            deliveryMethod = DeliveryMethod.SMS
        )

        assertFalse("Standard SMS must not be isVoice", smsLog.isVoice)
    }

    @Test
    fun testMmsFailureStatuses() {
        val mmsFailLog = CallActivityLog(
            callerNumber = "+15559876543",
            scheduleTitle = "MMS Error Rule",
            messageSent = null,
            status = ReplyStatus.FAILED_MMS_ERROR,
            detailMessage = "MMS failed: Carrier mobile data is unavailable",
            deliveryMethod = DeliveryMethod.MMS
        )

        assertTrue("FAILED_MMS_ERROR must be marked as failed", mmsFailLog.isFailed)
        assertFalse("Failed log must not be successful", mmsFailLog.isSuccess)

        val voiceMissingLog = CallActivityLog(
            callerNumber = "+15559876543",
            scheduleTitle = "Missing Audio Rule",
            messageSent = null,
            status = ReplyStatus.FAILED_VOICE_FILE_MISSING,
            detailMessage = "Voice recording file not found on disk",
            deliveryMethod = DeliveryMethod.MMS
        )

        assertTrue("FAILED_VOICE_FILE_MISSING must be marked as failed", voiceMissingLog.isFailed)
    }
}
