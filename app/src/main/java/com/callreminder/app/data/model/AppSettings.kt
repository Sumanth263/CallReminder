package com.callreminder.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class AppSettings(
    val isMasterEnabled: Boolean = true,
    val showNotificationsOnReply: Boolean = true,
    val defaultSimSlot: Int = -1, // -1: System Default, 0: SIM 1, 1: SIM 2
    val deduplicateWindowSeconds: Int = 5 // prevent duplicate SMS if multiple rings fire within 5s for the same call
)

data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String
)
