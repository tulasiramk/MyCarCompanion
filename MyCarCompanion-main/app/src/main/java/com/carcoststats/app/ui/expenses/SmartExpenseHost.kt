package com.carcoststats.app.ui.expenses

import com.carcoststats.app.ui.common.rememberValidationText
import com.carcoststats.app.R
import com.carcoststats.app.domain.fuel.validateExpenseEntryInline
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.TealSecondary
import androidx.compose.ui.res.stringResource

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.catalogue.AccountingClassification
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.data.catalogue.BillLine
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.catalogue.CataloguePrefs
import com.carcoststats.app.data.catalogue.CostCatalogue
import com.carcoststats.app.data.catalogue.CostCatalogueItem
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.catalogue.EntryChoice
import com.carcoststats.app.data.catalogue.EntrySuggest
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.catalogue.NewExpense
import com.carcoststats.app.data.catalogue.QUICK_ENTRY_CHIPS
import com.carcoststats.app.data.catalogue.TransactionPurpose
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.TripChipRow
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.expenses.receipts.ReceiptField
import com.carcoststats.app.ui.expenses.receipts.ReceiptScanPanel

/** Everything typed so far in the quick sheet; kept by the host so it survives opening the catalogue browser. */
internal data class SmartDraft(
    /** The bill's items; the first is always there, extra ones are added with "Add another item". */
    val lines: List<BillLine> = listOf(BillLine()),
    val odometer: String = "",
    val date: String = LocalDate.now().toString(),
    val vendor: String = "",
    val receiptUri: String = "",
    /** The insurance due date once the person picked one; blank = one year from the date. */
    val insuranceEnd: String = "",
    val notes: String = "",
    val insuranceClaim: String = "",
    val tripId: Long = 0L
)

private enum class EntryStage { SMART, PICKER }

private fun formatMoneyInput(v: Double): String =
    String.format(java.util.Locale.US, "%.2f", v).removeSuffix(".00")

private fun choiceFromExisting(log: ExpenseLog): EntryChoice {
    val item = log.catalogueItemId.takeIf { it.isNotBlank() }?.let { CostCatalogue.byId(it) }
    val purpose = runCatching { TransactionPurpose.valueOf(log.transactionPurpose) }
        .getOrDefault(TransactionPurpose.DEFAULT)
    return if (item != null) {
        EntrySuggest.choiceFromItem(item, purpose)
    } else {
        EntryChoice(
            title = log.title.ifBlank { log.category.label },
            category = log.category,
            accountingClass = log.accountingClass
        )
    }
}

/**
 * The unified cost entry sheet: 75% "What for" + 25% "Amount" side-by-side, odometer below,
 * multi-item bills with a shared billId, date, receipt scan, vendor, trip, and optional notes/claim.
 *
 * [lockedTripId] > 0 pre-selects that trip (used from a trip's own screen); otherwise [defaultTripId] is used.
 * [existingBill] non-empty opens the sheet in edit mode for a multi-item bill.
 */
@Composable
fun ExpenseEntryHost(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    defaultTripId: Long,
    lockedTripId: Long = 0L,
    existingBill: List<ExpenseLog> = emptyList(),
    onAdd: (List<NewExpense>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE) }
    val startTrip = if (lockedTripId > 0L) lockedTripId else defaultTripId
    val odometer = state.odometerKm
    var stage by remember { mutableStateOf(EntryStage.SMART) }
    var pickerLine by remember { mutableStateOf(0) }
    var draft by remember(existingBill) {
        mutableStateOf(
            if (existingBill.isNotEmpty()) {
                val first = existingBill.first()
                val totalClaim = existingBill.sumOf { it.insuranceClaim }
                SmartDraft(
                    lines = existingBill.map { e ->
                        BillLine(
                            text = e.title,
                            amount = formatMoneyInput(e.billAmount),
                            choice = choiceFromExisting(e)
                        )
                    },
                    odometer = if (first.odometerKm > 0) first.odometerKm.toString() else "",
                    date = first.date,
                    vendor = first.vendor,
                    receiptUri = existingBill.firstOrNull { it.receiptUri.isNotBlank() }?.receiptUri.orEmpty(),
                    notes = existingBill.firstOrNull { it.notes.isNotBlank() }?.notes.orEmpty(),
                    insuranceClaim = if (totalClaim > 0.0) formatMoneyInput(totalClaim) else "",
                    tripId = startTrip
                )
            } else {
                SmartDraft(odometer = if (odometer > 0) odometer.toString() else "", tripId = startTrip)
            }
        )
    }
    val customItems = remember(prefs) { CataloguePrefs.getCustomItems(prefs).map { it.toCatalogueItem() } }
    val recentVendors = remember(state.expenseLogs) {
        state.expenseLogs.map { it.vendor.trim() }.filter { it.isNotBlank() }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }.take(6)
    }
    val vendorByItem = remember(state.expenseLogs) {
        buildMap<String, String> {
            state.expenseLogs.forEach { e ->
                val v = e.vendor.trim()
                if (v.isNotBlank()) {
                    if (e.catalogueItemId.isNotBlank()) putIfAbsent(e.catalogueItemId, v)
                    if (e.title.isNotBlank()) putIfAbsent("title:${e.title.trim().lowercase()}", v)
                    putIfAbsent("cat:${e.category.name}", v)
                }
            }
        }
    }
    val lastBillLogs = remember(state.expenseLogs) {
        val newest = state.expenseLogs.firstOrNull() ?: return@remember emptyList()
        if (newest.billId.isNotBlank()) {
            state.expenseLogs.filter { it.billId == newest.billId }
        } else {
            listOf(newest)
        }
    }

    fun suggestedVendorFor(c: EntryChoice?): String? {
        if (c == null) return null
        return c.catalogueItemId.takeIf { it.isNotBlank() }?.let { vendorByItem[it] }
            ?: vendorByItem["title:${c.title.trim().lowercase()}"]
            ?: vendorByItem["cat:${c.category.name}"]
    }

    fun finish(list: List<NewExpense>) {
        list.forEach { e -> e.catalogueItemId.takeIf { it.isNotBlank() }?.let { CataloguePrefs.recordUse(prefs, it) } }
        onAdd(list)
    }

    when (stage) {
        EntryStage.SMART -> SmartExpenseSheet(
            draft = draft,
            isEditingBill = existingBill.isNotEmpty(),
            existingBillId = existingBill.firstOrNull()?.billId.orEmpty(),
            lastBillLogs = lastBillLogs,
            suggestedVendorFor = ::suggestedVendorFor,
            onDraft = { draft = it },
            customItems = customItems,
            prefs = prefs,
            currencySymbol = state.carProfile.currencySymbol,
            dateFormat = dateFormat,
            trips = state.trips,
            fallbackOdometer = odometer,
            recentVendors = recentVendors,
            onBrowse = { line -> pickerLine = line; stage = EntryStage.PICKER },
            onSave = { finish(it) },
            onDismiss = onDismiss
        )
        EntryStage.PICKER -> CostCataloguePickerSheet(
            onSelect = { resolved ->
                val c = EntrySuggest.choiceFromSelection(resolved)
                val i = pickerLine.coerceIn(0, draft.lines.lastIndex)
                val autoVendor = if (draft.vendor.isBlank()) suggestedVendorFor(c).orEmpty() else draft.vendor
                draft = draft.copy(
                    lines = draft.lines.mapIndexed { idx, l -> if (idx == i) l.copy(text = c.title, choice = c) else l },
                    vendor = autoVendor
                )
                stage = EntryStage.SMART
            },
            onDismiss = { stage = EntryStage.SMART }
        )
    }
}

private fun amountFilter(old: String, v: String): String {
    val f = v.filter { it.isDigit() || it == '.' }
    return if (f.count { it == '.' } > 1) old else f
}

/**
 * Renders one bill item row: 75% "What for" and 25% "Amount" (plus optional remove button for extra lines),
 * followed by full-width suggestions, quick chips, and category classification hints below.
 */
@Composable
private fun BillLineRowWithHints(
    line: BillLine,
    whatForLabel: String,
    currencySymbol: String,
    customItems: List<CostCatalogueItem>,
    quickChoices: List<Pair<String, EntryChoice>>,
    focus: FocusRequester?,
    onLine: (BillLine) -> Unit,
    onBrowse: () -> Unit,
    onRemove: (() -> Unit)? = null
) {
    val suggestions = remember(line.text, line.choice, customItems) {
        if (line.choice != null) emptyList() else EntrySuggest.suggest(line.text, customItems)
    }
    fun pick(c: EntryChoice) = onLine(line.copy(text = c.title, choice = c))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = line.text,
                onValueChange = { v ->
                    val keep = line.choice?.takeIf { it.title == v }
                    onLine(line.copy(text = v, choice = keep))
                },
                label = { Text(whatForLabel, maxLines = 1) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = (if (focus != null) Modifier.focusRequester(focus) else Modifier).weight(0.75f)
            )
            OutlinedTextField(
                value = line.amount,
                onValueChange = { v -> onLine(line.copy(amount = amountFilter(line.amount, v))) },
                label = { Text(currencySymbol, maxLines = 1) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.weight(0.25f)
            )
            if (onRemove != null) {
                IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.costs_remove_item))
                }
            }
        }

        if (line.choice == null && line.text.isNotBlank()) {
            Column {
                suggestions.forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pick(EntrySuggest.choiceFromItem(item)) }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(item.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${item.mainCategory.label} \u203A ${item.subcategory}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    HorizontalDivider()
                }
                if (suggestions.isEmpty()) {
                    Text(
                        if (EntrySuggest.fallbackForText(line.text) == null) {
                            stringResource(R.string.costs_no_catalogue_match_other, line.text.trim())
                        } else {
                            stringResource(R.string.costs_no_catalogue_match_auto, line.text.trim())
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (line.choice == null) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChoices.forEach { (chipLabel, c) ->
                    FilterChip(selected = false, onClick = { pick(c) }, label = { Text(chipLabel, maxLines = 1) })
                }
            }
            TextButton(onClick = onBrowse) { Text(stringResource(R.string.catalogue_browse_all)) }
        }

        line.choice?.let { c ->
            val acc = runCatching { AccountingClassification.valueOf(c.accountingClass) }.getOrNull()
            Text(
                when {
                    c.item != null -> "${c.catalogueMainCategory} \u203A ${c.catalogueSubcategory}" +
                        (acc?.let { " \u2022 ${it.shortLabel}" } ?: "")
                    acc == AccountingClassification.EXCLUDED_NON_VEHICLE -> stringResource(R.string.costs_trip_spending_hint)
                    else -> c.category.label
                },
                style = MaterialTheme.typography.bodySmall,
                color = acc?.let { classificationColor(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (c.needsPurpose && c.item != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = c.purpose == TransactionPurpose.REPLACEMENT_REPAIR,
                        onClick = { onLine(line.copy(choice = EntrySuggest.choiceFromItem(c.item, TransactionPurpose.REPLACEMENT_REPAIR))) },
                        label = { Text(stringResource(R.string.costs_replacement_repair)) }
                    )
                    FilterChip(
                        selected = c.purpose == TransactionPurpose.UPGRADE_ADDITION,
                        onClick = { onLine(line.copy(choice = EntrySuggest.choiceFromItem(c.item, TransactionPurpose.UPGRADE_ADDITION))) },
                        label = { Text(stringResource(R.string.costs_upgrade)) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartExpenseSheet(
    draft: SmartDraft,
    isEditingBill: Boolean,
    existingBillId: String,
    lastBillLogs: List<ExpenseLog>,
    suggestedVendorFor: (EntryChoice?) -> String?,
    onDraft: (SmartDraft) -> Unit,
    customItems: List<CostCatalogueItem>,
    prefs: android.content.SharedPreferences,
    currencySymbol: String,
    dateFormat: DateFormatOption,
    trips: List<com.carcoststats.app.data.trips.Trip>,
    fallbackOdometer: Int,
    recentVendors: List<String>,
    onBrowse: (Int) -> Unit,
    allExpenses: List<ExpenseLog> = emptyList(),
    kmPerDay: Double? = null,
    onSave: (List<NewExpense>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focus = remember { FocusRequester() }
    var error by remember { mutableStateOf<String?>(null) }
    var showDateField by remember { mutableStateOf(false) }
    var showExtras by remember { mutableStateOf(draft.notes.isNotBlank() || draft.insuranceClaim.isNotBlank()) }
    val today = remember { LocalDate.now().toString() }
    val yesterday = remember { LocalDate.now().minusDays(1).toString() }

    LaunchedEffect(Unit) { if (!isEditingBill) runCatching { focus.requestFocus() } }

    val favourites = remember(prefs) { CataloguePrefs.getFavourites(prefs).toList() }
    val recents = remember(prefs) { CataloguePrefs.getRecentIds(prefs) }
    val itemsById = remember(customItems) { customItems.associateBy { it.id } }
    val quickChoices: List<Pair<String, EntryChoice>> = remember(favourites, recents, customItems) {
        val seen = mutableSetOf<String>()
        val out = mutableListOf<Pair<String, EntryChoice>>()
        (favourites + recents).mapNotNull { CostCatalogue.byId(it) ?: itemsById[it] }.take(5).forEach { item ->
            if (seen.add(item.id)) out += item.name to EntrySuggest.choiceFromItem(item)
        }
        QUICK_ENTRY_CHIPS.forEach { chip ->
            val key = chip.itemId ?: "fallback_${chip.label}"
            if (key !in seen) {
                EntrySuggest.choiceFromChip(chip)?.let { seen.add(key); out += chip.label to it }
            }
        }
        out
    }

    fun setLine(i: Int, line: BillLine) {
        val autoVendor = if (draft.vendor.isBlank()) suggestedVendorFor(line.choice).orEmpty() else draft.vendor
        onDraft(
            draft.copy(
                lines = draft.lines.mapIndexed { idx, l -> if (idx == i) line else l },
                vendor = autoVendor
            )
        )
        error = null
    }

    val resolvedChoices = draft.lines.map { it.choice ?: EntrySuggest.choiceForTyped(it.text, customItems) }
    val hasInsurance = resolvedChoices.any { it?.category == ExpenseCategory.INSURANCE }
    val hasClaimable = resolvedChoices.any { it?.category?.claimable == true }
    val insuranceEnd = draft.insuranceEnd.ifBlank { EntrySuggest.defaultInsuranceEnd(draft.date) }
    val billTotal = draft.lines.sumOf { it.amount.trim().toDoubleOrNull() ?: 0.0 }
    val validationText = rememberValidationText()
    val liveWarnings = remember(draft.date, draft.odometer, billTotal, allExpenses, kmPerDay, existingBillId, validationText) {
        val others = if (existingBillId.isNotBlank()) allExpenses.filter { it.billId != existingBillId } else allExpenses
        validateExpenseEntryInline(
            others = others,
            date = draft.date,
            odometerKm = draft.odometer.trim().toIntOrNull(),
            totalBillAmount = billTotal.takeIf { it > 0.0 },
            avgKmPerDay = kmPerDay,
            text = validationText
        )
    }

    fun save() {
        val r = EntrySuggest.buildBill(
            lines = draft.lines,
            date = draft.date,
            odometerText = draft.odometer,
            fallbackOdometer = fallbackOdometer,
            vendor = draft.vendor,
            receiptUri = draft.receiptUri,
            insuranceEndDate = insuranceEnd,
            tripId = draft.tripId,
            custom = customItems,
            notes = draft.notes,
            insuranceClaimText = if (hasClaimable) draft.insuranceClaim else "",
            existingBillId = existingBillId
        )
        if (r.error != null) error = r.error else onSave(r.expenses)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(if (isEditingBill) R.string.costs_edit_bill_title else R.string.costs_add_cost_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (!isEditingBill && lastBillLogs.isNotEmpty()) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val first = lastBillLogs.first()
                            onDraft(
                                draft.copy(
                                    lines = lastBillLogs.map { e ->
                                        BillLine(
                                            text = e.title,
                                            amount = formatMoneyInput(e.billAmount),
                                            choice = choiceFromExisting(e)
                                        )
                                    },
                                    odometer = if (fallbackOdometer > 0) fallbackOdometer.toString() else if (first.odometerKm > 0) first.odometerKm.toString() else "",
                                    date = today,
                                    vendor = first.vendor,
                                    notes = first.notes
                                )
                            )
                            showDateField = false
                            error = null
                        },
                        label = { Text(stringResource(R.string.costs_repeat_last)) }
                    )
                }
            }

            // Photo of the bill first so OCR can populate amount, date and vendor before typing
            ReceiptField(value = draft.receiptUri, onValueChange = { onDraft(draft.copy(receiptUri = it)) })
            ReceiptScanPanel(
                receiptPath = draft.receiptUri, dateFormat = dateFormat, currencySymbol = currencySymbol,
                onUseMerchant = { onDraft(draft.copy(vendor = it)) },
                onUseDate = { onDraft(draft.copy(date = it)) },
                onUseAmount = { amt -> setLine(0, draft.lines[0].copy(amount = formatMoneyInput(amt))) }
            )

            // 1. Item 1: 75% What for + 25% Amount
            BillLineRowWithHints(
                line = draft.lines[0],
                whatForLabel = stringResource(R.string.costs_what_for_hint),
                currencySymbol = currencySymbol,
                customItems = customItems,
                quickChoices = quickChoices,
                focus = if (isEditingBill) null else focus,
                onLine = { setLine(0, it) },
                onBrowse = { onBrowse(0) }
            )

            // 2. Odometer directly below first item (with live delta vs last known odometer)
            val enteredOdo = draft.odometer.trim().toIntOrNull()
            val odoDelta = if (!isEditingBill && fallbackOdometer > 0 && enteredOdo != null && enteredOdo > fallbackOdometer) {
                enteredOdo - fallbackOdometer
            } else null
            OutlinedTextField(
                value = draft.odometer,
                onValueChange = { v -> onDraft(draft.copy(odometer = v.filter(Char::isDigit))); error = null },
                label = { Text(stringResource(R.string.fuel_odometer_km_label)) },
                supportingText = liveWarnings.odometerWarning?.let { w -> { Text(w, color = AmberAccent) } }
                    ?: odoDelta?.let { d -> { Text(stringResource(R.string.fuel_odo_delta, d), color = TealSecondary) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth()
            )

            // 3. Additional items on the same bill (each 75% What for + 25% Amount)
            draft.lines.drop(1).forEachIndexed { k, line ->
                val i = k + 1
                HorizontalDivider()
                BillLineRowWithHints(
                    line = line,
                    whatForLabel = stringResource(R.string.costs_item_numbered, i + 1),
                    currencySymbol = currencySymbol,
                    customItems = customItems,
                    quickChoices = quickChoices,
                    focus = null,
                    onLine = { setLine(i, it) },
                    onBrowse = { onBrowse(i) },
                    onRemove = {
                        onDraft(draft.copy(lines = draft.lines.filterIndexed { idx, _ -> idx != i }))
                        error = null
                    }
                )
            }
            androidx.compose.material3.OutlinedButton(
                onClick = { onDraft(draft.copy(lines = draft.lines + BillLine())); error = null }
            ) {
                Text(stringResource(R.string.costs_add_item_btn))
            }
            if (draft.lines.size > 1) {
                Text(
                    stringResource(R.string.costs_bill_total, formatCurrency(billTotal, currencySymbol)),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            liveWarnings.duplicateWarning?.let { w ->
                Text(w, color = AmberAccent, style = MaterialTheme.typography.bodySmall)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = draft.date == today && !showDateField, onClick = { showDateField = false; onDraft(draft.copy(date = today)) }, label = { Text(stringResource(R.string.common_today)) })
                FilterChip(selected = draft.date == yesterday && !showDateField, onClick = { showDateField = false; onDraft(draft.copy(date = yesterday)) }, label = { Text(stringResource(R.string.common_yesterday)) })
                FilterChip(
                    selected = showDateField || (draft.date != today && draft.date != yesterday),
                    onClick = { showDateField = true },
                    label = { Text(if (draft.date != today && draft.date != yesterday) formatDate(draft.date, dateFormat) else stringResource(R.string.common_other_date)) }
                )
            }
            if (showDateField) {
                DatePickerField(
                    value = draft.date,
                    onValueChange = { onDraft(draft.copy(date = it)) },
                    label = stringResource(if (hasInsurance) R.string.expense_start_date else R.string.common_date),
                    dateFormat = dateFormat,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            liveWarnings.dateWarning?.let { w ->
                Text(w, color = AmberAccent, style = MaterialTheme.typography.bodySmall)
            }

            if (hasInsurance) {
                DatePickerField(
                    value = insuranceEnd,
                    onValueChange = { onDraft(draft.copy(insuranceEnd = it)); error = null },
                    label = stringResource(R.string.costs_insurance_due_date),
                    dateFormat = dateFormat,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = draft.vendor,
                onValueChange = { onDraft(draft.copy(vendor = it)) },
                label = { Text(stringResource(R.string.costs_vendor_workshop_optional)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val itemSuggestedVendor = resolvedChoices.firstNotNullOfOrNull { suggestedVendorFor(it) }
            val vendorChips = remember(itemSuggestedVendor, recentVendors) {
                (listOfNotNull(itemSuggestedVendor) + recentVendors).distinct().take(6)
            }
            if (vendorChips.isNotEmpty() && draft.vendor.isBlank()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    vendorChips.forEach { v ->
                        androidx.compose.material3.SuggestionChip(onClick = { onDraft(draft.copy(vendor = v)) }, label = { Text(v) })
                    }
                }
            }

            if (!isEditingBill) {
                TripChipRow(trips = trips, selectedTripId = draft.tripId, onSelect = { onDraft(draft.copy(tripId = it)) })
            }

            TextButton(onClick = { showExtras = !showExtras }) {
                Text(
                    stringResource(
                        when {
                            showExtras && hasClaimable -> R.string.costs_hide_notes_claim
                            showExtras -> R.string.costs_hide_notes
                            hasClaimable -> R.string.costs_add_notes_claim_opt
                            else -> R.string.costs_add_notes_opt
                        }
                    )
                )
            }
            if (showExtras) {
                OutlinedTextField(
                    value = draft.notes,
                    onValueChange = { onDraft(draft.copy(notes = it)) },
                    label = { Text(stringResource(R.string.common_notes_opt)) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (hasClaimable) {
                    OutlinedTextField(
                        value = draft.insuranceClaim,
                        onValueChange = { v -> onDraft(draft.copy(insuranceClaim = amountFilter(draft.insuranceClaim, v))); error = null },
                        label = { Text(stringResource(R.string.costs_insurance_claim_paid_by_insurer_amount, currencySymbol)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            Button(
                onClick = { save() },
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Text(
                    when {
                        isEditingBill && draft.lines.size > 1 -> stringResource(R.string.costs_save_bill_count, draft.lines.size)
                        isEditingBill -> stringResource(R.string.costs_save_changes)
                        draft.lines.size > 1 -> stringResource(R.string.costs_save_items_count, draft.lines.size)
                        else -> stringResource(R.string.common_save)
                    }
                )
            }
        }
    }
}
