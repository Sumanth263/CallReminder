package com.callreminder.app.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.ui.screens.DashboardScreen
import com.callreminder.app.ui.screens.HistoryScreen
import com.callreminder.app.ui.screens.PoliciesGuideScreen
import com.callreminder.app.ui.screens.ScheduleEditSheet
import com.callreminder.app.ui.screens.ScheduleListScreen
import com.callreminder.app.ui.theme.CallReminderTheme
import com.callreminder.app.ui.viewmodel.MainViewModel
import com.callreminder.app.ui.viewmodel.ViewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        ViewModelFactory(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
    }
}

enum class NavigationTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Dashboard),
    SCHEDULES("Schedules", Icons.Default.Schedule),
    HISTORY("History", Icons.Default.History),
    GUIDE("Policies", Icons.AutoMirrored.Filled.MenuBook)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen(viewModel: MainViewModel) {
    var currentTab by remember { mutableStateOf(NavigationTab.DASHBOARD) }
    var editingSchedule by remember { mutableStateOf<ReminderSchedule?>(null) }
    var isSheetOpen by remember { mutableStateOf(false) }

    val availableSims by viewModel.availableSims.collectAsState()

    // Permission launcher for required telephony runtime permissions
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.checkPermissions()
        viewModel.refreshSims()
    }

    fun requestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.SEND_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "CallReminder",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationTab.values().forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { paddingValues ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            color = MaterialTheme.colorScheme.background
        ) {
            when (currentTab) {
                NavigationTab.DASHBOARD -> DashboardScreen(
                    viewModel = viewModel,
                    onRequestPermissions = { requestPermissions() },
                    onNavigateToSchedules = { currentTab = NavigationTab.SCHEDULES },
                    onNavigateToHistory = { currentTab = NavigationTab.HISTORY },
                    onNavigateToGuide = { currentTab = NavigationTab.GUIDE },
                    onCreateSchedule = {
                        editingSchedule = null
                        isSheetOpen = true
                    }
                )

                NavigationTab.SCHEDULES -> ScheduleListScreen(
                    viewModel = viewModel,
                    onCreateSchedule = {
                        editingSchedule = null
                        isSheetOpen = true
                    },
                    onEditSchedule = { schedule ->
                        editingSchedule = schedule
                        isSheetOpen = true
                    }
                )

                NavigationTab.HISTORY -> HistoryScreen(
                    viewModel = viewModel
                )

                NavigationTab.GUIDE -> PoliciesGuideScreen()
            }
        }
    }

    // Modal Bottom Sheet for Schedule Creation & Editing
    if (isSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { isSheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ScheduleEditSheet(
                initialSchedule = editingSchedule,
                availableSims = availableSims,
                onDismiss = { isSheetOpen = false },
                onSave = { schedule ->
                    viewModel.saveSchedule(schedule)
                    isSheetOpen = false
                }
            )
        }
    }
}
