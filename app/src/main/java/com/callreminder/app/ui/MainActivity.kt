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
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callreminder.app.data.model.ReminderSchedule
import com.callreminder.app.ui.screens.DashboardScreen
import com.callreminder.app.ui.screens.HistoryScreen
import com.callreminder.app.ui.screens.PoliciesGuideScreen
import com.callreminder.app.ui.screens.ScheduleEditSheet
import com.callreminder.app.ui.screens.ScheduleListScreen
import com.callreminder.app.ui.theme.*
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
    POLICIES("Policies", Icons.AutoMirrored.Filled.MenuBook)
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
        containerColor = DeepNavyBlack,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "CallReminder",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = TextPrimaryWhite
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DeepNavyBlack,
                    titleContentColor = TextPrimaryWhite
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = DeepNavyBlack,
                contentColor = TextSecondaryMuted,
                tonalElevation = 0.dp
            ) {
                NavigationTab.values().forEach { tab ->
                    val isSelected = currentTab == tab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 12.sp
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentLavender,
                            selectedTextColor = AccentLavender,
                            indicatorColor = AccentPurpleContainer,
                            unselectedIconColor = TextTertiaryDark,
                            unselectedTextColor = TextTertiaryDark
                        )
                    )
                }
            }
        }
    ) { paddingValues ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            color = DeepNavyBlack
        ) {
            when (currentTab) {
                NavigationTab.DASHBOARD -> DashboardScreen(
                    viewModel = viewModel,
                    onRequestPermissions = { requestPermissions() },
                    onNavigateToSchedules = { currentTab = NavigationTab.SCHEDULES },
                    onNavigateToHistory = { currentTab = NavigationTab.HISTORY },
                    onNavigateToGuide = { currentTab = NavigationTab.POLICIES },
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

                NavigationTab.POLICIES -> PoliciesGuideScreen()
            }
        }
    }

    // Modal Bottom Sheet for Schedule Creation & Editing
    if (isSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { isSheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = DarkCardSurface,
            contentColor = TextPrimaryWhite,
            scrimColor = DeepNavyBlack.copy(alpha = 0.75f)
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
