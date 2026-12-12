package com.callreminder.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.callreminder.app.ui.components.*
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel

@Composable
fun PhoneSetupScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    var copiedBanner by remember { mutableStateOf<String?>(null) }

    fun copyForwardingNumber() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Forwarding Number", settings.vobizNumber))
        copiedBanner = "Number copied."
    }

    fun openPhoneSettings() {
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
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = PrimaryInk)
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
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = "Connect your phone",
                    style = MaterialTheme.typography.headlineLarge,
                    color = PrimaryInk
                )
                Text(
                    text = "Complete a quick setup so your assistant can answer calls when you're unavailable.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SecondaryInk
                )
            }

            if (copiedBanner != null) {
                AppSnackbarBanner(message = copiedBanner, onDismiss = { copiedBanner = null })
            }

            // Step 1: Mobile network
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                Text("Step 1 · Select your mobile network", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.md), modifier = Modifier.fillMaxWidth()) {
                    listOf("Airtel", "Jio").forEach { carrier ->
                        val selected = settings.selectedCarrier == carrier
                        Surface(
                            color = if (selected) SoftSage else WarmSurface,
                            shape = AppShapes.secondaryCard,
                            border = BorderStroke(1.dp, if (selected) ForestGreen else SubtleBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clip(AppShapes.secondaryCard)
                                .clickable { viewModel.setSelectedCarrier(carrier) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(AppSpacing.md)) {
                                Text(
                                    text = carrier,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) ForestGreen else PrimaryInk
                                )
                            }
                        }
                    }
                }
            }

            // Step 2: Enable call forwarding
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
                    Text("Step 2 · Enable call forwarding", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                    Text(
                        text = "Forwarding number",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryInk
                    )
                    Surface(
                        color = WarmSand,
                        shape = AppShapes.secondaryCard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = settings.vobizNumber.ifBlank { "Not configured" },
                                style = MaterialTheme.typography.titleLarge,
                                color = PrimaryInk
                            )
                            TextButton(onClick = { copyForwardingNumber() }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = ForestGreen)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy number", color = ForestGreen)
                            }
                        }
                    }
                    Text(
                        text = "1. Open your phone's call settings.\n" +
                            "2. Select your ${settings.selectedCarrier} SIM.\n" +
                            "3. Open Call Forwarding → Always Forward.\n" +
                            "4. Paste the number above and tap Turn On.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryInk
                    )
                    SecondaryButton(
                        text = "Open phone settings",
                        onClick = { openPhoneSettings() },
                        icon = Icons.Outlined.SettingsPhone,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Step 3: Confirm setup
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
                    Text("Step 3 · Confirm setup", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                    Text(
                        text = if (settings.isForwardingConfirmed) {
                            "Marked as enabled (user confirmed). Remember to turn forwarding off when you're available again."
                        } else {
                            "Once you've turned on Always Forward in your phone settings, confirm below."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryInk
                    )
                    PrimaryButton(
                        text = if (settings.isForwardingConfirmed) "Forwarding confirmed" else "I've enabled call forwarding",
                        onClick = {
                            viewModel.setForwardingConfirmed(true)
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (settings.isForwardingConfirmed) {
                        SecondaryButton(
                            text = "Mark as turned off",
                            onClick = { viewModel.setForwardingConfirmed(false) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(AppSpacing.xl))
        }
    }
}
