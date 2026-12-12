package com.callreminder.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class AppSettings(
    val isMasterEnabled: Boolean = true,
    val showNotificationsOnReply: Boolean = true,
    val defaultSimSlot: Int = -1,
    val deduplicateWindowSeconds: Int = 5,
    val backendUrl: String = "https://troy-architecture-bryant-qty.trycloudflare.com",
    val vobizNumber: String = "+917965862626",
    val selectedCarrier: String = "Airtel",
    val isBackendActivated: Boolean = false,
    val isForwardingConfirmed: Boolean = false,
    val defaultVoiceLanguage: String = "English (India)"
)

data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String
)
