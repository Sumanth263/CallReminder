package com.callreminder.app.telephony

import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Encapsulates an audio file into a standard WAP-209 / OMA MMS M-Send.req PDU
 * for transmission via Android's SmsManager.sendMultimediaMessage().
 */
object MmsPduBuilder {

    private const val TAG = "MmsPduBuilder"

    // WAP-209 Header Field Assignments
    private const val MMS_MESSAGE_TYPE: Byte = 0x8C.toByte()
    private const val MESSAGE_TYPE_M_SEND_REQ: Byte = 0x80.toByte()

    private const val MMS_TRANSACTION_ID: Byte = 0x98.toByte()
    private const val MMS_VERSION: Byte = 0x8D.toByte()
    private const val MMS_VERSION_1_2: Byte = 0x92.toByte()

    private const val MMS_FROM: Byte = 0x89.toByte()
    private const val MMS_FROM_INSERT_ADDRESS_TOKEN: Byte = 0x81.toByte()

    private const val MMS_TO: Byte = 0x97.toByte()
    private const val MMS_SUBJECT: Byte = 0x96.toByte()
    private const val MMS_CONTENT_TYPE: Byte = 0x84.toByte()

    // Part header fields
    private const val PART_CONTENT_LOCATION: Byte = 0x8E.toByte()
    private const val PART_CONTENT_ID: Byte = 0xC0.toByte()

    /**
     * Builds an M-Send.req PDU file containing the specified audio attachment.
     */
    fun buildMmsPdu(
        outputFile: File,
        recipientPhoneNumber: String,
        subject: String,
        audioFile: File,
        mimeType: String
    ): Boolean {
        return try {
            val pduBytes = createPduBytes(
                recipient = recipientPhoneNumber,
                subject = subject,
                audioFile = audioFile,
                mimeType = mimeType
            )

            FileOutputStream(outputFile).use { fos ->
                fos.write(pduBytes)
                fos.flush()
            }
            Log.i(TAG, "MMS PDU created at ${outputFile.absolutePath} (${pduBytes.size} bytes)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to build MMS PDU", e)
            false
        }
    }

    internal fun createPduBytes(
        recipient: String,
        subject: String,
        audioFile: File,
        mimeType: String
    ): ByteArray {
        val out = ByteArrayOutputStream()

        // 1. Message Type: m-send-req
        out.write(byteArrayOf(MMS_MESSAGE_TYPE, MESSAGE_TYPE_M_SEND_REQ))

        // 2. Transaction ID
        val transactionId = UUID.randomUUID().toString().replace("-", "").take(16)
        out.write(MMS_TRANSACTION_ID.toInt())
        out.write(transactionId.toByteArray(StandardCharsets.US_ASCII))
        out.write(0x00) // Null terminator

        // 3. MMS Version: 1.2
        out.write(byteArrayOf(MMS_VERSION, MMS_VERSION_1_2))

        // 4. From: Insert-Address-Token (carrier MMSC replaces with phone number)
        out.write(MMS_FROM.toInt())
        out.write(0x01) // Value length
        out.write(MMS_FROM_INSERT_ADDRESS_TOKEN.toInt())

        // 5. To: Recipient phone number
        val formattedRecipient = if (recipient.contains("/")) recipient else "$recipient/TYPE=PLMN"
        out.write(MMS_TO.toInt())
        out.write(formattedRecipient.toByteArray(StandardCharsets.US_ASCII))
        out.write(0x00)

        // 6. Subject
        if (subject.isNotBlank()) {
            out.write(MMS_SUBJECT.toInt())
            out.write(subject.toByteArray(StandardCharsets.UTF_8))
            out.write(0x00)
        }

        // 7. Content-Type: application/vnd.wap.multipart.related
        val contentTypeStr = "application/vnd.wap.multipart.related\u0000"
        val ctBytes = contentTypeStr.toByteArray(StandardCharsets.US_ASCII)
        out.write(MMS_CONTENT_TYPE.toInt())
        writeUintVar(out, ctBytes.size.toLong())
        out.write(ctBytes)

        // 8. Body: Multi-part content with audio attachment
        val audioBytes = audioFile.readBytes()
        val partHeaderStream = ByteArrayOutputStream()

        // Part Content-Type
        val partContentType = "$mimeType\u0000".toByteArray(StandardCharsets.US_ASCII)
        partHeaderStream.write(partContentType)

        // Part Content-Location
        partHeaderStream.write(PART_CONTENT_LOCATION.toInt())
        partHeaderStream.write(audioFile.name.toByteArray(StandardCharsets.US_ASCII))
        partHeaderStream.write(0x00)

        // Part Content-ID
        val contentId = "<${audioFile.name}>\u0000".toByteArray(StandardCharsets.US_ASCII)
        partHeaderStream.write(PART_CONTENT_ID.toInt())
        partHeaderStream.write(contentId)

        val partHeaders = partHeaderStream.toByteArray()

        // Number of parts: 1
        writeUintVar(out, 1L)

        // Header length
        writeUintVar(out, partHeaders.size.toLong())
        // Data length
        writeUintVar(out, audioBytes.size.toLong())
        // Part headers
        out.write(partHeaders)
        // Part data (audio file)
        out.write(audioBytes)

        return out.toByteArray()
    }

    private fun writeUintVar(out: ByteArrayOutputStream, value: Long) {
        var v = value
        val buf = ByteArray(8)
        var idx = 0
        buf[idx++] = (v and 0x7F).toByte()
        v = v ushr 7
        while (v > 0) {
            buf[idx++] = ((v and 0x7F) or 0x80).toByte()
            v = v ushr 7
        }
        while (idx > 0) {
            out.write(buf[--idx].toInt())
        }
    }
}
