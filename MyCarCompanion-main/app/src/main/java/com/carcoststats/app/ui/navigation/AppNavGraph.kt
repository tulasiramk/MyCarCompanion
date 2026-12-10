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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.carcoststats.app.domain.costs.AttentionItem
import com.carcoststats.app.domain.costs.AttentionKind
import com.carcoststats.app.domain.costs.AttentionSeverity
import com.carcoststats.app.domain.costs.TimelineKind
import com.carcoststats.app.domain.costs.attentionItems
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
import com.carcoststats.app.ui.home.NeedsAttentionScreen
import com.carcoststats.app.ui.home.TimelineScreen
import com.carcoststats.app.ui.maintenance.MaintenanceScreen
import com.carcoststats.app.ui.maintenance.MaintenanceViewModel
import com.carcoststats.app.ui.reminders.RemindersScreen
import com.carcoststats.app.ui.reminders.RemindersViewModel
import com.carcoststats.app.ui.settings.SettingsScreen
import com.carcoststats.app.ui.settings.SettingsViewModel
import com.carcoststats.app.ui.theme.AppRadius
import com.carcoststats.app.ui.theme.AppSpacing
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.MaxContentWidth
import com.carcoststats.app.ui.theme.SegmentedTabs
import com.carcoststats.app.ui.theme.SemanticTone
import com.carcoststats.app.ui.theme.StatusBadge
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
                    AppTab.DASHBOARD -> {
                        val allCatBudgets by dashboardVm.categoryBudgets.collectAsState()
                        val hideAmounts by dashboardVm.hideAmounts.collectAsState()
                        DashboardScreen(
                        state = state,
                        dateFormat = dateFormat,
                        range = heroRange,
                        onRangeChange = dashboardVm::setHeroRange,
                        backupWarning = backupWarning,
                        monthlyBudget = monthlyBudgets[state.activeVehicleId] ?: 0.0,
                        onSetMonthlyBudget = { amount -> dashboardVm.setMonthlyBudget(state.activeVehicleId, amount) },
                        categoryBudgets = allCatBudgets[state.activeVehicleId].orEmpty(),
                        onSetCategoryBudget = { cat, amt -> dashboardVm.setCategoryBudget(state.activeVehicleId, cat, amt) },
                        hideAmounts = hideAmounts,
                        onToggleHideAmounts = dashboardVm::toggleHideAmounts,
                        autoTripId = autoTripId,
                        onSetAutoTrip = tripsVm::setAutoTrip,
                        autoBackupOn = autoBackupEnabled && autoBackupUri != null,
                        showSetupCard = !setupCardDismissed,
                        onDismissSetupCard = dashboardVm::dismissSetupCard,
                        onOpenAttention = actions::openAttention,
                        onOpenTrips = { actions.openMore(MoreDestination.TRIPS) },
                        onSetupStep = actions::openSetupStep,
                        onOpenBackupSettings = { actions.openMore(MoreDestination.SETTINGS) },
                        onOpenFuelTab = { actions.selectTab(AppTab.FUEL) },
                        costOptions = vehicleVm.getCostOptions(state.activeVehicleId)
                    )
                    }

                    AppTab.TIMELINE -> {
                        val tlQuery by dashboardVm.timelineQuery.collectAsState()
                        val tlRange by dashboardVm.timelineRange.collectAsState()
                        val tlKinds by dashboardVm.timelineKinds.collectAsState()
                        val tlReceipt by dashboardVm.timelineOnlyWithReceipt.collectAsState()
                        val tlReview by dashboardVm.timelineOnlyNeedsReview.collectAsState()
                        val tlSort by dashboardVm.timelineSortOrder.collectAsState()
                        val tlSearchExp by dashboardVm.timelineSearchExpanded.collectAsState()
                        val tlFiltersExp by dashboardVm.timelineFiltersExpanded.collectAsState()
                        TimelineScreen(
                        state = state,
                        dateFormat = dateFormat,
                        onOpenBill = { billId -> navState.expenseRequest = ExpenseRequest.EditBill(billId) },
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
                        onOpen = actions::openTimelineEntry,
                        query = tlQuery,
                        onQueryChange = dashboardVm::setTimelineQuery,
                        range = tlRange,
                        onRangeChange = dashboardVm::setTimelineRange,
                        kinds = tlKinds,
                        onKindsChange = dashboardVm::setTimelineKinds,
                        onlyWithReceipt = tlReceipt,
                        onOnlyWithReceiptChange = dashboardVm::setTimelineOnlyWithReceipt,
                        onlyNeedsReview = tlReview,
                        onOnlyNeedsReviewChange = dashboardVm::setTimelineOnlyNeedsReview,
                        onClearTypeFilters = dashboardVm::clearTimelineFilters,
                        sortOrder = tlSort,
                        onSortOrderChange = dashboardVm::setTimelineSortOrder,
                        searchExpanded = tlSearchExp,
                        filtersExpanded = tlFiltersExp,
                        onToggleFilters = dashboardVm::toggleTimelineFilters
                    )
                    }

                    AppTab.FUEL -> {
                        val fuelQuery by fuelVm.query.collectAsState()
                        val fuelRange by fuelVm.range.collectAsState()
                        val fuelSort by fuelVm.sortOrder.collectAsState()
                        val fuelSearchExp by fuelVm.searchExpanded.collectAsState()
                        val fuelFiltersExp by fuelVm.filtersExpanded.collectAsState()
                        FuelScreen(
                        state = state,
                        dateFormat = dateFormat,
                        onAddFuel = fuelVm::addFuelEntry,
                        defaultTripId = activeTripId(state.trips, autoTripId),
                        onUpdateFuel = fuelVm::updateFuelLog,
                        onDeleteFuel = fuelVm::deleteFuelLog,
                        onImportFuelLogs = fuelVm::importPastedFuelLogs,
                        autoOpenAdd = navState.fuelRequest == FuelRequest.AddInTab,
                        onAutoOpenHandled = {
                            if (navState.fuelRequest == FuelRequest.AddInTab) navState.fuelRequest = FuelRequest.None
                        },
                        editRequestId = (navState.fuelRequest as? FuelRequest.Edit)?.id ?: 0L,
                        onEditRequestHandled = {
                            if (navState.fuelRequest is FuelRequest.Edit) navState.fuelRequest = FuelRequest.None
                        },
                        query = fuelQuery,
                        onQueryChange = fuelVm::setQuery,
                        range = fuelRange,
                        onRangeChange = fuelVm::setRange,
                        sortOrder = fuelSort,
                        onSortOrderChange = fuelVm::setSortOrder,
                        searchExpanded = fuelSearchExp,
                        filtersExpanded = fuelFiltersExp,
                        onToggleFilters = fuelVm::toggleFilters
                    )
                    }

                    AppTab.COSTS -> {
                        val expQuery by expensesVm.query.collectAsState()
                        val expRange by expensesVm.range.collectAsState()
                        val expCat by expensesVm.selectedCategory.collectAsState()
                        val expSort by expensesVm.sortOrder.collectAsState()
                        val expSearchExp by expensesVm.searchExpanded.collectAsState()
                        val expFiltersExp by expensesVm.filtersExpanded.collectAsState()
                        ExpensesScreen(
                        state = state,
                        dateFormat = dateFormat,
                        onAddExpense = expensesVm::addExpenses,
                        defaultTripId = activeTripId(state.trips, autoTripId),
                        editRequestId = (navState.expenseRequest as? ExpenseRequest.Edit)?.id ?: 0L,
                        onEditRequestHandled = {
                            if (navState.expenseRequest is ExpenseRequest.Edit) navState.expenseRequest = ExpenseRequest.None
                        },
                        onUpdateExpense = expensesVm::updateExpenseLog,
                        onDeleteExpense = expensesVm::deleteExpenseLog,
                        onBulkDelete = expensesVm::bulkDeleteExpenses,
                        onBulkRecategorize = expensesVm::bulkRecategorizeExpenses,
                        onBulkLinkTrip = expensesVm::bulkLinkExpensesToTrip,
                        autoOpenAdd = navState.expenseRequest == ExpenseRequest.AddInTab,
                        onAutoOpenHandled = {
                            if (navState.expenseRequest == ExpenseRequest.AddInTab) navState.expenseRequest = ExpenseRequest.None
                        },
                        query = expQuery,
                        onQueryChange = expensesVm::setQuery,
                        range = expRange,
                        onRangeChange = expensesVm::setRange,
                        selectedMainFilter = expCat,
                        onSelectedMainFilterChange = expensesVm::setSelectedCategory,
                        sortOrder = expSort,
                        onSortOrderChange = expensesVm::setSortOrder,
                        searchExpanded = expSearchExp,
                        filtersExpanded = expFiltersExp,
                        onToggleFilters = expensesVm::toggleFilters
                    )
                    }

                    AppTab.MORE -> when (subDest) {
                        MoreDestination.HUB -> {
                            val attention = remember(state) { state.attentionItems() }
                            MoreHubScreen(
                                attention = attention,
                                reminderCount = state.reminders.size,
                                tripCount = state.trips.size,
                                documentCount = state.documents.size,
                                vehicleName = state.carProfile.name.ifBlank { stringResource(R.string.auto_default_car_name) },
                                onSelect = actions::openMore,
                                onOpenAttention = actions::openAttention
                            )
                        }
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
                                    autoOpenAdd = navState.addRequest == AddRequest.Reminder,
                                    onAutoOpenHandled = {
                                        if (navState.addRequest == AddRequest.Reminder) navState.addRequest = AddRequest.None
                                    },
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
                                    autoOpenAdd = navState.addRequest == AddRequest.Maintenance,
                                    onAutoOpenHandled = {
                                        if (navState.addRequest == AddRequest.Maintenance) navState.addRequest = AddRequest.None
                                    },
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
                            autoOpenAdd = navState.addRequest == AddRequest.Trip,
                            onAutoOpenHandled = {
                                if (navState.addRequest == AddRequest.Trip) navState.addRequest = AddRequest.None
                            },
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
                                autoOpenAdd = navState.addRequest == AddRequest.Document,
                                onAutoOpenHandled = {
                                    if (navState.addRequest == AddRequest.Document) navState.addRequest = AddRequest.None
                                }
                            )
                        }
                        MoreDestination.VALUE -> DepreciationScreen(
                            state = state,
                            onSave = depreciationVm::saveDepreciation,
                            onReset = depreciationVm::resetDepreciation,
                            costOptions = vehicleVm.getCostOptions(state.activeVehicleId),
                            onUpdateCostOptions = { opts -> vehicleVm.updateCostOptions(state.activeVehicleId, opts) }
                        )
                        MoreDestination.ATTENTION -> NeedsAttentionScreen(
                            state = state,
                            onOpenAttention = actions::openAttention
                        )
                        MoreDestination.SETTINGS -> {
                            val fuelBudgets by dashboardVm.fuelBudgets.collectAsState()
                            val expensesBudgets by dashboardVm.expensesBudgets.collectAsState()
                            val catBudgets by dashboardVm.categoryBudgets.collectAsState()
                            val nvPlan by dashboardVm.newVehiclePlan.collectAsState()
                            SettingsScreen(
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
                            autoBackupPassphraseSet = settingsVm.autoBackupPassphraseSet.collectAsState().value,
                            onSetAutoBackupPassphrase = settingsVm::setAutoBackupPassphrase,
                            globalDepreciation = globalDepreciation,
                            onSaveGlobalDepreciation = depreciationVm::saveGlobalDepreciation,
                            fuelLogs = state.fuelLogs.map { it.log },
                            expenseLogs = state.expenseLogs,
                            monthlyBudget = monthlyBudgets[state.activeVehicleId] ?: 0.0,
                            fuelBudget = fuelBudgets[state.activeVehicleId] ?: 0.0,
                            expensesBudget = expensesBudgets[state.activeVehicleId] ?: 0.0,
                            subcategoryBudgets = catBudgets[state.activeVehicleId].orEmpty(),
                            onSaveMonthlyBudget = { dashboardVm.setMonthlyBudget(state.activeVehicleId, it) },
                            onSaveFuelBudget = { dashboardVm.setFuelBudget(state.activeVehicleId, it) },
                            onSaveExpensesBudget = { dashboardVm.setExpensesBudget(state.activeVehicleId, it) },
                            onSaveSubcategoryBudget = { cat, amt -> dashboardVm.setCategoryBudget(state.activeVehicleId, cat, amt) },
                            newVehiclePlan = nvPlan,
                            onSaveNewVehiclePlan = dashboardVm::saveNewVehiclePlan
                        )
                        }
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
    attention: List<AttentionItem>,
    reminderCount: Int,
    tripCount: Int,
    documentCount: Int,
    vehicleName: String,
    onSelect: (MoreDestination) -> Unit,
    onOpenAttention: (AttentionKind) -> Unit
) {
    val items = listOf(
        MoreMenuItem(MoreDestination.MAINTENANCE, stringResource(R.string.nav_maintenance_reminders), pluralStringResource(R.plurals.nav_active_reminders, reminderCount, reminderCount), Icons.Default.Build),
        MoreMenuItem(MoreDestination.DOCUMENTS, stringResource(R.string.nav_documents), pluralStringResource(R.plurals.nav_saved_documents, documentCount, documentCount), Icons.Default.Description),
        MoreMenuItem(MoreDestination.TRIPS, stringResource(R.string.nav_trips), pluralStringResource(R.plurals.nav_recorded_trips, tripCount, tripCount), Icons.Default.Place),
        MoreMenuItem(MoreDestination.VEHICLE, stringResource(R.string.nav_garage), vehicleName, Icons.Default.DirectionsCar),
        MoreMenuItem(MoreDestination.VALUE, stringResource(R.string.nav_value_depreciation), stringResource(R.string.nav_value_subtitle), Icons.AutoMirrored.Filled.TrendingDown),
        MoreMenuItem(MoreDestination.SETTINGS, stringResource(R.string.nav_settings), stringResource(R.string.nav_settings_subtitle), Icons.Default.Settings)
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = AppSpacing.ScreenHorizontal),
        contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)
    ) {
        if (attention.isNotEmpty()) {
            item(key = "needs-attention-header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.home_needs_attention),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { onSelect(MoreDestination.ATTENTION) }) {
                        Text(stringResource(R.string.attention_view_all))
                    }
                }
            }
            items(attention.take(3), key = { "att-${it.kind.name}-${it.title}-${it.detail}" }) { item ->
                val tone = when (item.severity) {
                    AttentionSeverity.OVERDUE -> SemanticTone.CRITICAL
                    AttentionSeverity.DUE_SOON -> SemanticTone.WARNING
                    AttentionSeverity.UPCOMING -> SemanticTone.ACCENT
                }
                val badgeText = when (item.severity) {
                    AttentionSeverity.OVERDUE -> stringResource(R.string.home_overdue)
                    AttentionSeverity.DUE_SOON -> stringResource(R.string.home_due_soon)
                    AttentionSeverity.UPCOMING -> stringResource(R.string.timeline_upcoming)
                }
                FlatCard(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(AppRadius.Card)).clickable { onOpenAttention(item.kind) }) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusBadge(text = badgeText, tone = tone)
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (item.detail.isNotBlank()) {
                                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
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
        items(items.chunked(2), key = { row -> row.joinToString("-") { it.dest.name } }) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)
            ) {
                rowItems.forEach { item ->
                    FlatCard(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(AppRadius.Card))
                            .clickable { onSelect(item.dest) }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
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
    onTrip: () -> Unit,
    lastAction: SpeedDialAction? = null
) {
    FloatingActionButton(onClick = onToggle) {
        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.nav_quick_add))
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = onToggle) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.nav_quick_add),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                val isElectric = DisplayUnits.fuelType.isElectric
                val fuelLabel = stringResource(if (isElectric) R.string.home_tab_charge else R.string.nav_fuel_fillup)
                val fuelSub = stringResource(if (isElectric) R.string.nav_quick_charge_sub else R.string.nav_quick_fuel_sub)
                val fuelIcon = if (isElectric) Icons.Default.EvStation else Icons.Default.LocalGasStation
                val expenseLabel = stringResource(R.string.nav_expense)
                val expenseSub = stringResource(R.string.nav_quick_expense_sub)
                val tripLabel = stringResource(R.string.nav_trip)
                val tripSub = stringResource(R.string.nav_quick_trip_sub)
                orderedSpeedDialActions(lastAction).map { kind ->
                    when (kind) {
                        SpeedDialAction.FUEL -> Triple(fuelLabel to fuelSub, fuelIcon, onFuel)
                        SpeedDialAction.EXPENSE -> Triple(expenseLabel to expenseSub, Icons.Default.Build, onExpense)
                        SpeedDialAction.TRIP -> Triple(tripLabel to tripSub, Icons.Default.DirectionsCar, onTrip)
                    }
                }.forEach { (labels, icon, action) ->
                    Surface(
                        onClick = action,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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
                                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(labels.first, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(labels.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
