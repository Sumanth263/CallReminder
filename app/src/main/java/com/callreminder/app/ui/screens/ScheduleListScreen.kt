package com.callreminder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.ui.components.*
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel
import java.time.LocalDateTime

private enum class ScheduleFilter(val label: String) {
    UPCOMING("Upcoming"),
    ACTIVE("Active"),
    COMPLETED("Completed")
}

@Composable
fun ScheduleListScreen(
    viewModel: MainViewModel,
    onCreateSchedule: () -> Unit,
    onOpenScheduleDetails: (ReminderSchedule) -> Unit,
    onEditSchedule: (ReminderSchedule) -> Unit
) {
    val schedules by viewModel.schedules.collectAsState()
    val activeSchedule by viewModel.activeScheduleNow.collectAsState()
    var selectedFilter by remember { mutableStateOf(ScheduleFilter.UPCOMING) }
    var scheduleToDelete by remember { mutableStateOf<ReminderSchedule?>(null) }

    val now = remember { LocalDateTime.now() }

    val filteredSchedules = remember(schedules, activeSchedule, selectedFilter) {
        when (selectedFilter) {
            ScheduleFilter.ACTIVE -> schedules.filter { it.id == activeSchedule?.id || it.matches(now) }
            ScheduleFilter.COMPLETED -> schedules.filter { !it.isEnabled }
            ScheduleFilter.UPCOMING -> schedules.filter { it.isEnabled && it.id != activeSchedule?.id }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppSpacing.screenHorizontal,
                end = AppSpacing.screenHorizontal,
                top = AppSpacing.sm,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    Text(
                        text = "Your schedules",
                        style = MaterialTheme.typography.headlineLarge,
                        color = PrimaryInk
                    )
                    Text(
                        text = "Make room for what matters.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SecondaryInk
                    )
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ScheduleFilter.values().forEach { filter ->
                        val selected = selectedFilter == filter
                        Surface(
                            color = if (selected) ForestGreen else WarmSurface,
                            shape = AppShapes.statusChip,
                            border = BorderStroke(1.dp, if (selected) ForestGreen else SubtleBorder),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .clip(AppShapes.statusChip)
                                .clickable { selectedFilter = filter }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) PureWhite else PrimaryInk
                                )
                            }
                        }
                    }
                }
            }

            if (filteredSchedules.isEmpty()) {
                item {
                    Surface(
                        color = WarmSurface,
                        shape = AppShapes.mainCard,
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EmptyState(
                            title = when (selectedFilter) {
                                ScheduleFilter.ACTIVE -> "No active schedule right now."
                                ScheduleFilter.COMPLETED -> "No paused or completed schedules."
                                ScheduleFilter.UPCOMING -> "Nothing scheduled yet."
                            },
                            subtitle = "Set a time when you don't want to be interrupted.",
                            actionLabel = "New schedule",
                            onActionClick = onCreateSchedule
                        )
                    }
                }
            } else {
                items(filteredSchedules, key = { it.id }) { schedule ->
                    val isActiveNow = schedule.id == activeSchedule?.id
                    val (statusLabel, statusBg, statusFg) = when {
                        isActiveNow -> Triple("Active", SoftSage, ForestGreen)
                        schedule.isEnabled -> Triple("Upcoming", WarmSand, PrimaryInk)
                        else -> Triple("Paused", SoftOlive, SecondaryInk)
                    }

                    ScheduleCard(
                        schedule = schedule,
                        statusLabel = statusLabel,
                        statusBg = statusBg,
                        statusFg = statusFg,
                        onClick = { onOpenScheduleDetails(schedule) },
                        onEdit = { onEditSchedule(schedule) },
                        onDuplicate = { viewModel.duplicateSchedule(schedule) },
                        onTogglePause = { viewModel.toggleSchedule(schedule.id, !schedule.isEnabled) },
                        onDelete = { scheduleToDelete = schedule }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onCreateSchedule,
            containerColor = ForestGreen,
            contentColor = PureWhite,
            shape = AppShapes.primaryButton,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(AppSpacing.screenHorizontal)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(AppSpacing.sm))
                Text("New schedule", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (scheduleToDelete != null) {
        ConfirmationBottomSheet(
            title = "Delete schedule?",
            message = "Are you sure you want to delete \"${scheduleToDelete?.title}\"? This cannot be undone.",
            confirmText = "Delete schedule",
            isDestructive = true,
            onConfirm = {
                scheduleToDelete?.let { viewModel.deleteSchedule(it.id) }
                scheduleToDelete = null
            },
            onDismiss = { scheduleToDelete = null }
        )
    }
}
