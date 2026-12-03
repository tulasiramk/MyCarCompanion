package com.carcoststats.app.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.carcoststats.app.data.AccountingClassification
import com.carcoststats.app.data.BillLine
import com.carcoststats.app.data.BackupManager
import com.carcoststats.app.data.CarCostDataState
import com.carcoststats.app.data.CataloguePrefs
import com.carcoststats.app.data.CostCatalogue
import com.carcoststats.app.data.CostCatalogueItem
import com.carcoststats.app.data.DateFormatOption
import com.carcoststats.app.data.EntryChoice
import com.carcoststats.app.data.EntrySuggest
import com.carcoststats.app.data.ExpenseCategory
import com.carcoststats.app.data.NewExpense
import com.carcoststats.app.data.QUICK_ENTRY_CHIPS
import com.carcoststats.app.data.TransactionPurpose
import com.carcoststats.app.data.isValidIsoDate
import java.time.LocalDate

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
    val tripId: Long = 0L
)

private enum class EntryStage { SMART, PICKER, FULL }

/**
 * The one way to add a cost: a short sheet (what for, amount, odometer, date, photo, trip) that saves in a few taps.
 * Several items can share one bill. "More details" opens the full form with everything carried over;
 * "Browse all categories" opens the catalogue.
 *
 * [lockedTripId] > 0 pre-selects that trip (used from a trip's own screen); otherwise [defaultTripId] is used.
 * [onAdd] receives one cost per bill line.
 */
@Composable
fun ExpenseEntryHost(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    defaultTripId: Long,
    lockedTripId: Long = 0L,
    onAdd: (List<NewExpense>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE) }
    val startTrip = if (lockedTripId > 0L) lockedTripId else defaultTripId
    val odometer = state.odometerKm
    var stage by remember { mutableStateOf(EntryStage.SMART) }
    var returnTo by remember { mutableStateOf(EntryStage.SMART) }
    var pickerLine by remember { mutableStateOf(0) }
    var draft by remember {
        mutableStateOf(SmartDraft(odometer = if (odometer > 0) odometer.toString() else "", tripId = startTrip))
    }
    val customItems = remember(prefs) { CataloguePrefs.getCustomItems(prefs).map { it.toCatalogueItem() } }
    // Things entered before, offered as one-tap suggestions in the full form
    val recentTitles = remember(state.expenseLogs) {
        state.expenseLogs.groupBy { it.category }
            .mapValues { (_, logs) -> logs.map { it.title }.filter { it.isNotBlank() }.distinct().take(5) }
    }
    val recentVendors = remember(state.expenseLogs) {
        state.expenseLogs.map { it.vendor.trim() }.filter { it.isNotBlank() }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }.take(6)
    }

    fun finish(list: List<NewExpense>) {
        list.forEach { e -> e.catalogueItemId.takeIf { it.isNotBlank() }?.let { CataloguePrefs.recordUse(prefs, it) } }
        onAdd(list)
    }

    when (stage) {
        EntryStage.SMART -> SmartExpenseSheet(
            draft = draft,
            onDraft = { draft = it },
            customItems = customItems,
            prefs = prefs,
            currencySymbol = state.carProfile.currencySymbol,
            dateFormat = dateFormat,
            trips = state.trips,
            fallbackOdometer = odometer,
            recentVendors = recentVendors,
            onBrowse = { line -> pickerLine = line; returnTo = EntryStage.SMART; stage = EntryStage.PICKER },
            onMoreDetails = { resolved ->
                val first = draft.lines.first()
                draft = draft.copy(lines = listOf(first.copy(choice = resolved ?: first.choice)) + draft.lines.drop(1))
                stage = EntryStage.FULL
            },
            onSave = { finish(it) },
            onDismiss = onDismiss
        )
        EntryStage.PICKER -> CostCataloguePickerSheet(
            onSelect = { resolved ->
                val c = EntrySuggest.choiceFromSelection(resolved)
                val i = pickerLine.coerceIn(0, draft.lines.lastIndex)
                draft = draft.copy(lines = draft.lines.mapIndexed { idx, l -> if (idx == i) l.copy(text = c.title, choice = c) else l })
                stage = returnTo
            },
            onDismiss = { stage = returnTo }
        )
        EntryStage.FULL -> {
            val first = draft.lines.first()
            AddEditExpenseDialog(
                existing = null,
                catalogueSelection = first.choice?.selection,
                currencySymbol = state.carProfile.currencySymbol,
                dateFormat = dateFormat,
                lastOdometer = state.stats.currentOdometerKm,
                initialCategory = first.choice?.category ?: ExpenseCategory.SERVICE,
                recentTitles = recentTitles,
                recentVendors = recentVendors,
                defaultInsuranceEndDate = state.carProfile.insuranceNextDueDate,
                onPickFromCatalogue = { pickerLine = 0; returnTo = EntryStage.FULL; stage = EntryStage.PICKER },
                onDismiss = onDismiss,
                onSave = { date, odo, category, title, cost, vendor, notes, receipt, claim, itemId, main, sub, acc, purpose, insEnd ->
                    finish(
                        listOf(
                            NewExpense(
                                date = date, odometerKm = odo, category = category, title = title, cost = cost,
                                vendor = vendor, notes = notes, receiptUri = receipt, insuranceClaim = claim,
                                catalogueItemId = itemId, catalogueMainCategory = main, catalogueSubcategory = sub,
                                accountingClass = acc, transactionPurpose = purpose, insuranceEndDate = insEnd,
                                tripId = draft.tripId
                            )
                        )
                    )
                },
                initialTitle = first.choice?.title ?: first.text.trim(),
                initialBill = first.amount,
                initialDate = draft.date,
                initialVendor = draft.vendor,
                initialOdometer = draft.odometer,
                initialReceipt = draft.receiptUri,
                initialInsuranceEnd = draft.insuranceEnd,
                trips = state.trips,
                tripId = draft.tripId,
                onTripChange = { draft = draft.copy(tripId = it) }
            )
        }
    }
}

/** The item field for one bill line: search-as-you-type, one-tap chips while empty, and what the pick means. */
@Composable
private fun ItemField(
    line: BillLine,
    label: String,
    customItems: List<CostCatalogueItem>,
    quickChoices: List<Pair<String, EntryChoice>>,
    focus: FocusRequester?,
    onLine: (BillLine) -> Unit,
    onBrowse: () -> Unit
) {
    val suggestions = remember(line.text, line.choice, customItems) {
        if (line.choice != null) emptyList() else EntrySuggest.suggest(line.text, customItems)
    }
    fun pick(c: EntryChoice) = onLine(line.copy(text = c.title, choice = c))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = line.text,
            onValueChange = { v ->
                val keep = line.choice?.takeIf { it.title == v }
                onLine(line.copy(text = v, choice = keep))
            },
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = (if (focus != null) Modifier.focusRequester(focus) else Modifier).fillMaxWidth()
        )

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
                        "No match in the catalogue. It will be saved as \u201C${line.text.trim()}\u201D" +
                            if (EntrySuggest.fallbackForText(line.text) == null) " under Other; you can fix it later from Needs review." else ".",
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
            TextButton(onClick = onBrowse) { Text("Browse all categories") }
        }

        line.choice?.let { c ->
            val acc = runCatching { AccountingClassification.valueOf(c.accountingClass) }.getOrNull()
            Text(
                when {
                    c.item != null -> "${c.catalogueMainCategory} \u203A ${c.catalogueSubcategory}" +
                        (acc?.let { " \u2022 ${it.shortLabel}" } ?: "")
                    acc == AccountingClassification.EXCLUDED_NON_VEHICLE -> "Trip spending \u2022 not counted as a vehicle cost"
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
                        label = { Text("Replacement / repair") }
                    )
                    FilterChip(
                        selected = c.purpose == TransactionPurpose.UPGRADE_ADDITION,
                        onClick = { onLine(line.copy(choice = EntrySuggest.choiceFromItem(c.item, TransactionPurpose.UPGRADE_ADDITION))) },
                        label = { Text("Upgrade") }
                    )
                }
            }
        }
    }
}

private fun amountFilter(old: String, v: String): String {
    val f = v.filter { it.isDigit() || it == '.' }
    return if (f.count { it == '.' } > 1) old else f
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartExpenseSheet(
    draft: SmartDraft,
    onDraft: (SmartDraft) -> Unit,
    customItems: List<CostCatalogueItem>,
    prefs: android.content.SharedPreferences,
    currencySymbol: String,
    dateFormat: DateFormatOption,
    trips: List<com.carcoststats.app.data.Trip>,
    fallbackOdometer: Int,
    recentVendors: List<String>,
    onBrowse: (Int) -> Unit,
    onMoreDetails: (EntryChoice?) -> Unit,
    onSave: (List<NewExpense>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focus = remember { FocusRequester() }
    var error by remember { mutableStateOf<String?>(null) }
    var showDateField by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now().toString() }
    val yesterday = remember { LocalDate.now().minusDays(1).toString() }

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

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
        onDraft(draft.copy(lines = draft.lines.mapIndexed { idx, l -> if (idx == i) line else l }))
        error = null
    }

    val hasInsurance = draft.lines.any {
        (it.choice ?: EntrySuggest.choiceForTyped(it.text, customItems))?.category == ExpenseCategory.INSURANCE
    }
    val insuranceEnd = draft.insuranceEnd.ifBlank { EntrySuggest.defaultInsuranceEnd(draft.date) }
    val billTotal = draft.lines.sumOf { it.amount.trim().toDoubleOrNull() ?: 0.0 }

    fun save() {
        val r = EntrySuggest.buildBill(
            lines = draft.lines, date = draft.date, odometerText = draft.odometer, fallbackOdometer = fallbackOdometer,
            vendor = draft.vendor, receiptUri = draft.receiptUri, insuranceEndDate = insuranceEnd,
            tripId = draft.tripId, custom = customItems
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
            Text("Add cost", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

            // 1. What for  2. Amount  3. Odometer
            ItemField(
                line = draft.lines[0],
                label = "What for? (toll, service, parking...)",
                customItems = customItems,
                quickChoices = quickChoices,
                focus = focus,
                onLine = { setLine(0, it) },
                onBrowse = { onBrowse(0) }
            )
            OutlinedTextField(
                value = draft.lines[0].amount,
                onValueChange = { v -> setLine(0, draft.lines[0].copy(amount = amountFilter(draft.lines[0].amount, v))) },
                label = { Text("Amount ($currencySymbol)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.odometer,
                onValueChange = { v -> onDraft(draft.copy(odometer = v.filter(Char::isDigit))); error = null },
                label = { Text("Odometer (km)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth()
            )

            // More items on the same bill
            draft.lines.drop(1).forEachIndexed { k, line ->
                val i = k + 1
                HorizontalDivider()
                ItemField(
                    line = line,
                    label = "Item ${i + 1}",
                    customItems = customItems,
                    quickChoices = quickChoices,
                    focus = null,
                    onLine = { setLine(i, it) },
                    onBrowse = { onBrowse(i) }
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = line.amount,
                        onValueChange = { v -> setLine(i, line.copy(amount = amountFilter(line.amount, v))) },
                        label = { Text("Amount ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onDraft(draft.copy(lines = draft.lines.filterIndexed { idx, _ -> idx != i })); error = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Remove item ${i + 1}")
                    }
                }
            }
            TextButton(onClick = { onDraft(draft.copy(lines = draft.lines + BillLine())); error = null }) {
                Text("+ Add another item to this bill")
            }
            if (draft.lines.size > 1) {
                Text(
                    "Bill total: ${formatCurrency(billTotal, currencySymbol)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = draft.date == today && !showDateField, onClick = { showDateField = false; onDraft(draft.copy(date = today)) }, label = { Text("Today") })
                FilterChip(selected = draft.date == yesterday && !showDateField, onClick = { showDateField = false; onDraft(draft.copy(date = yesterday)) }, label = { Text("Yesterday") })
                FilterChip(
                    selected = showDateField || (draft.date != today && draft.date != yesterday),
                    onClick = { showDateField = true },
                    label = { Text(if (draft.date != today && draft.date != yesterday) formatDate(draft.date, dateFormat) else "Other date") }
                )
            }
            if (showDateField) {
                DatePickerField(
                    value = draft.date,
                    onValueChange = { onDraft(draft.copy(date = it)) },
                    label = if (hasInsurance) "Start date" else "Date",
                    dateFormat = dateFormat,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (hasInsurance) {
                DatePickerField(
                    value = insuranceEnd,
                    onValueChange = { onDraft(draft.copy(insuranceEnd = it)); error = null },
                    label = "Insurance due date",
                    dateFormat = dateFormat,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Photo of the bill, with the optional scan that can fill in vendor, date and amount
            ReceiptField(value = draft.receiptUri, onValueChange = { onDraft(draft.copy(receiptUri = it)) })
            ReceiptScanPanel(
                receiptPath = draft.receiptUri, dateFormat = dateFormat, currencySymbol = currencySymbol,
                onUseMerchant = { onDraft(draft.copy(vendor = it)) },
                onUseDate = { onDraft(draft.copy(date = it)) },
                onUseAmount = { amt -> setLine(0, draft.lines[0].copy(amount = String.format(java.util.Locale.US, "%.2f", amt).removeSuffix(".00"))) }
            )

            OutlinedTextField(
                value = draft.vendor,
                onValueChange = { onDraft(draft.copy(vendor = it)) },
                label = { Text("Vendor / workshop (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (recentVendors.isNotEmpty() && draft.vendor.isBlank()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recentVendors.forEach { v ->
                        androidx.compose.material3.SuggestionChip(onClick = { onDraft(draft.copy(vendor = v)) }, label = { Text(v) })
                    }
                }
            }

            TripChipRow(trips = trips, selectedTripId = draft.tripId, onSelect = { onDraft(draft.copy(tripId = it)) })

            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                if (draft.lines.size == 1) {
                    OutlinedButton(
                        onClick = { onMoreDetails(draft.lines[0].choice ?: EntrySuggest.choiceForTyped(draft.lines[0].text, customItems)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("More details") }
                }
                Button(onClick = { save() }, modifier = Modifier.weight(1f)) {
                    Text(if (draft.lines.size > 1) "Save ${draft.lines.size} items" else "Save")
                }
            }
        }
    }
}
