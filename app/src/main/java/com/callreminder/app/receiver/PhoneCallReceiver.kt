package com.callreminder.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log
import com.callreminder.app.service.CallMonitorService
import com.callreminder.app.telephony.CallHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PhoneCallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d(TAG, "PhoneCallReceiver triggered with action: $action")

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                Log.i(TAG, "Device rebooted or package updated; restarting CallMonitorService")
                CallMonitorService.startMonitoringService(context)
            }

            TelephonyManager.ACTION_PHONE_STATE_CHANGED -> {
                val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
                Log.d(TAG, "Telephony state changed: $state")

                if (state == TelephonyManager.EXTRA_STATE_RINGING) {
                    @Suppress("DEPRECATION")
                    val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                    Log.i(TAG, "Incoming call detected (RINGING). Number extra: $incomingNumber")

                    // Use goAsync() so background receiver isn't killed before SMS is dispatched
                    val pendingResult = goAsync()
                    val scope = CoroutineScope(Dispatchers.IO)
                    scope.launch {
                        try {
                            CallHandler.handleIncomingCall(context, incomingNumber, this)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error handling incoming call in receiver", e)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "PhoneCallReceiver"
    }
}
