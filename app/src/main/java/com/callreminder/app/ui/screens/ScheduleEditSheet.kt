package com.callreminder.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.data.model.ReplyType
import com.callreminder.app.data.model.SimInfo
import com.callreminder.app.telephony.VoicePlayerHelper
import com.callreminder.app.telephony.VoiceRecorderHelper
import com.callreminder.app.telephony.VoiceStorageManager
import com.callreminder.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File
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
    val context = LocalContext.current

    var title by remember { mutableStateOf(initialSchedule?.title ?: "") }
    var smsMessage by remember {
        mutableStateOf(
            initialSchedule?.smsMessage
                ?: "Hi! I am currently unable to take your call and will get back to you shortly."
        )
    }

    var replyType by remember { mutableStateOf(initialSchedule?.replyType ?: ReplyType.TEXT_SMS) }
    var voiceFilePath by remember { mutableStateOf(initialSchedule?.voiceFilePath) }
    var voiceFileName by remember { mutableStateOf(initialSchedule?.voiceFileName) }
    var voiceDurationSeconds by remember { mutableIntStateOf(initialSchedule?.voiceDurationSeconds ?: 0) }
    var audioShareLink by remember { mutableStateOf(initialSchedule?.audioShareLink ?: "") }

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

    // Audio Recorder & Player State
    val recorderHelper = remember { VoiceRecorderHelper(context) }
    val playerHelper = remember { VoicePlayerHelper() }

    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsedSec by remember { mutableIntStateOf(0) }
    var isPlayingPreview by remember { mutableStateOf(false) }

    // Timer effect for recording
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingElapsedSec = 0
            while (isActive && isRecording) {
                delay(1000)
                recordingElapsedSec++
            }
        }
    }

    // Cleanup audio resources on dismiss
    DisposableEffect(Unit) {
        onDispose {
            if (recorderHelper.isRecording) {
                recorderHelper.cancelRecording()
            }
            playerHelper.stop()
        }
    }

    // Permission launcher for RECORD_AUDIO
    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = VoiceStorageManager.createNewRecordingFile(context, initialSchedule?.id)
            if (recorderHelper.startRecording(file)) {
                isRecording = true
            } else {
                errorMessage = "Failed to access microphone for recording."
            }
        } else {
            errorMessage = "Microphone permission is required to record voice messages."
        }
    }

    // Audio file picker launcher (MP3, M4A, AAC, WAV)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val importedFile = VoiceStorageManager.importAudioFile(context, uri)
            if (importedFile != null) {
                voiceFilePath = importedFile.absolutePath
                voiceFileName = importedFile.name
                voiceDurationSeconds = VoiceStorageManager.getAudioDurationSeconds(context, importedFile.absolutePath)
                errorMessage = null
            } else {
                errorMessage = "Failed to import selected audio file."
            }
        }
    }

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
            .background(DarkCardSurface)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Sheet Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (initialSchedule == null) "New Auto-Reply Rule" else "Edit Schedule",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryWhite
                )
                Text(
                    text = "Configure time window and reply format",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryMuted
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = TextSecondaryMuted
                )
            }
        }

        // Schedule Title
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                errorMessage = null
            },
            label = { Text("Schedule Name", color = TextSecondaryMuted) },
            placeholder = { Text("e.g. Office Hours, Gym Session, Driving", color = TextTertiaryDark) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentPurple,
                unfocusedBorderColor = SubtleCardBorder,
                focusedTextColor = TextPrimaryWhite,
                unfocusedTextColor = TextPrimaryWhite,
                focusedContainerColor = DarkCardElevated,
                unfocusedContainerColor = DarkCardElevated,
                cursorColor = AccentPurple
            )
        )

        // Reply Mode Selector (Text SMS vs Voice Message)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Auto-Reply Format",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryWhite
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { replyType = ReplyType.TEXT_SMS },
                    color = if (replyType == ReplyType.TEXT_SMS) AccentPurple else DarkCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (replyType == ReplyType.TEXT_SMS) AccentPurple else SubtleCardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sms,
                            contentDescription = null,
                            tint = if (replyType == ReplyType.TEXT_SMS) Color.White else TextSecondaryMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Text SMS",
                            fontSize = 13.sp,
                            fontWeight = if (replyType == ReplyType.TEXT_SMS) FontWeight.Bold else FontWeight.Medium,
                            color = if (replyType == ReplyType.TEXT_SMS) Color.White else TextSecondaryMuted
                        )
                    }
                }

                Surface(
                    onClick = {
                        if (replyType == ReplyType.TEXT_SMS) {
                            replyType = ReplyType.VOICE_MMS
                        }
                    },
                    color = if (replyType != ReplyType.TEXT_SMS) AccentPurple else DarkCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (replyType != ReplyType.TEXT_SMS) AccentPurple else SubtleCardBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = if (replyType != ReplyType.TEXT_SMS) Color.White else TextSecondaryMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Voice Message",
                            fontSize = 13.sp,
                            fontWeight = if (replyType != ReplyType.TEXT_SMS) FontWeight.Bold else FontWeight.Medium,
                            color = if (replyType != ReplyType.TEXT_SMS) Color.White else TextSecondaryMuted
                        )
                    }
                }
            }
        }

        // Voice Message Configuration Section (when Voice Message is selected)
        if (replyType != ReplyType.TEXT_SMS) {
            Surface(
                color = DarkCardElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SubtleCardBorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Voice Message Delivery Channel",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimaryWhite
                    )

                    // Delivery method chips: MMS vs Audio Link
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = replyType == ReplyType.VOICE_MMS,
                            onClick = { replyType = ReplyType.VOICE_MMS },
                            label = { Text("MMS Audio Attachment") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentPurple,
                                selectedLabelColor = Color.White,
                                containerColor = DarkCardSurface,
                                labelColor = TextSecondaryMuted
                            )
                        )
                        FilterChip(
                            selected = replyType == ReplyType.VOICE_AUDIO_LINK,
                            onClick = { replyType = ReplyType.VOICE_AUDIO_LINK },
                            label = { Text("Private Audio Link") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentPurple,
                                selectedLabelColor = Color.White,
                                containerColor = DarkCardSurface,
                                labelColor = TextSecondaryMuted
                            )
                        )
                    }

                    if (replyType == ReplyType.VOICE_MMS) {
                        Text(
                            text = "• Sends the recorded audio directly as an MMS attachment to the caller's phone.\n• Requires carrier MMS & mobile data enabled on your SIM.",
                            fontSize = 12.sp,
                            color = TextSecondaryMuted,
                            lineHeight = 16.sp
                        )
                    } else {
                        Text(
                            text = "• Sends an SMS containing a private link where the caller can stream or download your voice message.\n• Works reliably across all carriers without requiring MMS.",
                            fontSize = 12.sp,
                            color = TextSecondaryMuted,
                            lineHeight = 16.sp
                        )

                        OutlinedTextField(
                            value = audioShareLink,
                            onValueChange = { audioShareLink = it },
                            label = { Text("Private Audio Listening Link", color = TextSecondaryMuted) },
                            placeholder = { Text("e.g. https://mycloud.example.com/audio/msg.m4a", color = TextTertiaryDark) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AccentPurple,
                                unfocusedBorderColor = SubtleCardBorder,
                                focusedTextColor = TextPrimaryWhite,
                                unfocusedTextColor = TextPrimaryWhite,
                                focusedContainerColor = DarkCardSurface,
                                unfocusedContainerColor = DarkCardSurface
                            )
                        )
                    }

                    HorizontalDivider(color = SubtleCardBorder, thickness = 1.dp)

                    // Audio Recording / File Display Card
                    if (isRecording) {
                        // Live Recording UI
                        Surface(
                            color = ErrorRedContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(ErrorRed)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Recording... " + String.format("%02d:%02d", recordingElapsedSec / 60, recordingElapsedSec % 60),
                                        fontWeight = FontWeight.Bold,
                                        color = ErrorRed,
                                        fontSize = 14.sp
                                    )
                                }

                                Button(
                                    onClick = {
                                        val dur = recorderHelper.stopRecording()
                                        isRecording = false
                                        val recFile = File(context.filesDir, "voice_recordings").listFiles()
                                            ?.maxByOrNull { it.lastModified() }
                                        if (recFile != null && recFile.exists() && recFile.length() > 0L) {
                                            voiceFilePath = recFile.absolutePath
                                            voiceFileName = recFile.name
                                            voiceDurationSeconds = if (dur > 0) dur else VoiceStorageManager.getAudioDurationSeconds(context, recFile.absolutePath)
                                            errorMessage = null
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Done", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else if (voiceFilePath != null && File(voiceFilePath!!).exists()) {
                        // Audio file attached: Preview & Playback UI
                        val audioFile = File(voiceFilePath!!)
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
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
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(AccentPurpleContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Audiotrack,
                                                contentDescription = null,
                                                tint = AccentLavender,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = voiceFileName ?: audioFile.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = TextPrimaryWhite
                                            )
                                            Text(
                                                text = "${voiceDurationSeconds}s • ${(audioFile.length() / 1024)} KB",
                                                fontSize = 12.sp,
                                                color = TextSecondaryMuted
                                            )
                                        }
                                    }

                                    // Play / Stop Preview button
                                    IconButton(
                                        onClick = {
                                            if (isPlayingPreview) {
                                                playerHelper.stop()
                                                isPlayingPreview = false
                                            } else {
                                                isPlayingPreview = true
                                                playerHelper.play(voiceFilePath!!) {
                                                    isPlayingPreview = false
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingPreview) Icons.Default.PauseCircle else Icons.Default.PlayCircle,
                                            contentDescription = "Preview Audio",
                                            tint = AccentLavender,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Replace or Delete buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            playerHelper.stop()
                                            isPlayingPreview = false
                                            val hasRecordPerm = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasRecordPerm) {
                                                val file = VoiceStorageManager.createNewRecordingFile(context, initialSchedule?.id)
                                                if (recorderHelper.startRecording(file)) {
                                                    isRecording = true
                                                }
                                            } else {
                                                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(14.dp), tint = AccentLavender)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Re-record", fontSize = 12.sp, color = AccentLavender)
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    TextButton(
                                        onClick = {
                                            playerHelper.stop()
                                            isPlayingPreview = false
                                            VoiceStorageManager.deleteFile(voiceFilePath)
                                            voiceFilePath = null
                                            voiceFileName = null
                                            voiceDurationSeconds = 0
                                        }
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(14.dp), tint = ErrorRed)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Remove", fontSize = 12.sp, color = ErrorRed)
                                    }
                                }
                            }
                        }
                    } else {
                        // Action buttons: Record with Mic OR Upload Existing File
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val hasRecordPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasRecordPerm) {
                                        val file = VoiceStorageManager.createNewRecordingFile(context, initialSchedule?.id)
                                        if (recorderHelper.startRecording(file)) {
                                            isRecording = true
                                        } else {
                                            errorMessage = "Failed to start audio recording."
                                        }
                                    } else {
                                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentPurple, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Record Voice", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }

                            OutlinedButton(
                                onClick = { audioPickerLauncher.launch("audio/*") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, SubtleCardBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimaryWhite)
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = AccentLavender)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload File", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        // Time Range Selectors
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Active Time Window",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryWhite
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
                    color = WarningAmberContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.3f)),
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
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Overnight schedule: Spans past midnight into the next morning.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningAmber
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
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryWhite
                )
                Row {
                    TextButton(
                        onClick = { activeDays = listOf(1, 2, 3, 4, 5) },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("Weekdays", fontSize = 12.sp, color = AccentLavender)
                    }
                    TextButton(
                        onClick = { activeDays = listOf(1, 2, 3, 4, 5, 6, 7) },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("Everyday", fontSize = 12.sp, color = AccentLavender)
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
                    Surface(
                        onClick = {
                            activeDays = if (isSelected) {
                                activeDays - dayNum
                            } else {
                                (activeDays + dayNum).sorted()
                            }
                        },
                        color = if (isSelected) AccentPurple else DarkCardElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isSelected) AccentPurple else SubtleCardBorder)
                    ) {
                        Text(
                            text = name,
                            color = if (isSelected) Color.White else TextSecondaryMuted,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Text / Caption Editor
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (replyType == ReplyType.TEXT_SMS) "Automated SMS Reply" else "Message Caption / Text Note",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryWhite
            )

            OutlinedTextField(
                value = smsMessage,
                onValueChange = { smsMessage = it },
                label = { Text(if (replyType == ReplyType.TEXT_SMS) "Custom SMS Content" else "Accompanying Note (optional)", color = TextSecondaryMuted) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentPurple,
                    unfocusedBorderColor = SubtleCardBorder,
                    focusedTextColor = TextPrimaryWhite,
                    unfocusedTextColor = TextPrimaryWhite,
                    focusedContainerColor = DarkCardElevated,
                    unfocusedContainerColor = DarkCardElevated,
                    cursorColor = AccentPurple
                )
            )

            // Length indicator
            val charCount = smsMessage.length
            val segments = if (charCount <= 160) 1 else (charCount + 152) / 153
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$charCount chars ($segments SMS ${if (segments > 1) "parts" else "part"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryMuted
                )
                Text(
                    text = "Sent only if call is unanswered",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccentLavender
                )
            }

            if (replyType == ReplyType.TEXT_SMS) {
                // Quick Templates
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Quick Presets:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondaryMuted
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(templates) { template ->
                        Surface(
                            onClick = { smsMessage = template },
                            color = DarkCardElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SubtleCardBorder)
                        ) {
                            Text(
                                text = template,
                                fontSize = 12.sp,
                                color = TextPrimaryWhite,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Dual SIM Selector (if multiple SIMs found)
        if (availableSims.size > 1) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "SIM Card to Send From",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryWhite
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { selectedSimSlot = -1 },
                        color = if (selectedSimSlot == -1) AccentPurple else DarkCardElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selectedSimSlot == -1) AccentPurple else SubtleCardBorder)
                    ) {
                        Text(
                            text = "Default SIM",
                            fontSize = 12.sp,
                            color = if (selectedSimSlot == -1) Color.White else TextSecondaryMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    availableSims.forEach { sim ->
                        Surface(
                            onClick = { selectedSimSlot = sim.slotIndex },
                            color = if (selectedSimSlot == sim.slotIndex) AccentPurple else DarkCardElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selectedSimSlot == sim.slotIndex) AccentPurple else SubtleCardBorder)
                        ) {
                            Text(
                                text = sim.displayName,
                                fontSize = 12.sp,
                                color = if (selectedSimSlot == sim.slotIndex) Color.White else TextSecondaryMuted,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Enable Switch
        Surface(
            color = DarkCardElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SubtleCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Enable this schedule immediately",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimaryWhite
                )
                Switch(
                    checked = isEnabled,
                    onCheckedChange = { isEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AccentPurple,
                        uncheckedThumbColor = TextTertiaryDark,
                        uncheckedTrackColor = DarkCardSurface,
                        uncheckedBorderColor = SubtleCardBorder
                    )
                )
            }
        }

        // Error message if any
        if (errorMessage != null) {
            Text(
                text = errorMessage ?: "",
                color = ErrorRed,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Action Buttons: Cancel & Save
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SubtleCardBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimaryWhite)
            ) {
                Text("Cancel", fontWeight = FontWeight.Medium)
            }
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMessage = "Please enter a schedule name."
                        return@Button
                    }
                    if (replyType == ReplyType.TEXT_SMS && smsMessage.isBlank()) {
                        errorMessage = "Please enter an SMS reply message."
                        return@Button
                    }
                    if (replyType != ReplyType.TEXT_SMS && (voiceFilePath.isNullOrBlank() || !File(voiceFilePath!!).exists())) {
                        errorMessage = "Please record a voice message or upload an audio file."
                        return@Button
                    }
                    if (replyType == ReplyType.VOICE_AUDIO_LINK && audioShareLink.isBlank()) {
                        errorMessage = "Please provide an audio listening link."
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
                        simSlotIndex = selectedSimSlot,
                        replyType = replyType,
                        voiceFilePath = voiceFilePath,
                        voiceFileName = voiceFileName,
                        voiceDurationSeconds = voiceDurationSeconds,
                        audioShareLink = audioShareLink.trim().ifBlank { null }
                    )
                    onSave(schedule)
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentPurple,
                    contentColor = Color.White
                )
            ) {
                Text("Save Schedule", fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    // Material 3 TimePicker Dialogs
    if (showStartTimePicker) {
        val state = rememberTimePickerState(
            initialHour = startHour,
            initialMinute = startMinute,
            is24Hour = false
        )
        TimePickerDialog(
            onCancel = { showStartTimePicker = false },
            onConfirm = {
                startHour = state.hour
                startMinute = state.minute
                showStartTimePicker = false
            }
        ) {
            TimePicker(state = state)
        }
    }

    if (showEndTimePicker) {
        val state = rememberTimePickerState(
            initialHour = endHour,
            initialMinute = endMinute,
            is24Hour = false
        )
        TimePickerDialog(
            onCancel = { showEndTimePicker = false },
            onConfirm = {
                endHour = state.hour
                endMinute = state.minute
                showEndTimePicker = false
            }
        ) {
            TimePicker(state = state)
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
    val formatted = time.format(DateTimeFormatter.ofPattern("hh:mm a"))

    Surface(
        onClick = onClick,
        color = DarkCardElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubtleCardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondaryMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = null,
                    tint = AccentLavender,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = formatted,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryWhite
                )
            }
        }
    }
}

@Composable
fun TimePickerDialog(
    title: String = "Select Time",
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    toggle: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = DarkCardSurface,
        titleContentColor = TextPrimaryWhite,
        textContentColor = TextSecondaryMuted,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                content()
                toggle()
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = AccentPurple, contentColor = Color.White),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Confirm", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                colors = ButtonDefaults.textButtonColors(contentColor = TextSecondaryMuted)
            ) {
                Text("Cancel")
            }
        }
    )
}
