package com.carcoststats.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carcoststats.app.data.AppThemeMode
import com.carcoststats.app.data.AttentionKind
import com.carcoststats.app.data.SetupStep
import com.carcoststats.app.data.TimelineKind
import com.carcoststats.app.data.activeTripId
import com.carcoststats.app.data.attentionItems
import com.carcoststats.app.security.AppLock
import com.carcoststats.app.ui.CarCostViewModel
import com.carcoststats.app.ui.screens.AddEditFuelDialog
import com.carcoststats.app.ui.screens.DashboardScreen
import com.carcoststats.app.ui.screens.DepreciationScreen
import com.carcoststats.app.ui.screens.DocumentsScreen
import com.carcoststats.app.ui.screens.ExpenseEntryHost
import com.carcoststats.app.ui.screens.ExpensesScreen
import com.carcoststats.app.ui.screens.FirstVehicleOnboardingScreen
import com.carcoststats.app.ui.screens.FuelScreen
import com.carcoststats.app.ui.screens.MaintenanceScreen
import com.carcoststats.app.ui.screens.RemindersScreen
import com.carcoststats.app.ui.screens.RestorePreviewDialog
import com.carcoststats.app.ui.screens.SettingsScreen
import com.carcoststats.app.ui.screens.TimelineScreen
import com.carcoststats.app.ui.screens.TripsScreen
import com.carcoststats.app.ui.screens.VehicleScreen
import com.carcoststats.app.ui.theme.AppSpacing
import com.carcoststats.app.ui.theme.CarCostStatsTheme
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.MaxContentWidth
import com.carcoststats.app.ui.theme.SegmentedTabs
import com.carcoststats.app.ui.theme.VehicleSwitcher
import com.carcoststats.app.ui.theme.VehicleSwitcherMeta

enum class AppTab(
    val label: String,
    val icon: ImageVector,
    val iconSelected: ImageVector
) {
    DASHBOARD("Home", Icons.Outlined.Dashboard, Icons.Default.Dashboard),
    TIMELINE("Timeline", Icons.Outlined.History, Icons.Default.History),
    FUEL("Fuel", Icons.Outlined.LocalGasStation, Icons.Default.LocalGasStation),
    COSTS("Costs", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Filled.ReceiptLong),
    MORE("More", Icons.Outlined.MoreHoriz, Icons.Default.MoreHoriz)
}

enum class MoreDestination(val title: String) {
    HUB("More"),
    MAINTENANCE("Maintenance & Reminders"),
    TRIPS("Trips"),
    VEHICLE("Garage & Vehicle"),
    DOCUMENTS("Documents"),
    VALUE("Value & Depreciation"),
    SETTINGS("Reports & Settings")
}

class MainActivity : FragmentActivity() {

    private var locked by mutableStateOf(false)
    private var pendingAction by mutableStateOf<String?>(null)
    private var lastStopElapsed = 0L
    private var promptShowing = false

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        locked = AppLock.isEnabled(this) && AppLock.canAuthenticate(this)
        pendingAction = intent?.getStringExtra(EXTRA_QUICK_ACTION)

        setContent {
            val vm: CarCostViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            val themeMode by vm.themeMode.collectAsState()
            val colorScheme by vm.colorScheme.collectAsState()
            val textSize by vm.textSize.collectAsState()
            val dateFormat by vm.dateFormat.collectAsState()
            val heroRange by vm.heroRange.collectAsState()
            val autoBackupEnabled by vm.autoBackupEnabled.collectAsState()
            val autoBackupUri by vm.autoBackupUri.collectAsState()
            val backupStatus by vm.backupStatus.collectAsState()
            val lastBackupMs by vm.lastBackupMs.collectAsState()
            val lastBackupError by vm.lastBackupError.collectAsState()
            val appLockEnabled by vm.appLockEnabled.collectAsState()
            val pendingRestore by vm.pendingRestore.collectAsState()
            val passwordPromptUri by vm.passwordPromptUri.collectAsState()
            val autoTripId by vm.autoTripId.collectAsState()
            val monthlyBudgets by vm.monthlyBudgets.collectAsState()
            val setupCardDismissed by vm.setupCardDismissed.collectAsState()
            val globalDepreciation by vm.globalDepreciation.collectAsState()

            SideEffect { com.carcoststats.app.data.DisplayUnits.fuelType = state.carProfile.fuelType }
            LaunchedEffect(appLockEnabled) {
                if (appLockEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val useDarkTheme = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            val snackbarHostState = remember { SnackbarHostState() }
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }

            LaunchedEffect(Unit) {
                vm.undoEvents.collect { event ->
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) event.undo()
                }
            }

            LaunchedEffect(state.hasVehicles, locked) {
                if (state.hasVehicles && !locked && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            val backupWarning: String? = when {
                !autoBackupEnabled || autoBackupUri == null ->
                    "Auto-backup is off. Turn it on in Reports & Settings so your data is saved to Google Drive after every change."
                lastBackupError != null ->
                    "Auto-backup is failing: $lastBackupError. It keeps retrying; make sure Google Drive is available."
                lastBackupMs > 0L && System.currentTimeMillis() - lastBackupMs > 30L * 24 * 60 * 60 * 1000 ->
                    "Your last backup was over 30 days ago. Open the app on Wi-Fi so it can sync."
                else -> null
            }

            CarCostStatsTheme(darkTheme = useDarkTheme, colorScheme = colorScheme, textSize = textSize) {
                var currentTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
                var moreDestination by rememberSaveable { mutableStateOf(MoreDestination.HUB) }
                var remindersSection by rememberSaveable { mutableIntStateOf(1) }
                var speedDialOpen by remember { mutableStateOf(false) }
                var autoOpenFuel by remember { mutableStateOf(false) }
                var autoOpenExpense by remember { mutableStateOf(false) }
                var homeExpenseOpen by remember { mutableStateOf(false) }
                var homeFuelOpen by remember { mutableStateOf(false) }
                var fuelEditRequest by remember { mutableStateOf(0L) }
                var expenseEditRequest by remember { mutableStateOf(0L) }
                var billEditId by remember { mutableStateOf("") }
                var tripOpenRequest by remember { mutableStateOf(0L) }
                var autoOpenTrip by remember { mutableStateOf(false) }
                var tripDetailOpen by remember { mutableStateOf(false) }
                var autoOpenReminder by remember { mutableStateOf(false) }
                var autoOpenMaintenance by remember { mutableStateOf(false) }
                var autoOpenDocument by remember { mutableStateOf(false) }

                val isMoreSubPage = currentTab == AppTab.MORE && moreDestination != MoreDestination.HUB

                BackHandler(enabled = speedDialOpen || isMoreSubPage) {
                    when {
                        speedDialOpen -> speedDialOpen = false
                        isMoreSubPage -> moreDestination = MoreDestination.HUB
                    }
                }

                if (homeExpenseOpen && state.hasVehicles) {
                    ExpenseEntryHost(
                        state = state,
                        dateFormat = dateFormat,
                        defaultTripId = activeTripId(state.trips, autoTripId),
                        onAdd = { vm.addExpenses(it); homeExpenseOpen = false },
                        onDismiss = { homeExpenseOpen = false }
                    )
                }
                if (billEditId.isNotBlank() && state.hasVehicles) {
                    val billLogs = state.expenseLogs.filter { it.billId == billEditId }
                    if (billLogs.isNotEmpty()) {
                        ExpenseEntryHost(
                            state = state,
                            dateFormat = dateFormat,
                            defaultTripId = activeTripId(state.trips, autoTripId),
                            existingBill = billLogs,
                            onAdd = { updated ->
                                vm.saveBillChanges(billLogs.map { it.id }, updated)
                                billEditId = ""
                            },
                            onDismiss = { billEditId = "" }
                        )
                    } else {
                        billEditId = ""
                    }
                }
                if (homeFuelOpen && state.hasVehicles) {
                    var fuelTripId by remember { mutableStateOf(activeTripId(state.trips, autoTripId)) }
                    AddEditFuelDialog(
                        existing = null,
                        currencySymbol = state.carProfile.currencySymbol,
                        dateFormat = dateFormat,
                        lastOdometer = state.stats.currentOdometerKm,
                        allLogs = state.fuelLogs.map { it.log },
                        avgPrice = state.stats.avgPricePerLiter,
                        onDismiss = { homeFuelOpen = false },
                        onSave = { date, odo, liters, cost, fullTank, station, notes, receipt ->
                            vm.addFuelLog(date, odo, liters, cost, fullTank, station, notes, receipt, fuelTripId)
                            homeFuelOpen = false
                        },
                        trips = state.trips,
                        tripId = fuelTripId,
                        onTripChange = { fuelTripId = it }
                    )
                }

                val action = pendingAction
                LaunchedEffect(action, state.hasVehicles, locked) {
                    if (action != null && state.hasVehicles && !locked) {
                        when (action) {
                            ACTION_ADD_FUEL -> {
                                currentTab = AppTab.FUEL
                                autoOpenFuel = true
                            }
                            ACTION_ADD_EXPENSE -> {
                                currentTab = AppTab.COSTS
                                autoOpenExpense = true
                            }
                            ACTION_OPEN_REMINDERS -> {
                                currentTab = AppTab.MORE
                                moreDestination = MoreDestination.MAINTENANCE
                                remindersSection = 0
                            }
                        }
                        pendingAction = null
                    }
                }

                var crashText by remember {
                    mutableStateOf(
                        runCatching {
                            java.io.File(filesDir, CarApp.CRASH_FILE).takeIf { it.exists() }?.readText()
                        }.getOrNull()
                    )
                }
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                crashText?.let { text ->
                    AlertDialog(
                        onDismissRequest = {
                            java.io.File(filesDir, CarApp.CRASH_FILE).delete()
                            crashText = null
                        },
                        title = { Text("The app crashed last time") },
                        text = {
                            Text(
                                text.take(2500),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
                            }) { Text("Copy error") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                java.io.File(filesDir, CarApp.CRASH_FILE).delete()
                                crashText = null
                            }) { Text("Dismiss") }
                        }
                    )
                }

                if (!locked) {
                    pendingRestore?.let { pending ->
                        RestorePreviewDialog(
                            pending = pending,
                            onConfirm = vm::confirmRestore,
                            onCancel = vm::cancelRestore
                        )
                    }
                    if (passwordPromptUri != null) {
                        var pass by remember { mutableStateOf("") }
                        AlertDialog(
                            onDismissRequest = vm::dismissPasswordPrompt,
                            title = { Text("Encrypted Backup") },
                            text = {
                                OutlinedTextField(
                                    value = pass,
                                    onValueChange = { pass = it },
                                    label = { Text("Enter passphrase") },
                                    singleLine = true,
                                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = { vm.submitRestorePassphrase(pass) },
                                    enabled = pass.isNotEmpty()
                                ) { Text("Decrypt") }
                            },
                            dismissButton = {
                                TextButton(onClick = vm::dismissPasswordPrompt) { Text("Cancel") }
                            }
                        )
                    }
                }

                val topBarColors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )

                if (locked) {
                    LaunchedEffect(Unit) { promptUnlock() }
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("My Car Companion is locked", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = { promptUnlock() }) { Text("Unlock") }
                        }
                    }
                } else if (!state.hasVehicles) {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        topBar = {
                            TopAppBar(
                                title = { Text("My Car Companion", style = MaterialTheme.typography.titleLarge) },
                                colors = topBarColors
                            )
                        }
                    ) { innerPadding ->
                        FirstVehicleOnboardingScreen(
                            dateFormat = dateFormat,
                            backupStatus = backupStatus,
                            onCreateVehicle = vm::addVehicle,
                            onRestoreBackupUri = vm::restoreAndLinkBackup,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                } else {
                    val useRail = LocalConfiguration.current.screenWidthDp >= 600
                    val switcherVehicles = state.vehicles.filter { !it.isArchived || it.id == state.activeVehicleId }
                    val switcherMeta = remember(state.vehicleMeta) {
                        state.vehicleMeta.mapValues { (_, m) ->
                            VehicleSwitcherMeta(odometerKm = m.odometerKm, overdueCount = m.overdueCount)
                        }
                    }
                    val onManageVehicles: () -> Unit = {
                        speedDialOpen = false
                        currentTab = AppTab.MORE
                        moreDestination = MoreDestination.VEHICLE
                    }
                    val selectTab: (AppTab) -> Unit = { tab ->
                        speedDialOpen = false
                        if (tab == AppTab.MORE && currentTab == AppTab.MORE) {
                            moreDestination = MoreDestination.HUB
                        }
                        currentTab = tab
                    }

                    Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                AppTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { selectTab(tab) },
                                        icon = {
                                            Icon(
                                                if (selected) tab.iconSelected else tab.icon,
                                                contentDescription = tab.label,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                tab.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }

                        Scaffold(
                            modifier = Modifier.weight(1f),
                            containerColor = MaterialTheme.colorScheme.background,
                            topBar = {
                                TopAppBar(
                                    title = {
                                        if (currentTab == AppTab.DASHBOARD) {
                                            VehicleSwitcher(
                                                vehicles = switcherVehicles,
                                                activeVehicleId = state.activeVehicleId,
                                                onSwitch = vm::switchVehicle,
                                                onManage = onManageVehicles,
                                                capsuleMode = true,
                                                vehicleMeta = switcherMeta
                                            )
                                        } else {
                                            Text(
                                                if (currentTab == AppTab.MORE) moreDestination.title else currentTab.label,
                                                style = MaterialTheme.typography.titleLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    },
                                    navigationIcon = {
                                        if (isMoreSubPage) {
                                            IconButton(onClick = { moreDestination = MoreDestination.HUB }) {
                                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to More")
                                            }
                                        }
                                    },
                                    actions = {
                                        if (currentTab != AppTab.DASHBOARD) {
                                            VehicleSwitcher(
                                                vehicles = switcherVehicles,
                                                activeVehicleId = state.activeVehicleId,
                                                onSwitch = vm::switchVehicle,
                                                onManage = onManageVehicles,
                                                vehicleMeta = switcherMeta
                                            )
                                        }
                                        val careCount = remember(state) { state.attentionItems().size }
                                        IconButton(onClick = {
                                            speedDialOpen = false
                                            currentTab = AppTab.MORE
                                            moreDestination = MoreDestination.MAINTENANCE
                                            remindersSection = 0
                                        }) {
                                            BadgedBox(badge = {
                                                if (careCount > 0) Badge { Text(if (careCount > 9) "9+" else careCount.toString()) }
                                            }) {
                                                Icon(
                                                    if (currentTab == AppTab.MORE && moreDestination == MoreDestination.MAINTENANCE && remindersSection == 0) Icons.Default.Notifications else Icons.Outlined.Notifications,
                                                    contentDescription = if (careCount > 0) "Reminders: $careCount need attention" else "Reminders"
                                                )
                                            }
                                        }
                                        IconButton(onClick = {
                                            speedDialOpen = false
                                            currentTab = AppTab.MORE
                                            moreDestination = MoreDestination.SETTINGS
                                        }) {
                                            Icon(Icons.Default.Settings, contentDescription = "Reports & Settings")
                                        }
                                    },
                                    colors = topBarColors
                                )
                            },
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            floatingActionButton = {
                                val fabSpec: Pair<String, () -> Unit>? = when (currentTab) {
                                    AppTab.FUEL -> "Add Fuel Log" to { autoOpenFuel = true }
                                    AppTab.COSTS -> "Add Cost" to { autoOpenExpense = true }
                                    AppTab.MORE -> when (moreDestination) {
                                        MoreDestination.MAINTENANCE -> if (remindersSection == 0) {
                                            "Add Reminder" to { autoOpenReminder = true }
                                        } else {
                                            "Log Service" to { autoOpenMaintenance = true }
                                        }
                                        MoreDestination.TRIPS -> if (!tripDetailOpen) "New Trip" to { autoOpenTrip = true } else null
                                        MoreDestination.DOCUMENTS -> "Add Document" to { autoOpenDocument = true }
                                        else -> null
                                    }
                                    AppTab.DASHBOARD, AppTab.TIMELINE -> null
                                }
                                if (currentTab == AppTab.DASHBOARD || currentTab == AppTab.TIMELINE) {
                                    SpeedDialFab(
                                        open = speedDialOpen,
                                        onToggle = { speedDialOpen = !speedDialOpen },
                                        onFuel = {
                                            speedDialOpen = false
                                            homeFuelOpen = true
                                        },
                                        onExpense = {
                                            speedDialOpen = false
                                            homeExpenseOpen = true
                                        },
                                        onTrip = {
                                            speedDialOpen = false
                                            currentTab = AppTab.MORE
                                            moreDestination = MoreDestination.TRIPS
                                            autoOpenTrip = true
                                        }
                                    )
                                }
                                fabSpec?.let { (label, onClick) ->
                                    FloatingActionButton(onClick = onClick) {
                                        Icon(Icons.Default.Add, contentDescription = label)
                                    }
                                }
                            },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 0.dp
                                    ) {
                                        AppTab.entries.forEach { tab ->
                                            val selected = currentTab == tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { selectTab(tab) },
                                                icon = {
                                                    Icon(
                                                        if (selected) tab.iconSelected else tab.icon,
                                                        contentDescription = tab.label,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        tab.label,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.TopCenter) {
                                Box(modifier = Modifier.fillMaxHeight().widthIn(max = MaxContentWidth)) {
                                    Crossfade(
                                        targetState = currentTab to moreDestination,
                                        animationSpec = tween(durationMillis = 160),
                                        label = "main_nav_crossfade"
                                    ) { (tab, subDest) ->
                                        when (tab) {
                                            AppTab.DASHBOARD -> DashboardScreen(
                                                state = state,
                                                dateFormat = dateFormat,
                                                range = heroRange,
                                                onRangeChange = vm::setHeroRange,
                                                backupWarning = backupWarning,
                                                monthlyBudget = monthlyBudgets[state.activeVehicleId] ?: 0.0,
                                                onSetMonthlyBudget = { amount -> vm.setMonthlyBudget(state.activeVehicleId, amount) },
                                                autoTripId = autoTripId,
                                                onSetAutoTrip = vm::setAutoTrip,
                                                autoBackupOn = autoBackupEnabled && autoBackupUri != null,
                                                showSetupCard = !setupCardDismissed,
                                                onDismissSetupCard = vm::dismissSetupCard,
                                                onOpenAttention = { kind ->
                                                    when (kind) {
                                                        AttentionKind.REMINDER -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.MAINTENANCE
                                                            remindersSection = 0
                                                        }
                                                        AttentionKind.MAINTENANCE -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.MAINTENANCE
                                                            remindersSection = 1
                                                        }
                                                        AttentionKind.DOCUMENT -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.DOCUMENTS
                                                        }
                                                        AttentionKind.INSURANCE -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.VEHICLE
                                                        }
                                                    }
                                                },
                                                onOpenTrips = {
                                                    currentTab = AppTab.MORE
                                                    moreDestination = MoreDestination.TRIPS
                                                },
                                                onSetupStep = { step ->
                                                    when (step) {
                                                        SetupStep.PURCHASE, SetupStep.INSURANCE -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.VEHICLE
                                                        }
                                                        SetupStep.FIRST_FUEL -> {
                                                            currentTab = AppTab.FUEL
                                                            autoOpenFuel = true
                                                        }
                                                        SetupStep.DOCUMENTS -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.DOCUMENTS
                                                            autoOpenDocument = true
                                                        }
                                                        SetupStep.REMINDERS -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.MAINTENANCE
                                                            remindersSection = 0
                                                            autoOpenReminder = true
                                                        }
                                                        SetupStep.BACKUP -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.SETTINGS
                                                        }
                                                    }
                                                },
                                                onOpenBackupSettings = {
                                                    currentTab = AppTab.MORE
                                                    moreDestination = MoreDestination.SETTINGS
                                                },
                                                costOptions = vm.getCostOptions(state.activeVehicleId)
                                            )

                                            AppTab.TIMELINE -> TimelineScreen(
                                                state = state,
                                                dateFormat = dateFormat,
                                                onOpenBill = { billId -> billEditId = billId },
                                                onOpenAttention = { kind ->
                                                    when (kind) {
                                                        AttentionKind.REMINDER -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.MAINTENANCE
                                                            remindersSection = 0
                                                        }
                                                        AttentionKind.MAINTENANCE -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.MAINTENANCE
                                                            remindersSection = 1
                                                        }
                                                        AttentionKind.DOCUMENT -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.DOCUMENTS
                                                        }
                                                        AttentionKind.INSURANCE -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.VEHICLE
                                                        }
                                                    }
                                                },
                                                onDuplicate = { e ->
                                                    val todayStr = java.time.LocalDate.now().toString()
                                                    when (e.kind) {
                                                        TimelineKind.FUEL -> {
                                                            state.fuelLogs.firstOrNull { it.log.id == e.id }?.log?.let { f ->
                                                                vm.addFuelLog(
                                                                    date = todayStr,
                                                                    odometerKm = f.odometerKm,
                                                                    liters = f.liters,
                                                                    totalCost = f.totalCost,
                                                                    isFullTank = f.isFullTank,
                                                                    station = f.station,
                                                                    notes = f.notes,
                                                                    receiptUri = "",
                                                                    tripId = activeTripId(state.trips, autoTripId)
                                                                )
                                                            }
                                                        }
                                                        TimelineKind.COST -> {
                                                            state.expenseLogs.firstOrNull { it.id == e.id }?.let { x ->
                                                                vm.addExpenses(
                                                                    listOf(
                                                                        com.carcoststats.app.data.NewExpense(
                                                                            date = todayStr,
                                                                            odometerKm = x.odometerKm,
                                                                            category = x.category,
                                                                            title = x.title,
                                                                            cost = x.cost,
                                                                            vendor = x.vendor,
                                                                            notes = x.notes,
                                                                            receiptUri = "",
                                                                            insuranceClaim = 0.0,
                                                                            catalogueItemId = x.catalogueItemId,
                                                                            catalogueMainCategory = x.catalogueMainCategory,
                                                                            catalogueSubcategory = x.catalogueSubcategory,
                                                                            accountingClass = x.accountingClass,
                                                                            transactionPurpose = x.transactionPurpose,
                                                                            tripId = activeTripId(state.trips, autoTripId)
                                                                        )
                                                                    )
                                                                )
                                                            }
                                                        }
                                                        TimelineKind.SERVICE -> {
                                                            state.maintenanceRecords.firstOrNull { it.id == e.id }?.let { r ->
                                                                val linkedCost = state.expenseLogs.firstOrNull { it.id == r.expenseId }?.cost ?: 0.0
                                                                vm.addMaintenanceRecord(r.categoryId, todayStr, r.odometerKm, linkedCost, r.notes)
                                                            }
                                                        }
                                                        else -> {}
                                                    }
                                                },
                                                onDelete = { e ->
                                                    when (e.kind) {
                                                        TimelineKind.FUEL -> vm.deleteFuelLog(e.id)
                                                        TimelineKind.COST -> vm.deleteExpenseLog(e.id)
                                                        TimelineKind.SERVICE -> state.maintenanceRecords.firstOrNull { it.id == e.id }?.let { vm.deleteMaintenanceRecord(it) }
                                                        TimelineKind.DOCUMENT -> state.documents.firstOrNull { it.id == e.id }?.let { vm.deleteDocument(it) }
                                                        TimelineKind.TRIP -> vm.deleteTrip(e.id)
                                                    }
                                                },
                                                onDeleteBill = { items ->
                                                    items.forEach { vm.deleteExpenseLog(it.id) }
                                                },
                                                onOpen = { e ->
                                                    when (e.kind) {
                                                        TimelineKind.FUEL -> { fuelEditRequest = e.id; currentTab = AppTab.FUEL }
                                                        TimelineKind.COST -> {
                                                            expenseEditRequest = e.id
                                                            currentTab = AppTab.COSTS
                                                        }
                                                        TimelineKind.TRIP -> {
                                                            tripOpenRequest = e.id
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.TRIPS
                                                        }
                                                        TimelineKind.SERVICE -> {
                                                            remindersSection = 1
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.MAINTENANCE
                                                        }
                                                        TimelineKind.DOCUMENT -> {
                                                            currentTab = AppTab.MORE
                                                            moreDestination = MoreDestination.DOCUMENTS
                                                        }
                                                    }
                                                }
                                            )

                                            AppTab.FUEL -> FuelScreen(
                                                state = state,
                                                dateFormat = dateFormat,
                                                onAddFuel = vm::addFuelLog,
                                                defaultTripId = activeTripId(state.trips, autoTripId),
                                                onUpdateFuel = vm::updateFuelLog,
                                                onDeleteFuel = vm::deleteFuelLog,
                                                autoOpenAdd = autoOpenFuel,
                                                onAutoOpenHandled = { autoOpenFuel = false },
                                                editRequestId = fuelEditRequest,
                                                onEditRequestHandled = { fuelEditRequest = 0L }
                                            )

                                            AppTab.COSTS -> ExpensesScreen(
                                                state = state,
                                                dateFormat = dateFormat,
                                                onAddExpense = vm::addExpenses,
                                                defaultTripId = activeTripId(state.trips, autoTripId),
                                                editRequestId = expenseEditRequest,
                                                onEditRequestHandled = { expenseEditRequest = 0L },
                                                onUpdateExpense = vm::updateExpenseLog,
                                                onDeleteExpense = vm::deleteExpenseLog,
                                                autoOpenAdd = autoOpenExpense,
                                                onAutoOpenHandled = { autoOpenExpense = false }
                                            )

                                            AppTab.MORE -> when (subDest) {
                                                MoreDestination.HUB -> MoreHubScreen(
                                                    reminderCount = state.reminders.size,
                                                    tripCount = state.trips.size,
                                                    documentCount = state.documents.size,
                                                    vehicleName = state.carProfile.name.ifBlank { "My Car" },
                                                    onSelect = { moreDestination = it }
                                                )
                                                MoreDestination.MAINTENANCE -> Column(modifier = Modifier.fillMaxSize()) {
                                                    SegmentedTabs(
                                                        titles = listOf("Reminders", "Maintenance"),
                                                        selectedIndex = remindersSection,
                                                        onSelect = { remindersSection = it },
                                                        modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp)
                                                    )
                                                    if (remindersSection == 0) {
                                                        RemindersScreen(
                                                            state = state,
                                                            dateFormat = dateFormat,
                                                            onAddReminder = vm::addReminder,
                                                            onUpdateReminder = vm::updateReminder,
                                                            onCompleteReminder = vm::completeReminder,
                                                            onDeleteReminder = vm::deleteReminder,
                                                            autoOpenAdd = autoOpenReminder,
                                                            onAutoOpenHandled = { autoOpenReminder = false },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    } else {
                                                        MaintenanceScreen(
                                                            state = state,
                                                            dateFormat = dateFormat,
                                                            onAddRecord = vm::addMaintenanceRecord,
                                                            onUpdateRecord = vm::updateMaintenanceRecord,
                                                            onDeleteRecord = vm::deleteMaintenanceRecord,
                                                            onAddCategory = vm::addMaintenanceCategory,
                                                            onUpdateCategory = vm::updateMaintenanceCategory,
                                                            onDeleteCategory = vm::deleteMaintenanceCategory,
                                                            onSetInterval = vm::setMaintenanceInterval,
                                                            onResetInterval = vm::resetMaintenanceInterval,
                                                            autoOpenAdd = autoOpenMaintenance,
                                                            onAutoOpenHandled = { autoOpenMaintenance = false },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                                MoreDestination.TRIPS -> TripsScreen(
                                                    state = state,
                                                    dateFormat = dateFormat,
                                                    onAddTrip = vm::addTrip,
                                                    onUpdateTrip = vm::updateTrip,
                                                    onDeleteTrip = vm::deleteTrip,
                                                    onAddExpense = vm::addExpenses,
                                                    openTripRequest = tripOpenRequest,
                                                    onOpenTripHandled = { tripOpenRequest = 0L },
                                                    onLinkItems = vm::linkToTrip,
                                                    onUnlink = vm::unlinkFromTrip,
                                                    autoOpenAdd = autoOpenTrip,
                                                    onAutoOpenHandled = { autoOpenTrip = false },
                                                    onDetailOpenChange = { tripDetailOpen = it }
                                                )
                                                MoreDestination.VEHICLE -> VehicleScreen(
                                                    activeVehicleId = state.activeVehicleId,
                                                    profile = state.carProfile,
                                                    dateFormat = dateFormat,
                                                    onAddVehicle = vm::addVehicleByName,
                                                    onSaveProfile = vm::saveCarProfile
                                                )
                                                MoreDestination.DOCUMENTS -> {
                                                    val documentMessage by vm.documentMessage.collectAsState()
                                                    DocumentsScreen(
                                                        state = state,
                                                        dateFormat = dateFormat,
                                                        message = documentMessage,
                                                        onMessageShown = vm::clearDocumentMessage,
                                                        onSave = vm::saveDocument,
                                                        onDelete = vm::deleteDocument,
                                                        autoOpenAdd = autoOpenDocument,
                                                        onAutoOpenHandled = { autoOpenDocument = false }
                                                    )
                                                }
                                                MoreDestination.VALUE -> DepreciationScreen(
                                                    state = state,
                                                    onSave = vm::saveDepreciation,
                                                    onReset = vm::resetDepreciation,
                                                    costOptions = vm.getCostOptions(state.activeVehicleId),
                                                    onUpdateCostOptions = { opts -> vm.updateCostOptions(state.activeVehicleId, opts) }
                                                )
                                                MoreDestination.SETTINGS -> SettingsScreen(
                                                    vehicles = state.vehicles,
                                                    activeVehicleId = state.activeVehicleId,
                                                    profile = state.carProfile,
                                                    themeMode = themeMode,
                                                    colorScheme = colorScheme,
                                                    textSize = textSize,
                                                    autoBackupEnabled = autoBackupEnabled,
                                                    autoBackupUri = autoBackupUri,
                                                    backupStatus = backupStatus,
                                                    lastBackupMs = lastBackupMs,
                                                    lastBackupError = lastBackupError,
                                                    appLockEnabled = appLockEnabled,
                                                    onSetAppLockEnabled = vm::setAppLockEnabled,
                                                    onExportPdf = vm::exportPdfReport,
                                                    onSetVehicleArchived = vm::setVehicleArchived,
                                                    onSetThemeMode = vm::setThemeMode,
                                                    onSetColorScheme = vm::setColorScheme,
                                                    onSetTextSize = vm::setTextSize,
                                                    onSetEconomyUnit = vm::setEconomyUnit,
                                                    onSetNumberStyle = vm::setNumberStyle,
                                                    onSetAutoBackupEnabled = vm::setAutoBackupEnabled,
                                                    onRegisterAutoBackupUri = vm::registerAutoBackupUri,
                                                    onExportBackupUri = vm::exportBackupToUri,
                                                    onRestoreBackupUri = vm::restoreBackupFromUri,
                                                    onImportCsvUri = vm::importCsvFromUri,
                                                    onGetCsvExport = vm::getCsvExportText,
                                                    globalDepreciation = globalDepreciation,
                                                    onSaveGlobalDepreciation = vm::saveGlobalDepreciation
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingAction = intent.getStringExtra(EXTRA_QUICK_ACTION)
    }

    override fun onStop() {
        super.onStop()
        lastStopElapsed = SystemClock.elapsedRealtime()
        runCatching { com.carcoststats.app.widget.QuickAddWidgetProvider.refresh(applicationContext) }
    }

    override fun onStart() {
        super.onStart()
        if (lastStopElapsed > 0L &&
            SystemClock.elapsedRealtime() - lastStopElapsed > LOCK_GRACE_MS &&
            AppLock.isEnabled(this) && AppLock.canAuthenticate(this)
        ) {
            locked = true
        }
    }

    private fun promptUnlock() {
        if (promptShowing) return
        promptShowing = true
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    promptShowing = false
                    locked = false
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    promptShowing = false
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock My Car Companion")
            .setAllowedAuthenticators(AppLock.authenticators())
            .apply { if (Build.VERSION.SDK_INT < 30) setNegativeButtonText("Cancel") }
            .build()
        prompt.authenticate(info)
    }

    companion object {
        const val EXTRA_QUICK_ACTION = "quick_action"
        const val ACTION_ADD_FUEL = "add_fuel"
        const val ACTION_ADD_EXPENSE = "add_expense"
        const val ACTION_OPEN_REMINDERS = "open_reminders"
        private const val LOCK_GRACE_MS = 30_000L
    }
}

private data class MoreMenuItem(
    val dest: MoreDestination,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
private fun MoreHubScreen(
    reminderCount: Int,
    tripCount: Int,
    documentCount: Int,
    vehicleName: String,
    onSelect: (MoreDestination) -> Unit
) {
    val items = remember(reminderCount, tripCount, documentCount, vehicleName) {
        listOf(
            MoreMenuItem(MoreDestination.MAINTENANCE, "Maintenance & Reminders", "$reminderCount active reminders", Icons.Default.Build),
            MoreMenuItem(MoreDestination.TRIPS, "Trips", "$tripCount recorded trips", Icons.Default.Place),
            MoreMenuItem(MoreDestination.DOCUMENTS, "Documents", "$documentCount saved documents", Icons.Default.Description),
            MoreMenuItem(MoreDestination.VEHICLE, "Garage & Vehicle", vehicleName, Icons.Default.DirectionsCar),
            MoreMenuItem(MoreDestination.VALUE, "Value & Depreciation", "Resale & total ownership cost", Icons.AutoMirrored.Filled.TrendingDown),
            MoreMenuItem(MoreDestination.SETTINGS, "Reports, Export & Settings", "PDF, CSV, backup, theme & lock", Icons.Default.Settings)
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = AppSpacing.ScreenHorizontal),
        contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)
    ) {
        items(items, key = { it.dest.name }) { item ->
            FlatCard(modifier = Modifier.fillMaxWidth().clickable { onSelect(item.dest) }) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Home-screen "+" button: one calm FAB that opens a short sheet with Fuel, Expense and Trip. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedDialFab(
    open: Boolean,
    onToggle: () -> Unit,
    onFuel: () -> Unit,
    onExpense: () -> Unit,
    onTrip: () -> Unit
) {
    FloatingActionButton(onClick = onToggle) {
        Icon(Icons.Default.Add, contentDescription = "Quick add")
    }
    if (open) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = onToggle) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
                listOf(
                    Triple("Fuel fill-up", Icons.Default.LocalGasStation, onFuel),
                    Triple("Expense", Icons.Default.Build, onExpense),
                    Triple("Trip", Icons.Default.DirectionsCar, onTrip)
                ).forEach { (label, icon, action) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = action).padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
