package com.callreminder.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhoneCallback
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.callreminder.app.data.remote.BackendCallRecord
import com.callreminder.app.ui.components.*
import com.callreminder.app.ui.theme.*
import com.callreminder.app.ui.viewmodel.MainViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(
    viewModel: MainViewModel
) {
    val calls by viewModel.vobizCalls.collectAsState()
    val todayCalls by viewModel.todayCallsHandledCount.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshCallActivity()
    }

    val groupedCalls = remember(calls) {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        calls.groupBy { record ->
            val date = runCatching {
                Instant.parse(record.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
            }.getOrNull()
            when (date) {
                today -> "Today"
                yesterday -> "Yesterday"
                else -> "Earlier"
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory),
        contentPadding = PaddingValues(
            start = AppSpacing.screenHorizontal,
            end = AppSpacing.screenHorizontal,
            top = AppSpacing.sm,
            bottom = AppSpacing.xl
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    Text(
                        text = "Call activity",
                        style = MaterialTheme.typography.headlineLarge,
                        color = PrimaryInk
                    )
                    Text(
                        text = "See the calls your assistant handled.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SecondaryInk
                    )
                }
                IconButton(
                    onClick = { viewModel.refreshCallActivity() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh call activity",
                        tint = ForestGreen
                    )
                }
            }
        }

        // Summary Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                Surface(
                    color = WarmSurface,
                    shape = AppShapes.secondaryCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(AppSpacing.lg)) {
                        Text("${calls.size}", style = MaterialTheme.typography.headlineMedium, color = ForestGreen)
                        Text("Total calls handled", style = MaterialTheme.typography.bodySmall, color = SecondaryInk)
                    }
                }
                Surface(
                    color = WarmSurface,
                    shape = AppShapes.secondaryCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(AppSpacing.lg)) {
                        Text("$todayCalls", style = MaterialTheme.typography.headlineMedium, color = PrimaryInk)
                        Text("Today's activity", style = MaterialTheme.typography.bodySmall, color = SecondaryInk)
                    }
                }
            }
        }

        if (calls.isEmpty()) {
            item {
                Surface(
                    color = WarmSurface,
                    shape = AppShapes.mainCard,
                    border = BorderStroke(1.dp, SubtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EmptyState(
                        title = "No calls handled yet.",
                        subtitle = "When your assistant answers a call, it will appear here.",
                        isPhoneIllustration = true
                    )
                }
            }
        } else {
            listOf("Today", "Yesterday", "Earlier").forEach { section ->
                val sectionCalls = groupedCalls[section].orEmpty()
                if (sectionCalls.isNotEmpty()) {
                    item(key = "header_$section") {
                        Text(
                            text = section,
                            style = MaterialTheme.typography.titleMedium,
                            color = SecondaryInk,
                            modifier = Modifier.padding(top = AppSpacing.xs)
                        )
                    }
                    items(sectionCalls, key = { "${it.callUuid}_${it.timestamp}" }) { call ->
                        CallActivityRow(call = call)
                    }
                }
            }
        }
    }
}

@Composable
private fun CallActivityRow(call: BackendCallRecord) {
    val timeText = remember(call.timestamp) {
        runCatching {
            Instant.parse(call.timestamp)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("hh:mm a"))
        }.getOrDefault(call.timestamp)
    }

    val (outcomeLabel, outcomeBg, outcomeFg) = when (call.status.lowercase()) {
        "played_audio", "played_tts_fallback" -> Triple("Message played", SoftSage, ForestGreen)
        "completed" -> Triple("Call completed", SoftSage, ForestGreen)
        else -> Triple("Unable to answer", WarningSand, MutedTerracotta)
    }

    Surface(
        color = WarmSurface,
        shape = AppShapes.secondaryCard,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(AppSpacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SoftOlive),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhoneCallback,
                    contentDescription = null,
                    tint = ForestGreen,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(AppSpacing.md))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = call.callerNumber.ifBlank { "Unknown caller" },
                    style = MaterialTheme.typography.titleMedium,
                    color = PrimaryInk
                )
                val metaParts = buildList {
                    add(timeText)
                    if (call.duration > 0) add("${call.duration}s")
                    if (!call.activityName.isNullOrBlank()) add(call.activityName)
                }
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryInk
                )
            }
            Spacer(modifier = Modifier.width(AppSpacing.sm))
            StatusIndicator(
                label = outcomeLabel,
                backgroundColor = outcomeBg,
                contentColor = outcomeFg,
                showDot = false
            )
        }
    }
}
