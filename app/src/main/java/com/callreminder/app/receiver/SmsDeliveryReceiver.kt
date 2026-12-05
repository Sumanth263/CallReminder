package com.callreminder.app.receiver

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import android.util.Log
import com.callreminder.app.data.model.ReplyStatus
import com.callreminder.app.data.repository.LogRepository
import com.callreminder.app.data.repository.SettingsRepository
import com.callreminder.app.telephony.CallHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class SmsDeliveryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val logId = intent.getStringExtra(EXTRA_LOG_ID) ?: ""
        val destination = intent.getStringExtra(EXTRA_PHONE_NUMBER) ?: "Unknown"

        val pendingResult = goAsync()
        val scope = CoroutineScope(Dispatchers.IO)

        scope.launch {
            try {
                val logRepo = LogRepository(context)

                when (action) {
                    ACTION_SMS_SENT -> {
                        val resultCode = resultCode
                        if (resultCode == Activity.RESULT_OK) {
                            Log.i(TAG, "SMS successfully dispatched to cellular network for $destination (Log: $logId)")
                            logRepo.updateLogStatus(
                                id = logId,
                                status = ReplyStatus.SENT_SUCCESS,
                                detailMessage = "SMS dispatched to network successfully."
                            )

                            val settings = SettingsRepository(context).getSettings()
                            if (settings.showNotificationsOnReply) {
                                CallHandler.notifyUser(context, destination, logId)
                            }
                        } else {
                            val errorDetail = when (resultCode) {
                                SmsManager.RESULT_ERROR_GENERIC_FAILURE ->
                                    "Generic failure (check SIM card, balance, or carrier SMS plan)."
                                SmsManager.RESULT_ERROR_NO_SERVICE ->
                                    "No cellular service available."
                                SmsManager.RESULT_ERROR_NULL_PDU ->
                                    "Null PDU error."
                                SmsManager.RESULT_ERROR_RADIO_OFF ->
                                    "Cellular radio is off or device is in Airplane Mode."
                                SmsManager.RESULT_ERROR_LIMIT_EXCEEDED ->
                                    "SMS sending limit exceeded on device."
                                else ->
                                    "SMS send failed with error code: $resultCode."
                            }
                            Log.e(TAG, "SMS failed for $destination (Log: $logId): $errorDetail")
                            logRepo.updateLogStatus(
                                id = logId,
                                status = ReplyStatus.FAILED_SMS_ERROR,
                                detailMessage = errorDetail
                            )
                        }
                    }

                    ACTION_SMS_DELIVERED -> {
                        Log.i(TAG, "SMS delivery receipt received for $destination (Log: $logId)")
                        logRepo.appendLogDetail(logId, " • Delivered to recipient.")
                    }

                    ACTION_MMS_SENT -> {
                        val resultCode = resultCode
                        val pduPath = intent.getStringExtra(EXTRA_PDU_PATH)
                        pduPath?.let {
                            try { File(it).delete() } catch (ignored: Exception) {}
                        }

                        if (resultCode == Activity.RESULT_OK) {
                            Log.i(TAG, "MMS voice message sent successfully to $destination (Log: $logId)")
                            logRepo.updateLogStatus(
                                id = logId,
                                status = ReplyStatus.SENT_SUCCESS,
                                detailMessage = "Voice message delivered as MMS attachment successfully."
                            )

                            val settings = SettingsRepository(context).getSettings()
                            if (settings.showNotificationsOnReply) {
                                CallHandler.notifyUser(context, destination, logId)
                            }
                        } else {
                            val errorDetail = when (resultCode) {
                                SmsManager.MMS_ERROR_INVALID_APN ->
                                    "Carrier MMS APN is invalid or unconfigured."
                                SmsManager.MMS_ERROR_HTTP_FAILURE ->
                                    "MMSC HTTP transaction failed."
                                SmsManager.MMS_ERROR_IO_ERROR ->
                                    "MMS network I/O error."
                                SmsManager.MMS_ERROR_CONFIGURATION_ERROR ->
                                    "MMS configuration error on device/SIM."
                                SmsManager.MMS_ERROR_RETRY ->
                                    "Temporary carrier MMS failure (retry required)."
                                3 ->
                                    "Unable to connect to carrier MMSC server."
                                else ->
                                    "MMS transmission failed (code $resultCode). Ensure mobile data is active and carrier supports MMS."
                            }
                            Log.e(TAG, "Voice MMS failed for $destination: $errorDetail")
                            logRepo.updateLogStatus(
                                id = logId,
                                status = ReplyStatus.FAILED_MMS_ERROR,
                                detailMessage = errorDetail
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error processing delivery feedback", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SmsDeliveryReceiver"
        const val ACTION_SMS_SENT = "com.callreminder.app.SMS_SENT"
        const val ACTION_SMS_DELIVERED = "com.callreminder.app.SMS_DELIVERED"
        const val ACTION_MMS_SENT = "com.callreminder.app.MMS_SENT"
        const val EXTRA_LOG_ID = "extra_log_id"
        const val EXTRA_PHONE_NUMBER = "extra_phone_number"
        const val EXTRA_PDU_PATH = "extra_pdu_path"
    }
}
