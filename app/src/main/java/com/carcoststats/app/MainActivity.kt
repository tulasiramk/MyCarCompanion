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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carcoststats.app.data.AppThemeMode
import com.carcoststats.app.data.AttentionKind
import com.carcoststats.app.data.SetupStep
import com.carcoststats.app.security.AppLock
import com.carcoststats.app.ui.CarCostViewModel
import com.carcoststats.app.data.TimelineKind
import com.carcoststats.app.data.activeTripId
import com.carcoststats.app.data.attentionItems
import com.carcoststats.app.ui.screens.DashboardScreen
import com.carcoststats.app.ui.screens.AddEditFuelDialog
import com.carcoststats.app.ui.screens.ExpenseEntryHost
import com.carcoststats.app.ui.screens.TimelineScreen
import com.carcoststats.app.ui.screens.ExpensesScreen
import com.carcoststats.app.ui.screens.FirstVehicleOnboardingScreen
import com.carcoststats.app.ui.screens.FuelScreen
import com.carcoststats.app.ui.screens.DepreciationScreen
import com.carcoststats.app.ui.screens.DocumentsScreen
import com.carcoststats.app.ui.screens.MaintenanceScreen
import com.carcoststats.app.ui.screens.TripsScreen
import com.carcoststats.app.ui.screens.RemindersScreen
import com.carcoststats.app.ui.theme.SegmentedTabs
import com.carcoststats.app.ui.screens.RestorePreviewDialog
import com.carcoststats.app.ui.screens.SettingsScreen
import com.carcoststats.app.ui.screens.VehicleScreen
import com.carcoststats.app.ui.theme.CarCostStatsTheme
import com.carcoststats.app.ui.theme.MaxContentWidth
import com.carcoststats.app.ui.theme.VehicleSwitcher

enum class AppTab(
    val label: String,
    val icon: ImageVector,
    val iconSelected: ImageVector,
    /** False for screens reached from the top bar instead of the bottom bar. */
    val inBottomBar: Boolean = true
) {
    DASHBOARD("Home", Icons.Outlined.Dashboard, Icons.Default.Dashboard),
    FUEL("Fuel", Icons.Outlined.LocalGasStation, Icons.Default.LocalGasStation),
    EXPENSES("Costs", Icons.Outlined.Build, Icons.Default.Build),
    TIMELINE("Timeline", Icons.Outlined.History, Icons.Default.History),
    VEHICLE("Garage", Icons.Outlined.DirectionsCar, Icons.Default.DirectionsCar),
    /** Reminders and maintenance: opened with the bell in the top bar. */
    REMINDERS("Care", Icons.Outlined.Notifications, Icons.Default.Notifications, inBottomBar = false)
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

            // Wording and units (litres, kWh, kg) follow the vehicle on screen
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

            // Undo for deletes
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

            // Ask for notification permission once there is something to remind about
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
                    "Auto-backup is off. Turn it on in Settings (gear icon) so your data is saved to Google Drive after every change."
                lastBackupError != null ->
                    "Auto-backup is failing: $lastBackupError. It keeps retrying; make sure Google Drive is available."
                lastBackupMs > 0L && System.currentTimeMillis() - lastBackupMs > 30L * 24 * 60 * 60 * 1000 ->
                    "Your last backup was over 30 days ago. Open the app on Wi-Fi so it can sync."
                else -> null
            }

            CarCostStatsTheme(darkTheme = useDarkTheme, colorScheme = colorScheme, textSize = textSize) {
                var currentTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
                var serviceSection by rememberSaveable { mutableIntStateOf(0) }
                var remindersSection by rememberSaveable { mutableIntStateOf(0) }
                var garageSection by rememberSaveable { mutableIntStateOf(0) }
                var showSettings by rememberSaveable { mutableStateOf(false) }
                var speedDialOpen by remember { mutableStateOf(false) }
                var autoOpenFuel by remember { mutableStateOf(false) }
                var autoOpenExpense by remember { mutableStateOf(false) }
                // Home's + button adds a cost right where the person is, without switching tabs
                var homeExpenseOpen by remember { mutableStateOf(false) }
                var homeFuelOpen by remember { mutableStateOf(false) }
                // Where the back arrow of Care (the bell) returns to
                var careReturnTab by remember { mutableStateOf(AppTab.DASHBOARD) }
                // Taps on timeline rows: open that entry where it can be edited
                var fuelEditRequest by remember { mutableStateOf(0L) }
                var expenseEditRequest by remember { mutableStateOf(0L) }
                var billEditId by remember { mutableStateOf("") }
                var tripOpenRequest by remember { mutableStateOf(0L) }
                var autoOpenTrip by remember { mutableStateOf(false) }
                var tripDetailOpen by remember { mutableStateOf(false) }
                var autoOpenReminder by remember { mutableStateOf(false) }
                var autoOpenMaintenance by remember { mutableStateOf(false) }
                var autoOpenDocument by remember { mutableStateOf(false) }

                BackHandler(enabled = showSettings || speedDialOpen || currentTab == AppTab.REMINDERS) {
                    when {
                        speedDialOpen -> speedDialOpen = false
                        showSettings -> showSettings = false
                        else -> currentTab = careReturnTab.takeIf { it != AppTab.REMINDERS } ?: AppTab.DASHBOARD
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
                        showSettings = false
                        when (action) {
                            ACTION_ADD_FUEL -> {
                                currentTab = AppTab.FUEL
                                autoOpenFuel = true
                            }
                            ACTION_ADD_EXPENSE -> {
                                currentTab = AppTab.EXPENSES
                                serviceSection = 0
                                autoOpenExpense = true
                            }
                            ACTION_OPEN_REMINDERS -> {
                                careReturnTab = currentTab; currentTab = AppTab.REMINDERS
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
                                modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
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
                    Surface(modifier = Modifier.fillMaxSize()) {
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
                    Scaffold(
                        topBar = {
                            val switcherVehicles = state.vehicles.filter { !it.isArchived || it.id == state.activeVehicleId }
                            val onManageVehicles: () -> Unit = {
                                speedDialOpen = false
                                currentTab = AppTab.VEHICLE
                                garageSection = 0
                            }
                            TopAppBar(
                                title = {
                                    if (!showSettings && currentTab == AppTab.DASHBOARD) {
                                        VehicleSwitcher(
                                            vehicles = switcherVehicles,
                                            activeVehicleId = state.activeVehicleId,
                                            onSwitch = vm::switchVehicle,
                                            onManage = onManageVehicles,
                                            capsuleMode = true
                                        )
                                    } else {
                                        Text(
                                            when {
                                                showSettings -> "Settings"
                                                currentTab == AppTab.REMINDERS -> "Care"
                                                else -> currentTab.label
                                            },
                                            style = MaterialTheme.typography.titleLarge,
                                            maxLines = 1
                                        )
                                    }
                                },
                                navigationIcon = {
                                    if (showSettings || currentTab == AppTab.REMINDERS) {
                                        IconButton(onClick = {
                                            if (showSettings) showSettings = false
                                            else currentTab = careReturnTab.takeIf { it != AppTab.REMINDERS } ?: AppTab.DASHBOARD
                                        }) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                        }
                                    }
                                },
                                actions = {
                                    if (!showSettings) {
                                        if (currentTab != AppTab.DASHBOARD) {
                                            VehicleSwitcher(
                                                vehicles = switcherVehicles,
                                                activeVehicleId = state.activeVehicleId,
                                                onSwitch = vm::switchVehicle,
                                                onManage = onManageVehicles
                                            )
                                        }
                                        val careCount = remember(state) { state.attentionItems().size }
                                        IconButton(onClick = {
                                            speedDialOpen = false
                                            if (currentTab != AppTab.REMINDERS) careReturnTab = currentTab
                                            currentTab = AppTab.REMINDERS
                                        }) {
                                            BadgedBox(badge = {
                                                if (careCount > 0) Badge { Text(if (careCount > 9) "9+" else careCount.toString()) }
                                            }) {
                                                Icon(
                                                    if (currentTab == AppTab.REMINDERS) Icons.Default.Notifications else Icons.Outlined.Notifications,
                                                    contentDescription = if (careCount > 0) "Care: $careCount need attention" else "Care: reminders and maintenance"
                                                )
                                            }
                                        }
                                        IconButton(onClick = { speedDialOpen = false; showSettings = true }) {
                                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                                        }
                                    }
                                },
                                colors = topBarColors
                            )
                        },
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        floatingActionButton = {
                          if (!showSettings) {
                            val fabSpec: Pair<String, () -> Unit>? = when (currentTab) {
                                AppTab.FUEL -> "Add Fuel Log" to { autoOpenFuel = true }
                                AppTab.EXPENSES -> when {
                                    serviceSection == 0 -> "Add Expense" to { autoOpenExpense = true }
                                    !tripDetailOpen -> "New Trip" to { autoOpenTrip = true }
                                    else -> null
                                }
                                AppTab.REMINDERS -> if (remindersSection == 0) {
                                    "Add Reminder" to { autoOpenReminder = true }
                                } else {
                                    "Log Service" to { autoOpenMaintenance = true }
                                }
                                AppTab.VEHICLE -> if (garageSection == 1) {
                                    "Add Document" to { autoOpenDocument = true }
                                } else null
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
                                        currentTab = AppTab.EXPENSES
                                        serviceSection = 1
                                        autoOpenTrip = true
                                    }
                                )
                            }
                            fabSpec?.let { (label, onClick) ->
                                FloatingActionButton(onClick = onClick) {
                                    Icon(Icons.Default.Add, contentDescription = label)
                                }
                            }
                          }
                        },
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                AppTab.entries.filter { it.inBottomBar }.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentTab == tab,
                                        onClick = { currentTab = tab; showSettings = false; speedDialOpen = false },
                                        icon = { Icon(if (currentTab == tab) tab.iconSelected else tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)) }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        // Centre and cap the content width so tablets / landscape stay readable.
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Box(modifier = Modifier.fillMaxHeight().widthIn(max = MaxContentWidth)) {
                        if (showSettings) {
                            SettingsScreen(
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
                                modifier = Modifier.padding(innerPadding)
                            )
                        } else when (currentTab) {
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
                                            careReturnTab = currentTab; currentTab = AppTab.REMINDERS
                                            remindersSection = 0
                                        }
                                        AttentionKind.MAINTENANCE -> {
                                            careReturnTab = currentTab; currentTab = AppTab.REMINDERS
                                            remindersSection = 1
                                        }
                                        AttentionKind.DOCUMENT -> {
                                            currentTab = AppTab.VEHICLE
                                            garageSection = 1
                                        }
                                        AttentionKind.INSURANCE -> {
                                            currentTab = AppTab.VEHICLE
                                            garageSection = 0
                                        }
                                    }
                                },
                                onOpenTrips = {
                                    currentTab = AppTab.EXPENSES
                                    serviceSection = 1
                                },
                                onSetupStep = { step ->
                                    when (step) {
                                        SetupStep.PURCHASE, SetupStep.INSURANCE -> {
                                            currentTab = AppTab.VEHICLE
                                            garageSection = 0
                                        }
                                        SetupStep.FIRST_FUEL -> {
                                            currentTab = AppTab.FUEL
                                            autoOpenFuel = true
                                        }
                                        SetupStep.DOCUMENTS -> {
                                            currentTab = AppTab.VEHICLE
                                            garageSection = 1
                                            autoOpenDocument = true
                                        }
                                        SetupStep.REMINDERS -> {
                                            careReturnTab = currentTab; currentTab = AppTab.REMINDERS
                                            remindersSection = 0
                                            autoOpenReminder = true
                                        }
                                        SetupStep.BACKUP -> showSettings = true
                                    }
                                },
                                onOpenBackupSettings = { showSettings = true },
                                costOptions = vm.getCostOptions(state.activeVehicleId),
                                modifier = Modifier.padding(innerPadding)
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
                                onEditRequestHandled = { fuelEditRequest = 0L },
                                modifier = Modifier.padding(innerPadding)
                            )
                            AppTab.TIMELINE -> TimelineScreen(
                                state = state,
                                dateFormat = dateFormat,
                                onOpenBill = { billId -> billEditId = billId },
                                onOpen = { e ->
                                    when (e.kind) {
                                        TimelineKind.FUEL -> { fuelEditRequest = e.id; currentTab = AppTab.FUEL }
                                        TimelineKind.COST -> { expenseEditRequest = e.id; serviceSection = 0; currentTab = AppTab.EXPENSES }
                                        TimelineKind.TRIP -> { tripOpenRequest = e.id; serviceSection = 1; currentTab = AppTab.EXPENSES }
                                        TimelineKind.SERVICE -> {
                                            careReturnTab = AppTab.TIMELINE
                                            remindersSection = 1
                                            currentTab = AppTab.REMINDERS
                                        }
                                    }
                                },
                                modifier = Modifier.padding(innerPadding)
                            )
                            AppTab.EXPENSES -> {
                                Column(modifier = Modifier.padding(innerPadding)) {
                                    SegmentedTabs(
                                        titles = listOf("Expenses", "Trips"),
                                        selectedIndex = serviceSection,
                                        onSelect = { serviceSection = it },
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                    if (serviceSection == 0) {
                                        ExpensesScreen(
                                            state = state,
                                            dateFormat = dateFormat,
                                            onAddExpense = vm::addExpenses,
                                            defaultTripId = activeTripId(state.trips, autoTripId),
                                            editRequestId = expenseEditRequest,
                                            onEditRequestHandled = { expenseEditRequest = 0L },
                                            onUpdateExpense = vm::updateExpenseLog,
                                            onDeleteExpense = vm::deleteExpenseLog,
                                            autoOpenAdd = autoOpenExpense,
                                            onAutoOpenHandled = { autoOpenExpense = false },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        TripsScreen(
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
                                            onDetailOpenChange = { tripDetailOpen = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            AppTab.REMINDERS -> {
                                Column(modifier = Modifier.padding(innerPadding)) {
                                    SegmentedTabs(
                                        titles = listOf("Reminders", "Maintenance"),
                                        selectedIndex = remindersSection,
                                        onSelect = { remindersSection = it },
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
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
                            }
                            AppTab.VEHICLE -> {
                                val documentMessage by vm.documentMessage.collectAsState()
                                Column(modifier = Modifier.padding(innerPadding)) {
                                    SegmentedTabs(
                                        titles = listOf("Vehicle", "Documents", "Value"),
                                        selectedIndex = garageSection,
                                        onSelect = { garageSection = it },
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                    if (garageSection == 2) {
                                        DepreciationScreen(
                                            state = state,
                                            onSave = vm::saveDepreciation,
                                            onReset = vm::resetDepreciation,
                                            costOptions = vm.getCostOptions(state.activeVehicleId),
                                            onUpdateCostOptions = { opts -> vm.updateCostOptions(state.activeVehicleId, opts) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else if (garageSection == 1) {
                                        DocumentsScreen(
                                            state = state,
                                            dateFormat = dateFormat,
                                            message = documentMessage,
                                            onMessageShown = vm::clearDocumentMessage,
                                            onSave = vm::saveDocument,
                                            onDelete = vm::deleteDocument,
                                            autoOpenAdd = autoOpenDocument,
                                            onAutoOpenHandled = { autoOpenDocument = false },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else
                            VehicleScreen(
                                activeVehicleId = state.activeVehicleId,
                                profile = state.carProfile,
                                dateFormat = dateFormat,
                                onAddVehicle = vm::addVehicleByName,
                                onSaveProfile = vm::saveCarProfile,
                                modifier = Modifier.weight(1f)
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingAction = intent.getStringExtra(EXTRA_QUICK_ACTION)
    }

    override fun onStop() {
        super.onStop()
        lastStopElapsed = SystemClock.elapsedRealtime()
        // Keep the home-screen widget in step with what was just saved
        runCatching { com.carcoststats.app.widget.QuickAddWidgetProvider.refresh(applicationContext) }
    }

    override fun onStart() {
        super.onStart()
        // Re-lock after the app has been in the background for a while (the grace period keeps
        // system pickers such as the backup file chooser from triggering a lock).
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
