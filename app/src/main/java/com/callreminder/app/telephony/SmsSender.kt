package com.callreminder.app.telephony

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.callreminder.app.data.model.SimInfo
import com.callreminder.app.receiver.SmsDeliveryReceiver

object SmsSender {

    private const val TAG = "SmsSender"

    /**
     * Retrieves all active SIM card subscriptions available on the device.
     */
    fun getAvailableSims(context: Context): List<SimInfo> {
        val simList = mutableListOf<SimInfo>()
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED) {
            return simList
        }

        try {
            val subscriptionManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val activeSubscriptions: List<SubscriptionInfo>? = subscriptionManager?.activeSubscriptionInfoList
            activeSubscriptions?.forEach { info ->
                simList.add(
                    SimInfo(
                        subscriptionId = info.subscriptionId,
                        slotIndex = info.simSlotIndex,
                        displayName = info.displayName?.toString() ?: "SIM ${info.simSlotIndex + 1}",
                        carrierName = info.carrierName?.toString() ?: "Carrier ${info.simSlotIndex + 1}"
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching available SIM cards", e)
        }
        return simList
    }

    /**
     * Resolves the proper SmsManager instance taking dual SIM preferences into account.
     */
    @Suppress("DEPRECATION")
    private fun getSmsManagerForSlot(context: Context, targetSlotIndex: Int): SmsManager {
        if (targetSlotIndex >= 0) {
            try {
                val availableSims = getAvailableSims(context)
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
                Log.w(TAG, "Could not bind to specific SIM slot $targetSlotIndex, falling back to default SIM", e)
            }
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }
    }

    /**
     * Sends an SMS message to the destination number.
     * Handles single-part and multi-part messages seamlessly.
     */
    fun sendSms(
        context: Context,
        destinationAddress: String,
        messageText: String,
        simSlotIndex: Int = -1,
        logId: String = ""
    ): Boolean {
        if (destinationAddress.isBlank() || messageText.isBlank()) {
            Log.e(TAG, "Cannot send SMS: destination or text is empty")
            return false
        }

        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Cannot send SMS: SEND_SMS permission is not granted")
            return false
        }

        return try {
            val smsManager = getSmsManagerForSlot(context, simSlotIndex)
            val parts = smsManager.divideMessage(messageText)

            val sentIntent = Intent(context, SmsDeliveryReceiver::class.java).apply {
                action = SmsDeliveryReceiver.ACTION_SMS_SENT
                putExtra(SmsDeliveryReceiver.EXTRA_LOG_ID, logId)
                putExtra(SmsDeliveryReceiver.EXTRA_PHONE_NUMBER, destinationAddress)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val sentPI = PendingIntent.getBroadcast(context, logId.hashCode(), sentIntent, flags)

            val deliveryIntent = Intent(context, SmsDeliveryReceiver::class.java).apply {
                action = SmsDeliveryReceiver.ACTION_SMS_DELIVERED
                putExtra(SmsDeliveryReceiver.EXTRA_LOG_ID, logId)
                putExtra(SmsDeliveryReceiver.EXTRA_PHONE_NUMBER, destinationAddress)
            }
            val deliveryPI = PendingIntent.getBroadcast(context, logId.hashCode() + 1, deliveryIntent, flags)

            if (parts.size > 1) {
                val sentIntents = ArrayList<PendingIntent>(parts.size).apply {
                    repeat(parts.size) { add(sentPI) }
                }
                val deliveryIntents = ArrayList<PendingIntent>(parts.size).apply {
                    repeat(parts.size) { add(deliveryPI) }
                }
                smsManager.sendMultipartTextMessage(
                    destinationAddress,
                    null,
                    parts,
                    sentIntents,
                    deliveryIntents
                )
            } else {
                smsManager.sendTextMessage(
                    destinationAddress,
                    null,
                    messageText,
                    sentPI,
                    deliveryPI
                )
            }
            Log.i(TAG, "SMS queued successfully for $destinationAddress via slot $simSlotIndex (${parts.size} parts)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send SMS to $destinationAddress", e)
            false
        }
    }
}
