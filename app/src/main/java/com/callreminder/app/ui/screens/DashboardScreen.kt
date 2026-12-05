package com.callreminder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callreminder.app.data.model.CallActivityLog
import com.callreminder.app.data.model.DeliveryMethod
import com.callreminder.app.data.model.ReplyStatus
import com.callreminder.app.data.model.ReplyType
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onRequestPermissions: () -> Unit,
    onNavigateToSchedules: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToGuide: () -> Unit,
    onCreateSchedule: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val schedules by viewModel.schedules.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val activeSchedule by viewModel.activeScheduleNow.collectAsState()
    val todayReplies by viewModel.todayRepliesCount.collectAsState()
    val missingPermissions by viewModel.missingPermissions.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepNavyBlack)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Permissions Missing Alert
        if (missingPermissions.isNotEmpty()) {
            item {
                Surface(
                    color = ErrorRedContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = ErrorRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Permissions Required",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimaryWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "To detect incoming calls and send automated replies, CallReminder requires Phone, Call Log, and SMS permissions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondaryMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRequestPermissions,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ErrorRed,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Grant Permissions", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Global Automatic-Reply Master Switch Card
        item {
            Surface(
                color = DarkCardSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, SubtleCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            // Status pill / badge
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (settings.isMasterEnabled) SuccessGreenContainer
                                        else DarkCardElevated
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (settings.isMasterEnabled) SuccessGreen else TextTertiaryDark)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (settings.isMasterEnabled) "AUTO-REPLY ACTIVE" else "AUTO-REPLY PAUSED",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = if (settings.isMasterEnabled) SuccessGreen else TextSecondaryMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Auto-Reply Service",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimaryWhite
                            )
                        }

                        Switch(
                            checked = settings.isMasterEnabled,
                            onCheckedChange = { viewModel.setMasterEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AccentPurple,
                                uncheckedThumbColor = TextTertiaryDark,
                                uncheckedTrackColor = DarkCardElevated,
                                uncheckedBorderColor = SubtleCardBorder
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = SubtleCardBorder, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Detailed Live Status
                    if (!settings.isMasterEnabled) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.PauseCircle,
                                contentDescription = null,
                                tint = TextSecondaryMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Auto-reply is paused. Incoming calls will not receive automated text replies.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondaryMuted
                            )
                        }
                    } else if (activeSchedule != null) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(18.dp).padding(top = 2.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                val currentRule = activeSchedule
                                Text(
                                    text = "Active Rule: ${currentRule?.title}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimaryWhite
                                )
                                val scheduleDetail = when (currentRule?.replyType) {
                                    ReplyType.VOICE_MMS -> "${currentRule.formattedTimeRange()} • Voice MMS (${currentRule.voiceFileName ?: "Recorded Message"})"
                                    ReplyType.VOICE_AUDIO_LINK -> "${currentRule.formattedTimeRange()} • Voice Link (${currentRule.voiceFileName ?: "Recorded Message"})"
                                    else -> "${currentRule?.formattedTimeRange()} • \"${currentRule?.smsMessage}\""
                                }
                                Text(
                                    text = scheduleDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = TextSecondaryMuted
                                )
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = AccentLavender,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "No schedule active right now. Outside configured hours.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondaryMuted
                            )
                        }
                    }
                }
            }
        }

        // Stats Row: Active Schedules & Replies Today
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Active Schedules",
                    value = "${schedules.count { it.isEnabled }} of ${schedules.size}",
                    subtitle = "Tap to manage",
                    icon = Icons.AutoMirrored.Filled.Rule,
                    accentColor = AccentLavender,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToSchedules
                )
                StatCard(
                    title = "Replies Today",
                    value = todayReplies.toString(),
                    subtitle = "Tap for history",
                    icon = Icons.Default.Sms,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToHistory
                )
            }
        }

        // Action Buttons: New Schedule & Guide
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onCreateSchedule,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentPurple,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "New Schedule",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }

                OutlinedButton(
                    onClick = onNavigateToGuide,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TextPrimaryWhite
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.HelpOutline,
                        contentDescription = null,
                        tint = AccentLavender,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Policies",
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )
                }
            }
        }

        // Recent Activity Section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryWhite
                )
                if (logs.isNotEmpty()) {
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AccentLavender,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { onNavigateToHistory() }
                            .padding(4.dp)
                    )
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallReceived,
                            contentDescription = null,
                            tint = TextTertiaryDark,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No Calls Processed Yet",
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryWhite,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Recent incoming calls and auto-reply actions will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryMuted
                        )
                    }
                }
            }
        } else {
            items(logs.take(5), key = { it.id }) { log ->
                DashboardActivityItem(log = log)
            }
        }
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = DarkCardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubtleCardBorder),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryMuted,
                    fontWeight = FontWeight.Medium
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryWhite
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = TextTertiaryDark
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = TextTertiaryDark,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
fun DashboardActivityItem(log: CallActivityLog) {
    Surface(
        color = DarkCardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SubtleCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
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
                                log.isSuccess -> if (log.isVoice) Icons.Default.GraphicEq else Icons.Default.Send
                                log.status == ReplyStatus.SKIPPED_CALL_ANSWERED -> Icons.Default.PhoneCallback
                                log.isFailed -> Icons.Default.ErrorOutline
                                else -> Icons.Default.CallMissed
                            },
                            contentDescription = null,
                            tint = when {
                                log.isSuccess -> SuccessGreen
                                log.status == ReplyStatus.SKIPPED_CALL_ANSWERED -> AccentLavender
                                log.isFailed -> ErrorRed
                                else -> TextSecondaryMuted
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = log.callerNumber,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextPrimaryWhite
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = log.formattedRelativeDate(),
                                fontSize = 12.sp,
                                color = TextSecondaryMuted
                            )
                            if (log.isVoice) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = if (log.deliveryMethod == DeliveryMethod.MMS) AccentPurpleSubtle else InfoBlueSubtle,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = if (log.deliveryMethod == DeliveryMethod.MMS) "MMS" else "Link",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (log.deliveryMethod == DeliveryMethod.MMS) AccentLavender else InfoBlue,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Delivery Status Badge
                StatusBadge(status = log.status, deliveryMethod = log.deliveryMethod)
            }

            if (log.isVoice && !log.voiceFileName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Audiotrack,
                        contentDescription = null,
                        tint = AccentLavender,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${log.voiceFileName} (${log.formattedDuration()})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimaryWhite
                    )
                }
            }

            if (!log.messageSent.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = DarkCardElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (log.deliveryMethod == DeliveryMethod.AUDIO_LINK) "Link: \"${log.messageSent}\"" else "\"${log.messageSent}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondaryMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (log.detailMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = log.detailMessage,
                    fontSize = 11.sp,
                    color = if (log.isFailed) ErrorRed else TextTertiaryDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatusBadge(
    status: ReplyStatus,
    deliveryMethod: DeliveryMethod = DeliveryMethod.SMS
) {
    val (label, bg, fg) = when (status) {
        ReplyStatus.SENT_SUCCESS -> when (deliveryMethod) {
            DeliveryMethod.MMS -> Triple("MMS Sent", SuccessGreenContainer, SuccessGreen)
            DeliveryMethod.AUDIO_LINK -> Triple("Link Sent", SuccessGreenContainer, SuccessGreen)
            DeliveryMethod.SMS -> Triple("SMS Sent", SuccessGreenContainer, SuccessGreen)
        }
        ReplyStatus.SENDING_PENDING -> Triple("Sending...", AccentPurpleContainer, AccentLavender)
        ReplyStatus.SKIPPED_CALL_ANSWERED -> Triple("Answered", DarkCardElevated, AccentLavender)
        ReplyStatus.SKIPPED_OUTSIDE_SCHEDULE -> Triple("Off Hours", DarkCardElevated, TextSecondaryMuted)
        ReplyStatus.SKIPPED_PRIVATE_NUMBER -> Triple("Private ID", WarningAmberContainer, WarningAmber)
        ReplyStatus.SKIPPED_DUPLICATE_CALL -> Triple("Duplicate", DarkCardElevated, TextTertiaryDark)
        ReplyStatus.SKIPPED_NO_PERMISSION -> Triple("No Permission", WarningAmberContainer, WarningAmber)
        ReplyStatus.SKIPPED_UNVERIFIED_CALL -> Triple("Skipped", DarkCardElevated, TextSecondaryMuted)
        ReplyStatus.FAILED_SMS_ERROR -> Triple("SMS Failed", ErrorRedContainer, ErrorRed)
        ReplyStatus.FAILED_MMS_ERROR -> Triple("MMS Failed", ErrorRedContainer, ErrorRed)
        ReplyStatus.FAILED_VOICE_FILE_MISSING -> Triple("Audio Missing", ErrorRedContainer, ErrorRed)
        ReplyStatus.SERVICE_DISABLED -> Triple("Service Paused", DarkCardElevated, TextTertiaryDark)
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
