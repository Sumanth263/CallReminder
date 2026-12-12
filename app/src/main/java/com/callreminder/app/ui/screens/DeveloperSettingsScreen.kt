package com.callreminder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.callreminder.app.ui.components.AppTextField
import com.callreminder.app.ui.components.PrimaryButton
import com.callreminder.app.ui.components.SecondaryButton
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel

@Composable
fun DeveloperSettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val diagnosticMessage by viewModel.diagnosticMessage.collectAsState()
    val backendHealth by viewModel.backendHealth.collectAsState()
    val isSyncing by viewModel.isSyncingBackend.collectAsState()

    var backendUrl by remember(settings.backendUrl) { mutableStateOf(settings.backendUrl) }
    var vobizNumber by remember(settings.vobizNumber) { mutableStateOf(settings.vobizNumber) }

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
                Text("Developer Settings", style = MaterialTheme.typography.titleLarge, color = PrimaryInk)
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
            Text(
                text = "Local testing configuration (debug builds only). Vobiz credentials remain strictly on the backend.",
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryInk
            )

            AppTextField(
                value = backendUrl,
                onValueChange = { backendUrl = it },
                label = "Backend URL",
                placeholder = "http://127.0.0.1:3000"
            )

            AppTextField(
                value = vobizNumber,
                onValueChange = { vobizNumber = it },
                label = "Forwarding Number (Vobiz)",
                placeholder = "+917965862626"
            )

            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.md), modifier = Modifier.fillMaxWidth()) {
                PrimaryButton(
                    text = "Save",
                    onClick = {
                        viewModel.updateDeveloperConfig(backendUrl, vobizNumber, settings.selectedCarrier)
                    },
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = if (isSyncing) "Testing..." else "Connection Test",
                    enabled = !isSyncing,
                    onClick = {
                        viewModel.updateDeveloperConfig(backendUrl, vobizNumber, settings.selectedCarrier)
                        viewModel.testBackendConnection(backendUrl)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                color = WarmSurface,
                shape = AppShapes.secondaryCard,
                border = BorderStroke(1.dp, SubtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(AppSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    Text("Diagnostics", style = MaterialTheme.typography.titleMedium, color = PrimaryInk)
                    Text(
                        text = diagnosticMessage ?: "Tap Connection Test to verify local backend health.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryInk
                    )
                    backendHealth?.let { health ->
                        Text(
                            text = "Port: ${health.port} • Activated: ${health.isActivated} • Audio: ${health.hasAudio} • Vobiz env: ${health.vobizConfigured}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestGreen
                        )
                    }
                }
            }
        }
    }
}
