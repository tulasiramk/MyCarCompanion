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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.AccountingClassification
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
    val amount: String = "",
    val what: String = "",
    val choice: EntryChoice? = null,
    val date: String = LocalDate.now().toString(),
    val vendor: String = "",
    val tripId: Long = 0L
)

private enum class EntryStage { SMART, PICKER, FULL }

/**
 * The one way to add a cost: a short sheet (amount, what for, when, trip) that saves in a few taps.
 * "More details" opens the full form with everything carried over; "Browse all categories" opens the catalogue.
 *
 * [lockedTripId] > 0 pre-selects that trip (used from a trip's own screen); otherwise [defaultTripId] is used.
 */
@Composable
fun ExpenseEntryHost(
    state: CarCostDataState,
    dateFormat: DateFormatOption,
    defaultTripId: Long,
    lockedTripId: Long = 0L,
    onAdd: (NewExpense) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(BackupManager.PREFS, Context.MODE_PRIVATE) }
    val startTrip = if (lockedTripId > 0L) lockedTripId else defaultTripId
    var stage by remember { mutableStateOf(EntryStage.SMART) }
    var returnTo by remember { mutableStateOf(EntryStage.SMART) }
    var draft by remember { mutableStateOf(SmartDraft(tripId = startTrip)) }
    val customItems = remember(prefs) { CataloguePrefs.getCustomItems(prefs).map { it.toCatalogueItem() } }
    val odometer = state.odometerKm
    // Things entered before, offered as one-tap suggestions in the full form
    val recentTitles = remember(state.expenseLogs) {
        state.expenseLogs.groupBy { it.category }
            .mapValues { (_, logs) -> logs.map { it.title }.filter { it.isNotBlank() }.distinct().take(5) }
    }
    val recentVendors = remember(state.expenseLogs) {
        state.expenseLogs.map { it.vendor.trim() }.filter { it.isNotBlank() }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }.take(6)
    }

    fun finish(e: NewExpense) {
        e.catalogueItemId.takeIf { it.isNotBlank() }?.let { CataloguePrefs.recordUse(prefs, it) }
        onAdd(e)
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
            onBrowse = { returnTo = EntryStage.SMART; stage = EntryStage.PICKER },
            onMoreDetails = { resolved ->
                draft = draft.copy(choice = resolved ?: draft.choice)
                stage = EntryStage.FULL
            },
            onSave = { choice, amount ->
                finish(EntrySuggest.buildNewExpense(choice, amount, draft.date, odometer, draft.vendor, draft.tripId))
            },
            onDismiss = onDismiss
        )
        EntryStage.PICKER -> CostCataloguePickerSheet(
            onSelect = { resolved ->
                val c = EntrySuggest.choiceFromSelection(resolved)
                draft = draft.copy(choice = c, what = c.title)
                stage = returnTo
            },
            onDismiss = { stage = returnTo }
        )
        EntryStage.FULL -> AddEditExpenseDialog(
            existing = null,
            catalogueSelection = draft.choice?.selection,
            currencySymbol = state.carProfile.currencySymbol,
            dateFormat = dateFormat,
            lastOdometer = state.stats.currentOdometerKm,
            initialCategory = draft.choice?.category ?: ExpenseCategory.SERVICE,
            recentTitles = recentTitles,
            recentVendors = recentVendors,
            defaultInsuranceEndDate = state.carProfile.insuranceNextDueDate,
            onPickFromCatalogue = { returnTo = EntryStage.FULL; stage = EntryStage.PICKER },
            onDismiss = onDismiss,
            onSave = { date, odo, category, title, cost, vendor, notes, receipt, claim, itemId, main, sub, acc, purpose, insEnd ->
                finish(
                    NewExpense(
                        date = date, odometerKm = odo, category = category, title = title, cost = cost,
                        vendor = vendor, notes = notes, receiptUri = receipt, insuranceClaim = claim,
                        catalogueItemId = itemId, catalogueMainCategory = main, catalogueSubcategory = sub,
                        accountingClass = acc, transactionPurpose = purpose, insuranceEndDate = insEnd,
                        tripId = draft.tripId
                    )
                )
            },
            initialTitle = draft.choice?.title ?: draft.what.trim(),
            initialBill = draft.amount,
            initialDate = draft.date,
            initialVendor = draft.vendor,
            trips = state.trips,
            tripId = draft.tripId,
            onTripChange = { draft = draft.copy(tripId = it) }
        )
    }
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
    onBrowse: () -> Unit,
    onMoreDetails: (EntryChoice?) -> Unit,
    onSave: (EntryChoice, Double) -> Unit,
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
    val suggestions = remember(draft.what, draft.choice, customItems) {
        if (draft.choice != null) emptyList() else EntrySuggest.suggest(draft.what, customItems)
    }

    fun pick(c: EntryChoice) {
        onDraft(draft.copy(choice = c, what = c.title))
        error = null
    }

    fun save() {
        val bill = draft.amount.trim().toDoubleOrNull()
        val choice = draft.choice ?: EntrySuggest.choiceForTyped(draft.what, customItems)
        when {
            bill == null || bill <= 0.0 -> error = "Enter the amount."
            choice == null -> error = "Pick or type what it was for."
            !isValidIsoDate(draft.date) -> error = "Pick a valid date."
            else -> onSave(choice, bill)
        }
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

            OutlinedTextField(
                value = draft.amount,
                onValueChange = { v ->
                    val f = v.filter { it.isDigit() || it == '.' }
                    onDraft(draft.copy(amount = if (f.count { it == '.' } > 1) draft.amount else f))
                    error = null
                },
                label = { Text("Amount ($currencySymbol)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )

            OutlinedTextField(
                value = draft.what,
                onValueChange = { v ->
                    val keep = draft.choice?.takeIf { it.title == v }
                    onDraft(draft.copy(what = v, choice = keep))
                    error = null
                },
                label = { Text("What for? (toll, service, parking...)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth()
            )

            if (draft.choice == null && draft.what.isNotBlank()) {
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
                            "No match in the catalogue. It will be saved as \u201C${draft.what.trim()}\u201D" +
                                if (EntrySuggest.fallbackForText(draft.what) == null) " under Other; you can fix it later from Needs review." else ".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (draft.choice == null) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickChoices.forEach { (label, c) ->
                        FilterChip(selected = false, onClick = { pick(c) }, label = { Text(label, maxLines = 1) })
                    }
                }
            }

            draft.choice?.let { c ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                onClick = { onDraft(draft.copy(choice = EntrySuggest.choiceFromItem(c.item, TransactionPurpose.REPLACEMENT_REPAIR))) },
                                label = { Text("Replacement / repair") }
                            )
                            FilterChip(
                                selected = c.purpose == TransactionPurpose.UPGRADE_ADDITION,
                                onClick = { onDraft(draft.copy(choice = EntrySuggest.choiceFromItem(c.item, TransactionPurpose.UPGRADE_ADDITION))) },
                                label = { Text("Upgrade") }
                            )
                        }
                    }
                    if (c.category == ExpenseCategory.INSURANCE) {
                        Text(
                            "Cover is assumed to run one year from the date. Use More details to change it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
                    label = "Date",
                    dateFormat = dateFormat,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            TripChipRow(trips = trips, selectedTripId = draft.tripId, onSelect = { onDraft(draft.copy(tripId = it)) })

            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            TextButton(onClick = onBrowse) { Text("Browse all categories") }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                OutlinedButton(
                    onClick = { onMoreDetails(draft.choice ?: EntrySuggest.choiceForTyped(draft.what, customItems)) },
                    modifier = Modifier.weight(1f)
                ) { Text("More details") }
                Button(onClick = { save() }, modifier = Modifier.weight(1f)) { Text("Save") }
            }
        }
    }
}
