package com.callreminder.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PoliciesGuideScreen() {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Android Policies & Architecture",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Important technical details regarding permissions, Play Store policies, and background execution.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Section 1: Google Play SMS & Call Log Policies
        item {
            PolicyCard(
                icon = Icons.Default.Security,
                title = "Google Play Store SMS Policy",
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = "Google Play categorizes SEND_SMS and READ_CALL_LOG as \"High-Risk & Sensitive Permissions\".\n\n" +
                            "• Play Store Restriction: Apps published on Google Play can only request these permissions if they serve as the user's Default SMS Handler or Default Phone Dialer app. General utility apps requesting SMS permissions are routinely rejected on Play Store.\n\n" +
                            "• Sideload / Internal Distribution: When installing this APK directly (via ADB, GitHub Releases, or F-Droid), the native Android operating system fully honors user-granted runtime permissions without Play Store restrictions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section 2: Android Version Evolution
        item {
            PolicyCard(
                icon = Icons.Default.Android,
                title = "Android OS Version Evolution",
                color = MaterialTheme.colorScheme.secondary
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VersionNote(
                        version = "Android 9 (API 28)",
                        note = "TelephonyManager.EXTRA_INCOMING_NUMBER was restricted. CallReminder explicitly requests READ_CALL_LOG alongside READ_PHONE_STATE to read caller numbers on API 28+."
                    )
                    VersionNote(
                        version = "Android 10 - 12 (API 29-31)",
                        note = "Strict background execution limits introduced. Static BroadcastReceivers cannot launch activities. Modern TelephonyCallback API replaces deprecated PhoneStateListener."
                    )
                    VersionNote(
                        version = "Android 13 (API 33)",
                        note = "Introduced runtime POST_NOTIFICATIONS permission. CallReminder prompts for notification access to show active monitoring status and auto-reply alerts."
                    )
                    VersionNote(
                        version = "Android 14+ (API 34/35)",
                        note = "Requires typed foreground services. CallReminder declares foregroundServiceType=\"specialUse\" with manifest property justification."
                    )
                }
            }
        }

        // Section 3: OEM Battery Optimization
        item {
            PolicyCard(
                icon = Icons.Default.BatteryChargingFull,
                title = "OEM Background Battery Limits",
                color = MaterialTheme.colorScheme.tertiary
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Aggressive device manufacturers (Samsung OneUI, Xiaomi MIUI/HyperOS, OnePlus OxygenOS, Vivo Funtouch) aggressively kill background processes unless whitelisted.\n\n" +
                                "To ensure 100% reliable auto-reply 24/7, set CallReminder's battery usage to \"Unrestricted\" in system settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                // Fallback to general settings
                                context.startActivity(Intent(Settings.ACTION_SETTINGS))
                            }
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open App Battery Settings")
                    }
                }
            }
        }

        // Section 4: Dual SIM & Privacy Architecture
        item {
            PolicyCard(
                icon = Icons.Default.SimCard,
                title = "Dual SIM & Zero-Backend Privacy",
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = "• Multi-SIM Handling: CallReminder uses SubscriptionManager (API 22+) to route auto-replies through your selected SIM slot (SIM 1, SIM 2, or system default).\n\n" +
                            "• Zero Cloud Telephony / 100% Local: Unlike cloud services (Twilio, Vonage), all calls are detected locally and all SMS replies are dispatched directly through your device's cellular SIM card using standard carrier SMS.\n\n" +
                            "• Data Storage: All schedules and history logs are stored purely in local encrypted Jetpack DataStore on your device. No analytics, tracking, or remote servers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PolicyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    color: androidx.compose.ui.graphics.Color,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = color.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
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
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
