package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AMhomecareRepository
import com.example.data.LocationWebSocketManager
import com.example.data.PreferencesManager
import com.example.data.signOutUser
import com.example.localization.AppStrings
import com.example.model.AppRole
import com.example.ui.components.NotificationsDialog
import com.example.ui.screens.AdminCatalogTab
import com.example.ui.screens.AdminControlsTab
import com.example.ui.screens.AdminDashboardTab
import com.example.ui.screens.AdminTeamTab
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CustomerBookingsTab
import com.example.ui.screens.CustomerProfileTab
import com.example.ui.screens.CustomerServicesTab
import com.example.ui.screens.TechnicianEarningsTab
import com.example.ui.screens.TechnicianJobsTab
import com.example.ui.screens.TechnicianSubscriptionTab
import com.example.ui.theme.AMhomecareTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AMhomecareRoot()
        }
    }
}

@Composable
fun AMhomecareRoot() {
    val context = LocalContext.current
    val prefsManager = remember(context) { PreferencesManager(context.applicationContext) }
    val language by prefsManager.languageFlow.collectAsStateWithLifecycle(initialValue = "en")
    val isDarkMode by prefsManager.darkModeFlow.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    AMhomecareTheme(darkTheme = isDarkMode) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                isHindi = language == "hi",
                onToggleLanguage = {
                    scope.launch {
                        prefsManager.setLanguage(if (language == "hi") "en" else "hi")
                    }
                },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            key(user.uid) {
                val vm: MainViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            val repo = AMhomecareRepository(db)
                            val wsManager = LocationWebSocketManager(app)
                            val prefs = PreferencesManager(app)
                            MainViewModel(
                                repo = repo,
                                locationWsManager = wsManager,
                                prefsManager = prefs,
                                currentUserId = user.uid,
                                currentUserEmail = user.email ?: "",
                                currentUserName = user.displayName ?: "AMhomecare User"
                            )
                        }
                    }
                )
                AMhomecareShell(viewModel = vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AMhomecareShell(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val language by viewModel.languageState.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.darkModeState.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRoleState.collectAsStateWithLifecycle()
    val strings = remember(language) { AppStrings(language == "hi") }

    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val techProfileState by viewModel.technicianProfile.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categories.collectAsStateWithLifecycle()
    val servicesState by viewModel.services.collectAsStateWithLifecycle()
    val promosState by viewModel.promos.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val customerBookingsState by viewModel.customerBookings.collectAsStateWithLifecycle()
    val techBookingsState by viewModel.technicianBookings.collectAsStateWithLifecycle()
    val techSubsState by viewModel.technicianSubscriptions.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()

    val allBookingsState by viewModel.allBookings.collectAsStateWithLifecycle()
    val allTechsState by viewModel.allTechnicians.collectAsStateWithLifecycle()
    val allCustomersState by viewModel.allCustomers.collectAsStateWithLifecycle()
    val allSubsState by viewModel.allSubscriptions.collectAsStateWithLifecycle()

    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearToast()
        }
    }

    var selectedTab by remember(activeRole) { mutableIntStateOf(0) }
    var showNotifications by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadCount = notifications.count { !it.read }

    val tabs: List<Pair<String, ImageVector>> = when (activeRole) {
        AppRole.CUSTOMER -> listOf(
            strings.services to Icons.Default.HomeRepairService,
            strings.bookings to Icons.Default.History,
            strings.profile to Icons.Default.Person
        )
        AppRole.TECHNICIAN -> listOf(
            strings.jobs to Icons.Default.Build,
            strings.subscription to Icons.Default.WorkspacePremium,
            strings.earnings to Icons.Default.AttachMoney
        )
        AppRole.ADMIN -> listOf(
            strings.dashboard to Icons.Default.Dashboard,
            strings.techTeam to Icons.Default.Engineering,
            strings.catalog to Icons.Default.Category,
            strings.billingAndSettings to Icons.Default.Settings
        )
    }

    val availableRoles = if (viewModel.isOwnerAdmin) {
        listOf(AppRole.CUSTOMER, AppRole.TECHNICIAN, AppRole.ADMIN)
    } else {
        listOf(AppRole.CUSTOMER, AppRole.TECHNICIAN)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Column {
                                Text("AMhomecare", fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (strings.isHindi) activeRole.labelHi else activeRole.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showNotifications = true },
                                modifier = Modifier.testTag("notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadCount > 0) {
                                            Badge { Text("$unreadCount") }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Notifications, contentDescription = strings.notifications)
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                    // Role Portal Switcher Strip
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(availableRoles, key = { it.name }) { role ->
                                FilterChip(
                                    selected = activeRole == role,
                                    onClick = { viewModel.switchRole(role) },
                                    leadingIcon = {
                                        val icon = when (role) {
                                            AppRole.CUSTOMER -> Icons.Default.HomeRepairService
                                            AppRole.TECHNICIAN -> Icons.Default.Build
                                            AppRole.ADMIN -> Icons.Default.AdminPanelSettings
                                        }
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(if (strings.isHindi) role.labelHi else role.labelEn) },
                                    modifier = Modifier.testTag("role_chip_${role.name}")
                                )
                            }
                        }
                    }
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        tabs.forEachIndexed { idx, (label, icon) ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_tab_$idx")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        tabs.forEachIndexed { idx, (label, icon) ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                val categories = (categoriesState as? UiState.Success)?.data ?: emptyList()
                val services = (servicesState as? UiState.Success)?.data ?: emptyList()
                val promos = (promosState as? UiState.Success)?.data ?: emptyList()
                val userProfile = (userProfileState as? UiState.Success)?.data
                val techProfile = (techProfileState as? UiState.Success)?.data

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (activeRole) {
                        AppRole.CUSTOMER -> when (selectedTab) {
                            0 -> CustomerServicesTab(categories, services, promos, userProfile, strings, viewModel)
                            1 -> CustomerBookingsTab(
                                bookings = (customerBookingsState as? UiState.Success)?.data ?: emptyList(),
                                settings = settings,
                                strings = strings,
                                viewModel = viewModel
                            )
                            else -> CustomerProfileTab(
                                userProfile = userProfile,
                                currentEmail = viewModel.currentUserEmail,
                                currentName = viewModel.currentUserName,
                                isDarkMode = isDarkMode,
                                strings = strings,
                                viewModel = viewModel,
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                }
                            )
                        }

                        AppRole.TECHNICIAN -> when (selectedTab) {
                            0 -> TechnicianJobsTab(
                                techProfile = techProfile,
                                userProfile = userProfile,
                                categories = categories,
                                bookings = (techBookingsState as? UiState.Success)?.data ?: emptyList(),
                                strings = strings,
                                viewModel = viewModel,
                                onNavigateToSubscription = { selectedTab = 1 }
                            )
                            1 -> TechnicianSubscriptionTab(
                                techProfile = techProfile,
                                subscriptions = (techSubsState as? UiState.Success)?.data ?: emptyList(),
                                settings = settings,
                                strings = strings,
                                viewModel = viewModel
                            )
                            else -> TechnicianEarningsTab(
                                techProfile = techProfile,
                                bookings = (techBookingsState as? UiState.Success)?.data ?: emptyList(),
                                categories = categories,
                                userProfile = userProfile,
                                strings = strings,
                                viewModel = viewModel
                            )
                        }

                        AppRole.ADMIN -> {
                            val allBookings = (allBookingsState as? UiState.Success)?.data ?: emptyList()
                            val allTechs = (allTechsState as? UiState.Success)?.data ?: emptyList()
                            val allCustomers = (allCustomersState as? UiState.Success)?.data ?: emptyList()
                            val allSubs = (allSubsState as? UiState.Success)?.data ?: emptyList()
                            when (selectedTab) {
                                0 -> AdminDashboardTab(allBookings, allTechs, allCustomers, allSubs, strings, viewModel)
                                1 -> AdminTeamTab(allTechs, allCustomers, allSubs, strings, viewModel)
                                2 -> AdminCatalogTab(categories, services, promos, strings, viewModel)
                                else -> AdminControlsTab(settings, allBookings, allSubs, allTechs, strings, viewModel)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotifications) {
        NotificationsDialog(
            notifications = notifications,
            strings = strings,
            onMarkRead = { viewModel.markNotificationRead(it) },
            onDismiss = { showNotifications = false }
        )
    }
}
