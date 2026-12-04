package com.carcoststats.app.ui.expenses

import com.carcoststats.app.ui.expenses.dialogs.*

import com.carcoststats.app.ui.expenses.components.*

import com.carcoststats.app.data.catalogue.costBenchmark
import com.carcoststats.app.data.catalogue.CostBenchmark
import com.carcoststats.app.ui.theme.SwipeToDeleteRow
import androidx.compose.foundation.verticalScroll
import com.carcoststats.app.data.model.DateRange
import com.carcoststats.app.data.model.inDateRange
import com.carcoststats.app.domain.fuel.isValidIsoDate
import com.carcoststats.app.data.model.matchesQuery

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
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    /** Trip that new entries are pre-filed under (the automatic trip); 0 = none. */
    defaultTripId: Long = 0L,
    /** Opens the edit sheet for this cost (used when a timeline row is tapped); 0 = none. */
    editRequestId: Long = 0L,
    onEditRequestHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedMainFilter by remember { mutableStateOf<String?>(null) }
    var showCataloguePicker by remember { mutableStateOf(false) }
    var pickerForEdit by remember { mutableStateOf(false) }
    var editCatalogue by remember { mutableStateOf<ResolvedCatalogueSelection?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseLog?>(null) }
    // How many entries sit in each group; the filter menu only lists groups that have entries
    val groupCounts = remember(state.expenseLogs) { state.expenseLogs.groupingBy { expenseGroupLabel(it) }.eachCount() }
    var pendingDeleteExpense by remember { mutableStateOf<ExpenseLog?>(null) }
    val cur = state.carProfile.currencySymbol
    var query by remember { mutableStateOf("") }
    var range by remember { mutableStateOf(DateRange.ALL) }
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

    val filtered = remember(state.expenseLogs, selectedMainFilter, query, range) {
        state.expenseLogs.filter { log ->
            val matchesCat = selectedMainFilter == null || expenseGroupLabel(log) == selectedMainFilter
            matchesCat &&
                matchesQuery(query, log.title, log.vendor, log.notes, log.date, log.catalogueMainCategory, log.catalogueSubcategory) &&
                inDateRange(log.date, range)
        }
    }
    val filteredTotal = filtered.sumOf { it.cost }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
            Spacer(modifier = Modifier.height(10.dp))

            Box {
                OutlinedButton(onClick = { filterMenuOpen = true }) {
                    Text(
                        stringResource(R.string.costs_category_filter, selectedMainFilter?.let { groupDisplayName(it) } ?: stringResource(R.string.common_all)),
                        maxLines = 1
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = filterMenuOpen, onDismissRequest = { filterMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.costs_all_count, state.expenseLogs.size)) },
                        onClick = { selectedMainFilter = null; filterMenuOpen = false }
                    )
                    val labels = CatalogueMainCategory.entries.map { it.label } +
                        listOf(TRIP_PERSONAL_LABEL, ExpenseMigration.UNMAPPED_LABEL)
                    labels.filter { (groupCounts[it] ?: 0) > 0 }.forEach { label ->
                        DropdownMenuItem(
                            text = { Text("${groupDisplayName(label)} (${groupCounts[label]})") },
                            onClick = { selectedMainFilter = label; filterMenuOpen = false }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            LogFilterBar(
                query = query,
                onQueryChange = { query = it },
                range = range,
                onRangeChange = { range = it },
                placeholder = stringResource(R.string.costs_search_hint)
            )
            Spacer(modifier = Modifier.height(8.dp))

            SummaryCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${selectedMainFilter?.let { groupDisplayName(it) } ?: stringResource(R.string.costs_all_expenses)} (${filtered.size})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        formatCurrency(filteredTotal, cur),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.layout.Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            stringResource(if (state.expenseLogs.isEmpty()) R.string.costs_empty_none else R.string.fuel_empty_filtered),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.expenseLogs.isEmpty()) {
                            androidx.compose.material3.Button(onClick = { showAdd = true }) { Text(stringResource(R.string.costs_add_first)) }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    filtered.groupBy { it.date.take(7) }.forEach { (month, entries) ->
                        item(key = "month-$month") {
                            MonthHeader(month, entries.sumOf { it.cost }, entries.size, cur)
                        }
                        items(entries, key = { it.id }) { item ->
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
}

