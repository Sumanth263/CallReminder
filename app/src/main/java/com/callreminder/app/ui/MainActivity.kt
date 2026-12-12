package com.callreminder.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.ui.components.AppBottomNavigation
import com.callreminder.app.ui.components.AppTopBar
import com.callreminder.app.ui.components.MainNavTab
import com.callreminder.app.ui.screens.*
import com.callreminder.app.ui.theme.CallReminderTheme
import com.callreminder.app.ui.theme.WarmIvory
import com.callreminder.app.ui.viewmodel.MainViewModel
import com.callreminder.app.ui.viewmodel.ViewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        ViewModelFactory(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CallReminderTheme {
                MainAppScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkPermissions()
        viewModel.refreshSims()
        viewModel.refreshCallActivity()
    }
}

private sealed class AppOverlay {
    object None : AppOverlay()
    data class CreateOrEdit(val schedule: ReminderSchedule?) : AppOverlay()
    data class Details(val schedule: ReminderSchedule) : AppOverlay()
    object PhoneSetup : AppOverlay()
    object Settings : AppOverlay()
    object DeveloperSettings : AppOverlay()
}

@Composable
fun MainAppScreen(viewModel: MainViewModel) {
    var currentTab by remember { mutableStateOf(MainNavTab.HOME) }
    var overlay by remember { mutableStateOf<AppOverlay>(AppOverlay.None) }
    val activeSchedule by viewModel.activeScheduleNow.collectAsState()

    when (val activeOverlay = overlay) {
        is AppOverlay.CreateOrEdit -> {
            ScheduleEditSheet(
                initialSchedule = activeOverlay.schedule,
                viewModel = viewModel,
                onDismiss = { overlay = AppOverlay.None },
                onSavedNeedsSetup = { overlay = AppOverlay.PhoneSetup }
            )
        }

        is AppOverlay.Details -> {
            val isActive = activeOverlay.schedule.id == activeSchedule?.id
            ScheduleDetailsScreen(
                schedule = activeOverlay.schedule,
                isActiveNow = isActive,
                onBack = { overlay = AppOverlay.None },
                onEdit = { overlay = AppOverlay.CreateOrEdit(activeOverlay.schedule) },
                onCancelOrEnd = {
                    if (isActive) {
                        viewModel.endActiveSession(activeOverlay.schedule.id)
                    } else {
                        viewModel.deleteSchedule(activeOverlay.schedule.id)
                    }
                    overlay = AppOverlay.None
                }
            )
        }

        is AppOverlay.PhoneSetup -> {
            PhoneSetupScreen(
                viewModel = viewModel,
                onBack = { overlay = AppOverlay.None }
            )
        }

        is AppOverlay.Settings -> {
            SettingsScreen(
                viewModel = viewModel,
                onBack = { overlay = AppOverlay.None },
                onOpenPhoneSetup = { overlay = AppOverlay.PhoneSetup },
                onOpenDeveloperSettings = { overlay = AppOverlay.DeveloperSettings }
            )
        }

        is AppOverlay.DeveloperSettings -> {
            DeveloperSettingsScreen(
                viewModel = viewModel,
                onBack = { overlay = AppOverlay.Settings }
            )
        }

        AppOverlay.None -> {
            Scaffold(
                containerColor = WarmIvory,
                topBar = {
                    AppTopBar(
                        title = "CallReminder",
                        onSettingsClick = { overlay = AppOverlay.Settings }
                    )
                },
                bottomBar = {
                    AppBottomNavigation(
                        selectedTab = currentTab,
                        onSelectTab = { currentTab = it }
                    )
                }
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    Crossfade(
                        targetState = currentTab,
                        animationSpec = tween(200),
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
                            MainNavTab.HOME -> DashboardScreen(
                                viewModel = viewModel,
                                onCreateSchedule = { overlay = AppOverlay.CreateOrEdit(null) },
                                onOpenScheduleDetails = { overlay = AppOverlay.Details(it) },
                                onNavigateToSchedules = { currentTab = MainNavTab.SCHEDULES },
                                onOpenPhoneSetup = { overlay = AppOverlay.PhoneSetup }
                            )

                            MainNavTab.SCHEDULES -> ScheduleListScreen(
                                viewModel = viewModel,
                                onCreateSchedule = { overlay = AppOverlay.CreateOrEdit(null) },
                                onOpenScheduleDetails = { overlay = AppOverlay.Details(it) },
                                onEditSchedule = { overlay = AppOverlay.CreateOrEdit(it) }
                            )

                            MainNavTab.ACTIVITY -> HistoryScreen(
                                viewModel = viewModel
                            )
                        }
                    }
                }
            }
        }
    }
}
