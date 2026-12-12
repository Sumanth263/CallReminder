package com.callreminder.app.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.data.model.ReplyType
import com.callreminder.app.telephony.VoicePlayerHelper
import com.callreminder.app.telephony.VoiceStorageManager
import com.callreminder.app.ui.components.*
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

private data class ActivityPreset(
    val key: String,
    val title: String,
    val phrase: String
)

private val ACTIVITY_PRESETS = listOf(
    ActivityPreset("Exam", "Writing an exam", "writing an exam"),
    ActivityPreset("Meeting", "In a meeting", "in a meeting"),
    ActivityPreset("Studying", "Studying", "studying"),
    ActivityPreset("Sleeping", "Sleeping", "sleeping"),
    ActivityPreset("Driving", "Driving", "driving"),
    ActivityPreset("Busy", "Busy", "busy"),
    ActivityPreset("Custom", "", "")
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditSheet(
    initialSchedule: ReminderSchedule?,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onSavedNeedsSetup: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsState()
    val isSyncing by viewModel.isSyncingBackend.collectAsState()

    val today = remember { LocalDate.now() }
    val tomorrow = remember { today.plusDays(1) }

    var selectedPreset by remember {
        mutableStateOf(
            initialSchedule?.activityCategory?.ifBlank { "Exam" } ?: "Exam"
        )
    }
    var customActivityName by remember {
        mutableStateOf(
            initialSchedule?.title ?: "Writing an exam"
        )
    }
    var selectedDateOption by remember {
        mutableStateOf(
            when (initialSchedule?.startDate) {
                "", null, today.toString() -> "Today"
                tomorrow.toString() -> "Tomorrow"
                else -> "Choose date"
            }
        )
    }
    var startDate by remember {
        mutableStateOf(initialSchedule?.startDate?.ifBlank { today.toString() } ?: today.toString())
    }
    var startHour by remember { mutableIntStateOf(initialSchedule?.startHour ?: 14) }
    var startMinute by remember { mutableIntStateOf(initialSchedule?.startMinute ?: 0) }
    var endHour by remember { mutableIntStateOf(initialSchedule?.endHour ?: 17) }
    var endMinute by remember { mutableIntStateOf(initialSchedule?.endMinute ?: 0) }

    fun formatTime(h: Int, m: Int): String =
        LocalTime.of(h, m).format(DateTimeFormatter.ofPattern("hh:mm a"))

    fun buildAutoMessage(activity: String, endH: Int, endM: Int): String {
        val phrase = ACTIVITY_PRESETS.firstOrNull { it.key == selectedPreset && it.phrase.isNotEmpty() }?.phrase
            ?: activity.trim().ifBlank { "unavailable" }.lowercase()
        val endStr = LocalTime.of(endH, endM).format(DateTimeFormatter.ofPattern("h:mm a"))
        return "Hello, I am currently $phrase. Please call me back after $endStr. Thank you."
    }

    var messageText by remember {
        mutableStateOf(
            initialSchedule?.smsMessage?.ifBlank {
                buildAutoMessage(customActivityName, endHour, endMinute)
            } ?: buildAutoMessage(customActivityName, endHour, endMinute)
        )
    }
    var userEditedMessage by remember { mutableStateOf(initialSchedule != null) }

    var voiceFilePath by remember { mutableStateOf(initialSchedule?.voiceFilePath) }
    var voiceFileName by remember { mutableStateOf(initialSchedule?.voiceFileName) }
    var voiceDurationSeconds by remember { mutableIntStateOf(initialSchedule?.voiceDurationSeconds ?: 0) }
    var generatedMessageText by remember {
        mutableStateOf(initialSchedule?.generatedMessageText ?: if (initialSchedule?.voiceFilePath != null) initialSchedule.smsMessage else null)
    }

    var activeDays by remember { mutableStateOf(initialSchedule?.activeDays ?: listOf(1, 2, 3, 4, 5, 6, 7)) }
    var repeatOption by remember { mutableStateOf("Does not repeat") }
    var repeatExpanded by remember { mutableStateOf(false) }

    var isGeneratingTts by remember { mutableStateOf(false) }
    var isPlayingPreview by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val playerHelper = remember { VoicePlayerHelper() }

    DisposableEffect(Unit) {
        onDispose { playerHelper.stop() }
    }

    val isAudioOutdated = voiceFilePath != null && generatedMessageText != messageText.trim()

    val durationText = remember(startHour, startMinute, endHour, endMinute) {
        val start = LocalTime.of(startHour, startMinute)
        val end = LocalTime.of(endHour, endMinute)
        var mins = Duration.between(start, end).toMinutes()
        if (mins <= 0) mins += 1440
        val h = mins / 60
        val m = mins % 60
        val overnightSuffix = if (end.isBefore(start)) " (next day)" else ""
        when {
            h > 0 && m > 0 -> "Unavailable for ${h}h ${m}m$overnightSuffix."
            h > 0 -> "Unavailable for $h hours$overnightSuffix."
            else -> "Unavailable for $m minutes$overnightSuffix."
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            VoiceStorageManager.importAudioFile(context, uri)?.let { file ->
                voiceFilePath = file.absolutePath
                voiceFileName = file.name
                voiceDurationSeconds = viewModel.getVoiceDuration(file.absolutePath)
                generatedMessageText = messageText.trim()
                errorMessage = null
            } ?: run {
                errorMessage = "Unable to import selected audio file."
            }
        }
    }

    fun openTimePicker(hour: Int, minute: Int, onPicked: (Int, Int) -> Unit) {
        TimePickerDialog(context, { _, h, m -> onPicked(h, m) }, hour, minute, false).show()
    }

    fun openDatePicker() {
        val parsed = runCatching { LocalDate.parse(startDate) }.getOrDefault(today)
        DatePickerDialog(
            context,
            { _, y, m, d ->
                startDate = LocalDate.of(y, m + 1, d).toString()
                selectedDateOption = "Choose date"
            },
            parsed.year,
            parsed.monthValue - 1,
            parsed.dayOfMonth
        ).show()
    }

    Scaffold(
        containerColor = WarmIvory,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialSchedule == null) "Schedule your time" else "Edit schedule",
                    style = MaterialTheme.typography.headlineLarge,
                    color = PrimaryInk
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close", tint = PrimaryInk)
                }
            }
        },
        bottomBar = {
            Surface(
                color = WarmIvory,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.md)
                ) {
                    PrimaryButton(
                        text = if (isSyncing) "Saving..." else "Save schedule",
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val title = customActivityName.trim()
                            if (title.isEmpty()) {
                                errorMessage = "Please enter what you're doing."
                                return@PrimaryButton
                            }
                            if (messageText.isBlank()) {
                                errorMessage = "Please enter what callers should hear."
                                return@PrimaryButton
                            }
                            if (isAudioOutdated) {
                                errorMessage = "Your message changed. Tap Generate Voice before saving."
                                return@PrimaryButton
                            }

                            val endDate = if (LocalTime.of(endHour, endMinute).isBefore(LocalTime.of(startHour, startMinute))) {
                                LocalDate.parse(startDate).plusDays(1).toString()
                            } else {
                                startDate
                            }

                            val schedule = ReminderSchedule(
                                id = initialSchedule?.id ?: UUID.randomUUID().toString(),
                                title = title,
                                smsMessage = messageText.trim().take(240),
                                startHour = startHour,
                                startMinute = startMinute,
                                endHour = endHour,
                                endMinute = endMinute,
                                startDate = startDate,
                                endDate = endDate,
                                activeDays = activeDays,
                                isEnabled = true,
                                simCarrier = settings.selectedCarrier,
                                vobizNumber = settings.vobizNumber,
                                replyType = ReplyType.VOBIZ_VOICE,
                                voiceFilePath = voiceFilePath,
                                voiceFileName = voiceFileName,
                                voiceDurationSeconds = voiceDurationSeconds,
                                remoteAudioFilename = initialSchedule?.remoteAudioFilename,
                                activityCategory = selectedPreset,
                                generatedMessageText = generatedMessageText
                            )

                            viewModel.saveAndSyncSchedule(schedule, activateImmediately = true) {
                                if (!settings.isForwardingConfirmed) {
                                    onSavedNeedsSetup()
                                } else {
                                    onDismiss()
                                }
                            }
                        }
                    )
                }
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
            Text(
                text = "Choose when you're unavailable and what callers should hear.",
                style = MaterialTheme.typography.bodyLarge,
                color = SecondaryInk
            )

            // Activity Selection
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                Text("What are you doing?", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    ACTIVITY_PRESETS.forEach { preset ->
                        ActivityPresetChip(
                            label = preset.key,
                            icon = activityIconFor(preset.key),
                            selected = selectedPreset == preset.key,
                            onClick = {
                                selectedPreset = preset.key
                                if (preset.title.isNotEmpty()) {
                                    customActivityName = preset.title
                                }
                                if (!userEditedMessage) {
                                    messageText = buildAutoMessage(customActivityName, endHour, endMinute)
                                }
                            }
                        )
                    }
                }
                if (selectedPreset == "Custom" || customActivityName.isNotBlank()) {
                    AppTextField(
                        value = customActivityName,
                        onValueChange = {
                            customActivityName = it
                            if (!userEditedMessage) {
                                messageText = buildAutoMessage(it, endHour, endMinute)
                            }
                        },
                        label = "Activity",
                        placeholder = "e.g. Writing an exam"
                    )
                }
            }

            // Date Selection
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                Text("Date", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    listOf("Today", "Tomorrow", "Choose date").forEach { option ->
                        val selected = selectedDateOption == option
                        Surface(
                            color = if (selected) SoftSage else WarmSurface,
                            shape = AppShapes.statusChip,
                            border = BorderStroke(1.dp, if (selected) ForestGreen else SubtleBorder),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(AppShapes.statusChip)
                                .clickable {
                                    when (option) {
                                        "Today" -> {
                                            selectedDateOption = "Today"
                                            startDate = today.toString()
                                        }
                                        "Tomorrow" -> {
                                            selectedDateOption = "Tomorrow"
                                            startDate = tomorrow.toString()
                                        }
                                        else -> openDatePicker()
                                    }
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = if (option == "Choose date" && selected) startDate else option,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) ForestGreen else PrimaryInk
                                )
                            }
                        }
                    }
                }
            }

            // Time Selection
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                Text("When will you be unavailable?", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    TimeSelectionCard(
                        label = "From",
                        timeText = formatTime(startHour, startMinute),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            openTimePicker(startHour, startMinute) { h, m ->
                                startHour = h
                                startMinute = m
                            }
                        }
                    )
                    TimeSelectionCard(
                        label = "Until",
                        timeText = formatTime(endHour, endMinute),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            openTimePicker(endHour, endMinute) { h, m ->
                                endHour = h
                                endMinute = m
                                if (!userEditedMessage) {
                                    messageText = buildAutoMessage(customActivityName, h, m)
                                }
                            }
                        }
                    )
                }
                Text(
                    text = durationText,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestGreen
                )
            }

            // Voice Message & Preview
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("What should callers hear?", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                    Text(
                        text = "${messageText.length}/240",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk
                    )
                }

                AppTextField(
                    value = messageText,
                    onValueChange = {
                        if (it.length <= 240) {
                            messageText = it
                            userEditedMessage = true
                            errorMessage = null
                        }
                    },
                    label = "Voice message",
                    placeholder = "Hello, I am currently busy...",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5
                )

                AudioPreviewCard(
                    hasAudio = voiceFilePath != null,
                    isAudioOutdated = isAudioOutdated,
                    durationSeconds = voiceDurationSeconds,
                    isPlaying = isPlayingPreview,
                    isGenerating = isGeneratingTts,
                    onPlayPauseClick = {
                        val path = voiceFilePath ?: return@AudioPreviewCard
                        if (isPlayingPreview) {
                            playerHelper.stop()
                            isPlayingPreview = false
                        } else {
                            isPlayingPreview = playerHelper.play(path) { isPlayingPreview = false }
                        }
                    },
                    onGenerateClick = {
                        isGeneratingTts = true
                        errorMessage = null
                        scope.launch {
                            viewModel.generateTtsVoiceFile(messageText, initialSchedule?.id)
                                .onSuccess { file ->
                                    voiceFilePath = file.absolutePath
                                    voiceFileName = file.name
                                    voiceDurationSeconds = viewModel.getVoiceDuration(file.absolutePath)
                                    generatedMessageText = messageText.trim()
                                }
                                .onFailure {
                                    errorMessage = "Unable to generate voice audio on this device."
                                }
                            isGeneratingTts = false
                        }
                    }
                )

                TextButton(onClick = { audioPickerLauncher.launch("audio/*") }) {
                    Icon(Icons.Outlined.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = ForestGreen)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Or choose a prerecorded audio file", color = ForestGreen)
                }
            }

            // Collapsed Repeat Options
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Surface(
                    color = WarmSurface,
                    shape = AppShapes.secondaryCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.secondaryCard)
                        .clickable { repeatExpanded = !repeatExpanded }
                ) {
                    Row(
                        modifier = Modifier.padding(AppSpacing.lg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Repeat", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                            Text(repeatOption, style = MaterialTheme.typography.bodySmall, color = SecondaryInk)
                        }
                        Icon(
                            imageVector = if (repeatExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "Toggle repeat options",
                            tint = SecondaryInk
                        )
                    }
                }

                AnimatedVisibility(visible = repeatExpanded) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        modifier = Modifier.padding(top = AppSpacing.xs)
                    ) {
                        listOf(
                            "Does not repeat" to listOf(1, 2, 3, 4, 5, 6, 7),
                            "Every day" to listOf(1, 2, 3, 4, 5, 6, 7),
                            "Weekdays" to listOf(1, 2, 3, 4, 5),
                            "Weekends" to listOf(6, 7)
                        ).forEach { (label, days) ->
                            val selected = repeatOption == label
                            Surface(
                                color = if (selected) SoftSage else WarmSurface,
                                shape = AppShapes.statusChip,
                                border = BorderStroke(1.dp, if (selected) ForestGreen else SubtleBorder),
                                modifier = Modifier
                                    .clip(AppShapes.statusChip)
                                    .clickable {
                                        repeatOption = label
                                        activeDays = days
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) ForestGreen else PrimaryInk,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedTerracotta
                )
            }

            Spacer(modifier = Modifier.height(AppSpacing.xl))
        }
    }
}
