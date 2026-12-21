package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.GroupSettings
import com.example.data.UiState
import com.example.data.UnityDuesRepository
import com.example.ui.MainViewModel
import com.example.ui.components.GroupSettingsDialog
import com.example.ui.screens.AnnouncementsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MeetingsScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.WeeklyDuesScreen
import com.example.ui.theme.UnityDuesTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

// Exactly five main navigation sections as required
enum class AdminDestination(
    val fullLabel: String,
    val compactLabel: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(
        fullLabel = "Dashboard",
        compactLabel = "Dashboard",
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    MEMBERS(
        fullLabel = "Members",
        compactLabel = "Members",
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_members"
    ),
    WEEKLY_DUES(
        fullLabel = "Weekly Dues",
        compactLabel = "Dues",
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_weekly_dues"
    ),
    MEETINGS(
        fullLabel = "Meetings",
        compactLabel = "Meetings",
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_meetings"
    ),
    ANNOUNCEMENTS(
        fullLabel = "Announcements",
        compactLabel = "Notices",
        selectedIcon = Icons.Rounded.Campaign,
        unselectedIcon = Icons.Outlined.Campaign,
        testTag = "nav_announcements"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UnityDuesTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates automatically */ })
    } else {
        key(user.uid) {
            val adminName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Administrator"
            AdminDashboardShell(
                currentUserId = user.uid,
                adminDisplayName = adminName
            )
        }
    }
}

@Composable
private fun AdminDashboardShell(
    currentUserId: String,
    adminDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = UnityDuesRepository(db),
                    currentUserId = currentUserId,
                    adminDisplayName = adminDisplayName
                )
            }
        }
    )

    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val weeklyDuesState by viewModel.weeklyDuesState.collectAsStateWithLifecycle()
    val supportCyclesState by viewModel.supportCyclesState.collectAsStateWithLifecycle()
    val supportContributionsState by viewModel.supportContributionsState.collectAsStateWithLifecycle()
    val supportPayoutsState by viewModel.supportPayoutsState.collectAsStateWithLifecycle()
    val meetingsState by viewModel.meetingsState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val selectedSunday by viewModel.selectedSunday.collectAsStateWithLifecycle()
    val selectedMonthKey by viewModel.selectedMonthKey.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val settings = (settingsState as? UiState.Success)?.data ?: GroupSettings()
    val members = (membersState as? UiState.Success)?.data ?: emptyList()
    val weeklyDues = (weeklyDuesState as? UiState.Success)?.data ?: emptyList()
    val supportCycles = (supportCyclesState as? UiState.Success)?.data ?: emptyList()
    val supportContributions = (supportContributionsState as? UiState.Success)?.data ?: emptyList()
    val supportPayouts = (supportPayoutsState as? UiState.Success)?.data ?: emptyList()
    val meetings = (meetingsState as? UiState.Success)?.data ?: emptyList()
    val attendance = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val announcements = (announcementsState as? UiState.Success)?.data ?: emptyList()

    val firstError = remember(
        settingsState, membersState, weeklyDuesState, supportCyclesState,
        supportContributionsState, supportPayoutsState, meetingsState, attendanceState, announcementsState
    ) {
        listOf(
            settingsState, membersState, weeklyDuesState, supportCyclesState,
            supportContributionsState, supportPayoutsState, meetingsState, attendanceState, announcementsState
        ).filterIsInstance<UiState.Error>().firstOrNull()?.message
    }

    val isInitialLoading = membersState is UiState.Loading &&
        weeklyDuesState is UiState.Loading &&
        meetingsState is UiState.Loading &&
        announcementsState is UiState.Loading

    var currentTab by rememberSaveable { mutableStateOf(AdminDestination.DASHBOARD) }
    var duesSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Weekly Savings, 1 = Monthly Support
    var showSettingsDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back navigation returns from secondary tabs to Dashboard
    if (currentTab != AdminDestination.DASHBOARD) {
        BackHandler {
            currentTab = AdminDestination.DASHBOARD
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
            Box(
                modifier = contentModifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = if (useRail) 900.dp else 640.dp)
                ) {
                    if (firstError != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = firstError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (isInitialLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(34.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Syncing group records...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        when (currentTab) {
                            AdminDestination.DASHBOARD -> DashboardScreen(
                                settings = settings,
                                members = members,
                                weeklyDues = weeklyDues,
                                selectedSunday = selectedSunday,
                                selectedMonthKey = selectedMonthKey,
                                supportCycles = supportCycles,
                                supportContributions = supportContributions,
                                supportPayouts = supportPayouts,
                                meetings = meetings,
                                announcements = announcements,
                                onNavigateToMembers = { currentTab = AdminDestination.MEMBERS },
                                onNavigateToDues = { openSupport ->
                                    duesSubTab = if (openSupport) 1 else 0
                                    currentTab = AdminDestination.WEEKLY_DUES
                                },
                                onNavigateToMeetings = { currentTab = AdminDestination.MEETINGS },
                                onNavigateToAnnouncements = { currentTab = AdminDestination.ANNOUNCEMENTS },
                                onOpenSettings = { showSettingsDialog = true }
                            )

                            AdminDestination.MEMBERS -> MembersScreen(
                                members = members,
                                weeklyDues = weeklyDues,
                                isBusy = isBusy,
                                onAddMember = viewModel::addMember,
                                onUpdateMember = viewModel::updateMember,
                                onDeleteMember = viewModel::deleteMember
                            )

                            AdminDestination.WEEKLY_DUES -> WeeklyDuesScreen(
                                settings = settings,
                                members = members,
                                weeklyDues = weeklyDues,
                                selectedSunday = selectedSunday,
                                selectedMonthKey = selectedMonthKey,
                                supportCycles = supportCycles,
                                supportContributions = supportContributions,
                                supportPayouts = supportPayouts,
                                meetings = meetings,
                                attendance = attendance,
                                activeSubTab = duesSubTab,
                                onSubTabChange = { duesSubTab = it },
                                isBusy = isBusy,
                                onShiftSunday = viewModel::shiftSunday,
                                onShiftMonth = viewModel::shiftMonth,
                                onRecordWeeklyDue = viewModel::recordWeeklyDue,
                                onMarkAllPaid = viewModel::markAllActiveWeeklyDuesPaid,
                                onRecordSupportContribution = viewModel::recordSupportContribution,
                                onRunSupportBatch = viewModel::runMonthlySupportBatch,
                                onRecordSupportPayout = viewModel::recordSupportPayout,
                                onDeleteSupportPayout = viewModel::deleteSupportPayout
                            )

                            AdminDestination.MEETINGS -> MeetingsScreen(
                                meetings = meetings,
                                members = members,
                                attendance = attendance,
                                isBusy = isBusy,
                                onSaveMeeting = viewModel::saveMeeting,
                                onDeleteMeeting = viewModel::deleteMeeting,
                                onSaveAttendance = viewModel::saveAttendance
                            )

                            AdminDestination.ANNOUNCEMENTS -> AnnouncementsScreen(
                                announcements = announcements,
                                groupName = settings.groupName,
                                isBusy = isBusy,
                                onSaveAnnouncement = viewModel::saveAnnouncement,
                                onTogglePin = viewModel::toggleAnnouncementPinned,
                                onDeleteAnnouncement = viewModel::deleteAnnouncement
                            )
                        }
                    }
                }
            }
        }

        if (useRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AdminDestination.entries.forEach { destination ->
                            val selected = currentTab == destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = destination.fullLabel
                                    )
                                },
                                label = {
                                    Text(
                                        text = destination.fullLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                    mainContent(Modifier.weight(1f))
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AdminDestination.entries.forEach { destination ->
                            val selected = currentTab == destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = destination.fullLabel
                                    )
                                },
                                label = {
                                    Text(
                                        text = destination.compactLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(destination.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                mainContent(Modifier.padding(innerPadding))
            }
        }
    }

    if (showSettingsDialog) {
        GroupSettingsDialog(
            currentSettings = settings,
            onDismiss = { showSettingsDialog = false },
            onSave = { name, weeklyDue ->
                viewModel.saveSettings(name, weeklyDue) {
                    showSettingsDialog = false
                }
            },
            onSignOut = {
                showSettingsDialog = false
                signOut(credentialManager, scope)
            }
        )
    }
}
