package com.carcoststats.app.ui.expenses.dialogs

import com.carcoststats.app.ui.common.rememberValidationText
import com.carcoststats.app.R
import androidx.compose.ui.res.stringResource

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
import androidx.compose.ui.unit.dp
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
import com.carcoststats.app.domain.fuel.validateExpenseEntryInline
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
import com.carcoststats.app.ui.expenses.CostCataloguePickerSheet
import com.carcoststats.app.ui.expenses.classificationColor
import com.carcoststats.app.ui.expenses.components.QUICK_TITLES
import com.carcoststats.app.ui.expenses.receipts.ReceiptField
import com.carcoststats.app.ui.expenses.receipts.ReceiptScanPanel


internal fun money(v: Double) = String.format(java.util.Locale.US, "%.2f", v).removeSuffix(".00")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddEditExpenseDialog(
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
    onSave: (String, Int, ExpenseCategory, String, Double, String, String, String, Double, String, String, String, String, String, String) -> Unit,
    /** Editing an older insurance entry must not show the vehicle's current due date. */
    existingIsNewestInsurance: Boolean = true,
    /** Values carried over from the quick-add sheet. */
    initialTitle: String = "",
    initialBill: String = "",
    initialDate: String = "",
    initialVendor: String = "",
    initialOdometer: String = "",
    initialReceipt: String = "",
    /** The insurance due date already picked in the quick sheet (blank = work it out). */
    initialInsuranceEnd: String = "",
    /** New entries can be filed under a trip; hidden while editing or when no handler is given. */
    trips: List<Trip> = emptyList(),
    tripId: Long = 0L,
    onTripChange: ((Long) -> Unit)? = null,
    allExpenses: List<ExpenseLog> = emptyList(),
    kmPerDay: Double? = null
) {
    var category by remember(existing, catalogueSelection) {
        mutableStateOf(catalogueSelection?.legacyCategory ?: existing?.category ?: initialCategory)
    }
    val catItemId = catalogueSelection?.item?.id ?: existing?.catalogueItemId.orEmpty()
    val catMain = catalogueSelection?.item?.mainCategory?.label ?: existing?.catalogueMainCategory.orEmpty()
    val catSub = catalogueSelection?.item?.subcategory ?: existing?.catalogueSubcategory.orEmpty()
    val catAcc = catalogueSelection?.accountingClass?.name ?: existing?.accountingClass.orEmpty()
    val catPurpose = catalogueSelection?.purpose?.name ?: existing?.transactionPurpose.orEmpty()
    var date by remember { mutableStateOf(existing?.date ?: initialDate.ifBlank { LocalDate.now().toString() }) }
    var endDateManuallyEdited by remember(existing, catalogueSelection) {
        mutableStateOf(
            (existing != null && existing.category == ExpenseCategory.INSURANCE &&
                existingIsNewestInsurance && defaultInsuranceEndDate.isNotBlank()) ||
                (existing == null && initialInsuranceEnd.isNotBlank())
        )
    }
    var insuranceEndDate by remember(existing, catalogueSelection) {
        mutableStateOf(
            if (existing != null && existing.category == ExpenseCategory.INSURANCE) {
                insuranceEndDateForEdit(existing.date, existingIsNewestInsurance, defaultInsuranceEndDate)
            } else if (existing == null && initialInsuranceEnd.isNotBlank()) {
                initialInsuranceEnd
            } else {
                runCatching { LocalDate.parse(existing?.date ?: date).plusYears(1).toString() }.getOrDefault("")
            }
        )
    }
    // New entries start from the last known odometer so only a small change is needed
    var odoText by remember {
        mutableStateOf(existing?.odometerKm?.let { if (it > 0) it.toString() else "" } ?: initialOdometer.ifBlank { if (lastOdometer > 0) lastOdometer.toString() else "" })
    }
    var title by remember(existing, catalogueSelection) {
        mutableStateOf(catalogueSelection?.item?.name ?: existing?.title ?: initialTitle)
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
    var billText by remember { mutableStateOf(existing?.let { money(it.billAmount) } ?: initialBill) }
    var claimText by remember { mutableStateOf(existing?.insuranceClaim?.takeIf { it > 0 }?.let { money(it) } ?: "") }
    var vendor by remember { mutableStateOf(existing?.vendor ?: initialVendor) }
    var notes by remember { mutableStateOf(if (parsedExisting.first.isNotEmpty()) parsedExisting.second else existing?.notes.orEmpty()) }
    var receiptUri by remember { mutableStateOf(existing?.receiptUri ?: initialReceipt) }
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
    val validationText = rememberValidationText()
    val liveWarnings = remember(date, odoText, bill, allExpenses, kmPerDay, existing, validationText) {
        val others = allExpenses.filter { it.id != existing?.id }
        validateExpenseEntryInline(
            others = others,
            date = date,
            odometerKm = odoText.trim().toIntOrNull(),
            totalBillAmount = bill,
            avgKmPerDay = kmPerDay,
            text = validationText
        )
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = androidx.compose.ui.platform.LocalContext.current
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
                    stringResource(if (existing == null) R.string.expense_add_cost else R.string.expense_edit_cost),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (onPickFromCatalogue != null) {
                    TextButton(onClick = onPickFromCatalogue) { Text(stringResource(R.string.expense_change_item)) }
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
                            Text(stringResource(R.string.expense_category_val, catMain), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        if (catSub.isNotBlank()) {
                            Text(stringResource(R.string.expense_subcategory_val, catSub), style = MaterialTheme.typography.labelSmall)
                        }
                        if (accEnum != null) {
                            Text(
                                stringResource(R.string.expense_classification_val, accEnum.label),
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
                    label = { Text(stringResource(R.string.costs_what_was_it_for)) },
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
                        label = stringResource(if (category == ExpenseCategory.INSURANCE) R.string.expense_start_date else R.string.common_date),
                        dateFormat = dateFormat,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = odoText,
                        onValueChange = { odoText = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.reminders_odo_km_label)) },
                        supportingText = liveWarnings.odometerWarning?.let { w -> { Text(w, color = AmberAccent) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                liveWarnings.dateWarning?.let { w ->
                    Text(w, color = AmberAccent, style = MaterialTheme.typography.bodySmall)
                }
                if (category == ExpenseCategory.INSURANCE) {
                    DatePickerField(
                        value = insuranceEndDate,
                        onValueChange = {
                            insuranceEndDate = it
                            endDateManuallyEdited = true
                        },
                        label = stringResource(R.string.costs_insurance_end_due_date),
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
                        label = { Text(stringResource(R.string.costs_whole_sum)) }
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
                        label = { Text(stringResource(R.string.costs_multiple_items)) }
                    )
                }
                if (!useItemizedParts) {
                    OutlinedTextField(
                        value = billText,
                        onValueChange = { billText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(if (category.claimable) R.string.expense_total_bill else R.string.expense_cost_label, currencySymbol)) },
                        supportingText = liveWarnings.duplicateWarning?.let { w -> { Text(w, color = AmberAccent) } },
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
                                        label = { Text(stringResource(R.string.expense_item_n, index + 1)) },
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
                                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.costs_remove_item))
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
                                ) { Text(stringResource(R.string.expense_add_item)) }
                                TextButton(
                                    onClick = { showAddPartPicker = true }
                                ) { Text(stringResource(R.string.expense_from_catalogue)) }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.expense_total_items, parsedLineItems.size),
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
                        label = { Text(stringResource(R.string.costs_insurance_claim_paid_by_insurer_optional)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (claim > 0 && youPay != null) {
                        Text(
                            if (youPay >= 0) stringResource(R.string.expense_you_pay, formatCurrency(youPay, currencySymbol)) +
                                stringResource(R.string.expense_insurance_benefit, formatCurrency(claim, currencySymbol))
                            else stringResource(R.string.expense_claim_exceeds),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (youPay >= 0) TealSecondary else MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text(if (category.claimable) stringResource(R.string.expense_workshop_insurer) else stringResource(R.string.expense_vendor)) },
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
                    label = { Text(stringResource(R.string.common_notes_opt)) },
                    modifier = Modifier.fillMaxWidth()
                )
                ReceiptField(value = receiptUri, onValueChange = { receiptUri = it })
                ReceiptScanPanel(
                    receiptPath = receiptUri, dateFormat = dateFormat, currencySymbol = currencySymbol,
                    onUseMerchant = { vendor = it },
                    onUseDate = { date = it },
                    onUseAmount = { billText = money(it) }
                )
            if (existing == null && onTripChange != null) {
                TripChipRow(trips = trips, selectedTripId = tripId, onSelect = onTripChange)
            }
            errorMsg?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.common_cancel)) }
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
                                else context.getString(R.string.expense_items_summary, parsedLineItems[0].name, parsedLineItems.size - 1)
                            } else category.label
                        }
                        val effectiveNotes = if (useItemizedParts) {
                            mergeLineItemsIntoNotes(notes, parsedLineItems)
                        } else {
                            notes.trim()
                        }
                        val trimmedInsEnd = if (category == ExpenseCategory.INSURANCE) insuranceEndDate.trim() else ""
                        if (!isValidIsoDate(date.trim())) {
                            errorMsg = context.getString(R.string.expense_err_valid_date)
                        } else if (category == ExpenseCategory.INSURANCE && !isValidIsoDate(trimmedInsEnd)) {
                            errorMsg = context.getString(R.string.expense_err_valid_ins_date)
                        } else if (category == ExpenseCategory.INSURANCE && LocalDate.parse(trimmedInsEnd).isBefore(LocalDate.parse(date.trim()))) {
                            errorMsg = context.getString(R.string.expense_err_ins_before_start)
                        } else if (hasIncompleteRow) {
                            errorMsg = context.getString(R.string.expense_err_each_item)
                        } else if (bill == null || bill <= 0) {
                            errorMsg = if (useItemizedParts) context.getString(R.string.expense_err_min_one_item) else context.getString(R.string.expense_err_enter_amount)
                        } else if (claim < 0 || claim > bill) {
                            errorMsg = context.getString(R.string.expense_err_claim_exceeds)
                        } else {
                            onSave(date.trim(), odo, category, effectiveTitle, bill - claim, vendor.trim(), effectiveNotes, receiptUri.trim(), claim, catItemId, catMain, catSub, catAcc, catPurpose, trimmedInsEnd)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(stringResource(if (existing == null) R.string.common_save else R.string.common_update)) }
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
