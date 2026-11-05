package com.callreminder.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.data.model.SimInfo
import com.callreminder.app.ui.theme.WarningAmber
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditSheet(
    initialSchedule: ReminderSchedule?,
    availableSims: List<SimInfo>,
    onDismiss: () -> Unit,
    onSave: (ReminderSchedule) -> Unit
) {
    var title by remember { mutableStateOf(initialSchedule?.title ?: "") }
    var smsMessage by remember { mutableStateOf(initialSchedule?.smsMessage ?: "Hi! I'm currently unavailable to take your call and will get back to you shortly.") }

    var startHour by remember { mutableIntStateOf(initialSchedule?.startHour ?: 9) }
    var startMinute by remember { mutableIntStateOf(initialSchedule?.startMinute ?: 0) }
    var endHour by remember { mutableIntStateOf(initialSchedule?.endHour ?: 17) }
    var endMinute by remember { mutableIntStateOf(initialSchedule?.endMinute ?: 0) }

    var activeDays by remember { mutableStateOf(initialSchedule?.activeDays ?: listOf(1, 2, 3, 4, 5)) }
    var isEnabled by remember { mutableStateOf(initialSchedule?.isEnabled ?: true) }
    var selectedSimSlot by remember { mutableIntStateOf(initialSchedule?.simSlotIndex ?: -1) }

    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val isOvernight = (endHour < startHour) || (endHour == startHour && endMinute < startMinute)

    val templates = listOf(
        "In a meeting right now. Will call you back shortly.",
        "Currently driving. I will return your call once parked.",
        "Outside office hours. I'll get back to you next business day.",
        "Resting / DND. If urgent, please reply with URGENT."
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Sheet Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (initialSchedule == null) "New Auto-Reply Rule" else "Edit Schedule",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // Schedule Title
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                errorMessage = null
            },
            label = { Text("Schedule Name") },
            placeholder = { Text("e.g. Office Hours, Gym Session, Driving") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        // Time Range Selectors
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Active Time Window",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TimePickerButton(
                    label = "Start Time",
                    hour = startHour,
                    minute = startMinute,
                    modifier = Modifier.weight(1f),
                    onClick = { showStartTimePicker = true }
                )

                TimePickerButton(
                    label = "End Time",
                    hour = endHour,
                    minute = endMinute,
                    modifier = Modifier.weight(1f),
                    onClick = { showEndTimePicker = true }
                )
            }

            if (isOvernight) {
                Surface(
                    color = WarningAmber.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.NightsStay,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Overnight schedule: spans past midnight into the next morning.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Weekday Selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recurring Days",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row {
                    TextButton(onClick = { activeDays = listOf(1, 2, 3, 4, 5) }) {
                        Text("Weekdays", fontSize = 12.sp)
                    }
                    TextButton(onClick = { activeDays = listOf(1, 2, 3, 4, 5, 6, 7) }) {
                        Text("Everyday", fontSize = 12.sp)
                    }
                }
            }

            val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                dayNames.forEachIndexed { index, name ->
                    val dayNum = index + 1
                    val isSelected = activeDays.contains(dayNum)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            activeDays = if (isSelected) {
                                activeDays - dayNum
                            } else {
                                (activeDays + dayNum).sorted()
                            }
                        },
                        label = { Text(name, fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }
        }

        // SMS Message Editor
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Automated SMS Reply",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = smsMessage,
                onValueChange = { smsMessage = it },
                label = { Text("Custom SMS Content") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // Length & Segments indicator
            val charCount = smsMessage.length
            val segments = if (charCount <= 160) 1 else (charCount + 152) / 153
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$charCount chars ($segments SMS ${if (segments > 1) "parts" else "part"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Sends instantly on incoming call",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Quick Templates
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Quick Presets:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(templates) { template ->
                    AssistChip(
                        onClick = { smsMessage = template },
                        label = { Text(template, maxLines = 1) }
                    )
                }
            }
        }

        // Dual SIM Selector (if multiple SIMs found)
        if (availableSims.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "SIM Card to Send From",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedSimSlot == -1,
                        onClick = { selectedSimSlot = -1 },
                        label = { Text("Default SIM") }
                    )
                    availableSims.forEach { sim ->
                        FilterChip(
                            selected = selectedSimSlot == sim.slotIndex,
                            onClick = { selectedSimSlot = sim.slotIndex },
                            label = { Text(sim.displayName) }
                        )
                    }
                }
            }
        }

        // Enable Switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Enable this schedule immediately",
                style = MaterialTheme.typography.bodyLarge
            )
            Switch(
                checked = isEnabled,
                onCheckedChange = { isEnabled = it }
            )
        }

        // Error message if any
        if (errorMessage != null) {
            Text(
                text = errorMessage ?: "",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMessage = "Please enter a schedule name."
                        return@Button
                    }
                    if (smsMessage.isBlank()) {
                        errorMessage = "Please enter an SMS reply message."
                        return@Button
                    }
                    if (activeDays.isEmpty()) {
                        errorMessage = "Please select at least one active day."
                        return@Button
                    }

                    val schedule = ReminderSchedule(
                        id = initialSchedule?.id ?: java.util.UUID.randomUUID().toString(),
                        title = title.trim(),
                        smsMessage = smsMessage.trim(),
                        startHour = startHour,
                        startMinute = startMinute,
                        endHour = endHour,
                        endMinute = endMinute,
                        activeDays = activeDays,
                        isEnabled = isEnabled,
                        simSlotIndex = selectedSimSlot
                    )
                    onSave(schedule)
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Schedule")
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    // Start Time Picker Dialog
    if (showStartTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = startHour,
            initialMinute = startMinute,
            is24Hour = false
        )
        TimePickerDialog(
            title = "Select Start Time",
            onDismiss = { showStartTimePicker = false },
            onConfirm = {
                startHour = timePickerState.hour
                startMinute = timePickerState.minute
                showStartTimePicker = false
            }
        ) {
            TimePicker(state = timePickerState)
        }
    }

    // End Time Picker Dialog
    if (showEndTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = endHour,
            initialMinute = endMinute,
            is24Hour = false
        )
        TimePickerDialog(
            title = "Select End Time",
            onDismiss = { showEndTimePicker = false },
            onConfirm = {
                endHour = timePickerState.hour
                endMinute = timePickerState.minute
                showEndTimePicker = false
            }
        ) {
            TimePicker(state = timePickerState)
        }
    }
}

@Composable
fun TimePickerButton(
    label: String,
    hour: Int,
    minute: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val time = LocalTime.of(hour, minute)
    val formatter = DateTimeFormatter.ofPattern("hh:mm a")

    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = time.format(formatter),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun TimePickerDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                content()
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
