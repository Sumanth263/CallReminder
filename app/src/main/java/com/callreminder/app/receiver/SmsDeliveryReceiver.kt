package com.callreminder.app.receiver

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import android.util.Log

class SmsDeliveryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val logId = intent.getStringExtra(EXTRA_LOG_ID) ?: ""
        val destination = intent.getStringExtra(EXTRA_PHONE_NUMBER) ?: "Unknown"

        when (action) {
            ACTION_SMS_SENT -> {
                val resultCode = resultCode
                val statusString = when (resultCode) {
                    Activity.RESULT_OK -> "SMS Sent successfully to $destination"
                    SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "Generic SMS failure (check SIM/carrier plan)"
                    SmsManager.RESULT_ERROR_NO_SERVICE -> "No cellular service available"
                    SmsManager.RESULT_ERROR_NULL_PDU -> "Null PDU error"
                    SmsManager.RESULT_ERROR_RADIO_OFF -> "Radio/Airplane mode is on"
                    else -> "SMS send failed with error code: $resultCode"
                }
                Log.i(TAG, "Sent result for $destination (Log: $logId): $statusString (Code: $resultCode)")
            }

            ACTION_SMS_DELIVERED -> {
                Log.i(TAG, "SMS delivery receipt for $destination (Log: $logId, Result: $resultCode)")
            }
        }
    }

    companion object {
        private const val TAG = "SmsDeliveryReceiver"
        const val ACTION_SMS_SENT = "com.callreminder.app.SMS_SENT"
        const val ACTION_SMS_DELIVERED = "com.callreminder.app.SMS_DELIVERED"
        const val EXTRA_LOG_ID = "extra_log_id"
        const val EXTRA_PHONE_NUMBER = "extra_phone_number"
    }
}
