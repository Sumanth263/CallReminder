package com.callreminder.app.ui.screens

import android.content.pm.ApplicationInfo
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.callreminder.app.ui.components.ConfirmationBottomSheet
import com.callreminder.app.ui.components.StatusIndicator
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenPhoneSetup: () -> Unit,
    onOpenDeveloperSettings: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    val isDebugBuild = remember {
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showPrivacySheet by remember { mutableStateOf(false) }
    var aboutTapCount by remember { mutableIntStateOf(0) }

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
                Spacer(modifier = Modifier.width(AppSpacing.xs))
                Text("Settings", style = MaterialTheme.typography.titleLarge, color = PrimaryInk)
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = AppSpacing.screenHorizontal)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
        ) {
            Surface(
                color = WarmSurface,
                shape = AppShapes.mainCard,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SettingsRow(
                        icon = Icons.Outlined.PhoneForwarded,
                        title = "Phone connection",
                        subtitle = if (settings.isForwardingConfirmed) "${settings.selectedCarrier} · Confirmed" else "Set up call forwarding",
                        trailing = {
                            StatusIndicator(
                                label = if (settings.isForwardingConfirmed) "Ready" else "Setup",
                                backgroundColor = if (settings.isForwardingConfirmed) SoftSage else WarningSand,
                                contentColor = if (settings.isForwardingConfirmed) ForestGreen else MutedTerracotta,
                                showDot = false
                            )
                        },
                        onClick = onOpenPhoneSetup
                    )
                    HorizontalDivider(color = SubtleBorder)
                    SettingsRow(
                        icon = Icons.Outlined.Translate,
                        title = "Default voice language",
                        subtitle = settings.defaultVoiceLanguage,
                        onClick = { showLanguageDialog = true }
                    )
                    HorizontalDivider(color = SubtleBorder)
                    SettingsRow(
                        icon = Icons.Outlined.Notifications,
                        title = "Notifications",
                        subtitle = "Session alerts and reminders",
                        trailing = {
                            Switch(
                                checked = settings.showNotificationsOnReply,
                                onCheckedChange = { viewModel.setShowNotifications(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PureWhite,
                                    checkedTrackColor = ForestGreen,
                                    uncheckedThumbColor = SecondaryInk,
                                    uncheckedTrackColor = SoftOlive
                                )
                            )
                        },
                        onClick = { viewModel.setShowNotifications(!settings.showNotificationsOnReply) }
                    )
                    HorizontalDivider(color = SubtleBorder)
                    SettingsRow(
                        icon = Icons.Outlined.Shield,
                        title = "Privacy",
                        subtitle = "How your voice messages are handled",
                        onClick = { showPrivacySheet = true }
                    )
                    HorizontalDivider(color = SubtleBorder)
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = "About CallReminder",
                        subtitle = "Version 1.0",
                        onClick = {
                            if (isDebugBuild) {
                                aboutTapCount++
                                if (aboutTapCount >= 5) {
                                    aboutTapCount = 0
                                    onOpenDeveloperSettings()
                                }
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(AppSpacing.xl))
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = WarmSurface,
            title = { Text("Default voice language", color = PrimaryInk) },
            text = {
                Column {
                    listOf("English (India)", "English (US)", "English (UK)").forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setDefaultVoiceLanguage(lang)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.defaultVoiceLanguage == lang,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(selectedColor = ForestGreen)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(lang, color = PrimaryInk)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = ForestGreen)
                }
            }
        )
    }

    if (showPrivacySheet) {
        ConfirmationBottomSheet(
            title = "Your privacy",
            message = "CallReminder only plays the voice greeting you create when you are unavailable. Callers' voices are never recorded.",
            confirmText = "Got it",
            isDestructive = false,
            onConfirm = { showPrivacySheet = false },
            onDismiss = { showPrivacySheet = false }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(AppSpacing.lg)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = ForestGreen, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(AppSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SecondaryInk)
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(AppSpacing.sm))
            trailing()
        }
    }
}
