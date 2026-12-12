package com.callreminder.app.ui.screens

import android.content.Intent
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.PhoneForwarded
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.ui.components.*
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onCreateSchedule: () -> Unit,
    onOpenScheduleDetails: (ReminderSchedule) -> Unit,
    onNavigateToSchedules: () -> Unit,
    onOpenPhoneSetup: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val schedules by viewModel.schedules.collectAsState()
    val activeSchedule by viewModel.activeScheduleNow.collectAsState()
    val todayCallsCount by viewModel.todayCallsHandledCount.collectAsState()
    val statusMessage by viewModel.backendStatusMessage.collectAsState()
    val isBackendReachable by viewModel.isBackendReachable.collectAsState()
    val showEndReminder by viewModel.showEndSessionForwardingReminder.collectAsState()
    val context = LocalContext.current

    val upcomingSchedule = remember(schedules, activeSchedule) {
        schedules.firstOrNull { it.isEnabled && it.id != activeSchedule?.id }
            ?: schedules.firstOrNull { it.id != activeSchedule?.id }
    }

    val timeUntilEndText = remember(activeSchedule) {
        activeSchedule?.let { sched ->
            val now = LocalTime.now()
            val end = sched.endTime
            val mins = Duration.between(now, end).toMinutes().let { if (it < 0) it + 1440 else it }
            val h = mins / 60
            val m = mins % 60
            when {
                h > 0 && m > 0 -> "Ends in ${h}h ${m}m"
                h > 0 -> "Ends in ${h} hours"
                else -> "Ends in $m minutes"
            }
        }
    }

    fun openCallSettings() {
        val intent = Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(
                Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory),
        contentPadding = PaddingValues(
            start = AppSpacing.screenHorizontal,
            end = AppSpacing.screenHorizontal,
            top = AppSpacing.sm,
            bottom = AppSpacing.xl
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.section)
    ) {
        // Editorial Intro
        item {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = "Make time for yourself.",
                    style = MaterialTheme.typography.displaySmall,
                    color = PrimaryInk
                )
                Text(
                    text = "We'll let callers know when you're busy.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SecondaryInk
                )
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            item {
                AppSnackbarBanner(
                    message = statusMessage,
                    onDismiss = { viewModel.clearStatusMessage() }
                )
            }
        }

        if (showEndReminder) {
            item {
                Surface(
                    color = WarningSand,
                    shape = AppShapes.secondaryCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(AppSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.PhoneForwarded,
                                contentDescription = null,
                                tint = ForestGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(AppSpacing.sm))
                            Text(
                                text = "You're available again. Turn off call forwarding to receive calls normally.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PrimaryInk
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            PrimaryButton(
                                text = "Open phone settings",
                                onClick = {
                                    openCallSettings()
                                    viewModel.dismissEndSessionReminder()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryButton(
                                text = "Done",
                                onClick = {
                                    viewModel.setForwardingConfirmed(false)
                                    viewModel.dismissEndSessionReminder()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Main Availability Card
        item {
            AvailabilityCard(
                isScheduleActive = activeSchedule != null || settings.isBackendActivated,
                isForwardingConfirmed = settings.isForwardingConfirmed,
                isBackendReachable = isBackendReachable,
                activeActivity = activeSchedule?.title ?: "Unavailable",
                timeUntilEndText = timeUntilEndText,
                hasVoiceMessage = (activeSchedule?.voiceFilePath != null),
                onScheduleClick = onCreateSchedule,
                onCompleteSetupClick = onOpenPhoneSetup,
                onEndSessionClick = { viewModel.endActiveSession(activeSchedule?.id) }
            )
        }

        // Upcoming Schedule or Empty State
        item {
            if (schedules.isEmpty()) {
                Surface(
                    color = WarmSurface,
                    shape = AppShapes.mainCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EmptyState(
                        title = "Nothing scheduled yet.",
                        subtitle = "Set a time when you don't want to be interrupted.",
                        actionLabel = "Create your first schedule.",
                        onActionClick = onCreateSchedule
                    )
                }
            } else if (upcomingSchedule != null) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Upcoming schedule",
                            style = MaterialTheme.typography.titleLarge,
                            color = PrimaryInk
                        )
                        TextButton(onClick = onNavigateToSchedules) {
                            Text("See all", color = ForestGreen)
                        }
                    }

                    val dateLabel = remember(upcomingSchedule.startDate) {
                        val today = LocalDate.now().toString()
                        val tomorrow = LocalDate.now().plusDays(1).toString()
                        when (upcomingSchedule.startDate) {
                            "", today -> "Today"
                            tomorrow -> "Tomorrow"
                            else -> upcomingSchedule.startDate
                        }
                    }

                    Surface(
                        color = WarmSand,
                        shape = AppShapes.mainCard,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.mainCard)
                            .clickable { onOpenScheduleDetails(upcomingSchedule) }
                    ) {
                        Row(
                            modifier = Modifier.padding(AppSpacing.lg),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(WarmSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = activityIconFor(upcomingSchedule.activityCategory.ifBlank { upcomingSchedule.title }),
                                    contentDescription = null,
                                    tint = ForestGreen
                                )
                            }
                            Spacer(modifier = Modifier.width(AppSpacing.md))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = upcomingSchedule.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PrimaryInk,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusIndicator(
                                        label = if (upcomingSchedule.isEnabled) "Upcoming" else "Paused",
                                        backgroundColor = if (upcomingSchedule.isEnabled) SoftSage else WarmSurface,
                                        contentColor = if (upcomingSchedule.isEnabled) ForestGreen else SecondaryInk,
                                        showDot = false
                                    )
                                }
                                Text(
                                    text = "$dateLabel, ${upcomingSchedule.formattedTimeRange()}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SecondaryInk
                                )
                                Text(
                                    text = if (upcomingSchedule.voiceFilePath != null) {
                                        "Your voice message · ${upcomingSchedule.voiceDurationSeconds.coerceAtLeast(1)} seconds"
                                    } else {
                                        "\"${upcomingSchedule.smsMessage}\""
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedInk,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(AppSpacing.xs))
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = "Open schedule",
                                tint = SecondaryInk
                            )
                        }
                    }
                }
            }
        }

        // Daily Summary
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                Surface(
                    color = WarmSurface,
                    shape = AppShapes.secondaryCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(AppSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                    ) {
                        Text(
                            text = "$todayCallsCount",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ForestGreen
                        )
                        Text(
                            text = "Calls handled today",
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryInk
                        )
                    }
                }
                Surface(
                    color = WarmSurface,
                    shape = AppShapes.secondaryCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(AppShapes.secondaryCard)
                        .clickable(onClick = onNavigateToSchedules)
                ) {
                    Column(
                        modifier = Modifier.padding(AppSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                    ) {
                        Text(
                            text = "${schedules.count { it.isEnabled }}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PrimaryInk
                        )
                        Text(
                            text = "Upcoming schedules",
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryInk
                        )
                    }
                }
            }
        }
    }
}
