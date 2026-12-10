package com.carcoststats.app.ui.fuel

import com.carcoststats.app.ui.common.rememberValidationText
import com.carcoststats.app.ui.common.LocalFuelWords
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.runtime.saveable.rememberSaveable
import com.carcoststats.app.domain.fuel.fuelCostPerKm
import com.carcoststats.app.domain.fuel.monthlyFuelSpend
import com.carcoststats.app.domain.fuel.priceTrend
import com.carcoststats.app.ui.home.components.EconPoint
import com.carcoststats.app.ui.home.components.EconomyChart
import com.carcoststats.app.ui.home.components.StatTile
import com.carcoststats.app.ui.theme.EmptyStateView
import com.carcoststats.app.ui.theme.SegmentedTabs
import com.carcoststats.app.ui.theme.SwipeToDeleteRow
import com.carcoststats.app.data.model.priceUnitSuffix
import com.carcoststats.app.data.model.formatQuantity
import com.carcoststats.app.data.model.DisplayUnits
import androidx.compose.foundation.horizontalScroll
import com.carcoststats.app.domain.fuel.lastPriceAtStation
import com.carcoststats.app.domain.fuel.recentStations
import com.carcoststats.app.domain.fuel.mileageRange
import com.carcoststats.app.domain.fuel.fuelForecast
import com.carcoststats.app.data.model.formatEconomy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import com.carcoststats.app.data.backup.FilteredCsvExport
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.FuelSortOrder
import com.carcoststats.app.data.model.sortFuelLogs
import com.carcoststats.app.domain.fuel.fuelEntryWarnings
import com.carcoststats.app.domain.fuel.validateFuelEntryInline
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.domain.fuel.isValidIsoDate
import com.carcoststats.app.data.model.matchesQuery
import com.carcoststats.app.ui.theme.AmberAccent

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.carcoststats.app.ui.theme.AppRadius
import com.carcoststats.app.ui.theme.AttachmentActionButton
import com.carcoststats.app.ui.theme.SummaryCard
import com.carcoststats.app.ui.theme.FlatCard
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.ChargerType
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.domain.fuel.kwhPer100Km
import com.carcoststats.app.data.model.FuelLogWithEconomy
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.LogFilterBar
import com.carcoststats.app.ui.common.SortMenuButton
import com.carcoststats.app.ui.common.displayLabel
import com.carcoststats.app.ui.common.MonthHeader
import com.carcoststats.app.ui.common.TripChipRow
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm
import com.carcoststats.app.ui.expenses.receipts.ReceiptField
import com.carcoststats.app.ui.expenses.receipts.ReceiptScanPanel

@Composable
fun FuelScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    onAddFuel: (FuelLog, Long) -> Unit,
    onUpdateFuel: (FuelLog) -> Unit,
    onDeleteFuel: (Long) -> Unit,
    onImportFuelLogs: (List<FuelLog>, (Int) -> Unit) -> Unit = { _, _ -> },
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    /** Trip that new fill-ups are pre-filed under (the automatic trip); 0 = none. */
    defaultTripId: Long = 0L,
    /** Opens the edit sheet for this fill-up (used when a timeline row is tapped); 0 = none. */
    editRequestId: Long = 0L,
    onEditRequestHandled: () -> Unit = {},
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    range: DateRange = DateRange.ALL,
    onRangeChange: (DateRange) -> Unit = {},
    sortOrder: FuelSortOrder = FuelSortOrder.NEWEST,
    onSortOrderChange: (FuelSortOrder) -> Unit = {},
    searchExpanded: Boolean = false,
    filtersExpanded: Boolean = false,
    onToggleFilters: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    // Reset to the default trip each time the add dialog is opened
    var addTripId by remember(showAddDialog) { mutableStateOf(defaultTripId) }
    var editingLog by remember { mutableStateOf<FuelLog?>(null) }
    LaunchedEffect(editRequestId, state.fuelLogs) {
        if (editRequestId > 0L) {
            state.fuelLogs.firstOrNull { it.log.id == editRequestId }?.let { editingLog = it.log }
            onEditRequestHandled()
        }
    }
    var pendingDeleteLog by remember { mutableStateOf<FuelLog?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var importResultBanner by remember { mutableStateOf<String?>(null) }
    var fuelSubTab by rememberSaveable { mutableIntStateOf(0) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val cur = state.carProfile.currencySymbol
    LaunchedEffect(autoOpenAdd) {
        if (autoOpenAdd) {
            showAddDialog = true
            onAutoOpenHandled()
        }
    }
    val visibleLogs = remember(state.fuelLogs, query, range, sortOrder) {
        val matching = state.fuelLogs.filter {
            matchesQuery(query, it.log.station, it.log.notes, it.log.date) && inDateRange(it.log.date, range)
        }
        sortFuelLogs(matching, sortOrder)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
            Spacer(modifier = Modifier.height(8.dp))
            importResultBanner?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = { importResultBanner = null }) { Text(stringResource(R.string.home_dismiss)) }
                    }
                }
            }
            SummaryCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(stringResource(R.string.fuel_total_label, LocalFuelWords.current.tabLabel), style = MaterialTheme.typography.labelSmall)
                        Text(formatCurrency(state.stats.totalFuelCost, cur), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Column {
                        Text(stringResource(R.string.fuel_avg_price_unit, priceUnitSuffix), style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (state.stats.avgPricePerLiter > 0) "${formatCurrencyDecimal(state.stats.avgPricePerLiter, cur)}$priceUnitSuffix" else "--",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(stringResource(if (DisplayUnits.fuelType.isElectric) R.string.fuel_avg_efficiency else R.string.fuel_avg_economy), style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (state.stats.averageFuelEconomyKmPerL > 0) formatEconomy(state.stats.averageFuelEconomyKmPerL, 2) else "--",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (DisplayUnits.fuelType.isElectric && state.stats.averageFuelEconomyKmPerL > 0) {
                            Text(
                                "${"%.1f".format(java.util.Locale.US, kwhPer100Km(state.stats.averageFuelEconomyKmPerL))} kWh/100 km",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.fuel_more_options))
                        }
                        DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.fuel_paste_title)) },
                                onClick = {
                                    showOverflowMenu = false
                                    showPasteDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_export_csv)) },
                                enabled = visibleLogs.isNotEmpty(),
                                onClick = {
                                    showOverflowMenu = false
                                    val csv = FilteredCsvExport.exportFuel(
                                        visibleLogs.map { it.log },
                                        cur,
                                        DisplayUnits.fuelType.isElectric
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.export_csv_subject_fuel, state.carProfile.name))
                                        putExtra(Intent.EXTRA_TEXT, csv)
                                    }
                                    context.startActivity(Intent.createChooser(intent, context.getString(R.string.export_csv_chooser)))
                                }
                            )
                        }
                    }
                }
            }

            val allFuelLogs = remember(state.fuelLogs) { state.fuelLogs.map { it.log } }
            val forecast = remember(allFuelLogs) { fuelForecast(allFuelLogs) }
            val mileage = remember(allFuelLogs) { mileageRange(allFuelLogs) }
            if (forecast != null || mileage != null) {
                Column(modifier = Modifier.padding(top = 8.dp, start = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    mileage?.let {
                        Text(
                            stringResource(R.string.fuel_best_worst, formatEconomy(it.best), formatEconomy(it.worst)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    forecast?.let { f ->
                        val cost = if (f.estimatedCost > 0) stringResource(R.string.fuel_forecast_about, formatCurrency(f.estimatedCost, cur)) else ""
                        Text(
                            if (f.daysLeft >= 0) pluralStringResource(R.plurals.fuel_forecast_next, f.daysLeft, LocalFuelWords.current.fillName.lowercase(), formatDate(f.nextDate.toString(), dateFormat), f.daysLeft, cost)
                            else stringResource(R.string.fuel_forecast_due, LocalFuelWords.current.fillName.lowercase(), f.avgIntervalDays.toInt(), cost),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            SegmentedTabs(
                titles = listOf(stringResource(R.string.fuel_tab_history), stringResource(R.string.fuel_tab_analytics)),
                selectedIndex = fuelSubTab,
                onSelect = { fuelSubTab = it }
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (fuelSubTab == 0) {
                LogFilterBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    range = range,
                    onRangeChange = onRangeChange,
                    placeholder = stringResource(R.string.fuel_search_placeholder),
                    searchExpanded = searchExpanded,
                    filtersExpanded = filtersExpanded,
                    onToggleFilters = onToggleFilters,
                    activeFilterCount = if (range != DateRange.ALL) 1 else 0,
                    sortControl = {
                        SortMenuButton(
                            options = FuelSortOrder.entries,
                            selected = sortOrder,
                            labelOf = { it.displayLabel() },
                            onSelect = onSortOrderChange
                        )
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (visibleLogs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateView(
                            icon = if (DisplayUnits.fuelType.isElectric) Icons.Default.EvStation else Icons.Default.LocalGasStation,
                            message = if (state.fuelLogs.isEmpty()) stringResource(R.string.fuel_empty_none, LocalFuelWords.current.fillName.lowercase()) else stringResource(R.string.fuel_empty_filtered),
                            actionLabel = if (state.fuelLogs.isEmpty()) stringResource(R.string.fuel_add_first, LocalFuelWords.current.fillName.lowercase()) else null,
                            onAction = if (state.fuelLogs.isEmpty()) { { showAddDialog = true } } else null,
                            secondaryActionLabel = if (state.fuelLogs.isEmpty()) stringResource(R.string.fuel_paste_title) else null,
                            onSecondaryAction = if (state.fuelLogs.isEmpty()) { { showPasteDialog = true } } else null
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        if (sortOrder.isDateSorted) {
                            visibleLogs.groupBy { it.log.date.take(7) }.forEach { (month, entries) ->
                                item(key = "month-$month") {
                                    MonthHeader(month, entries.sumOf { it.log.totalCost }, entries.size, cur)
                                }
                                items(entries, key = { it.log.id }) { item ->
                                    SwipeToDeleteRow(onRequestDelete = { pendingDeleteLog = item.log }) {
                                        FuelLogCard(
                                            item = item,
                                            cur = cur,
                                            dateFormat = dateFormat,
                                            onEdit = { editingLog = item.log },
                                            onRequestDelete = { pendingDeleteLog = item.log }
                                        )
                                    }
                                }
                            }
                        } else {
                            items(visibleLogs, key = { it.log.id }) { item ->
                                SwipeToDeleteRow(onRequestDelete = { pendingDeleteLog = item.log }) {
                                    FuelLogCard(
                                        item = item,
                                        cur = cur,
                                        dateFormat = dateFormat,
                                        onEdit = { editingLog = item.log },
                                        onRequestDelete = { pendingDeleteLog = item.log }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val points = remember(state.fuelLogs) {
                    state.fuelLogs.mapNotNull { item ->
                        item.economyKmPerLiter?.let { EconPoint(item.log.date, it, item.fillsInSpan) }
                    }.take(20).reversed()
                }
                val costPerKm = remember(allFuelLogs) { fuelCostPerKm(allFuelLogs) }
                val monthly = remember(allFuelLogs) { monthlyFuelSpend(allFuelLogs).takeLast(12) }
                val prices = remember(allFuelLogs) { priceTrend(allFuelLogs).takeLast(30) }
                if (allFuelLogs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateView(
                            icon = if (DisplayUnits.fuelType.isElectric) Icons.Default.EvStation else Icons.Default.LocalGasStation,
                            message = stringResource(R.string.fuel_empty_none, LocalFuelWords.current.fillName.lowercase()),
                            actionLabel = stringResource(R.string.fuel_add_first, LocalFuelWords.current.fillName.lowercase()),
                            onAction = { showAddDialog = true }
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val bg = MaterialTheme.colorScheme.surfaceVariant
                                val fg = MaterialTheme.colorScheme.onSurfaceVariant
                                StatTile(
                                    stringResource(R.string.home_cost_per_km),
                                    costPerKm?.let { formatCurrencyDecimal(it, cur) } ?: "--",
                                    bg, fg, Modifier.weight(1f)
                                )
                                StatTile(
                                    stringResource(R.string.home_avg_per_month),
                                    if (monthly.isNotEmpty()) formatCurrency(monthly.map { it.cost }.average(), cur) else "--",
                                    bg, fg, Modifier.weight(1f)
                                )
                            }
                        }
                        if (points.size >= 2) {
                            item { EconomyChart(points, dateFormat) }
                        } else {
                            item {
                                Text(
                                    stringResource(if (DisplayUnits.fuelType.isElectric) R.string.home_need_two_charges else R.string.home_need_two_fills),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (monthly.size >= 2) item { MonthlyFuelChart(monthly, cur, allFuelLogs) }
                        if (prices.size >= 2) item { FuelPriceChart(prices, cur, dateFormat) }
                        if (state.vehicleFuelSummaries.size > 1) item { VehicleFuelComparison(state.vehicleFuelSummaries, cur) }
                    }
                }
            }
    }

    if (showPasteDialog) {
        PasteHistoryDialog(
            fuelType = DisplayUnits.fuelType,
            existingLogs = state.fuelLogs.map { it.log },
            avgPrice = state.stats.avgPricePerLiter,
            currencySymbol = cur,
            onDismiss = { showPasteDialog = false },
            onImport = { validLogs, errorCount, warningCount ->
                showPasteDialog = false
                onImportFuelLogs(validLogs) { imported ->
                    val skipped = if (errorCount > 0) context.getString(R.string.fuel_import_skipped, errorCount) else ""
                    val flagged = if (warningCount > 0) context.getString(R.string.fuel_import_flagged, warningCount) else ""
                    importResultBanner = context.getString(
                        // fallback via quantity string
                        R.string.fuel_paste_title
                    ).let {
                        context.resources.getQuantityString(R.plurals.fuel_import_result, imported, imported, skipped, flagged)
                    }
                }
            }
        )
    }

    if (showAddDialog) {
        AddEditFuelDialog(
            currencySymbol = cur,
            existing = null,
            dateFormat = dateFormat,
            lastOdometer = state.stats.currentOdometerKm,
            allLogs = state.fuelLogs.map { it.log },
            avgPrice = state.stats.avgPricePerLiter,
            kmPerDay = state.kmPerDay,
            onDismiss = { showAddDialog = false },
            trips = state.trips,
            tripId = addTripId,
            onTripChange = { addTripId = it },
            onSave = { log ->
                onAddFuel(log, addTripId)
                showAddDialog = false
            }
        )
    }

    editingLog?.let { logToEdit ->
        AddEditFuelDialog(
            currencySymbol = cur,
            existing = logToEdit,
            dateFormat = dateFormat,
            lastOdometer = state.stats.currentOdometerKm,
            allLogs = state.fuelLogs.map { it.log },
            avgPrice = state.stats.avgPricePerLiter,
            kmPerDay = state.kmPerDay,
            onDismiss = { editingLog = null },
            onSave = { log ->
                onUpdateFuel(log.copy(id = logToEdit.id, vehicleId = logToEdit.vehicleId))
                editingLog = null
            }
        )
    }

    pendingDeleteLog?.let { logToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLog = null },
            title = { Text(stringResource(R.string.fuel_delete_title, LocalFuelWords.current.fillName)) },
            text = {
                Text(stringResource(R.string.fuel_delete_confirm, formatCurrency(logToDelete.totalCost, cur), formatDate(logToDelete.date, dateFormat)))
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFuel(logToDelete.id)
                        pendingDeleteLog = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLog = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FuelLogCard(
    item: FuelLogWithEconomy,
    cur: String,
    dateFormat: DateFormatOption,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val log = item.log
    val context = androidx.compose.ui.platform.LocalContext.current
    val hasManagedReceipt = ReceiptStore.isManaged(log.receiptUri)
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        FlatCard(
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .combinedClickable(onClick = onEdit, onLongClick = { menuOpen = true })
        ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(formatDate(log.date, dateFormat), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        buildString {
                            append(stringResource(R.string.fuel_odo_label, formatKm(log.odometerKm)))
                            if (item.distanceSincePreviousKm != null && item.distanceSincePreviousKm > 0) {
                                append(" (+${item.distanceSincePreviousKm} km)")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "${formatQuantity(log.liters, 2)} @ ${formatCurrencyDecimal(log.pricePerLiter, cur)}$priceUnitSuffix",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (log.receiptUri.isNotBlank()) {
                            AttachmentActionButton(
                                onClick = {
                                    if (hasManagedReceipt) {
                                        ReceiptStore.openReceipt(context, log.receiptUri)
                                    } else {
                                        android.widget.Toast.makeText(context, context.getString(R.string.fuel_receipt_note, log.receiptUri), android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                contentDescription = stringResource(if (DisplayUnits.fuelType.isElectric) R.string.fuel_open_charge_receipt else R.string.fuel_open_fuel_receipt)
                            )
                        }
                        Text(
                            formatCurrency(log.totalCost, cur),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.fuel_more_options))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.common_edit)) },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = { menuOpen = false; onEdit() }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { menuOpen = false; onRequestDelete() }
                                )
                            }
                        }
                    }
                    item.economyKmPerLiter?.let { econ ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = TealSecondary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                formatEconomy(econ, 2),
                                color = TealSecondary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (DisplayUnits.fuelType.isElectric) {
                            Text(
                                "${"%.1f".format(java.util.Locale.US, kwhPer100Km(econ))} kWh/100 km",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.fillsInSpan > 1) {
                            Text(
                                pluralStringResource(if (DisplayUnits.fuelType.isElectric) R.plurals.home_avg_of_charges else R.plurals.home_avg_of_fills, item.fillsInSpan, item.fillsInSpan).trim().removePrefix("(").removeSuffix(")"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            val chargerLabel = log.chargerTypeEnum?.label ?: log.chargerType.takeIf { it.isNotBlank() }
            val batteryRange = when {
                log.batteryStartPercent != null && log.batteryEndPercent != null -> "${log.batteryStartPercent}% → ${log.batteryEndPercent}%"
                log.batteryStartPercent != null -> "${log.batteryStartPercent}% →"
                log.batteryEndPercent != null -> "→ ${log.batteryEndPercent}%"
                else -> null
            }
            if (log.station.isNotBlank() || !log.isFullTank || log.missedBefore || log.receiptUri.isNotBlank() || chargerLabel != null || batteryRange != null) {
                Text(
                    buildString {
                        if (chargerLabel != null) append(chargerLabel)
                        if (batteryRange != null) {
                            if (isNotEmpty()) append(" • ")
                            append(batteryRange)
                        }
                        if (log.station.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(log.station)
                        }
                        if (!log.isFullTank) {
                            if (isNotEmpty()) append(" • ")
                            append(stringResource(if (log.isKwh || DisplayUnits.fuelType.isElectric) R.string.fuel_partial_charge else R.string.fuel_partial_fill))
                        }
                        if (log.missedBefore) {
                            if (isNotEmpty()) append(" • ")
                            append(stringResource(R.string.fuel_missed_before_tag))
                        }
                        if (log.receiptUri.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(stringResource(R.string.fuel_receipt_attached))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddEditFuelDialog(
    existing: FuelLog?,
    currencySymbol: String,
    dateFormat: DateFormatOption,
    lastOdometer: Int,
    allLogs: List<FuelLog>,
    avgPrice: Double,
    kmPerDay: Double? = null,
    onDismiss: () -> Unit,
    onSave: (FuelLog) -> Unit,
    /** New fill-ups can be filed under a trip; hidden while editing or when no handler is given. */
    trips: List<com.carcoststats.app.data.trips.Trip> = emptyList(),
    tripId: Long = 0L,
    onTripChange: ((Long) -> Unit)? = null
) {
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now().toString()) }
    var odoText by remember { mutableStateOf(existing?.odometerKm?.toString() ?: "") }
    var litersText by remember { mutableStateOf(existing?.liters?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "") }
    var pricePerLText by remember { mutableStateOf(existing?.let { if (it.liters > 0) String.format(java.util.Locale.US, "%.2f", it.pricePerLiter) else "" } ?: "") }
    var costText by remember { mutableStateOf(existing?.totalCost?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val isElectric = DisplayUnits.fuelType.isElectric
    var station by remember { mutableStateOf(existing?.station ?: "") }
    var chargerType by remember { mutableStateOf(existing?.chargerType?.takeIf { it.isNotBlank() } ?: if (isElectric) ChargerType.HOME_AC.name else "") }
    var batteryStartText by remember { mutableStateOf(existing?.batteryStartPercent?.toString() ?: "") }
    var batteryEndText by remember { mutableStateOf(existing?.batteryEndPercent?.toString() ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var receiptUri by remember { mutableStateOf(existing?.receiptUri ?: "") }
    var isFullTank by remember { mutableStateOf(existing?.isFullTank ?: true) }
    var missedBefore by remember { mutableStateOf(existing?.missedBefore ?: false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var shownWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
    val validationText = rememberValidationText()
    val liveWarnings = remember(date, odoText, litersText, costText, allLogs, avgPrice, kmPerDay, existing, validationText) {
        val others = allLogs.filter { it.id != existing?.id }
        validateFuelEntryInline(
            others = others,
            date = date,
            odometerKm = odoText.trim().toIntOrNull(),
            quantity = litersText.trim().toDoubleOrNull(),
            totalCost = costText.trim().toDoubleOrNull(),
            avgPricePerUnit = avgPrice,
            avgKmPerDay = kmPerDay,
            text = validationText
        )
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            var showFuelDateField by remember { mutableStateOf(false) }
            val fuelToday = remember { LocalDate.now().toString() }
            val fuelYesterday = remember { LocalDate.now().minusDays(1).toString() }
            Text(
                stringResource(if (existing == null) R.string.fuel_log_title else R.string.fuel_edit_title, LocalFuelWords.current.fillName),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            ReceiptField(value = receiptUri, onValueChange = { receiptUri = it })
            ReceiptScanPanel(
                receiptPath = receiptUri, dateFormat = dateFormat, currencySymbol = currencySymbol,
                onUseMerchant = { station = it },
                onUseDate = { date = it },
                onUseAmount = { a ->
                    costText = String.format(java.util.Locale.US, "%.2f", a)
                    val l = litersText.toDoubleOrNull()
                    if (l != null && l > 0) pricePerLText = String.format(java.util.Locale.US, "%.2f", a / l)
                },
                onUseLiters = { l ->
                    litersText = String.format(java.util.Locale.US, "%.2f", l)
                    val c = costText.toDoubleOrNull()
                    if (c != null && c > 0 && l > 0) pricePerLText = String.format(java.util.Locale.US, "%.2f", c / l)
                }
            )
            // Amount-first style consistent with Costs Quick Add
            OutlinedTextField(
                value = costText,
                onValueChange = { v ->
                    costText = v
                    val c = v.toDoubleOrNull()
                    val l = litersText.toDoubleOrNull()
                    val p = pricePerLText.toDoubleOrNull()
                    if (c != null && c > 0) {
                        if (l != null && l > 0) {
                            pricePerLText = String.format(java.util.Locale.US, "%.2f", c / l)
                        } else if (p != null && p > 0) {
                            litersText = String.format(java.util.Locale.US, "%.2f", c / p)
                        }
                    }
                },
                label = { Text(stringResource(R.string.fuel_total_amount_label, currencySymbol)) },
                supportingText = liveWarnings.duplicateWarning?.let { w -> { Text(w, color = AmberAccent) } },
                textStyle = MaterialTheme.typography.titleLarge,
                shape = RoundedCornerShape(AppRadius.Input),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = litersText,
                    onValueChange = { v ->
                        litersText = v
                        val l = v.toDoubleOrNull()
                        val p = pricePerLText.toDoubleOrNull()
                        val c = costText.toDoubleOrNull()
                        if (l != null && l > 0) {
                            if (p != null && p > 0) {
                                costText = String.format(java.util.Locale.US, "%.2f", l * p)
                            } else if (c != null && c > 0) {
                                pricePerLText = String.format(java.util.Locale.US, "%.2f", c / l)
                            }
                        }
                    },
                    label = { Text(LocalFuelWords.current.quantityName) },
                    shape = RoundedCornerShape(AppRadius.Input),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pricePerLText,
                    onValueChange = { v ->
                        pricePerLText = v
                        val l = litersText.toDoubleOrNull()
                        val p = v.toDoubleOrNull()
                        val c = costText.toDoubleOrNull()
                        if (p != null && p > 0) {
                            if (l != null && l > 0) {
                                costText = String.format(java.util.Locale.US, "%.2f", l * p)
                            } else if (c != null && c > 0) {
                                litersText = String.format(java.util.Locale.US, "%.2f", c / p)
                            }
                        }
                    },
                    label = { Text(stringResource(R.string.fuel_price_unit_label, priceUnitSuffix)) },
                    supportingText = liveWarnings.priceWarning?.let { w -> { Text(w, color = AmberAccent) } },
                    shape = RoundedCornerShape(AppRadius.Input),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            val enteredOdo = odoText.trim().toIntOrNull()
            val odoDelta = if (existing == null && lastOdometer > 0 && enteredOdo != null && enteredOdo > lastOdometer) {
                enteredOdo - lastOdometer
            } else null
            OutlinedTextField(
                value = odoText,
                onValueChange = { odoText = it.filter(Char::isDigit) },
                label = { Text(stringResource(R.string.fuel_odometer_km_label)) },
                supportingText = liveWarnings.odometerWarning?.let { w -> { Text(w, color = AmberAccent) } }
                    ?: odoDelta?.let { d -> { Text(stringResource(R.string.fuel_odo_delta, d), color = TealSecondary) } },
                placeholder = { if (existing == null && lastOdometer > 0) Text(stringResource(R.string.fuel_last_odo_hint, lastOdometer)) },
                shape = RoundedCornerShape(AppRadius.Input),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = date == fuelToday && !showFuelDateField,
                    onClick = { showFuelDateField = false; date = fuelToday },
                    label = { Text(stringResource(R.string.common_today)) }
                )
                FilterChip(
                    selected = date == fuelYesterday && !showFuelDateField,
                    onClick = { showFuelDateField = false; date = fuelYesterday },
                    label = { Text(stringResource(R.string.common_yesterday)) }
                )
                FilterChip(
                    selected = showFuelDateField || (date != fuelToday && date != fuelYesterday),
                    onClick = { showFuelDateField = true },
                    label = { Text(if (date != fuelToday && date != fuelYesterday) formatDate(date, dateFormat) else stringResource(R.string.common_other_date)) }
                )
            }
            if (showFuelDateField) {
                DatePickerField(
                    value = date,
                    onValueChange = { date = it },
                    label = stringResource(R.string.common_date),
                    dateFormat = dateFormat,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            liveWarnings.dateWarning?.let { w ->
                Text(w, color = AmberAccent, style = MaterialTheme.typography.bodySmall)
            }
                if (isElectric) {
                    Text(stringResource(R.string.fuel_charger_type), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChargerType.entries.forEach { ct ->
                            FilterChip(
                                selected = chargerType == ct.name,
                                onClick = { chargerType = if (chargerType == ct.name) "" else ct.name },
                                label = { Text(ct.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = batteryStartText,
                            onValueChange = { batteryStartText = it.filter(Char::isDigit).take(3) },
                            label = { Text(stringResource(R.string.fuel_battery_before)) },
                            shape = RoundedCornerShape(AppRadius.Input),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = batteryEndText,
                            onValueChange = { v ->
                                val clean = v.filter(Char::isDigit).take(3)
                                batteryEndText = clean
                                if (clean.toIntOrNull() == 100) isFullTank = true
                            },
                            label = { Text(stringResource(R.string.fuel_battery_after)) },
                            shape = RoundedCornerShape(AppRadius.Input),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = station,
                    onValueChange = { station = it },
                    label = { Text(stringResource(if (isElectric) R.string.fuel_charging_station_opt else R.string.fuel_station_opt)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val stationChoices = remember(allLogs) { recentStations(allLogs) }
                if (existing == null && stationChoices.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        stationChoices.forEach { name ->
                            androidx.compose.material3.SuggestionChip(
                                onClick = {
                                    station = name
                                    if (pricePerLText.isBlank()) {
                                        lastPriceAtStation(allLogs, name)?.let { pricePerLText = String.format(java.util.Locale.US, "%.2f", it) }
                                    }
                                },
                                label = { Text(name, maxLines = 1) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.common_notes_opt)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isFullTank, onCheckedChange = { isFullTank = it })
                    Text(stringResource(if (isElectric) R.string.fuel_full_charge_check else R.string.fuel_full_tank_check))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = missedBefore, onCheckedChange = { missedBefore = it })
                    Text(stringResource(R.string.fuel_missed_before_check))
                }
                if (existing == null && onTripChange != null) {
                    TripChipRow(trips = trips, selectedTripId = tripId, onSelect = onTripChange)
                }
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            shownWarnings.forEach {
                Text(stringResource(R.string.fuel_check_warning, it), color = AmberAccent, style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.common_cancel)) }
                Button(
                    onClick = {
                        val odo = odoText.trim().toIntOrNull()
                        val liters = litersText.trim().toDoubleOrNull()
                        val cost = costText.trim().toDoubleOrNull()
                        val bStart = batteryStartText.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                        val bEnd = batteryEndText.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                        if (!isValidIsoDate(date.trim())) {
                            errorMsg = context.getString(R.string.fuel_err_date_iso)
                        } else if (odo == null || liters == null || liters <= 0 || cost == null || cost <= 0) {
                            errorMsg = context.getString(R.string.fuel_err_invalid_fields, DisplayUnits.fuelType.quantityUnit)
                        } else if ((batteryStartText.isNotBlank() && bStart == null) || (batteryEndText.isNotBlank() && bEnd == null)) {
                            errorMsg = context.getString(R.string.fuel_err_battery_pct)
                        } else {
                            errorMsg = null
                            val others = allLogs.filter { it.id != existing?.id }
                            val warnings = fuelEntryWarnings(
                                others = others,
                                date = date.trim(),
                                odometerKm = odo,
                                liters = liters,
                                totalCost = cost,
                                isFullTank = isFullTank,
                                avgPricePerLiter = avgPrice,
                                batteryStartPercent = bStart,
                                batteryEndPercent = bEnd
                            )
                            if (warnings.isNotEmpty() && warnings != shownWarnings) {
                                shownWarnings = warnings
                            } else {
                                onSave(
                                    FuelLog(
                                        id = existing?.id ?: 0L,
                                        vehicleId = existing?.vehicleId ?: 1L,
                                        date = date.trim(),
                                        odometerKm = odo,
                                        liters = liters,
                                        totalCost = cost,
                                        isFullTank = isFullTank,
                                        missedBefore = missedBefore,
                                        station = station.trim(),
                                        notes = notes.trim(),
                                        receiptUri = receiptUri.trim(),
                                        isKwh = isElectric || (existing?.isKwh == true),
                                        chargerType = if (isElectric) chargerType else (existing?.chargerType ?: ""),
                                        batteryStartPercent = if (isElectric) bStart else existing?.batteryStartPercent,
                                        batteryEndPercent = if (isElectric) bEnd else existing?.batteryEndPercent
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(when { shownWarnings.isNotEmpty() -> R.string.fuel_save_anyway; existing == null -> R.string.common_save; else -> R.string.common_update })) }
            }
        }
    }
}
