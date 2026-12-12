package com.callreminder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.telephony.VoicePlayerHelper
import com.callreminder.app.ui.components.*
import com.callreminder.app.ui.theme.*
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun ScheduleDetailsScreen(
    schedule: ReminderSchedule,
    isActiveNow: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onCancelOrEnd: () -> Unit
) {
    var showConfirmSheet by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    val playerHelper = remember { VoicePlayerHelper() }

    DisposableEffect(Unit) {
        onDispose { playerHelper.stop() }
    }

    val durationLabel = remember(schedule) {
        var mins = Duration.between(schedule.startTime, schedule.endTime).toMinutes()
        if (mins <= 0) mins += 1440
        val h = mins / 60
        val m = mins % 60
        if (m == 0L) "$h hours" else "${h}h ${m}m"
    }

    val dateDisplay = remember(schedule.startDate) {
        val today = LocalDate.now().toString()
        val tomorrow = LocalDate.now().plusDays(1).toString()
        when (schedule.startDate) {
            "", today -> "Today"
            tomorrow -> "Tomorrow"
            else -> schedule.startDate
        }
    }

    Scaffold(
        containerColor = WarmIvory,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = PrimaryInk
                    )
                }
                Spacer(modifier = Modifier.width(AppSpacing.xs))
                Text(
                    text = "Schedule details",
                    style = MaterialTheme.typography.titleLarge,
                    color = PrimaryInk
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = AppSpacing.screenHorizontal)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.section)
        ) {
            // Activity Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SoftSage),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = activityIconFor(schedule.activityCategory.ifBlank { schedule.title }),
                        contentDescription = null,
                        tint = ForestGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(AppSpacing.lg))
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    Text(schedule.title, style = MaterialTheme.typography.headlineLarge, color = PrimaryInk)
                    StatusIndicator(
                        label = when {
                            isActiveNow -> "Active now"
                            schedule.isEnabled -> "Upcoming"
                            else -> "Paused"
                        },
                        backgroundColor = if (isActiveNow) SoftSage else WarmSand,
                        contentColor = if (isActiveNow) ForestGreen else PrimaryInk
                    )
                }
            }

            // Timing Summary
            Surface(
                color = WarmSurface,
                shape = AppShapes.mainCard,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(AppSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    DetailRow("Date", dateDisplay)
                    DetailRow("Start time", schedule.startTime.format(DateTimeFormatter.ofPattern("hh:mm a")))
                    DetailRow("End time", schedule.endTime.format(DateTimeFormatter.ofPattern("hh:mm a")))
                    DetailRow("Duration", durationLabel)
                    DetailRow("Repeats", schedule.formattedDays())
                }
            }

            // Voice Message & Audio Preview
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                Text("What callers hear", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                Surface(
                    color = WarmSand,
                    shape = AppShapes.secondaryCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = schedule.smsMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = PrimaryInk,
                        modifier = Modifier.padding(AppSpacing.lg)
                    )
                }

                if (schedule.voiceFilePath != null) {
                    AudioPreviewCard(
                        hasAudio = true,
                        isAudioOutdated = false,
                        durationSeconds = schedule.voiceDurationSeconds,
                        isPlaying = isPlaying,
                        isGenerating = false,
                        onPlayPauseClick = {
                            if (isPlaying) {
                                playerHelper.stop()
                                isPlaying = false
                            } else {
                                isPlaying = playerHelper.play(schedule.voiceFilePath) { isPlaying = false }
                            }
                        },
                        onGenerateClick = {}
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                PrimaryButton(
                    text = "Edit schedule",
                    onClick = onEdit,
                    modifier = Modifier.fillMaxWidth()
                )
                SecondaryButton(
                    text = if (isActiveNow) "End session" else "Cancel schedule",
                    onClick = { showConfirmSheet = true },
                    contentColor = MutedTerracotta,
                    borderColor = MutedTerracotta.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(AppSpacing.xl))
        }
    }

    if (showConfirmSheet) {
        ConfirmationBottomSheet(
            title = if (isActiveNow) "End this session?" else "Cancel this schedule?",
            message = if (isActiveNow) {
                "Callers will no longer hear this message. Remember to turn off call forwarding if needed."
            } else {
                "This schedule will be removed from your upcoming list."
            },
            confirmText = if (isActiveNow) "End session" else "Cancel schedule",
            isDestructive = true,
            onConfirm = {
                showConfirmSheet = false
                onCancelOrEnd()
            },
            onDismiss = { showConfirmSheet = false }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SecondaryInk)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = PrimaryInk)
    }
}
