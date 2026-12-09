package com.carcoststats.app.ui.expenses

import com.carcoststats.app.ui.expenses.dialogs.*

import com.carcoststats.app.ui.expenses.components.*

import com.carcoststats.app.data.catalogue.costBenchmark
import com.carcoststats.app.data.catalogue.CostBenchmark
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import com.carcoststats.app.ui.theme.EmptyStateView
import com.carcoststats.app.ui.theme.SwipeToDeleteRow
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.carcoststats.app.data.backup.FilteredCsvExport
import com.carcoststats.app.data.model.CostSortOrder
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.costCategoryChips
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.domain.fuel.isValidIsoDate
import com.carcoststats.app.data.model.matchesQuery
import com.carcoststats.app.data.model.sortExpenses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.carcoststats.app.ui.theme.CategoryColors
import com.carcoststats.app.ui.theme.SummaryCard
import com.carcoststats.app.ui.theme.FlatCard
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carcoststats.app.R
import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.catalogue.CatalogueMainCategory
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.db.ExpenseMigration
import com.carcoststats.app.data.catalogue.NewExpense
import com.carcoststats.app.data.catalogue.TRIP_PERSONAL_LABEL
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.countExpensesLinkedElsewhere
import com.carcoststats.app.data.catalogue.expenseGroupLabel
import com.carcoststats.app.data.catalogue.insuranceEndDateForEdit
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.receipts.ReceiptStore
import com.carcoststats.app.data.catalogue.ResolvedCatalogueSelection
import com.carcoststats.app.domain.costs.VehicleCostCalculator
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.TealSecondary
import androidx.compose.material.icons.filled.Close
import com.carcoststats.app.data.model.CostLineItem
import com.carcoststats.app.data.model.mergeLineItemsIntoNotes
import com.carcoststats.app.data.model.parseLineItemsFromNotes
import com.carcoststats.app.data.model.sumCostLineItems
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.LogFilterBar
import com.carcoststats.app.ui.common.SortMenuButton
import com.carcoststats.app.ui.common.displayLabel
import com.carcoststats.app.ui.common.MonthHeader
import com.carcoststats.app.ui.common.TripChipRow
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm
import com.carcoststats.app.ui.expenses.receipts.ReceiptField
import com.carcoststats.app.ui.expenses.receipts.ReceiptScanPanel

@Composable
fun ExpensesScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    onAddExpense: (List<NewExpense>) -> Unit,
    onUpdateExpense: (ExpenseLog, String) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onBulkDelete: (Set<Long>) -> Unit = {},
    onBulkRecategorize: (Set<Long>, ExpenseCategory) -> Unit = { _, _ -> },
    onBulkLinkTrip: (Set<Long>, Long) -> Unit = { _, _ -> },
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    /** Trip that new entries are pre-filed under (the automatic trip); 0 = none. */
    defaultTripId: Long = 0L,
    /** Opens the edit sheet for this cost (used when a timeline row is tapped); 0 = none. */
    editRequestId: Long = 0L,
    onEditRequestHandled: () -> Unit = {},
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    range: DateRange = DateRange.ALL,
    onRangeChange: (DateRange) -> Unit = {},
    selectedMainFilter: String? = null,
    onSelectedMainFilterChange: (String?) -> Unit = {},
    sortOrder: CostSortOrder = CostSortOrder.NEWEST,
    onSortOrderChange: (CostSortOrder) -> Unit = {},
    searchExpanded: Boolean = false,
    filtersExpanded: Boolean = false,
    onToggleFilters: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showCataloguePicker by remember { mutableStateOf(false) }
    var pickerForEdit by remember { mutableStateOf(false) }
    var editCatalogue by remember { mutableStateOf<ResolvedCatalogueSelection?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseLog?>(null) }
    val categoryChips = remember(state.expenseLogs) { costCategoryChips(state.expenseLogs) }
    var pendingDeleteExpense by remember { mutableStateOf<ExpenseLog?>(null) }
    val cur = state.carProfile.currencySymbol
    val context = LocalContext.current
    var showOverflowMenu by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showBulkCategoryDialog by remember { mutableStateOf(false) }
    var showBulkTripDialog by remember { mutableStateOf(false) }
    var pendingMoveTrip by remember { mutableStateOf<Trip?>(null) }
    // Things entered before, offered as one-tap suggestions in the add dialog
    val recentTitles = remember(state.expenseLogs) {
        state.expenseLogs.groupBy { it.category }
            .mapValues { (_, logs) -> logs.map { it.title }.filter { it.isNotBlank() }.distinct().take(5) }
    }
    val recentVendors = remember(state.expenseLogs) {
        state.expenseLogs.map { it.vendor.trim() }.filter { it.isNotBlank() }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }.take(6)
    }
    LaunchedEffect(editRequestId, state.expenseLogs) {
        if (editRequestId > 0L) {
            state.expenseLogs.firstOrNull { it.id == editRequestId }?.let { editingExpense = it }
            onEditRequestHandled()
        }
    }
    LaunchedEffect(autoOpenAdd) {
        if (autoOpenAdd) {
            showAdd = true
            onAutoOpenHandled()
        }
    }

    val filtered = remember(state.expenseLogs, selectedMainFilter, query, range, sortOrder) {
        val matching = state.expenseLogs.filter { log ->
            val matchesCat = selectedMainFilter == null || expenseGroupLabel(log) == selectedMainFilter
            matchesCat &&
                matchesQuery(query, log.title, log.vendor, log.notes, log.date, log.catalogueMainCategory, log.catalogueSubcategory) &&
                inDateRange(log.date, range)
        }
        sortExpenses(matching, sortOrder)
    }
    val filteredTotal = filtered.sumOf { it.cost }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
            Spacer(modifier = Modifier.height(6.dp))
            LogFilterBar(
                query = query,
                onQueryChange = onQueryChange,
                range = range,
                onRangeChange = onRangeChange,
                placeholder = stringResource(R.string.costs_search_hint),
                searchExpanded = searchExpanded,
                filtersExpanded = filtersExpanded,
                onToggleFilters = onToggleFilters,
                activeFilterCount = (if (range != DateRange.ALL) 1 else 0) + (if (selectedMainFilter != null) 1 else 0),
                sortControl = {
                    SortMenuButton(
                        options = CostSortOrder.entries,
                        selected = sortOrder,
                        labelOf = { it.displayLabel() },
                        onSelect = onSortOrderChange
                    )
                },
                extraFilterContent = if (categoryChips.isEmpty()) null else {
                    {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedMainFilter == null,
                                onClick = { onSelectedMainFilterChange(null) },
                                label = { Text(stringResource(R.string.costs_all_count, state.expenseLogs.size)) }
                            )
                            categoryChips.forEach { chip ->
                                FilterChip(
                                    selected = selectedMainFilter == chip.label,
                                    onClick = {
                                        onSelectedMainFilterChange(if (selectedMainFilter == chip.label) null else chip.label)
                                    },
                                    label = { Text("${groupDisplayName(chip.label)} (${chip.count})") }
                                )
                            }
                        }
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))

            SummaryCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${selectedMainFilter?.let { groupDisplayName(it) } ?: stringResource(R.string.costs_all_expenses)} (${filtered.size})",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        formatCurrency(filteredTotal, cur),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.fuel_more_options))
                        }
                        DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.costs_bulk_select)) },
                                enabled = filtered.isNotEmpty(),
                                onClick = {
                                    showOverflowMenu = false
                                    selectionMode = true
                                    selectedIds = emptySet()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_export_csv)) },
                                enabled = filtered.isNotEmpty(),
                                onClick = {
                                    showOverflowMenu = false
                                    val csv = FilteredCsvExport.exportExpenses(filtered, cur)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/csv"
                                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.export_csv_subject_costs, state.carProfile.name))
                                        putExtra(Intent.EXTRA_TEXT, csv)
                                    }
                                    context.startActivity(Intent.createChooser(intent, context.getString(R.string.export_csv_chooser)))
                                }
                            )
                        }
                    }
                }
            }

            if (selectionMode) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.costs_selected_count, selectedIds.size),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    selectedIds = if (selectedIds.size == filtered.size) emptySet() else filtered.map { it.id }.toSet()
                                }) { Text(stringResource(R.string.costs_select_all)) }
                                IconButton(onClick = { selectionMode = false; selectedIds = emptySet() }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_cancel))
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                enabled = selectedIds.isNotEmpty(),
                                onClick = { showBulkCategoryDialog = true }
                            ) { Text(stringResource(R.string.costs_recategorise)) }
                            TextButton(
                                enabled = selectedIds.isNotEmpty(),
                                onClick = { showBulkTripDialog = true }
                            ) { Text(stringResource(R.string.costs_link_trip)) }
                            IconButton(
                                enabled = selectedIds.isNotEmpty(),
                                onClick = { showBulkDeleteConfirm = true }
                            ) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.common_delete), tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        message = stringResource(if (state.expenseLogs.isEmpty()) R.string.costs_empty_none else R.string.fuel_empty_filtered),
                        actionLabel = if (state.expenseLogs.isEmpty()) stringResource(R.string.costs_add_first) else null,
                        onAction = if (state.expenseLogs.isEmpty()) { { showAdd = true } } else null
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    if (sortOrder.isDateSorted) {
                        filtered.groupBy { it.date.take(7) }.forEach { (month, entries) ->
                            item(key = "month-$month") {
                                MonthHeader(month, entries.sumOf { it.cost }, entries.size, cur)
                            }
                            items(entries, key = { it.id }) { item ->
                                if (selectionMode) {
                                    val checked = item.id in selectedIds
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                        },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = {
                                                selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                            }
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            ExpenseLogCard(
                                                log = item,
                                                benchmark = remember(item, state.expenseLogs) { costBenchmark(item, state.expenseLogs) },
                                                cur = cur,
                                                dateFormat = dateFormat,
                                                onEdit = { selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id },
                                                onRequestDelete = { pendingDeleteExpense = item }
                                            )
                                        }
                                    }
                                } else {
                                    SwipeToDeleteRow(onRequestDelete = { pendingDeleteExpense = item }) {
                                        ExpenseLogCard(
                                            log = item,
                                            benchmark = remember(item, state.expenseLogs) { costBenchmark(item, state.expenseLogs) },
                                            cur = cur,
                                            dateFormat = dateFormat,
                                            onEdit = { editingExpense = item },
                                            onRequestDelete = { pendingDeleteExpense = item }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            if (selectionMode) {
                                val checked = item.id in selectedIds
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                        }
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        ExpenseLogCard(
                                            log = item,
                                            benchmark = remember(item, state.expenseLogs) { costBenchmark(item, state.expenseLogs) },
                                            cur = cur,
                                            dateFormat = dateFormat,
                                            onEdit = { selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id },
                                            onRequestDelete = { pendingDeleteExpense = item }
                                        )
                                    }
                                }
                            } else {
                                SwipeToDeleteRow(onRequestDelete = { pendingDeleteExpense = item }) {
                                    ExpenseLogCard(
                                        log = item,
                                        benchmark = remember(item, state.expenseLogs) { costBenchmark(item, state.expenseLogs) },
                                        cur = cur,
                                        dateFormat = dateFormat,
                                        onEdit = { editingExpense = item },
                                        onRequestDelete = { pendingDeleteExpense = item }
                                    )
                                }
                            }
                        }
                    }
                }
            }
    }

    if (showCataloguePicker) {
        val editRef = if (pickerForEdit) editingExpense else null
        CostCataloguePickerSheet(
            initialItemId = editRef?.catalogueItemId.orEmpty(),
            initialMainCategoryLabel = editRef?.catalogueMainCategory.orEmpty(),
            initialSubcategoryLabel = editRef?.catalogueSubcategory.orEmpty(),
            onSelect = { resolved ->
                editCatalogue = resolved
                showCataloguePicker = false
                pickerForEdit = false
            },
            onDismiss = {
                showCataloguePicker = false
                pickerForEdit = false
            }
        )
    }

    if (showAdd) {
        ExpenseEntryHost(
            state = state,
            dateFormat = dateFormat,
            defaultTripId = defaultTripId,
            onAdd = { onAddExpense(it); showAdd = false },
            onDismiss = { showAdd = false }
        )
    }

    editingExpense?.let { expToEdit ->
        if (!showCataloguePicker) {
            AddEditExpenseDialog(
                currencySymbol = cur,
                existing = expToEdit,
                catalogueSelection = editCatalogue,
                dateFormat = dateFormat,
                lastOdometer = state.stats.currentOdometerKm,
                allExpenses = state.expenseLogs,
                kmPerDay = state.kmPerDay,
                initialCategory = editCatalogue?.legacyCategory ?: expToEdit.category,
                recentTitles = recentTitles,
                recentVendors = recentVendors,
                defaultInsuranceEndDate = state.carProfile.insuranceNextDueDate,
                existingIsNewestInsurance = remember(state.expenseLogs, expToEdit) {
                    state.expenseLogs.filter { it.category == ExpenseCategory.INSURANCE }
                        .maxWithOrNull(compareBy<ExpenseLog>({ it.date }, { it.id }))?.id == expToEdit.id
                },
                onPickFromCatalogue = {
                    pickerForEdit = true
                    showCataloguePicker = true
                },
                onDismiss = {
                    editingExpense = null
                    editCatalogue = null
                },
                onSave = { date, odo, cat, title, cost, vendor, notes, receipt, claim, catId, mainCat, subCat, accClass, purpose, insEndDate ->
                    onUpdateExpense(
                        expToEdit.copy(
                            date = date,
                            odometerKm = odo,
                            category = cat,
                            title = title,
                            cost = cost,
                            vendor = vendor,
                            notes = notes,
                            receiptUri = receipt,
                            insuranceClaim = claim,
                            catalogueItemId = catId,
                            catalogueMainCategory = mainCat,
                            catalogueSubcategory = subCat,
                            accountingClass = accClass,
                            transactionPurpose = purpose
                        ),
                        insEndDate
                    )
                    editingExpense = null
                    editCatalogue = null
                }
            )
        }
    }

    pendingDeleteExpense?.let { expToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteExpense = null },
            title = { Text(stringResource(R.string.costs_delete_title)) },
            text = {
                Text(stringResource(R.string.costs_delete_confirm, expToDelete.title, formatCurrency(expToDelete.cost, cur)))
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteExpense(expToDelete.id)
                        pendingDeleteExpense = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteExpense = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text(stringResource(R.string.costs_delete_title)) },
            text = { Text(stringResource(R.string.costs_bulk_delete_confirm, selectedIds.size)) },
            confirmButton = {
                Button(
                    onClick = {
                        onBulkDelete(selectedIds)
                        showBulkDeleteConfirm = false
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showBulkCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showBulkCategoryDialog = false },
            title = { Text(stringResource(R.string.costs_recategorise_title, selectedIds.size)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ExpenseCategory.entries.forEach { cat ->
                        TextButton(
                            onClick = {
                                onBulkRecategorize(selectedIds, cat)
                                showBulkCategoryDialog = false
                                selectionMode = false
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(cat.label, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBulkCategoryDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    if (showBulkTripDialog) {
        AlertDialog(
            onDismissRequest = { showBulkTripDialog = false },
            title = { Text(stringResource(R.string.costs_link_trip_title, selectedIds.size)) },
            text = {
                if (state.trips.isEmpty()) {
                    Text(stringResource(R.string.costs_no_trips_available))
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.trips.forEach { trip ->
                            TextButton(
                                onClick = {
                                    if (countExpensesLinkedElsewhere(state.tripLinks, selectedIds, trip.id) > 0) {
                                        // Some are already in another trip: ask before moving them.
                                        pendingMoveTrip = trip
                                    } else {
                                        onBulkLinkTrip(selectedIds, trip.id)
                                        showBulkTripDialog = false
                                        selectionMode = false
                                        selectedIds = emptySet()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${trip.name} (${formatDate(trip.startDate, dateFormat)})", modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBulkTripDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    pendingMoveTrip?.let { trip ->
        val movedCount = countExpensesLinkedElsewhere(state.tripLinks, selectedIds, trip.id)
        AlertDialog(
            onDismissRequest = { pendingMoveTrip = null },
            title = { Text(stringResource(R.string.costs_link_trip_move_title)) },
            text = { Text(pluralStringResource(R.plurals.costs_link_trip_move_body, movedCount, movedCount, trip.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onBulkLinkTrip(selectedIds, trip.id)
                    pendingMoveTrip = null
                    showBulkTripDialog = false
                    selectionMode = false
                    selectedIds = emptySet()
                }) { Text(stringResource(R.string.costs_link_trip_move_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingMoveTrip = null }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
