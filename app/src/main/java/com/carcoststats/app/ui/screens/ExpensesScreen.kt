package com.carcoststats.app.ui.screens

import com.carcoststats.app.data.costBenchmark
import com.carcoststats.app.data.CostBenchmark
import com.carcoststats.app.ui.theme.SwipeToDeleteRow
import androidx.compose.foundation.verticalScroll
import com.carcoststats.app.data.DateRange
import com.carcoststats.app.data.inDateRange
import com.carcoststats.app.data.isValidIsoDate
import com.carcoststats.app.data.matchesQuery

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.AccountingClassification
import com.carcoststats.app.data.CatalogueMainCategory
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.ExpenseMigration
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.ExpenseLog
import com.carcoststats.app.data.ReceiptStore
import com.carcoststats.app.data.ResolvedCatalogueSelection
import com.carcoststats.app.data.VehicleCostCalculator
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CoralRepair
import com.carcoststats.app.ui.theme.IndigoSpares
import com.carcoststats.app.ui.theme.TealSecondary
import androidx.compose.material.icons.filled.Close
import com.carcoststats.app.data.CostLineItem
import com.carcoststats.app.data.mergeLineItemsIntoNotes
import com.carcoststats.app.data.parseLineItemsFromNotes
import com.carcoststats.app.data.sumCostLineItems
import com.carcoststats.app.data.isIncomeOrRecovery
import com.carcoststats.app.data.isWalletTransfer
import com.carcoststats.app.ui.theme.AdaptiveWidthClass
import com.carcoststats.app.ui.theme.LocalAdaptiveWidthClass
import com.carcoststats.app.ui.theme.StatusBadge
import java.time.LocalDate

private enum class ExpenseViewFilter(val label: String) {
    ALL("All"),
    ACTUAL("Actual Expenses"),
    TRANSFERS("Wallet Transfers"),
    INCOME("Income / Recoveries")
}

@Composable
fun ExpensesScreen(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    onAddExpense: (date: String, odometerKm: Int, category: ExpenseCategory, title: String, cost: Double, vendor: String, notes: String, receiptUri: String, insuranceClaim: Double, catalogueItemId: String, catalogueMainCategory: String, catalogueSubcategory: String, accountingClass: String, transactionPurpose: String, insuranceEndDate: String) -> Unit,
    onUpdateExpense: (ExpenseLog, String) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    autoOpenAdd: Boolean = false,
    onAutoOpenHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedMainFilter by remember { mutableStateOf<String?>(null) }
    var txFilter by remember { mutableStateOf(ExpenseViewFilter.ALL) }
    val widthClass = LocalAdaptiveWidthClass.current
    var showCataloguePicker by remember { mutableStateOf(false) }
    var pickerForEdit by remember { mutableStateOf(false) }
    var selectedCatalogue by remember { mutableStateOf<ResolvedCatalogueSelection?>(null) }
    var editCatalogue by remember { mutableStateOf<ResolvedCatalogueSelection?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseLog?>(null) }
    val hasUnmapped = remember(state.expenseLogs) {
        state.expenseLogs.any { it.catalogueMainCategory == ExpenseMigration.UNMAPPED_LABEL || it.catalogueMainCategory.isBlank() }
    }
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
    LaunchedEffect(autoOpenAdd) {
        if (autoOpenAdd) {
            showCataloguePicker = true
            onAutoOpenHandled()
        }
    }

    val filtered = remember(state.expenseLogs, selectedMainFilter, txFilter, query, range) {
        state.expenseLogs.filter { log ->
            val mainLabel = log.catalogueMainCategory.ifBlank { ExpenseMigration.UNMAPPED_LABEL }
            val matchesCat = when (selectedMainFilter) {
                null -> true
                ExpenseMigration.UNMAPPED_LABEL -> mainLabel == ExpenseMigration.UNMAPPED_LABEL
                else -> mainLabel == selectedMainFilter
            }
            val matchesTx = when (txFilter) {
                ExpenseViewFilter.ALL -> true
                ExpenseViewFilter.ACTUAL -> !log.isWalletTransfer() && !log.isIncomeOrRecovery()
                ExpenseViewFilter.TRANSFERS -> log.isWalletTransfer()
                ExpenseViewFilter.INCOME -> log.isIncomeOrRecovery()
            }
            matchesCat && matchesTx &&
                matchesQuery(query, log.title, log.vendor, log.notes, log.date, log.catalogueMainCategory, log.catalogueSubcategory) &&
                inDateRange(log.date, range)
        }
    }
    val filteredActualTotal = filtered.filterNot { it.isWalletTransfer() || it.isIncomeOrRecovery() }.sumOf { it.cost }
    val filteredTransfersTotal = filtered.filter { it.isWalletTransfer() }.sumOf { it.cost }
    val filteredIncomeTotal = filtered.filter { it.isIncomeOrRecovery() }.sumOf { it.cost }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
            Spacer(modifier = Modifier.height(10.dp))

            // One search row; category / period / type filters live behind the filter button
            var filtersOpen by rememberSaveable { mutableStateOf(false) }
            val activeFilters = (if (selectedMainFilter != null) 1 else 0) +
                (if (txFilter != ExpenseViewFilter.ALL) 1 else 0) +
                (if (range != DateRange.ALL) 1 else 0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search costs") },
                    leadingIcon = { androidx.compose.material3.Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            androidx.compose.material3.IconButton(onClick = { query = "" }) {
                                androidx.compose.material3.Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.BadgedBox(
                    badge = {
                        if (activeFilters > 0) androidx.compose.material3.Badge { Text("$activeFilters") }
                    }
                ) {
                    androidx.compose.material3.FilledTonalIconButton(onClick = { filtersOpen = !filtersOpen }) {
                        androidx.compose.material3.Icon(Icons.Default.FilterList, contentDescription = "Filters")
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(visible = filtersOpen) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpenseViewFilter.entries.forEach { f ->
                            FilterChip(selected = txFilter == f, onClick = { txFilter = f }, label = { Text(f.label) })
                        }
                    }
                    Text("Period", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DateRange.entries.forEach { r ->
                            FilterChip(selected = range == r, onClick = { range = r }, label = { Text(r.label) })
                        }
                    }
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedMainFilter == null,
                            onClick = { selectedMainFilter = null },
                            label = { Text("All") }
                        )
                        CatalogueMainCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedMainFilter == cat.label,
                                onClick = { selectedMainFilter = if (selectedMainFilter == cat.label) null else cat.label },
                                label = { Text("${cat.number}. ${cat.label}") }
                            )
                        }
                        if (hasUnmapped) {
                            FilterChip(
                                selected = selectedMainFilter == ExpenseMigration.UNMAPPED_LABEL,
                                onClick = {
                                    selectedMainFilter = if (selectedMainFilter == ExpenseMigration.UNMAPPED_LABEL) null
                                    else ExpenseMigration.UNMAPPED_LABEL
                                },
                                label = { Text("Needs review") }
                            )
                        }
                    }
                    if (activeFilters > 0) {
                        androidx.compose.material3.TextButton(onClick = {
                            selectedMainFilter = null
                            txFilter = ExpenseViewFilter.ALL
                            range = DateRange.ALL
                        }) { Text("Clear filters") }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            SummaryCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${selectedMainFilter ?: txFilter.label} (${filtered.size})",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            formatCurrency(filteredActualTotal, cur),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (filteredTransfersTotal > 0 || filteredIncomeTotal > 0) {
                        Text(
                            buildString {
                                append("Actual expenses ${formatCurrency(filteredActualTotal, cur)}")
                                if (filteredTransfersTotal > 0) append(" • Transfers ${formatCurrency(filteredTransfersTotal, cur)}")
                                if (filteredIncomeTotal > 0) append(" • Income ${formatCurrency(filteredIncomeTotal, cur)}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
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
                            if (state.expenseLogs.isEmpty()) "No expenses yet: service, spares, insurance, tolls or repairs." else "No entries match your filters.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.expenseLogs.isEmpty()) {
                            androidx.compose.material3.Button(onClick = { showCataloguePicker = true }) { Text("Add first cost") }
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
                if (pickerForEdit) {
                    editCatalogue = resolved
                    showCataloguePicker = false
                    pickerForEdit = false
                } else {
                    selectedCatalogue = resolved
                    showCataloguePicker = false
                    showAddDialog = true
                }
            },
            onDismiss = {
                showCataloguePicker = false
                pickerForEdit = false
            }
        )
    }

    if (showAddDialog) {
        AddEditExpenseDialog(
            currencySymbol = cur,
            existing = null,
            catalogueSelection = selectedCatalogue,
            dateFormat = dateFormat,
            lastOdometer = state.stats.currentOdometerKm,
            initialCategory = selectedCatalogue?.legacyCategory ?: ExpenseCategory.SERVICE,
            recentTitles = recentTitles,
            recentVendors = recentVendors,
            defaultInsuranceEndDate = state.carProfile.insuranceNextDueDate,
            onPickFromCatalogue = {
                pickerForEdit = false
                showAddDialog = false
                showCataloguePicker = true
            },
            onDismiss = {
                showAddDialog = false
                selectedCatalogue = null
            },
            onSave = { date, odo, cat, title, cost, vendor, notes, receipt, claim, catId, mainCat, subCat, accClass, purpose, insEndDate ->
                onAddExpense(date, odo, cat, title, cost, vendor, notes, receipt, claim, catId, mainCat, subCat, accClass, purpose, insEndDate)
                showAddDialog = false
                selectedCatalogue = null
            }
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
                initialCategory = editCatalogue?.legacyCategory ?: expToEdit.category,
                recentTitles = recentTitles,
                recentVendors = recentVendors,
                defaultInsuranceEndDate = state.carProfile.insuranceNextDueDate,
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
            title = { Text("Delete Expense Entry?") },
            text = {
                Text("Delete '${expToDelete.title}' (${formatCurrency(expToDelete.cost, cur)})?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteExpense(expToDelete.id)
                        pendingDeleteExpense = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteExpense = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ExpenseLogCard(
    log: ExpenseLog,
    benchmark: CostBenchmark?,
    cur: String,
    dateFormat: DateFormatOption,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hasManagedReceipt = ReceiptStore.isManaged(log.receiptUri)
    val badgeColor: Color = CategoryColors.of(log.category)
    FlatCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = badgeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            log.catalogueMainCategory.ifBlank { log.category.label },
                            color = badgeColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(log.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    benchmark?.let { b ->
                        val pct = kotlin.math.abs(b.percentDiff).toInt()
                        Text(
                            if (b.percentDiff > 0) "$pct% above your usual ${formatCurrency(b.typical, cur)}" else "$pct% below your usual ${formatCurrency(b.typical, cur)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (b.percentDiff > 0) CoralRepair else TealSecondary
                        )
                    }
                    Text(
                        buildString {
                            append("${formatDate(log.date, dateFormat)} • Odo: ${formatKm(log.odometerKm)}")
                            if (log.vendor.isNotBlank()) append(" • ${log.vendor}")
                            if (log.receiptUri.isNotBlank()) append(" • Receipt")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (log.insuranceClaim > 0) {
                        Text(
                            "Bill ${formatCurrency(log.billAmount, cur)} • Insurance paid ${formatCurrency(log.insuranceClaim, cur)} • You paid ${formatCurrency(log.cost, cur)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TealSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    formatCurrency(log.cost, cur),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (log.notes.isNotBlank()) {
                Text(log.notes, style = MaterialTheme.typography.bodySmall)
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

private val QUICK_TITLES: Map<ExpenseCategory, List<String>> = mapOf(
    ExpenseCategory.SERVICE to listOf("Periodic service", "Oil change", "General service", "Wash & polish"),
    ExpenseCategory.MAINTENANCE to listOf("Wheel alignment", "Tyre rotation", "Battery", "AC service"),
    ExpenseCategory.SPARES to listOf("Brake pads", "Air filter", "Wiper blades", "Bulb", "Tyre"),
    ExpenseCategory.REPAIR to listOf("Accident repair", "Dent & paint", "Clutch", "Suspension", "Windshield"),
    ExpenseCategory.ACCESSORIES to listOf("Seat covers", "Floor mats", "Music system", "Dash cam"),
    ExpenseCategory.INSURANCE to listOf("Insurance renewal"),
    ExpenseCategory.TOLL to listOf("Toll"),
    ExpenseCategory.PARKING to listOf("Parking"),
    ExpenseCategory.FINES to listOf("Challan"),
    ExpenseCategory.FOOD to listOf("Food"),
    ExpenseCategory.ACCOMMODATION to listOf("Hotel"),
    ExpenseCategory.OTHER to listOf("PUC", "Road tax", "Fastag recharge")
)

private fun money(v: Double) = String.format(java.util.Locale.US, "%.2f", v).removeSuffix(".00")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditExpenseDialog(
    existing: ExpenseLog?,
    catalogueSelection: ResolvedCatalogueSelection?,
    currencySymbol: String,
    dateFormat: DateFormatOption,
    lastOdometer: Int,
    initialCategory: ExpenseCategory,
    recentTitles: Map<ExpenseCategory, List<String>>,
    recentVendors: List<String>,
    defaultInsuranceEndDate: String = "",
    onPickFromCatalogue: (() -> Unit)?,
    onDismiss: () -> Unit,
    onSave: (String, Int, ExpenseCategory, String, Double, String, String, String, Double, String, String, String, String, String, String) -> Unit
) {
    var category by remember(existing, catalogueSelection) {
        mutableStateOf(catalogueSelection?.legacyCategory ?: existing?.category ?: initialCategory)
    }
    val catItemId = catalogueSelection?.item?.id ?: existing?.catalogueItemId.orEmpty()
    val catMain = catalogueSelection?.item?.mainCategory?.label ?: existing?.catalogueMainCategory.orEmpty()
    val catSub = catalogueSelection?.item?.subcategory ?: existing?.catalogueSubcategory.orEmpty()
    val catAcc = catalogueSelection?.accountingClass?.name ?: existing?.accountingClass.orEmpty()
    val catPurpose = catalogueSelection?.purpose?.name ?: existing?.transactionPurpose.orEmpty()
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now().toString()) }
    var endDateManuallyEdited by remember(existing, catalogueSelection) {
        mutableStateOf(existing != null && existing.category == ExpenseCategory.INSURANCE && defaultInsuranceEndDate.isNotBlank())
    }
    var insuranceEndDate by remember(existing, catalogueSelection) {
        mutableStateOf(
            if (existing != null && existing.category == ExpenseCategory.INSURANCE && defaultInsuranceEndDate.isNotBlank()) {
                defaultInsuranceEndDate
            } else {
                runCatching { LocalDate.parse(existing?.date ?: LocalDate.now().toString()).plusYears(1).toString() }.getOrDefault("")
            }
        )
    }
    // New entries start from the last known odometer so only a small change is needed
    var odoText by remember {
        mutableStateOf(existing?.odometerKm?.let { if (it > 0) it.toString() else "" } ?: if (lastOdometer > 0) lastOdometer.toString() else "")
    }
    var title by remember(existing, catalogueSelection) {
        mutableStateOf(catalogueSelection?.item?.name ?: existing?.title ?: "")
    }
    val parsedExisting = remember(existing) { parseLineItemsFromNotes(existing?.notes.orEmpty()) }
    var useItemizedParts by remember(existing) { mutableStateOf(parsedExisting.first.isNotEmpty()) }
    var lineItems by remember(existing, catalogueSelection) {
        mutableStateOf(
            when {
                parsedExisting.first.isNotEmpty() -> parsedExisting.first.map { it.name to money(it.amount) }
                catalogueSelection != null -> listOf(catalogueSelection.item.name to "")
                else -> listOf("" to "")
            }
        )
    }
    var showAddPartPicker by remember { mutableStateOf(false) }

    // The amount typed is the full bill; what the owner pays is the bill minus the insurer's share
    var billText by remember { mutableStateOf(existing?.let { money(it.billAmount) } ?: "") }
    var claimText by remember { mutableStateOf(existing?.insuranceClaim?.takeIf { it > 0 }?.let { money(it) } ?: "") }
    var vendor by remember { mutableStateOf(existing?.vendor ?: "") }
    var notes by remember { mutableStateOf(if (parsedExisting.first.isNotEmpty()) parsedExisting.second else existing?.notes.orEmpty()) }
    var receiptUri by remember { mutableStateOf(existing?.receiptUri ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedLineItems = lineItems.mapNotNull { (name, amtStr) ->
        val amt = amtStr.trim().toDoubleOrNull()
        if (name.isNotBlank() && amt != null && amt > 0.0) CostLineItem(name.trim(), amt) else null
    }
    val itemizedTotal = sumCostLineItems(parsedLineItems)
    val bill = if (useItemizedParts) (if (parsedLineItems.isNotEmpty()) itemizedTotal else null) else billText.trim().toDoubleOrNull()
    val claim = if (category.claimable) (claimText.trim().toDoubleOrNull() ?: 0.0) else 0.0
    val youPay = if (bill != null) bill - claim else null
    val titleChips = (recentTitles[category].orEmpty() + QUICK_TITLES[category].orEmpty()).distinct().take(8)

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (existing == null) "Add cost" else "Edit cost",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (onPickFromCatalogue != null) {
                    TextButton(onClick = onPickFromCatalogue) { Text("Change item") }
                }
            }
            if (catMain.isNotBlank() || catAcc.isNotBlank()) {
                val accEnum = runCatching { AccountingClassification.valueOf(catAcc) }.getOrNull()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (catMain.isNotBlank()) {
                            Text("Category: $catMain", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        if (catSub.isNotBlank()) {
                            Text("Subcategory: $catSub", style = MaterialTheme.typography.labelSmall)
                        }
                        if (accEnum != null) {
                            Text(
                                "Classification: ${accEnum.label}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = classificationColor(accEnum)
                            )
                        }
                    }
                }
            }
                // Old ExpenseCategory chips removed: category is assigned by the 3-level Smart Cost Catalogue.
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What was it for?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (titleChips.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        titleChips.forEach { t ->
                            SuggestionChip(onClick = { title = t }, label = { Text(t) })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DatePickerField(
                        value = date,
                        onValueChange = { newDate ->
                            date = newDate
                            if (category == ExpenseCategory.INSURANCE && !endDateManuallyEdited) {
                                runCatching { LocalDate.parse(newDate).plusYears(1).toString() }
                                    .onSuccess { insuranceEndDate = it }
                            }
                        },
                        label = if (category == ExpenseCategory.INSURANCE) "Start date" else "Date",
                        dateFormat = dateFormat,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = odoText,
                        onValueChange = { odoText = it.filter(Char::isDigit) },
                        label = { Text("Odo (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (category == ExpenseCategory.INSURANCE) {
                    DatePickerField(
                        value = insuranceEndDate,
                        onValueChange = {
                            insuranceEndDate = it
                            endDateManuallyEdited = true
                        },
                        label = "Insurance end / due date",
                        dateFormat = dateFormat,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !useItemizedParts,
                        onClick = {
                            if (useItemizedParts && itemizedTotal > 0.0) {
                                billText = money(itemizedTotal)
                            }
                            useItemizedParts = false
                        },
                        label = { Text("Whole sum") }
                    )
                    FilterChip(
                        selected = useItemizedParts,
                        onClick = {
                            if (!useItemizedParts) {
                                val currentAmt = billText.trim()
                                val firstName = title.trim().ifBlank { catalogueSelection?.item?.name.orEmpty() }
                                if (lineItems.size == 1 && lineItems[0].second.isBlank() && currentAmt.isNotBlank()) {
                                    lineItems = listOf((lineItems[0].first.ifBlank { firstName }) to currentAmt)
                                } else if (lineItems.isEmpty()) {
                                    lineItems = listOf(firstName to currentAmt)
                                }
                            }
                            useItemizedParts = true
                        },
                        label = { Text("Multiple items") }
                    )
                }
                if (!useItemizedParts) {
                    OutlinedTextField(
                        value = billText,
                        onValueChange = { billText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(if (category.claimable) "Total bill ($currencySymbol)" else "Cost ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            lineItems.forEachIndexed { index, (itemName, itemAmt) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = itemName,
                                        onValueChange = { updated ->
                                            lineItems = lineItems.toMutableList().also {
                                                it[index] = updated to itemAmt
                                            }
                                        },
                                        label = { Text("Item ${index + 1}") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = itemAmt,
                                        onValueChange = { updated ->
                                            val filtered = updated.filter { ch -> ch.isDigit() || ch == '.' }
                                            lineItems = lineItems.toMutableList().also {
                                                it[index] = itemName to filtered
                                            }
                                        },
                                        label = { Text(currencySymbol) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                    if (lineItems.size > 1) {
                                        IconButton(
                                            onClick = {
                                                lineItems = lineItems.toMutableList().also { it.removeAt(index) }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove item")
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = { lineItems = lineItems + ("" to "") }
                                ) { Text("+ Add item") }
                                TextButton(
                                    onClick = { showAddPartPicker = true }
                                ) { Text("+ From catalogue") }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Total (${parsedLineItems.size} items)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    formatCurrency(itemizedTotal, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TealSecondary
                                )
                            }
                        }
                    }
                }
                if (category.claimable) {
                    OutlinedTextField(
                        value = claimText,
                        onValueChange = { claimText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Insurance claim paid by insurer (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (claim > 0 && youPay != null) {
                        Text(
                            if (youPay >= 0) "You pay ${formatCurrency(youPay, currencySymbol)} (counted in running cost) \u2022 " +
                                "Insurance benefit ${formatCurrency(claim, currencySymbol)}"
                            else "Claim is more than the bill",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (youPay >= 0) TealSecondary else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text(if (category.claimable) "Workshop / Insurer" else "Vendor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (recentVendors.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        recentVendors.forEach { v -> SuggestionChip(onClick = { vendor = v }, label = { Text(v) }) }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                ReceiptField(value = receiptUri, onValueChange = { receiptUri = it })
                ReceiptScanPanel(
                    receiptPath = receiptUri, dateFormat = dateFormat, currencySymbol = currencySymbol,
                    onUseMerchant = { vendor = it },
                    onUseDate = { date = it },
                    onUseAmount = { billText = money(it) }
                )
            errorMsg?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        val odo = odoText.trim().toIntOrNull() ?: 0
                        val nonEmptyRows = lineItems.filter { it.first.isNotBlank() || it.second.isNotBlank() }
                        val hasIncompleteRow = useItemizedParts && nonEmptyRows.any {
                            val amt = it.second.trim().toDoubleOrNull()
                            it.first.isBlank() || amt == null || amt <= 0.0
                        }
                        val effectiveTitle = title.trim().ifBlank {
                            if (useItemizedParts && parsedLineItems.isNotEmpty()) {
                                if (parsedLineItems.size == 1) parsedLineItems[0].name
                                else "${parsedLineItems[0].name} + ${parsedLineItems.size - 1} more"
                            } else category.label
                        }
                        val effectiveNotes = if (useItemizedParts) {
                            mergeLineItemsIntoNotes(notes, parsedLineItems)
                        } else {
                            notes.trim()
                        }
                        val trimmedInsEnd = if (category == ExpenseCategory.INSURANCE) insuranceEndDate.trim() else ""
                        if (!isValidIsoDate(date.trim())) {
                            errorMsg = "Pick a valid date."
                        } else if (category == ExpenseCategory.INSURANCE && !isValidIsoDate(trimmedInsEnd)) {
                            errorMsg = "Pick a valid insurance end date."
                        } else if (category == ExpenseCategory.INSURANCE && LocalDate.parse(trimmedInsEnd).isBefore(LocalDate.parse(date.trim()))) {
                            errorMsg = "Insurance end date must be on or after the start date."
                        } else if (hasIncompleteRow) {
                            errorMsg = "Enter a name and positive amount for each item, or remove empty rows."
                        } else if (bill == null || bill <= 0) {
                            errorMsg = if (useItemizedParts) "Add at least one item with an amount." else "Enter the amount."
                        } else if (claim < 0 || claim > bill) {
                            errorMsg = "The insurance claim cannot be more than the bill."
                        } else {
                            onSave(date.trim(), odo, category, effectiveTitle, bill - claim, vendor.trim(), effectiveNotes, receiptUri.trim(), claim, catItemId, catMain, catSub, catAcc, catPurpose, trimmedInsEnd)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(if (existing == null) "Save" else "Update") }
            }
        }
    }
    if (showAddPartPicker) {
        CostCataloguePickerSheet(
            onSelect = { resolved ->
                val pickedName = resolved.item.name
                val emptyIdx = lineItems.indexOfFirst { it.first.isBlank() && it.second.isBlank() }
                lineItems = if (emptyIdx >= 0) {
                    lineItems.toMutableList().also { it[emptyIdx] = pickedName to "" }
                } else {
                    lineItems + (pickedName to "")
                }
                showAddPartPicker = false
            },
            onDismiss = { showAddPartPicker = false }
        )
    }
}
