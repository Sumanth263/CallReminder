package com.callreminder.app.telephony

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.callreminder.app.receiver.SmsDeliveryReceiver
import java.io.File

object MmsSender {

    private const val TAG = "MmsSender"
    private const val MMS_CACHE_DIR = "mms_pdus"

    /**
     * Resolves appropriate SmsManager instance respecting dual-SIM preference.
     */
    @Suppress("DEPRECATION")
    private fun getSmsManagerForSlot(context: Context, targetSlotIndex: Int): SmsManager {
        if (targetSlotIndex >= 0) {
            try {
                val availableSims = SmsSender.getAvailableSims(context)
                val targetSim = availableSims.firstOrNull { it.slotIndex == targetSlotIndex }
                if (targetSim != null) {
                    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val baseManager = context.getSystemService(SmsManager::class.java)
                        baseManager.createForSubscriptionId(targetSim.subscriptionId)
                    } else {
                        SmsManager.getSmsManagerForSubscriptionId(targetSim.subscriptionId)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not bind SmsManager to SIM slot $targetSlotIndex, using default", e)
            }
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }
    }

    /**
     * Packages a voice recording file into an MMS PDU and dispatches it via
     * Android's SmsManager.sendMultimediaMessage API.
     */
    fun sendMmsVoiceMessage(
        context: Context,
        destinationAddress: String,
        audioFilePath: String,
        subject: String = "Voice Message",
        simSlotIndex: Int = -1,
        logId: String = ""
    ): Boolean {
        if (destinationAddress.isBlank()) {
            Log.e(TAG, "Cannot send MMS: Destination address is blank")
            return false
        }

        val audioFile = File(audioFilePath)
        if (!audioFile.exists() || audioFile.length() == 0L) {
            Log.e(TAG, "Cannot send MMS: Voice audio file does not exist or is empty ($audioFilePath)")
            return false
        }

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Cannot send MMS: SEND_SMS permission is not granted")
            return false
        }

        return try {
            // 1. Prepare MMS PDU cache directory
            val pduDir = File(context.cacheDir, MMS_CACHE_DIR).apply {
                if (!exists()) mkdirs()
            }
            val pduFile = File(pduDir, "mms_${logId}_${System.currentTimeMillis()}.pdu")

            // 2. Build WAP-209 MMS PDU with voice attachment
            val mimeType = VoiceStorageManager.getMimeTypeForFile(audioFile)
            val buildSuccess = MmsPduBuilder.buildMmsPdu(
                outputFile = pduFile,
                recipientPhoneNumber = destinationAddress,
                subject = subject,
                audioFile = audioFile,
                mimeType = mimeType
            )

            if (!buildSuccess) {
                Log.e(TAG, "Failed to compile MMS PDU structure")
                return false
            }

            // 3. Obtain FileProvider URI with grant permissions for telephony process
            val authority = "${context.packageName}.fileprovider"
            val pduUri = FileProvider.getUriForFile(context, authority, pduFile)

            // 4. Create Sent Callback PendingIntent
            val sentIntent = Intent(context, SmsDeliveryReceiver::class.java).apply {
                action = SmsDeliveryReceiver.ACTION_MMS_SENT
                putExtra(SmsDeliveryReceiver.EXTRA_LOG_ID, logId)
                putExtra(SmsDeliveryReceiver.EXTRA_PHONE_NUMBER, destinationAddress)
                putExtra(SmsDeliveryReceiver.EXTRA_PDU_PATH, pduFile.absolutePath)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val sentPI = PendingIntent.getBroadcast(
                context,
                ("mms_$logId").hashCode(),
                sentIntent,
                flags
            )

            // 5. Grant temporary read permission for the PDU URI
            context.grantUriPermission(
                "com.android.phone",
                pduUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )

            // 6. Dispatch MMS via SmsManager
            val smsManager = getSmsManagerForSlot(context, simSlotIndex)
            smsManager.sendMultimediaMessage(
                context,
                pduUri,
                null, // Use default carrier MMSC URL
                null, // No config overrides
                sentPI
            )

            Log.i(TAG, "Voice MMS queued for $destinationAddress (${audioFile.name}, ${pduFile.length()} bytes)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to dispatch MMS voice message to $destinationAddress", e)
            false
        }
    }
}
