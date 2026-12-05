package com.callreminder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callreminder.app.data.model.CallActivityLog
import com.callreminder.app.data.model.DeliveryMethod
import com.callreminder.app.data.model.ReplyStatus
import com.callreminder.app.telephony.VoicePlayerHelper
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel

@Composable
fun HistoryScreen(
    viewModel: MainViewModel
) {
    val logs by viewModel.logs.collectAsState()
    var selectedFilter by remember { mutableStateOf("All") }
    var showClearDialog by remember { mutableStateOf(false) }
    val playerHelper = remember { VoicePlayerHelper() }

    DisposableEffect(Unit) {
        onDispose {
            playerHelper.stop()
        }
    }

    val filteredLogs = remember(logs, selectedFilter) {
        when (selectedFilter) {
            "Sent" -> logs.filter { it.isSuccess }
            "Skipped" -> logs.filter { it.isSkipped }
            else -> logs
        }
    }

    val sentCount = remember(logs) { logs.count { it.isSuccess } }
    val skippedCount = remember(logs) { logs.count { it.isSkipped } }

    Scaffold(
        containerColor = DeepNavyBlack
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DeepNavyBlack)
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            // Header row with Filters & Clear button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Filter chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HistoryFilterChip(
                        label = "All (${logs.size})",
                        selected = selectedFilter == "All",
                        onClick = { selectedFilter = "All" }
                    )
                    HistoryFilterChip(
                        label = "Sent ($sentCount)",
                        selected = selectedFilter == "Sent",
                        onClick = { selectedFilter = "Sent" }
                    )
                    HistoryFilterChip(
                        label = "Skipped ($skippedCount)",
                        selected = selectedFilter == "Skipped",
                        onClick = { selectedFilter = "Skipped" }
                    )
                }

                if (logs.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear History",
                            tint = TextSecondaryMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (filteredLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(DarkCardSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = AccentLavender,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (logs.isEmpty()) "No Call Activity Yet" else "No $selectedFilter Calls",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryWhite
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (logs.isEmpty()) {
                                "When incoming calls are detected, processed or skipped, full details will be recorded here."
                            } else {
                                "No calls matching the '$selectedFilter' filter were found."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryMuted,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { log ->
                        HistoryCard(log = log, playerHelper = playerHelper)
                    }
                }
            }
        }
    }

    // Clear History Confirmation Dialog
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = DarkCardSurface,
            titleContentColor = TextPrimaryWhite,
            textContentColor = TextSecondaryMuted,
            title = {
                Text(text = "Clear All Call History?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(text = "This will permanently delete all logged incoming call records, SMS/MMS replies and delivery history.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearLogs()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Clear All", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = TextSecondaryMuted)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun HistoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) AccentPurple else DarkCardSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, if (selected) AccentPurple else SubtleCardBorder)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else TextSecondaryMuted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun HistoryCard(
    log: CallActivityLog,
    playerHelper: VoicePlayerHelper
) {
    var isPlayingThis by remember { mutableStateOf(false) }

    Surface(
        color = DarkCardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubtleCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Caller Phone Number & Sent Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    log.isSuccess -> SuccessGreenContainer
                                    log.status == ReplyStatus.SKIPPED_CALL_ANSWERED -> AccentPurpleSubtle
                                    log.isFailed -> ErrorRedContainer
                                    else -> DarkCardElevated
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                log.isSuccess -> if (log.isVoice) Icons.Default.GraphicEq else Icons.Default.Check
                                log.status == ReplyStatus.SKIPPED_CALL_ANSWERED -> Icons.Default.PhoneCallback
                                log.isFailed -> Icons.Default.Close
                                else -> Icons.Default.PhoneMissed
                            },
                            contentDescription = null,
                            tint = when {
                                log.isSuccess -> SuccessGreen
                                log.status == ReplyStatus.SKIPPED_CALL_ANSWERED -> AccentLavender
                                log.isFailed -> ErrorRed
                                else -> TextSecondaryMuted
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = log.callerNumber,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryWhite
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = TextTertiaryDark,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = log.formattedDateTime(),
                                fontSize = 11.sp,
                                color = TextSecondaryMuted
                            )
                        }
                    }
                }

                StatusBadge(status = log.status, deliveryMethod = log.deliveryMethod)
            }

            // Meta tags row: Rule, Delivery Method, SIM slot
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Rule name pill
                if (!log.scheduleTitle.isNullOrBlank()) {
                    Surface(
                        color = DarkCardElevated,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, SubtleCardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = AccentLavender,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Rule: ${log.scheduleTitle}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AccentLavender
                            )
                        }
                    }
                }

                // Delivery Method Pill
                Surface(
                    color = when (log.deliveryMethod) {
                        DeliveryMethod.MMS -> AccentPurpleSubtle
                        DeliveryMethod.AUDIO_LINK -> InfoBlueSubtle
                        DeliveryMethod.SMS -> DarkCardElevated
                    },
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (log.deliveryMethod) {
                                DeliveryMethod.MMS -> Icons.Default.GraphicEq
                                DeliveryMethod.AUDIO_LINK -> Icons.Default.Link
                                DeliveryMethod.SMS -> Icons.Default.Sms
                            },
                            contentDescription = null,
                            tint = when (log.deliveryMethod) {
                                DeliveryMethod.MMS -> AccentLavender
                                DeliveryMethod.AUDIO_LINK -> InfoBlue
                                DeliveryMethod.SMS -> TextSecondaryMuted
                            },
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when (log.deliveryMethod) {
                                DeliveryMethod.MMS -> "Voice MMS"
                                DeliveryMethod.AUDIO_LINK -> "Voice Link"
                                DeliveryMethod.SMS -> "SMS"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = when (log.deliveryMethod) {
                                DeliveryMethod.MMS -> AccentLavender
                                DeliveryMethod.AUDIO_LINK -> InfoBlue
                                DeliveryMethod.SMS -> TextSecondaryMuted
                            }
                        )
                    }
                }

                // SIM slot pill
                if (log.simSlot >= 0) {
                    Surface(
                        color = DarkCardElevated,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, SubtleCardBorder)
                    ) {
                        Text(
                            text = "SIM ${log.simSlot + 1}",
                            fontSize = 11.sp,
                            color = TextTertiaryDark,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Voice Recording Info & Preview Playback (for voice replies)
            if (log.isVoice && !log.voiceFileName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = DarkCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(AccentPurpleSubtle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Audiotrack,
                                    contentDescription = null,
                                    tint = AccentLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = log.voiceFileName,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimaryWhite
                                )
                                Text(
                                    text = "Duration: ${log.formattedDuration()}" +
                                            if (log.deliveryMethod == DeliveryMethod.MMS) " • MMS Audio" else " • Hosted Link",
                                    fontSize = 11.sp,
                                    color = TextSecondaryMuted
                                )
                            }
                        }

                        // Play/Pause button if file path is available
                        if (!log.voiceFilePath.isNullOrBlank()) {
                            IconButton(
                                onClick = {
                                    if (isPlayingThis) {
                                        playerHelper.stop()
                                        isPlayingThis = false
                                    } else {
                                        isPlayingThis = true
                                        val played = playerHelper.play(log.voiceFilePath) {
                                            isPlayingThis = false
                                        }
                                        if (!played) isPlayingThis = false
                                    }
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlayingThis) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                    contentDescription = "Preview Voice Reply",
                                    tint = AccentLavender,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Message Sent / Shared Link Box
            if (!log.messageSent.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = DarkCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (log.deliveryMethod == DeliveryMethod.AUDIO_LINK) "Audio Link Sent:" else "Message Sent:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentLavender
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "\"${log.messageSent}\"",
                            fontSize = 13.sp,
                            color = TextPrimaryWhite,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Clear Detail / Reason for Skipped, Sent or Failed calls
            if (log.detailMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = when {
                            log.isSuccess -> Icons.Default.CheckCircle
                            log.status == ReplyStatus.SKIPPED_CALL_ANSWERED -> Icons.Default.PhoneCallback
                            log.isFailed -> Icons.Default.Error
                            else -> Icons.Default.Info
                        },
                        contentDescription = null,
                        tint = when {
                            log.isSuccess -> SuccessGreen
                            log.status == ReplyStatus.SKIPPED_CALL_ANSWERED -> AccentLavender
                            log.isFailed -> ErrorRed
                            else -> TextTertiaryDark
                        },
                        modifier = Modifier.size(13.dp).padding(top = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = log.detailMessage,
                        fontSize = 12.sp,
                        color = if (log.isFailed) ErrorRed else TextSecondaryMuted,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}
