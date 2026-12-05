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
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.data.model.ReplyType
import com.callreminder.app.telephony.VoicePlayerHelper
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel

@Composable
fun ScheduleListScreen(
    viewModel: MainViewModel,
    onCreateSchedule: () -> Unit,
    onEditSchedule: (ReminderSchedule) -> Unit
) {
    val schedules by viewModel.schedules.collectAsState()
    var scheduleToDelete by remember { mutableStateOf<ReminderSchedule?>(null) }
    val playerHelper = remember { VoicePlayerHelper() }

    DisposableEffect(Unit) {
        onDispose {
            playerHelper.stop()
        }
    }

    Scaffold(
        containerColor = DeepNavyBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateSchedule,
                containerColor = AccentPurple,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Schedule",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) { paddingValues ->
        if (schedules.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepNavyBlack)
                    .padding(paddingValues)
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
                            imageVector = Icons.Default.EventBusy,
                            contentDescription = null,
                            tint = AccentLavender,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No Schedules Configured",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryWhite
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Create recurring time windows to automatically respond to callers with your custom SMS or voice message.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryMuted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onCreateSchedule,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentPurple,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create First Schedule", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepNavyBlack)
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Column {
                        Text(
                            text = "Auto-Reply Schedules",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimaryWhite
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Active schedules evaluate incoming calls during their configured time window.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondaryMuted
                        )
                    }
                }

                items(schedules, key = { it.id }) { schedule ->
                    ScheduleCard(
                        schedule = schedule,
                        playerHelper = playerHelper,
                        onToggle = { isEnabled -> viewModel.toggleSchedule(schedule.id, isEnabled) },
                        onEdit = { onEditSchedule(schedule) },
                        onDelete = { scheduleToDelete = schedule }
                    )
                }
            }
        }
    }

    // Delete Confirmation Dialog
    if (scheduleToDelete != null) {
        val toDelete = scheduleToDelete!!
        AlertDialog(
            onDismissRequest = { scheduleToDelete = null },
            containerColor = DarkCardSurface,
            titleContentColor = TextPrimaryWhite,
            textContentColor = TextSecondaryMuted,
            title = {
                Text(text = "Delete Schedule?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(text = "Are you sure you want to delete \"${toDelete.title}\"? This action cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSchedule(toDelete.id)
                        scheduleToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Delete", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { scheduleToDelete = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = TextSecondaryMuted)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ScheduleCard(
    schedule: ReminderSchedule,
    playerHelper: VoicePlayerHelper,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var isPlayingThis by remember { mutableStateOf(false) }

    Surface(
        color = DarkCardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (schedule.isEnabled) SubtleCardBorderLight else SubtleCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            // Header Row: Title & Toggle Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (schedule.isEnabled) AccentLavender else TextTertiaryDark)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = schedule.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryWhite
                    )
                }

                Switch(
                    checked = schedule.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AccentPurple,
                        uncheckedThumbColor = TextTertiaryDark,
                        uncheckedTrackColor = DarkCardElevated,
                        uncheckedBorderColor = SubtleCardBorder
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Time & Format Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Reply Format Badge
                Surface(
                    color = AccentPurpleContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AccentPurple.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (schedule.replyType) {
                                ReplyType.VOICE_MMS -> Icons.Default.Mic
                                ReplyType.VOICE_AUDIO_LINK -> Icons.Default.Link
                                ReplyType.TEXT_SMS -> Icons.Default.Sms
                            },
                            contentDescription = null,
                            tint = AccentLavender,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when (schedule.replyType) {
                                ReplyType.VOICE_MMS -> "Voice (MMS)"
                                ReplyType.VOICE_AUDIO_LINK -> "Voice Link"
                                ReplyType.TEXT_SMS -> "Text SMS"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentLavender
                        )
                    }
                }

                // Time Range Chip
                Surface(
                    color = DarkCardElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = AccentLavender,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = schedule.formattedTimeRange(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryWhite
                        )
                    }
                }

                // Days Chip
                Surface(
                    color = DarkCardElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = null,
                            tint = AccentLavender,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = schedule.formattedDays(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextSecondaryMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Configured Content Box
            if (schedule.replyType != ReplyType.TEXT_SMS && !schedule.voiceFilePath.isNullOrBlank()) {
                // Voice Message Info Box with Play Preview
                Surface(
                    color = DarkCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(AccentPurpleSubtle),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Audiotrack,
                                    contentDescription = null,
                                    tint = AccentLavender,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = schedule.voiceFileName ?: "Voice Message Recording",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimaryWhite
                                )
                                Text(
                                    text = "Duration: ${schedule.formattedDuration()}" +
                                            if (schedule.replyType == ReplyType.VOICE_MMS) " • Delivered via MMS" else " • Delivered via Link",
                                    fontSize = 11.sp,
                                    color = TextSecondaryMuted
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (isPlayingThis) {
                                    playerHelper.stop()
                                    isPlayingThis = false
                                } else {
                                    isPlayingThis = true
                                    val played = playerHelper.play(schedule.voiceFilePath) {
                                        isPlayingThis = false
                                    }
                                    if (!played) isPlayingThis = false
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlayingThis) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                contentDescription = "Play Recording",
                                tint = AccentLavender,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            } else {
                // Configured Automatic Reply Text Message Box
                Surface(
                    color = DarkCardElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Configured Auto-Reply Text:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentLavender
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "\"${schedule.smsMessage}\"",
                            fontSize = 13.sp,
                            color = TextPrimaryWhite,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // SIM Slot info (if dual SIM)
            if (schedule.simSlotIndex >= 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.SimCard,
                        contentDescription = null,
                        tint = TextTertiaryDark,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Outgoing SIM: SIM ${schedule.simSlotIndex + 1}",
                        fontSize = 11.sp,
                        color = TextSecondaryMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = SubtleCardBorder, thickness = 1.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Action Buttons: Edit and Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimaryWhite),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = AccentLavender,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }

                Spacer(modifier = Modifier.width(10.dp))

                TextButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = ErrorRed),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
