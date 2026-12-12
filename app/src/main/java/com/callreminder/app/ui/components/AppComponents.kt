package com.callreminder.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.ui.theme.*

enum class MainNavTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    SCHEDULES("Schedules", Icons.Outlined.CalendarToday),
    ACTIVITY("Activity", Icons.Outlined.PhoneInTalk)
}

fun activityIconFor(category: String): ImageVector {
    return when (category.lowercase()) {
        "exam", "writing an exam" -> Icons.Outlined.EditNote
        "meeting" -> Icons.Outlined.Groups
        "studying" -> Icons.Outlined.MenuBook
        "sleeping" -> Icons.Outlined.Bedtime
        "driving" -> Icons.Outlined.DirectionsCar
        "busy" -> Icons.Outlined.DoNotDisturbOn
        else -> Icons.Outlined.EventBusy
    }
}

@Composable
fun AppTopBar(
    title: String = "CallReminder",
    onSettingsClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = ForestGreen
        )
        if (onSettingsClick != null) {
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = PrimaryInk
                )
            }
        }
    }
}

@Composable
fun AppBottomNavigation(
    selectedTab: MainNavTab,
    onSelectTab: (MainNavTab) -> Unit
) {
    Surface(
        color = WarmIvory,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(color = SubtleBorder.copy(alpha = 0.7f), thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainNavTab.values().forEach { tab ->
                    val selected = selectedTab == tab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) SoftSage else Color.Transparent,
                        animationSpec = tween(180),
                        label = "navPill"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) ForestGreen else MutedInk,
                        animationSpec = tween(180),
                        label = "navTint"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(tab) }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(AppShapes.statusChip)
                                .background(pillColor)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = contentColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    containerColor: Color = ForestGreen,
    contentColor: Color = PureWhite
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp),
        shape = AppShapes.primaryButton,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = SubtleBorder,
            disabledContentColor = MutedInk
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(AppSpacing.sm))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentColor: Color = ForestGreen,
    borderColor: Color = SubtleBorder
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = AppShapes.primaryButton,
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(AppSpacing.sm))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun StatusIndicator(
    label: String,
    backgroundColor: Color = SoftSage,
    contentColor: Color = ForestGreen,
    showDot: Boolean = true
) {
    Surface(
        color = backgroundColor,
        shape = AppShapes.statusChip
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(contentColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@Composable
fun AppSnackbarBanner(
    message: String?,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(180))
    ) {
        Surface(
            color = SoftSage,
            shape = AppShapes.secondaryCard,
            border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = message ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ForestGreen,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss message",
                        tint = ForestGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = SecondaryInk) },
        placeholder = { Text(placeholder, color = MutedInk) },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = AppShapes.textInput,
        modifier = modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ForestGreen,
            unfocusedBorderColor = SubtleBorder,
            focusedContainerColor = WarmSurface,
            unfocusedContainerColor = WarmSurface,
            focusedTextColor = PrimaryInk,
            unfocusedTextColor = PrimaryInk,
            cursorColor = ForestGreen
        )
    )
}

@Composable
fun AvailabilityCard(
    isScheduleActive: Boolean,
    isForwardingConfirmed: Boolean,
    isBackendReachable: Boolean?,
    activeActivity: String?,
    timeUntilEndText: String?,
    hasVoiceMessage: Boolean,
    onScheduleClick: () -> Unit,
    onCompleteSetupClick: () -> Unit,
    onEndSessionClick: () -> Unit
) {
    val cardColor = when {
        isScheduleActive && !isForwardingConfirmed -> WarningSand
        else -> ForestGreen
    }
    val textColor = when {
        isScheduleActive && !isForwardingConfirmed -> PrimaryInk
        else -> PureWhite
    }
    val subTextColor = when {
        isScheduleActive && !isForwardingConfirmed -> SecondaryInk
        else -> PureWhite.copy(alpha = 0.82f)
    }

    Surface(
        color = cardColor,
        shape = AppShapes.mainCard,
        border = if (isScheduleActive && !isForwardingConfirmed) BorderStroke(1.dp, SubtleBorder) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.section),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            when {
                isScheduleActive && !isForwardingConfirmed -> {
                    StatusIndicator(
                        label = "Setup required",
                        backgroundColor = PureWhite,
                        contentColor = MutedTerracotta
                    )
                    Text(
                        text = activeActivity ?: "Unavailable session",
                        style = MaterialTheme.typography.headlineLarge,
                        color = textColor
                    )
                    Text(
                        text = "Your schedule is saved, but phone forwarding isn't confirmed yet. Complete a quick setup so callers hear your message.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = subTextColor
                    )
                    Spacer(modifier = Modifier.height(AppSpacing.xs))
                    PrimaryButton(
                        text = "Complete setup",
                        onClick = onCompleteSetupClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                isScheduleActive -> {
                    StatusIndicator(
                        label = "Unavailable",
                        backgroundColor = SoftSage,
                        contentColor = ForestGreen
                    )
                    Text(
                        text = activeActivity ?: "Busy right now",
                        style = MaterialTheme.typography.headlineLarge,
                        color = textColor
                    )
                    if (!timeUntilEndText.isNullOrBlank()) {
                        Text(
                            text = timeUntilEndText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = subTextColor
                        )
                    }
                    val readinessText = when {
                        isBackendReachable == false -> "Call assistant unavailable right now"
                        hasVoiceMessage -> "Voice message ready"
                        else -> "Using spoken greeting"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = SoftSage,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = readinessText,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSage
                        )
                    }
                    Spacer(modifier = Modifier.height(AppSpacing.xs))
                    Button(
                        onClick = onEndSessionClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = AppShapes.primaryButton,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = ForestGreen
                        )
                    ) {
                        Text("End session", style = MaterialTheme.typography.labelLarge)
                    }
                }

                else -> {
                    StatusIndicator(
                        label = if (isForwardingConfirmed) "Available · Forwarding on" else "Available",
                        backgroundColor = PureWhite.copy(alpha = 0.16f),
                        contentColor = PureWhite
                    )
                    Text(
                        text = "Your availability",
                        style = MaterialTheme.typography.headlineLarge,
                        color = PureWhite
                    )
                    Text(
                        text = if (isForwardingConfirmed) {
                            "No schedule is active right now. Turn off call forwarding in settings if you want to receive calls normally."
                        } else {
                            "Calls ring normally. Schedule a time window whenever you need uninterrupted focus."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = subTextColor
                    )
                    Spacer(modifier = Modifier.height(AppSpacing.xs))
                    Button(
                        onClick = onScheduleClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        shape = AppShapes.primaryButton,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = ForestGreen
                        )
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Schedule unavailable time", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun ScheduleCard(
    schedule: ReminderSchedule,
    statusLabel: String,
    statusBg: Color,
    statusFg: Color,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onTogglePause: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = WarmSurface,
        shape = AppShapes.mainCard,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.mainCard)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoftOlive),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = activityIconFor(schedule.activityCategory.ifBlank { schedule.title }),
                            contentDescription = null,
                            tint = ForestGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(AppSpacing.md))
                    Column {
                        Text(
                            text = schedule.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = PrimaryInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${schedule.formattedTimeRange()} • ${schedule.formattedDays()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryInk
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Schedule options",
                            tint = SecondaryInk
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(WarmSurface)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit", color = PrimaryInk) },
                            onClick = { menuExpanded = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate", color = PrimaryInk) },
                            onClick = { menuExpanded = false; onDuplicate() }
                        )
                        DropdownMenuItem(
                            text = { Text(if (schedule.isEnabled) "Pause" else "Resume", color = PrimaryInk) },
                            onClick = { menuExpanded = false; onTogglePause() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MutedTerracotta) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val preview = if (schedule.voiceFilePath != null) {
                    "Your voice message · ${schedule.voiceDurationSeconds.coerceAtLeast(1)}s"
                } else {
                    "\"${schedule.smsMessage}\""
                }
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = AppSpacing.sm)
                )
                StatusIndicator(
                    label = statusLabel,
                    backgroundColor = statusBg,
                    contentColor = statusFg,
                    showDot = false
                )
            }
        }
    }
}

@Composable
fun ActivityPresetChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) SoftSage else WarmSurface
    val border = if (selected) ForestGreen else SubtleBorder
    val fg = if (selected) ForestGreen else PrimaryInk

    Surface(
        color = bg,
        shape = AppShapes.statusChip,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(AppShapes.statusChip)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = fg
            )
        }
    }
}

@Composable
fun TimeSelectionCard(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = WarmSurface,
        shape = AppShapes.secondaryCard,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = modifier
            .clip(AppShapes.secondaryCard)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = SecondaryInk)
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleLarge,
                color = PrimaryInk
            )
        }
    }
}

@Composable
fun AudioPreviewCard(
    hasAudio: Boolean,
    isAudioOutdated: Boolean,
    durationSeconds: Int,
    isPlaying: Boolean,
    isGenerating: Boolean,
    onPlayPauseClick: () -> Unit,
    onGenerateClick: () -> Unit
) {
    Surface(
        color = SoftOlive,
        shape = AppShapes.secondaryCard,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = if (hasAudio && !isAudioOutdated) ForestGreen else SubtleBorder,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = hasAudio && !isAudioOutdated, onClick = onPlayPauseClick)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                            tint = if (hasAudio && !isAudioOutdated) PureWhite else MutedInk
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            !hasAudio -> "No voice preview yet"
                            isAudioOutdated -> "Message changed · Regenerate audio"
                            else -> "Your voice message"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = PrimaryInk
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { if (isPlaying) 0.65f else if (hasAudio && !isAudioOutdated) 1f else 0f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(AppShapes.statusChip),
                        color = ForestGreen,
                        trackColor = SubtleBorder
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (hasAudio && !isAudioOutdated) "${durationSeconds.coerceAtLeast(1)} seconds" else "Tap Generate Voice to preview",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryInk
                    )
                }
            }

            if (!hasAudio || isAudioOutdated) {
                SecondaryButton(
                    text = if (isGenerating) "Generating voice..." else "Generate Voice",
                    onClick = onGenerateClick,
                    enabled = !isGenerating,
                    icon = Icons.Outlined.RecordVoiceOver,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    isPhoneIllustration: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AppSpacing.xl, horizontal = AppSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(SoftSage),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(34.dp)) {
                if (isPhoneIllustration) {
                    drawRoundRect(
                        color = ForestGreen,
                        topLeft = Offset(size.width * 0.25f, size.height * 0.1f),
                        size = Size(size.width * 0.5f, size.height * 0.8f),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 3.5f)
                    )
                    drawLine(
                        color = ForestGreen,
                        start = Offset(size.width * 0.42f, size.height * 0.78f),
                        end = Offset(size.width * 0.58f, size.height * 0.78f),
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round
                    )
                } else {
                    drawRoundRect(
                        color = ForestGreen,
                        topLeft = Offset(size.width * 0.12f, size.height * 0.2f),
                        size = Size(size.width * 0.76f, size.height * 0.68f),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 3.5f)
                    )
                    drawLine(
                        color = ForestGreen,
                        start = Offset(size.width * 0.12f, size.height * 0.4f),
                        end = Offset(size.width * 0.88f, size.height * 0.4f),
                        strokeWidth = 3.5f
                    )
                }
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = PrimaryInk,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryInk,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            PrimaryButton(
                text = actionLabel,
                onClick = onActionClick
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmationBottomSheet(
    title: String,
    message: String,
    confirmText: String,
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = AppShapes.bottomSheet,
        containerColor = WarmSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = PrimaryInk)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = SecondaryInk)
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            PrimaryButton(
                text = confirmText,
                onClick = onConfirm,
                containerColor = if (isDestructive) MutedTerracotta else ForestGreen,
                modifier = Modifier.fillMaxWidth()
            )
            SecondaryButton(
                text = "Cancel",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(AppSpacing.lg))
        }
    }
}
