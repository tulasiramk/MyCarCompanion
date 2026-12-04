package com.carcoststats.app.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.catalogue.NewExpense
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.AppColorScheme
import com.carcoststats.app.data.model.AppTextSize
import com.carcoststats.app.data.model.AppThemeMode
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.DisplayUnits
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.domain.costs.TimelineKind
import com.carcoststats.app.domain.depreciation.GlobalDepreciationSettings
import com.carcoststats.app.domain.trips.activeTripId
import com.carcoststats.app.ui.depreciation.DepreciationScreen
import com.carcoststats.app.ui.depreciation.DepreciationViewModel
import com.carcoststats.app.ui.documents.DocumentsScreen
import com.carcoststats.app.ui.expenses.ExpensesScreen
import com.carcoststats.app.ui.expenses.ExpensesViewModel
import com.carcoststats.app.ui.fuel.FuelScreen
import com.carcoststats.app.ui.fuel.FuelViewModel
import com.carcoststats.app.ui.home.DashboardScreen
import com.carcoststats.app.ui.home.DashboardViewModel
import com.carcoststats.app.ui.home.TimelineScreen
import com.carcoststats.app.ui.maintenance.MaintenanceScreen
import com.carcoststats.app.ui.maintenance.MaintenanceViewModel
import com.carcoststats.app.ui.reminders.RemindersScreen
import com.carcoststats.app.ui.reminders.RemindersViewModel
import com.carcoststats.app.ui.settings.SettingsScreen
import com.carcoststats.app.ui.settings.SettingsViewModel
import com.carcoststats.app.ui.theme.AppSpacing
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.MaxContentWidth
import com.carcoststats.app.ui.theme.SegmentedTabs
import com.carcoststats.app.ui.trips.TripsScreen
import com.carcoststats.app.ui.trips.TripsViewModel
import com.carcoststats.app.ui.vehicle.VehicleScreen
import com.carcoststats.app.ui.vehicle.VehicleViewModel
import java.time.LocalDate

@Composable
fun AppNavGraph(
    navState: NavigationState,
    actions: NavigationActions,
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    heroRange: DateRange,
    backupWarning: String?,
    monthlyBudgets: Map<Long, Double>,
    autoTripId: Long,
    autoBackupEnabled: Boolean,
    autoBackupUri: String?,
    backupStatus: String?,
    lastBackupMs: Long,
    lastBackupError: String?,
    appLockEnabled: Boolean,
    setupCardDismissed: Boolean,
    themeMode: AppThemeMode,
    colorScheme: AppColorScheme,
    textSize: AppTextSize,
    globalDepreciation: GlobalDepreciationSettings,
    dashboardVm: DashboardViewModel,
    fuelVm: FuelViewModel,
    expensesVm: ExpensesViewModel,
    tripsVm: TripsViewModel,
    depreciationVm: DepreciationViewModel,
    maintenanceVm: MaintenanceViewModel,
    remindersVm: RemindersViewModel,
    vehicleVm: VehicleViewModel,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(modifier = Modifier.fillMaxHeight().widthIn(max = MaxContentWidth)) {
            Crossfade(
                targetState = navState.currentTab to navState.moreDestination,
                animationSpec = tween(durationMillis = 160),
                label = "main_nav_crossfade"
            ) { (tab, subDest) ->
                when (tab) {
                    AppTab.DASHBOARD -> DashboardScreen(
                        state = state,
                        dateFormat = dateFormat,
                        range = heroRange,
                        onRangeChange = dashboardVm::setHeroRange,
                        backupWarning = backupWarning,
                        monthlyBudget = monthlyBudgets[state.activeVehicleId] ?: 0.0,
                        onSetMonthlyBudget = { amount -> dashboardVm.setMonthlyBudget(state.activeVehicleId, amount) },
                        autoTripId = autoTripId,
                        onSetAutoTrip = tripsVm::setAutoTrip,
                        autoBackupOn = autoBackupEnabled && autoBackupUri != null,
                        showSetupCard = !setupCardDismissed,
                        onDismissSetupCard = dashboardVm::dismissSetupCard,
                        onOpenAttention = actions::openAttention,
                        onOpenTrips = { actions.openMore(MoreDestination.TRIPS) },
                        onSetupStep = actions::openSetupStep,
                        onOpenBackupSettings = { actions.openMore(MoreDestination.SETTINGS) },
                        costOptions = vehicleVm.getCostOptions(state.activeVehicleId)
                    )

                    AppTab.TIMELINE -> TimelineScreen(
                        state = state,
                        dateFormat = dateFormat,
                        onOpenBill = { billId -> navState.billEditId = billId },
                        onOpenAttention = actions::openAttention,
                        onDuplicate = { e ->
                            val todayStr = LocalDate.now().toString()
                            when (e.kind) {
                                TimelineKind.FUEL -> {
                                    state.fuelLogs.firstOrNull { it.log.id == e.id }?.log?.let { f ->
                                        fuelVm.addFuelEntry(
                                            f.copy(id = 0L, date = todayStr, receiptUri = ""),
                                            tripId = activeTripId(state.trips, autoTripId)
                                        )
                                    }
                                }
                                TimelineKind.COST -> {
                                    state.expenseLogs.firstOrNull { it.id == e.id }?.let { x ->
                                        expensesVm.addExpenses(
                                            listOf(
                                                NewExpense(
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
                                        maintenanceVm.addMaintenanceRecord(r.categoryId, todayStr, r.odometerKm, linkedCost, r.notes)
                                    }
                                }
                                else -> {}
                            }
                        },
                        onDelete = { e ->
                            when (e.kind) {
                                TimelineKind.FUEL -> fuelVm.deleteFuelLog(e.id)
                                TimelineKind.COST -> expensesVm.deleteExpenseLog(e.id)
                                TimelineKind.SERVICE -> state.maintenanceRecords.firstOrNull { it.id == e.id }?.let { maintenanceVm.deleteMaintenanceRecord(it) }
                                TimelineKind.DOCUMENT -> state.documents.firstOrNull { it.id == e.id }?.let { vehicleVm.deleteDocument(it) }
                                TimelineKind.TRIP -> tripsVm.deleteTrip(e.id)
                            }
                        },
                        onDeleteBill = { items ->
                            items.forEach { expensesVm.deleteExpenseLog(it.id) }
                        },
                        onOpen = actions::openTimelineEntry
                    )

                    AppTab.FUEL -> FuelScreen(
                        state = state,
                        dateFormat = dateFormat,
                        onAddFuel = fuelVm::addFuelEntry,
                        defaultTripId = activeTripId(state.trips, autoTripId),
                        onUpdateFuel = fuelVm::updateFuelLog,
                        onDeleteFuel = fuelVm::deleteFuelLog,
                        onImportFuelLogs = fuelVm::importPastedFuelLogs,
                        autoOpenAdd = navState.autoOpenFuel,
                        onAutoOpenHandled = { navState.autoOpenFuel = false },
                        editRequestId = navState.fuelEditRequest,
                        onEditRequestHandled = { navState.fuelEditRequest = 0L }
                    )

                    AppTab.COSTS -> ExpensesScreen(
                        state = state,
                        dateFormat = dateFormat,
                        onAddExpense = expensesVm::addExpenses,
                        defaultTripId = activeTripId(state.trips, autoTripId),
                        editRequestId = navState.expenseEditRequest,
                        onEditRequestHandled = { navState.expenseEditRequest = 0L },
                        onUpdateExpense = expensesVm::updateExpenseLog,
                        onDeleteExpense = expensesVm::deleteExpenseLog,
                        autoOpenAdd = navState.autoOpenExpense,
                        onAutoOpenHandled = { navState.autoOpenExpense = false }
                    )

                    AppTab.MORE -> when (subDest) {
                        MoreDestination.HUB -> MoreHubScreen(
                            reminderCount = state.reminders.size,
                            tripCount = state.trips.size,
                            documentCount = state.documents.size,
                            vehicleName = state.carProfile.name.ifBlank { stringResource(R.string.auto_default_car_name) },
                            onSelect = { navState.moreDestination = it }
                        )
                        MoreDestination.MAINTENANCE -> Column(modifier = Modifier.fillMaxSize()) {
                            SegmentedTabs(
                                titles = listOf(stringResource(R.string.nav_reminders), stringResource(R.string.nav_maintenance)),
                                selectedIndex = navState.remindersSection,
                                onSelect = { navState.remindersSection = it },
                                modifier = Modifier.padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp)
                            )
                            if (navState.remindersSection == 0) {
                                RemindersScreen(
                                    state = state,
                                    dateFormat = dateFormat,
                                    onAddReminder = remindersVm::addReminder,
                                    onUpdateReminder = remindersVm::updateReminder,
                                    onCompleteReminder = remindersVm::completeReminder,
                                    onDeleteReminder = remindersVm::deleteReminder,
                                    autoOpenAdd = navState.autoOpenReminder,
                                    onAutoOpenHandled = { navState.autoOpenReminder = false },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                MaintenanceScreen(
                                    state = state,
                                    dateFormat = dateFormat,
                                    onAddRecord = maintenanceVm::addMaintenanceRecord,
                                    onUpdateRecord = maintenanceVm::updateMaintenanceRecord,
                                    onDeleteRecord = maintenanceVm::deleteMaintenanceRecord,
                                    onAddCategory = maintenanceVm::addMaintenanceCategory,
                                    onUpdateCategory = maintenanceVm::updateMaintenanceCategory,
                                    onDeleteCategory = maintenanceVm::deleteMaintenanceCategory,
                                    onSetInterval = maintenanceVm::setMaintenanceInterval,
                                    onResetInterval = maintenanceVm::resetMaintenanceInterval,
                                    autoOpenAdd = navState.autoOpenMaintenance,
                                    onAutoOpenHandled = { navState.autoOpenMaintenance = false },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        MoreDestination.TRIPS -> TripsScreen(
                            state = state,
                            dateFormat = dateFormat,
                            onAddTrip = tripsVm::addTrip,
                            onUpdateTrip = tripsVm::updateTrip,
                            onDeleteTrip = tripsVm::deleteTrip,
                            onAddExpense = expensesVm::addExpenses,
                            openTripRequest = navState.tripOpenRequest,
                            onOpenTripHandled = { navState.tripOpenRequest = 0L },
                            onLinkItems = tripsVm::linkToTrip,
                            onUnlink = tripsVm::unlinkFromTrip,
                            autoOpenAdd = navState.autoOpenTrip,
                            onAutoOpenHandled = { navState.autoOpenTrip = false },
                            onDetailOpenChange = { navState.tripDetailOpen = it }
                        )
                        MoreDestination.VEHICLE -> VehicleScreen(
                            activeVehicleId = state.activeVehicleId,
                            profile = state.carProfile,
                            vehicles = state.vehicles,
                            dateFormat = dateFormat,
                            onAddVehicle = vehicleVm::addVehicleByName,
                            onSaveProfile = vehicleVm::saveCarProfile,
                            onSetVehicleArchived = vehicleVm::setVehicleArchived
                        )
                        MoreDestination.DOCUMENTS -> {
                            val documentMessage by vehicleVm.documentMessage.collectAsState()
                            DocumentsScreen(
                                state = state,
                                dateFormat = dateFormat,
                                message = documentMessage,
                                onMessageShown = vehicleVm::clearDocumentMessage,
                                onSave = vehicleVm::saveDocument,
                                onDelete = vehicleVm::deleteDocument,
                                autoOpenAdd = navState.autoOpenDocument,
                                onAutoOpenHandled = { navState.autoOpenDocument = false }
                            )
                        }
                        MoreDestination.VALUE -> DepreciationScreen(
                            state = state,
                            onSave = depreciationVm::saveDepreciation,
                            onReset = depreciationVm::resetDepreciation,
                            costOptions = vehicleVm.getCostOptions(state.activeVehicleId),
                            onUpdateCostOptions = { opts -> vehicleVm.updateCostOptions(state.activeVehicleId, opts) }
                        )
                        MoreDestination.SETTINGS -> SettingsScreen(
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
                            onSetAppLockEnabled = settingsVm::setAppLockEnabled,
                            onExportPdf = settingsVm::exportPdfReport,
                            onSetThemeMode = settingsVm::setThemeMode,
                            onSetColorScheme = settingsVm::setColorScheme,
                            onSetTextSize = settingsVm::setTextSize,
                            onSetCurrency = settingsVm::setCurrency,
                            onSetEconomyUnit = settingsVm::setEconomyUnit,
                            onSetNumberStyle = settingsVm::setNumberStyle,
                            onSetAutoBackupEnabled = settingsVm::setAutoBackupEnabled,
                            onRegisterAutoBackupUri = settingsVm::registerAutoBackupUri,
                            onExportBackupUri = settingsVm::exportBackupToUri,
                            onRestoreBackupUri = settingsVm::restoreBackupFromUri,
                            onImportCsvUri = settingsVm::importCsvFromUri,
                            onGetCsvExport = settingsVm::getCsvExportText,
                            globalDepreciation = globalDepreciation,
                            onSaveGlobalDepreciation = depreciationVm::saveGlobalDepreciation
                        )
                    }
                }
            }
        }
    }
}

private data class MoreMenuItem(
    val dest: MoreDestination,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
internal fun MoreHubScreen(
    reminderCount: Int,
    tripCount: Int,
    documentCount: Int,
    vehicleName: String,
    onSelect: (MoreDestination) -> Unit
) {
    val items = remember(reminderCount, tripCount, documentCount, vehicleName) {
        listOf(
            MoreMenuItem(MoreDestination.MAINTENANCE, stringResource(R.string.nav_maintenance_reminders), pluralStringResource(R.plurals.nav_active_reminders, reminderCount, reminderCount), Icons.Default.Build),
            MoreMenuItem(MoreDestination.TRIPS, stringResource(R.string.nav_trips), pluralStringResource(R.plurals.nav_recorded_trips, tripCount, tripCount), Icons.Default.Place),
            MoreMenuItem(MoreDestination.DOCUMENTS, stringResource(R.string.nav_documents), pluralStringResource(R.plurals.nav_saved_documents, documentCount, documentCount), Icons.Default.Description),
            MoreMenuItem(MoreDestination.VEHICLE, stringResource(R.string.nav_garage), vehicleName, Icons.Default.DirectionsCar),
            MoreMenuItem(MoreDestination.VALUE, stringResource(R.string.nav_value_depreciation), stringResource(R.string.nav_value_subtitle), Icons.AutoMirrored.Filled.TrendingDown),
            MoreMenuItem(MoreDestination.SETTINGS, stringResource(R.string.nav_settings), stringResource(R.string.nav_settings_subtitle), Icons.Default.Settings)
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
internal fun SpeedDialFab(
    open: Boolean,
    onToggle: () -> Unit,
    onFuel: () -> Unit,
    onExpense: () -> Unit,
    onTrip: () -> Unit
) {
    FloatingActionButton(onClick = onToggle) {
        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.nav_quick_add))
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = onToggle) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
                listOf(
                    Triple(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_tab_charge else R.string.nav_fuel_fillup), if (DisplayUnits.fuelType.isElectric) Icons.Default.EvStation else Icons.Default.LocalGasStation, onFuel),
                    Triple(stringResource(R.string.nav_expense), Icons.Default.Build, onExpense),
                    Triple(stringResource(R.string.nav_trip), Icons.Default.DirectionsCar, onTrip)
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
