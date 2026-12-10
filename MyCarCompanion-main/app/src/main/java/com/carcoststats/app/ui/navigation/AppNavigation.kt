package com.carcoststats.app.ui.navigation

import com.carcoststats.app.ui.common.rememberFuelWords
import com.carcoststats.app.ui.common.LocalFuelWords
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carcoststats.app.data.model.AppThemeMode
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.orderVehiclesLastUsedFirst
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
    val vmFactory = remember(context) { (context.applicationContext as CarApp).container.viewModelFactory }
    val dashboardVm: DashboardViewModel = viewModel(factory = vmFactory)
    val fuelVm: FuelViewModel = viewModel(factory = vmFactory)
    val expensesVm: ExpensesViewModel = viewModel(factory = vmFactory)
    val tripsVm: TripsViewModel = viewModel(factory = vmFactory)
    val depreciationVm: DepreciationViewModel = viewModel(factory = vmFactory)
    val maintenanceVm: MaintenanceViewModel = viewModel(factory = vmFactory)
    val remindersVm: RemindersViewModel = viewModel(factory = vmFactory)
    val vehicleVm: VehicleViewModel = viewModel(factory = vmFactory)
    val settingsVm: SettingsViewModel = viewModel(factory = vmFactory)

    val state by dashboardVm.uiState.collectAsState()
    val dateFormat by dashboardVm.dateFormat.collectAsState()
    val heroRange by dashboardVm.heroRange.collectAsState()
    val monthlyBudgets by dashboardVm.monthlyBudgets.collectAsState()
    val setupCardDismissed by dashboardVm.setupCardDismissed.collectAsState()
    val startupError by dashboardVm.startupError.collectAsState()
    val tlSearchExpanded by dashboardVm.timelineSearchExpanded.collectAsState()
    val tlQuery by dashboardVm.timelineQuery.collectAsState()
    val fuelSearchExpanded by fuelVm.searchExpanded.collectAsState()
    val fuelQuery by fuelVm.query.collectAsState()
    val expSearchExpanded by expensesVm.searchExpanded.collectAsState()
    val expQuery by expensesVm.query.collectAsState()
    val lastSpeedDialAction by dashboardVm.lastSpeedDialAction.collectAsState()
    val recentVehicleIds by vehicleVm.recentVehicleIds.collectAsState()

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
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = if (event.pluralRes != 0) {
                    context.resources.getQuantityString(event.pluralRes, event.count, event.count)
                } else {
                    context.getString(event.messageRes)
                },
                actionLabel = context.getString(R.string.nav_undo),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) event.undo()
        }
    }

    // A section that failed to load would otherwise look like empty data; tell the person once per distinct failure set.
    LaunchedEffect(state.loadWarnings) {
        if (state.loadWarnings.isNotEmpty()) {
            snackbarHostState.showSnackbar(
                message = context.getString(R.string.nav_data_partial),
                duration = SnackbarDuration.Long
            )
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
            stringResource(R.string.nav_autobackup_off)
        lastBackupError != null ->
            stringResource(R.string.nav_autobackup_failing, lastBackupError.orEmpty())
        lastBackupMs > 0L && System.currentTimeMillis() - lastBackupMs > 30L * 24 * 60 * 60 * 1000 ->
            stringResource(R.string.nav_autobackup_stale)
        else -> null
    }

    CarCostStatsTheme(darkTheme = useDarkTheme, colorScheme = colorScheme, textSize = textSize) {
    CompositionLocalProvider(LocalFuelWords provides rememberFuelWords(state.carProfile.fuelType)) {
        val navState = rememberNavigationState()
        val actions = remember(navState) { NavigationActions(navState) }

        BackHandler(enabled = navState.canNavigateBack) {
            actions.navigateBack()
        }

        if (navState.expenseRequest == ExpenseRequest.AddOverlay && state.hasVehicles) {
            ExpenseEntryHost(
                state = state,
                dateFormat = dateFormat,
                defaultTripId = activeTripId(state.trips, autoTripId),
                onAdd = { expensesVm.addExpenses(it); navState.expenseRequest = ExpenseRequest.None },
                onDismiss = { navState.expenseRequest = ExpenseRequest.None }
            )
        }
        val editingBillId = (navState.expenseRequest as? ExpenseRequest.EditBill)?.billId.orEmpty()
        if (editingBillId.isNotBlank() && state.hasVehicles) {
            val billLogs = state.expenseLogs.filter { it.billId == editingBillId }
            if (billLogs.isNotEmpty()) {
                ExpenseEntryHost(
                    state = state,
                    dateFormat = dateFormat,
                    defaultTripId = activeTripId(state.trips, autoTripId),
                    existingBill = billLogs,
                    onAdd = { updated ->
                        expensesVm.saveBillChanges(billLogs.map { it.id }, updated)
                        navState.expenseRequest = ExpenseRequest.None
                    },
                    onDismiss = { navState.expenseRequest = ExpenseRequest.None }
                )
            } else {
                navState.expenseRequest = ExpenseRequest.None
            }
        }
        if (navState.fuelRequest == FuelRequest.AddOverlay && state.hasVehicles) {
            var fuelTripId by remember { mutableStateOf(activeTripId(state.trips, autoTripId)) }
            AddEditFuelDialog(
                existing = null,
                currencySymbol = state.carProfile.currencySymbol,
                dateFormat = dateFormat,
                lastOdometer = state.stats.currentOdometerKm,
                allLogs = state.fuelLogs.map { it.log },
                avgPrice = state.stats.avgPricePerLiter,
                kmPerDay = state.kmPerDay,
                onDismiss = { navState.fuelRequest = FuelRequest.None },
                onSave = { log ->
                    fuelVm.addFuelEntry(log, fuelTripId)
                    navState.fuelRequest = FuelRequest.None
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
                    title = { Text(stringResource(R.string.nav_encrypted_backup)) },
                    text = {
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            label = { Text(stringResource(R.string.nav_enter_passphrase)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation()
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { settingsVm.submitRestorePassphrase(pass) },
                            enabled = pass.isNotEmpty()
                        ) { Text(stringResource(R.string.nav_decrypt)) }
                    },
                    dismissButton = {
                        TextButton(onClick = settingsVm::dismissPasswordPrompt) { Text(stringResource(R.string.common_cancel)) }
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
                    Text(stringResource(R.string.nav_app_locked), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onPromptUnlock) { Text(stringResource(R.string.nav_unlock)) }
                }
            }
        } else if (!state.isLoaded && startupError == null) {
            // First database read still running: show an empty background instead of the onboarding screen.
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
        } else if (!state.hasVehicles) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge) },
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
            val switcherVehicles = remember(state.vehicles, state.activeVehicleId, recentVehicleIds) {
                orderVehiclesLastUsedFirst(
                    state.vehicles.filter { !it.isArchived || it.id == state.activeVehicleId },
                    state.activeVehicleId,
                    recentVehicleIds
                )
            }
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
                                        tab.displayIcon(selected),
                                        contentDescription = tab.displayLabel(),
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        tab.displayLabel(),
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
                                        if (navState.currentTab == AppTab.MORE) navState.moreDestination.displayTitle() else navState.currentTab.displayLabel(),
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            navigationIcon = {
                                if (navState.isMoreSubPage) {
                                    IconButton(onClick = { actions.navigateBack() }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.costs_back))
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
                                if (navState.currentTab == AppTab.TIMELINE || navState.currentTab == AppTab.FUEL || navState.currentTab == AppTab.COSTS) {
                                    val searchActive = when (navState.currentTab) {
                                        AppTab.TIMELINE -> tlSearchExpanded || tlQuery.isNotEmpty()
                                        AppTab.FUEL -> fuelSearchExpanded || fuelQuery.isNotEmpty()
                                        AppTab.COSTS -> expSearchExpanded || expQuery.isNotEmpty()
                                        else -> false
                                    }
                                    IconButton(onClick = {
                                        when (navState.currentTab) {
                                            AppTab.TIMELINE -> dashboardVm.toggleTimelineSearch()
                                            AppTab.FUEL -> fuelVm.toggleSearch()
                                            AppTab.COSTS -> expensesVm.toggleSearch()
                                            else -> {}
                                        }
                                    }) {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = stringResource(R.string.filter_search),
                                            tint = if (searchActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                val careCount = remember(state) { state.attentionItems().size }
                                IconButton(onClick = { actions.openReminders() }) {
                                    BadgedBox(badge = {
                                        if (careCount > 0) Badge { Text(if (careCount > 9) "9+" else careCount.toString()) }
                                    }) {
                                        Icon(
                                            if (navState.currentTab == AppTab.MORE && navState.moreDestination == MoreDestination.MAINTENANCE && navState.remindersSection == 0) Icons.Default.Notifications else Icons.Outlined.Notifications,
                                            contentDescription = if (careCount > 0) pluralStringResource(R.plurals.nav_reminders_attention, careCount, careCount) else stringResource(R.string.nav_reminders)
                                        )
                                    }
                                }
                                if (!(navState.currentTab == AppTab.MORE && navState.moreDestination == MoreDestination.SETTINGS)) {
                                    IconButton(onClick = { actions.openMore(MoreDestination.SETTINGS) }) {
                                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_reports_settings))
                                    }
                                }
                            },
                            colors = topBarColors
                        )
                    },
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        val fabSpec: Pair<String, () -> Unit>? = when (navState.currentTab) {
                            AppTab.FUEL -> stringResource(if (DisplayUnits.fuelType.isElectric) R.string.nav_add_charge else R.string.nav_add_fuel_log) to { navState.fuelRequest = FuelRequest.AddInTab }
                            AppTab.COSTS -> stringResource(R.string.nav_add_cost) to { navState.expenseRequest = ExpenseRequest.AddInTab }
                            AppTab.MORE -> when (navState.moreDestination) {
                                MoreDestination.MAINTENANCE -> if (navState.remindersSection == 0) {
                                    stringResource(R.string.nav_add_reminder) to { navState.addRequest = AddRequest.Reminder }
                                } else {
                                    stringResource(R.string.nav_log_service) to { navState.addRequest = AddRequest.Maintenance }
                                }
                                MoreDestination.TRIPS -> if (!navState.tripDetailOpen) stringResource(R.string.nav_new_trip) to { navState.addRequest = AddRequest.Trip } else null
                                MoreDestination.DOCUMENTS -> stringResource(R.string.nav_add_document) to { navState.addRequest = AddRequest.Document }
                                else -> null
                            }
                            AppTab.DASHBOARD, AppTab.TIMELINE -> null
                        }
                        if (navState.currentTab == AppTab.DASHBOARD || navState.currentTab == AppTab.TIMELINE) {
                            SpeedDialFab(
                                open = navState.speedDialOpen,
                                onToggle = { navState.speedDialOpen = !navState.speedDialOpen },
                                lastAction = lastSpeedDialAction,
                                onFuel = {
                                    dashboardVm.recordSpeedDialAction(SpeedDialAction.FUEL)
                                    navState.speedDialOpen = false
                                    navState.fuelRequest = FuelRequest.AddOverlay
                                },
                                onExpense = {
                                    dashboardVm.recordSpeedDialAction(SpeedDialAction.EXPENSE)
                                    navState.speedDialOpen = false
                                    navState.expenseRequest = ExpenseRequest.AddOverlay
                                },
                                onTrip = {
                                    dashboardVm.recordSpeedDialAction(SpeedDialAction.TRIP)
                                    actions.openMore(MoreDestination.TRIPS)
                                    navState.addRequest = AddRequest.Trip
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
                                                tab.displayIcon(selected),
                                                contentDescription = tab.displayLabel(),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                tab.displayLabel(),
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
}
