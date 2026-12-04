package com.carcoststats.app.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carcoststats.app.data.model.AppThemeMode
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.domain.costs.attentionItems
import com.carcoststats.app.domain.trips.activeTripId
import com.carcoststats.app.platform.app.CarApp
import com.carcoststats.app.ui.depreciation.DepreciationViewModel
import com.carcoststats.app.ui.expenses.ExpenseEntryHost
import com.carcoststats.app.ui.expenses.ExpensesViewModel
import com.carcoststats.app.ui.fuel.AddEditFuelDialog
import com.carcoststats.app.ui.fuel.FuelViewModel
import com.carcoststats.app.ui.home.DashboardViewModel
import com.carcoststats.app.ui.maintenance.MaintenanceViewModel
import com.carcoststats.app.ui.onboarding.FirstVehicleOnboardingScreen
import com.carcoststats.app.ui.reminders.RemindersViewModel
import com.carcoststats.app.ui.settings.RestorePreviewDialog
import com.carcoststats.app.ui.settings.SettingsViewModel
import com.carcoststats.app.ui.theme.CarCostStatsTheme
import com.carcoststats.app.ui.theme.VehicleSwitcher
import com.carcoststats.app.ui.theme.VehicleSwitcherMeta
import com.carcoststats.app.ui.trips.TripsViewModel
import com.carcoststats.app.ui.vehicle.VehicleViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    locked: Boolean,
    pendingAction: String?,
    onPendingActionConsumed: () -> Unit,
    onPromptUnlock: () -> Unit,
    onAppLockChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val dashboardVm: DashboardViewModel = viewModel()
    val fuelVm: FuelViewModel = viewModel()
    val expensesVm: ExpensesViewModel = viewModel()
    val tripsVm: TripsViewModel = viewModel()
    val depreciationVm: DepreciationViewModel = viewModel()
    val maintenanceVm: MaintenanceViewModel = viewModel()
    val remindersVm: RemindersViewModel = viewModel()
    val vehicleVm: VehicleViewModel = viewModel()
    val settingsVm: SettingsViewModel = viewModel()

    val state by dashboardVm.uiState.collectAsState()
    val dateFormat by dashboardVm.dateFormat.collectAsState()
    val heroRange by dashboardVm.heroRange.collectAsState()
    val monthlyBudgets by dashboardVm.monthlyBudgets.collectAsState()
    val setupCardDismissed by dashboardVm.setupCardDismissed.collectAsState()
    val startupError by dashboardVm.startupError.collectAsState()

    val themeMode by settingsVm.themeMode.collectAsState()
    val colorScheme by settingsVm.colorScheme.collectAsState()
    val textSize by settingsVm.textSize.collectAsState()
    val autoBackupEnabled by settingsVm.autoBackupEnabled.collectAsState()
    val autoBackupUri by settingsVm.autoBackupUri.collectAsState()
    val settingsBackupStatus by settingsVm.backupStatus.collectAsState()
    val lastBackupMs by settingsVm.lastBackupMs.collectAsState()
    val lastBackupError by settingsVm.lastBackupError.collectAsState()
    val appLockEnabled by settingsVm.appLockEnabled.collectAsState()
    val pendingRestore by settingsVm.pendingRestore.collectAsState()
    val passwordPromptUri by settingsVm.passwordPromptUri.collectAsState()

    val autoTripId by tripsVm.autoTripId.collectAsState()
    val globalDepreciation by depreciationVm.globalDepreciation.collectAsState()

    val backupStatus = settingsBackupStatus ?: startupError

    SideEffect { DisplayUnits.fuelType = state.carProfile.fuelType }
    LaunchedEffect(appLockEnabled) { onAppLockChanged(appLockEnabled) }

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
        dashboardVm.undoEvents.collect { event ->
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
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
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
        val navState = rememberNavigationState()
        val actions = remember(navState) { NavigationActions(navState) }

        BackHandler(enabled = navState.speedDialOpen || navState.isMoreSubPage) {
            actions.navigateBack()
        }

        if (navState.homeExpenseOpen && state.hasVehicles) {
            ExpenseEntryHost(
                state = state,
                dateFormat = dateFormat,
                defaultTripId = activeTripId(state.trips, autoTripId),
                onAdd = { expensesVm.addExpenses(it); navState.homeExpenseOpen = false },
                onDismiss = { navState.homeExpenseOpen = false }
            )
        }
        if (navState.billEditId.isNotBlank() && state.hasVehicles) {
            val billLogs = state.expenseLogs.filter { it.billId == navState.billEditId }
            if (billLogs.isNotEmpty()) {
                ExpenseEntryHost(
                    state = state,
                    dateFormat = dateFormat,
                    defaultTripId = activeTripId(state.trips, autoTripId),
                    existingBill = billLogs,
                    onAdd = { updated ->
                        expensesVm.saveBillChanges(billLogs.map { it.id }, updated)
                        navState.billEditId = ""
                    },
                    onDismiss = { navState.billEditId = "" }
                )
            } else {
                navState.billEditId = ""
            }
        }
        if (navState.homeFuelOpen && state.hasVehicles) {
            var fuelTripId by remember { mutableStateOf(activeTripId(state.trips, autoTripId)) }
            AddEditFuelDialog(
                existing = null,
                currencySymbol = state.carProfile.currencySymbol,
                dateFormat = dateFormat,
                lastOdometer = state.stats.currentOdometerKm,
                allLogs = state.fuelLogs.map { it.log },
                avgPrice = state.stats.avgPricePerLiter,
                onDismiss = { navState.homeFuelOpen = false },
                onSave = { date, odo, liters, cost, fullTank, station, notes, receipt ->
                    fuelVm.addFuelLog(date, odo, liters, cost, fullTank, station, notes, receipt, fuelTripId)
                    navState.homeFuelOpen = false
                },
                trips = state.trips,
                tripId = fuelTripId,
                onTripChange = { fuelTripId = it }
            )
        }

        LaunchedEffect(pendingAction, state.hasVehicles, locked) {
            if (pendingAction != null && state.hasVehicles && !locked) {
                actions.handleQuickAction(pendingAction)
                onPendingActionConsumed()
            }
        }

        var crashText by remember {
            mutableStateOf(
                runCatching {
                    File(context.filesDir, CarApp.CRASH_FILE).takeIf { it.exists() }?.readText()
                }.getOrNull()
            )
        }
        val clipboard = LocalClipboardManager.current
        crashText?.let { text ->
            AlertDialog(
                onDismissRequest = {
                    File(context.filesDir, CarApp.CRASH_FILE).delete()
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
                    Button(onClick = { clipboard.setText(AnnotatedString(text)) }) { Text("Copy error") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        File(context.filesDir, CarApp.CRASH_FILE).delete()
                        crashText = null
                    }) { Text("Dismiss") }
                }
            )
        }

        if (!locked) {
            pendingRestore?.let { pending ->
                RestorePreviewDialog(
                    pending = pending,
                    onConfirm = settingsVm::confirmRestore,
                    onCancel = settingsVm::cancelRestore
                )
            }
            if (passwordPromptUri != null) {
                var pass by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = settingsVm::dismissPasswordPrompt,
                    title = { Text("Encrypted Backup") },
                    text = {
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            label = { Text("Enter passphrase") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation()
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { settingsVm.submitRestorePassphrase(pass) },
                            enabled = pass.isNotEmpty()
                        ) { Text("Decrypt") }
                    },
                    dismissButton = {
                        TextButton(onClick = settingsVm::dismissPasswordPrompt) { Text("Cancel") }
                    }
                )
            }
        }

        val topBarColors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )

        if (locked) {
            LaunchedEffect(Unit) { onPromptUnlock() }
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
                    Button(onClick = onPromptUnlock) { Text("Unlock") }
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
                    onCreateVehicle = vehicleVm::addVehicle,
                    onRestoreBackupUri = settingsVm::restoreAndLinkBackup,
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
            val onManageVehicles: () -> Unit = { actions.openMore(MoreDestination.VEHICLE) }

            Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = navState.currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { actions.selectTab(tab) },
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
                                if (navState.currentTab == AppTab.DASHBOARD) {
                                    VehicleSwitcher(
                                        vehicles = switcherVehicles,
                                        activeVehicleId = state.activeVehicleId,
                                        onSwitch = vehicleVm::switchVehicle,
                                        onManage = onManageVehicles,
                                        capsuleMode = true,
                                        vehicleMeta = switcherMeta
                                    )
                                } else {
                                    Text(
                                        if (navState.currentTab == AppTab.MORE) navState.moreDestination.title else navState.currentTab.label,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            navigationIcon = {
                                if (navState.isMoreSubPage) {
                                    IconButton(onClick = { navState.moreDestination = MoreDestination.HUB }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to More")
                                    }
                                }
                            },
                            actions = {
                                if (navState.currentTab != AppTab.DASHBOARD) {
                                    VehicleSwitcher(
                                        vehicles = switcherVehicles,
                                        activeVehicleId = state.activeVehicleId,
                                        onSwitch = vehicleVm::switchVehicle,
                                        onManage = onManageVehicles,
                                        vehicleMeta = switcherMeta
                                    )
                                }
                                val careCount = remember(state) { state.attentionItems().size }
                                IconButton(onClick = { actions.openReminders() }) {
                                    BadgedBox(badge = {
                                        if (careCount > 0) Badge { Text(if (careCount > 9) "9+" else careCount.toString()) }
                                    }) {
                                        Icon(
                                            if (navState.currentTab == AppTab.MORE && navState.moreDestination == MoreDestination.MAINTENANCE && navState.remindersSection == 0) Icons.Default.Notifications else Icons.Outlined.Notifications,
                                            contentDescription = if (careCount > 0) "Reminders: $careCount need attention" else "Reminders"
                                        )
                                    }
                                }
                                IconButton(onClick = { actions.openMore(MoreDestination.SETTINGS) }) {
                                    Icon(Icons.Default.Settings, contentDescription = "Reports & Settings")
                                }
                            },
                            colors = topBarColors
                        )
                    },
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        val fabSpec: Pair<String, () -> Unit>? = when (navState.currentTab) {
                            AppTab.FUEL -> "Add Fuel Log" to { navState.autoOpenFuel = true }
                            AppTab.COSTS -> "Add Cost" to { navState.autoOpenExpense = true }
                            AppTab.MORE -> when (navState.moreDestination) {
                                MoreDestination.MAINTENANCE -> if (navState.remindersSection == 0) {
                                    "Add Reminder" to { navState.autoOpenReminder = true }
                                } else {
                                    "Log Service" to { navState.autoOpenMaintenance = true }
                                }
                                MoreDestination.TRIPS -> if (!navState.tripDetailOpen) "New Trip" to { navState.autoOpenTrip = true } else null
                                MoreDestination.DOCUMENTS -> "Add Document" to { navState.autoOpenDocument = true }
                                else -> null
                            }
                            AppTab.DASHBOARD, AppTab.TIMELINE -> null
                        }
                        if (navState.currentTab == AppTab.DASHBOARD || navState.currentTab == AppTab.TIMELINE) {
                            SpeedDialFab(
                                open = navState.speedDialOpen,
                                onToggle = { navState.speedDialOpen = !navState.speedDialOpen },
                                onFuel = {
                                    navState.speedDialOpen = false
                                    navState.homeFuelOpen = true
                                },
                                onExpense = {
                                    navState.speedDialOpen = false
                                    navState.homeExpenseOpen = true
                                },
                                onTrip = {
                                    actions.openMore(MoreDestination.TRIPS)
                                    navState.autoOpenTrip = true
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
                                    val selected = navState.currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { actions.selectTab(tab) },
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
                    AppNavGraph(
                        navState = navState,
                        actions = actions,
                        state = state,
                        dateFormat = dateFormat,
                        heroRange = heroRange,
                        backupWarning = backupWarning,
                        monthlyBudgets = monthlyBudgets,
                        autoTripId = autoTripId,
                        autoBackupEnabled = autoBackupEnabled,
                        autoBackupUri = autoBackupUri,
                        backupStatus = backupStatus,
                        lastBackupMs = lastBackupMs,
                        lastBackupError = lastBackupError,
                        appLockEnabled = appLockEnabled,
                        setupCardDismissed = setupCardDismissed,
                        themeMode = themeMode,
                        colorScheme = colorScheme,
                        textSize = textSize,
                        globalDepreciation = globalDepreciation,
                        dashboardVm = dashboardVm,
                        fuelVm = fuelVm,
                        expensesVm = expensesVm,
                        tripsVm = tripsVm,
                        depreciationVm = depreciationVm,
                        maintenanceVm = maintenanceVm,
                        remindersVm = remindersVm,
                        vehicleVm = vehicleVm,
                        settingsVm = settingsVm,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
