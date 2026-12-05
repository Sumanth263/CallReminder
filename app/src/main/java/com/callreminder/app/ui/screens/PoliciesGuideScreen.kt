package com.callreminder.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callreminder.app.ui.theme.*

@Composable
fun PoliciesGuideScreen() {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepNavyBlack)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Android Policies & Architecture",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryWhite
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Permissions, call detection safeguards, and background battery guidelines.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondaryMuted
                )
            }
        }

        // Section 1: Call Detection Safeguard
        item {
            PolicyCard(
                icon = Icons.Default.PhoneCallback,
                title = "Answered Call Protection Guarantee",
                accentColor = AccentLavender
            ) {
                Text(
                    text = "CallReminder implements a strict multi-stage call-state machine correlating real-time telephony transitions (RINGING -> OFFHOOK -> IDLE) with the Android CallLog.\n\n" +
                            "• Never Replying to Answered Calls: If a user answers an incoming call, the session is locked as ANSWERED. When the line terminates, automatic SMS is strictly prohibited.\n\n" +
                            "• Unanswered Calls Only: Automatic replies are dispatched solely for verified missed or rejected calls within an active schedule time window.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryMuted,
                    lineHeight = 20.sp
                )
            }
        }

        // Section 2: Voice Message Delivery (MMS & Audio Link)
        item {
            PolicyCard(
                icon = Icons.Default.GraphicEq,
                title = "Voice Message Reply Architecture",
                accentColor = InfoBlue
            ) {
                Text(
                    text = "Standard text SMS protocol cannot carry audio waveforms or media attachments. CallReminder supports two robust voice delivery mechanisms:\n\n" +
                            "1. Direct MMS Audio Attachment:\n" +
                            "• Encodes your voice recording (AAC/MP3/M4A/WAV) into a standard WAP-209 MMS M-Send.req PDU and dispatches it via SmsManager.sendMultimediaMessage().\n" +
                            "• Transmitted directly to the caller's mobile carrier over cellular data via the carrier's MMSC APN.\n" +
                            "• Carrier & Data Requirement: MMS transmission requires cellular mobile data to be active and your carrier must support application-initiated MMS. If cellular data is off or the APN is invalid, CallReminder records a clear failure status and never silently substitutes a text message.\n\n" +
                            "2. Private Audio Link Workflow:\n" +
                            "• If your mobile plan or carrier does not support automated MMS, you can configure an Audio Share Link (e.g. hosted on your private cloud, Dropbox, Google Drive, or WebDAV).\n" +
                            "• The caller instantly receives an SMS with your configured personalized link to listen to your voice note.\n\n" +
                            "3. 100% On-Device Privacy:\n" +
                            "• Voice notes recorded with your microphone or imported from storage remain strictly in private internal app storage. They are never transmitted to any third-party cloud servers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryMuted,
                    lineHeight = 20.sp
                )
            }
        }

        // Section 2: Google Play SMS & Call Log Policies
        item {
            PolicyCard(
                icon = Icons.Default.Security,
                title = "Google Play Store SMS Policy",
                accentColor = AccentPurple
            ) {
                Text(
                    text = "Google Play categorizes SEND_SMS and READ_CALL_LOG as \"High-Risk & Sensitive Permissions\".\n\n" +
                            "• Play Store Restriction: Apps published on Google Play can only request these permissions if they serve as the user's Default SMS Handler or Default Phone Dialer app.\n\n" +
                            "• Sideload & Private Distribution: When installing this APK directly via ADB or package installer, the Android operating system honors all user-granted runtime permissions without Play Store restrictions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryMuted,
                    lineHeight = 20.sp
                )
            }
        }

        // Section 3: Android OS Version Evolution
        item {
            PolicyCard(
                icon = Icons.Default.Android,
                title = "Android OS Version Evolution",
                accentColor = InfoBlue
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VersionNote(
                        version = "Android 9 (API 28)",
                        note = "TelephonyManager.EXTRA_INCOMING_NUMBER restricted. CallReminder explicitly requests READ_CALL_LOG alongside READ_PHONE_STATE to read caller numbers on API 28+."
                    )
                    VersionNote(
                        version = "Android 10 - 12 (API 29-31)",
                        note = "Strict background execution limits introduced. Modern TelephonyCallback API complements BroadcastReceivers."
                    )
                    VersionNote(
                        version = "Android 13 (API 33)",
                        note = "Introduced runtime POST_NOTIFICATIONS permission to display active monitoring status and reply notifications."
                    )
                    VersionNote(
                        version = "Android 14+ (API 34)",
                        note = "Requires typed foreground services. CallReminder declares foregroundServiceType=\"specialUse\" with manifest justification."
                    )
                }
            }
        }

        // Section 4: OEM Battery Optimization
        item {
            PolicyCard(
                icon = Icons.Default.BatteryChargingFull,
                title = "OEM Background Battery Limits",
                accentColor = WarningAmber
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Aggressive device manufacturers (Samsung OneUI, Xiaomi HyperOS, OnePlus OxygenOS, Vivo Funtouch) terminate background services unless exempted.\n\n" +
                                "To ensure uninterrupted 24/7 auto-reply, set CallReminder's battery usage to \"Unrestricted\" in system settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondaryMuted,
                        lineHeight = 20.sp
                    )

                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                context.startActivity(Intent(Settings.ACTION_SETTINGS))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentPurple,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open App Battery Settings", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Section 5: Dual SIM & Privacy Architecture
        item {
            PolicyCard(
                icon = Icons.Default.SimCard,
                title = "Dual SIM & 100% Local Privacy",
                accentColor = SuccessGreen
            ) {
                Text(
                    text = "• Multi-SIM Routing: CallReminder uses SubscriptionManager (API 22+) to route auto-replies through your selected SIM slot (SIM 1, SIM 2, or system default).\n\n" +
                            "• Zero Cloud Telephony: Unlike cloud services (Twilio, Vonage), all calls are detected locally and all SMS replies are dispatched directly through your physical SIM card using carrier SMS.\n\n" +
                            "• On-Device Storage: All schedules and history logs are stored purely in local Jetpack DataStore on your device. No analytics, tracking, or remote servers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryMuted,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
fun PolicyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Surface(
        color = DarkCardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubtleCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(accentColor.copy(alpha = 0.15f), shape = RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryWhite
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
fun VersionNote(version: String, note: String) {
    Column {
        Text(
            text = version,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = AccentLavender
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondaryMuted,
            lineHeight = 16.sp
        )
    }
}
