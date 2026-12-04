package com.carcoststats.app.ui.fuel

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
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.domain.fuel.fuelEntryWarnings
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.domain.fuel.isValidIsoDate
import com.carcoststats.app.data.model.matchesQuery
import com.carcoststats.app.ui.theme.AmberAccent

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
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.FuelLog
import com.carcoststats.app.data.model.FuelLogWithEconomy
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.LogFilterBar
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
    onAddFuel: (date: String, odometerKm: Int, liters: Double, totalCost: Double, isFullTank: Boolean, station: String, notes: String, receiptUri: String, tripId: Long) -> Unit,
    onUpdateFuel: (FuelLog) -> Unit,
    onDeleteFuel: (Long) -> Unit,
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    /** Trip that new fill-ups are pre-filed under (the automatic trip); 0 = none. */
    defaultTripId: Long = 0L,
    /** Opens the edit sheet for this fill-up (used when a timeline row is tapped); 0 = none. */
    editRequestId: Long = 0L,
    onEditRequestHandled: () -> Unit = {},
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
    val cur = state.carProfile.currencySymbol
    var query by remember { mutableStateOf("") }
    var range by remember { mutableStateOf(DateRange.ALL) }
    LaunchedEffect(autoOpenAdd) {
        if (autoOpenAdd) {
            showAddDialog = true
            onAutoOpenHandled()
        }
    }
    val visibleLogs = remember(state.fuelLogs, query, range) {
        state.fuelLogs.filter {
            matchesQuery(query, it.log.station, it.log.notes, it.log.date) && inDateRange(it.log.date, range)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
            Spacer(modifier = Modifier.height(12.dp))
            SummaryCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Total Fuel", style = MaterialTheme.typography.labelSmall)
                        Text(formatCurrency(state.stats.totalFuelCost, cur), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Column {
                        Text("Avg Price$priceUnitSuffix", style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (state.stats.avgPricePerLiter > 0) "${formatCurrencyDecimal(state.stats.avgPricePerLiter, cur)}$priceUnitSuffix" else "--",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Avg Economy", style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (state.stats.averageFuelEconomyKmPerL > 0) formatEconomy(state.stats.averageFuelEconomyKmPerL, 2) else "--",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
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
                            "Best ${formatEconomy(it.best)}  \u2022  Worst ${formatEconomy(it.worst)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    forecast?.let { f ->
                        val cost = if (f.estimatedCost > 0) "  \u2022  about ${formatCurrency(f.estimatedCost, cur)}" else ""
                        Text(
                            if (f.daysLeft >= 0) "Next ${DisplayUnits.fuelType.fillName.lowercase()} around ${formatDate(f.nextDate.toString(), dateFormat)} (in ~${f.daysLeft} day(s))$cost"
                            else "A ${DisplayUnits.fuelType.fillName.lowercase()} looks due: you usually go every ~${f.avgIntervalDays.toInt()} days$cost",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LogFilterBar(
                query = query,
                onQueryChange = { query = it },
                range = range,
                onRangeChange = { range = it },
                placeholder = "Search station, notes or date"
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (visibleLogs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.layout.Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            if (state.fuelLogs.isEmpty()) "No ${DisplayUnits.fuelType.fillName.lowercase()}s logged yet." else "No entries match your filters.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.fuelLogs.isEmpty()) {
                            androidx.compose.material3.Button(onClick = { showAddDialog = true }) { Text("Add first ${DisplayUnits.fuelType.fillName.lowercase()}") }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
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
                }
            }
    }

    if (showAddDialog) {
        AddEditFuelDialog(
            currencySymbol = cur,
            existing = null,
            dateFormat = dateFormat,
            lastOdometer = state.stats.currentOdometerKm,
            allLogs = state.fuelLogs.map { it.log },
            avgPrice = state.stats.avgPricePerLiter,
            onDismiss = { showAddDialog = false },
            trips = state.trips,
            tripId = addTripId,
            onTripChange = { addTripId = it },
            onSave = { date, odo, liters, cost, fullTank, station, notes, receipt ->
                onAddFuel(date, odo, liters, cost, fullTank, station, notes, receipt, addTripId)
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
            onDismiss = { editingLog = null },
            onSave = { date, odo, liters, cost, fullTank, station, notes, receipt ->
                onUpdateFuel(
                    logToEdit.copy(
                        date = date,
                        odometerKm = odo,
                        liters = liters,
                        totalCost = cost,
                        isFullTank = fullTank,
                        station = station,
                        notes = notes,
                        receiptUri = receipt
                    )
                )
                editingLog = null
            }
        )
    }

    pendingDeleteLog?.let { logToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLog = null },
            title = { Text("Delete Fuel Entry?") },
            text = {
                Text("Delete ${formatCurrency(logToDelete.totalCost, cur)} on ${formatDate(logToDelete.date, dateFormat)}?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFuel(logToDelete.id)
                        pendingDeleteLog = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLog = null }) { Text("Cancel") }
            }
        )
    }
}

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
    FlatCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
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
                            append("Odo: ${formatKm(log.odometerKm)}")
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
                        Text(
                            formatCurrency(log.totalCost, cur),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (log.receiptUri.isNotBlank()) {
                            AttachmentActionButton(
                                onClick = {
                                    if (hasManagedReceipt) {
                                        ReceiptStore.openReceipt(context, log.receiptUri)
                                    } else {
                                        android.widget.Toast.makeText(context, "Receipt note: ${log.receiptUri}", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                                contentDescription = "Open fuel receipt"
                            )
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
                        if (item.fillsInSpan > 1) {
                            Text(
                                "avg of ${item.fillsInSpan} fills",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (log.station.isNotBlank() || !log.isFullTank || log.receiptUri.isNotBlank()) {
                Text(
                    buildString {
                        if (log.station.isNotBlank()) append(log.station)
                        if (!log.isFullTank) {
                            if (isNotEmpty()) append(" • ")
                            append("Partial fill")
                        }
                        if (log.receiptUri.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append("Receipt attached")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            // Separated View/Edit (left) and Delete (right) to prevent accidental deletes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasManagedReceipt) {
                        TextButton(onClick = { ReceiptStore.openReceipt(context, log.receiptUri) }) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Receipt")
                        }
                    }
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit")
                    }
                }
                TextButton(
                    onClick = onRequestDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete")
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
    onDismiss: () -> Unit,
    onSave: (String, Int, Double, Double, Boolean, String, String, String) -> Unit,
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
    var station by remember { mutableStateOf(existing?.station ?: "") }
    var receiptUri by remember { mutableStateOf(existing?.receiptUri ?: "") }
    var isFullTank by remember { mutableStateOf(existing?.isFullTank ?: true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var shownWarnings by remember { mutableStateOf<List<String>>(emptyList()) }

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
                if (existing == null) "Log ${DisplayUnits.fuelType.fillName}" else "Edit ${DisplayUnits.fuelType.fillName}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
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
                label = { Text("Total amount ($currencySymbol)") },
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
                    label = { Text(DisplayUnits.fuelType.quantityName) },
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
                    label = { Text("Price$priceUnitSuffix") },
                    shape = RoundedCornerShape(AppRadius.Input),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = odoText,
                onValueChange = { odoText = it.filter(Char::isDigit) },
                label = { Text("Odometer (km)") },
                placeholder = { if (existing == null && lastOdometer > 0) Text("Last: $lastOdometer") },
                shape = RoundedCornerShape(AppRadius.Input),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = date == fuelToday && !showFuelDateField,
                    onClick = { showFuelDateField = false; date = fuelToday },
                    label = { Text("Today") }
                )
                FilterChip(
                    selected = date == fuelYesterday && !showFuelDateField,
                    onClick = { showFuelDateField = false; date = fuelYesterday },
                    label = { Text("Yesterday") }
                )
                FilterChip(
                    selected = showFuelDateField || (date != fuelToday && date != fuelYesterday),
                    onClick = { showFuelDateField = true },
                    label = { Text(if (date != fuelToday && date != fuelYesterday) formatDate(date, dateFormat) else "Other date") }
                )
            }
            if (showFuelDateField) {
                DatePickerField(
                    value = date,
                    onValueChange = { date = it },
                    label = "Date",
                    dateFormat = dateFormat,
                    modifier = Modifier.fillMaxWidth()
                )
            }
                OutlinedTextField(
                    value = station,
                    onValueChange = { station = it },
                    label = { Text("Station (optional)") },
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isFullTank, onCheckedChange = { isFullTank = it })
                    Text("Full tank (for tank-to-tank mileage)")
                }
                if (existing == null && onTripChange != null) {
                    TripChipRow(trips = trips, selectedTripId = tripId, onSelect = onTripChange)
                }
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            shownWarnings.forEach {
                Text("Check: $it", color = AmberAccent, style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        val odo = odoText.trim().toIntOrNull()
                        val liters = litersText.trim().toDoubleOrNull()
                        val cost = costText.trim().toDoubleOrNull()
                        if (!isValidIsoDate(date.trim())) {
                            errorMsg = "Date must be in YYYY-MM-DD format."
                        } else if (odo == null || liters == null || liters <= 0 || cost == null || cost <= 0) {
                            errorMsg = "Enter valid odometer, liters, and cost."
                        } else {
                            errorMsg = null
                            val others = allLogs.filter { it.id != existing?.id }
                            val warnings = fuelEntryWarnings(others, date.trim(), odo, liters, cost, isFullTank, avgPrice)
                            if (warnings.isNotEmpty() && warnings != shownWarnings) {
                                shownWarnings = warnings
                            } else {
                                onSave(date.trim(), odo, liters, cost, isFullTank, station.trim(), existing?.notes ?: "", receiptUri.trim())
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(if (shownWarnings.isNotEmpty()) "Save anyway" else if (existing == null) "Save" else "Update") }
            }
        }
    }
}
