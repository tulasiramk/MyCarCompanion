package com.carcoststats.app.ui.trips.dialogs

import com.carcoststats.app.R
import androidx.compose.ui.res.stringResource

import com.carcoststats.app.data.model.formatQuantity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carcoststats.app.data.db.CarCostDataState
import com.carcoststats.app.data.model.DateFormatOption
import com.carcoststats.app.data.model.ExpenseCategory
import com.carcoststats.app.data.model.ExpenseLog
import com.carcoststats.app.data.catalogue.NewExpense
import com.carcoststats.app.domain.trips.RouteStat
import com.carcoststats.app.domain.trips.recentPlaces
import com.carcoststats.app.domain.trips.routeStats
import com.carcoststats.app.domain.trips.TRIP_EXPENSE_CATEGORIES
import com.carcoststats.app.data.trips.Trip
import com.carcoststats.app.data.trips.TripItemType
import com.carcoststats.app.domain.trips.TripSummary
import com.carcoststats.app.domain.fuel.isValidIsoDate
import com.carcoststats.app.domain.trips.linkableEntries
import com.carcoststats.app.domain.trips.summarizeAllTrips
import com.carcoststats.app.domain.trips.tripOverview
import com.carcoststats.app.ui.theme.AmberAccent
import com.carcoststats.app.ui.theme.CategoryColors
import com.carcoststats.app.ui.theme.FlatCard
import com.carcoststats.app.ui.theme.TealSecondary
import java.time.LocalDate
import com.carcoststats.app.ui.common.DatePickerField
import com.carcoststats.app.ui.common.formatCurrency
import com.carcoststats.app.ui.common.formatCurrencyDecimal
import com.carcoststats.app.ui.common.formatDate
import com.carcoststats.app.ui.common.formatKm
import com.carcoststats.app.ui.expenses.ExpenseEntryHost


@Composable
internal fun TripFormDialog(
    title: String,
    initial: Trip?,
    defaultOdo: Int,
    dateFormat: DateFormatOption,
    places: List<String>,
    onDismiss: () -> Unit,
    onSave: (Trip) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var fromPlace by remember { mutableStateOf(initial?.fromPlace ?: "") }
    var toPlace by remember { mutableStateOf(initial?.toPlace ?: "") }
    var start by remember { mutableStateOf(initial?.startDate ?: LocalDate.now().toString()) }
    var end by remember { mutableStateOf(initial?.endDate ?: "") }
    var startOdo by remember { mutableStateOf((initial?.startOdometerKm ?: defaultOdo).takeIf { it > 0 }?.toString() ?: "") }
    var endOdo by remember { mutableStateOf(initial?.endOdometerKm?.takeIf { it > 0 }?.toString() ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    // Optional carpool earnings: hidden until switched on, so a normal trip form stays short
    var carpool by remember { mutableStateOf((initial?.carpoolIncome ?: 0.0) > 0.0) }
    var carpoolAmount by remember { mutableStateOf(initial?.carpoolIncome?.takeIf { it > 0 }?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "") }
    var carpoolRiders by remember { mutableStateOf(initial?.carpoolRiders?.takeIf { it > 0 }?.toString() ?: "") }
    var showChecklist by remember { mutableStateOf(false) }
    val endOk = end.isBlank() || (isValidIsoDate(end) && end >= start)
    val odoOk = (endOdo.toIntOrNull() ?: 0) == 0 || (endOdo.toIntOrNull() ?: 0) > (startOdo.toIntOrNull() ?: 0)
    val valid = name.isNotBlank() && isValidIsoDate(start) && endOk && odoOk

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.trips_trip_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fromPlace, onValueChange = { fromPlace = it }, label = { Text(stringResource(R.string.trips_from)) },
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = toPlace, onValueChange = { toPlace = it }, label = { Text(stringResource(R.string.trips_to)) },
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                if (places.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        places.forEach { place ->
                            SuggestionChip(
                                onClick = { if (fromPlace.isBlank()) fromPlace = place else toPlace = place },
                                label = { Text(place, maxLines = 1) }
                            )
                        }
                    }
                }
                DatePickerField(value = start, onValueChange = { start = it }, label = stringResource(R.string.trips_start_date), dateFormat = dateFormat)
                DatePickerField(value = end, onValueChange = { end = it }, label = stringResource(R.string.trips_end_date_leave_empty_if_ongoing), dateFormat = dateFormat)
                if (end.isNotBlank()) TextButton(onClick = { end = "" }) { Text(stringResource(R.string.trips_clear_end_date)) }
                if (!endOk) Text(stringResource(R.string.trips_end_date_must_not_be_before_the_start_date), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = startOdo, onValueChange = { startOdo = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.trips_start_odometer_km)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endOdo, onValueChange = { endOdo = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.trips_end_odometer_km_optional)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (!odoOk) Text(stringResource(R.string.trips_end_odometer_must_be_higher_than_the_start), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(stringResource(R.string.common_notes)) }, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(stringResource(R.string.trips_carpooled_on_this_trip), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.trips_optional_record_what_riders_paid_you), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = carpool, onCheckedChange = { carpool = it })
                }
                if (carpool) {
                    OutlinedTextField(
                        value = carpoolAmount,
                        onValueChange = { v -> carpoolAmount = v.filter { it.isDigit() || it == '.' }.let { f -> if (f.count { it == '.' } > 1) carpoolAmount else f } },
                        label = { Text(stringResource(R.string.trips_carpool_earnings)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = carpoolRiders, onValueChange = { carpoolRiders = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.trips_riders_optional)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                if (initial == null) {
                    androidx.compose.material3.TextButton(onClick = { showChecklist = true }) { Text(stringResource(R.string.trips_pre_trip_checklist)) }
                }
                if (showChecklist) PreTripChecklistDialog(onDismiss = { showChecklist = false })
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = {
                onSave(
                    Trip(
                        name = name.trim(), startDate = start, endDate = end,
                        fromPlace = fromPlace.trim(), toPlace = toPlace.trim(),
                        startOdometerKm = startOdo.toIntOrNull() ?: 0, endOdometerKm = endOdo.toIntOrNull() ?: 0,
                        notes = notes.trim(),
                        carpoolIncome = if (carpool) (carpoolAmount.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) else 0.0,
                        carpoolRiders = if (carpool) (carpoolRiders.toIntOrNull() ?: 0) else 0
                    )
                )
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
internal fun LinkEntriesDialog(
    trip: Trip,
    state: CarCostDataState,
    rawFuel: List<com.carcoststats.app.data.model.FuelLog>,
    cur: String,
    dateFormat: DateFormatOption,
    onDismiss: () -> Unit,
    onLink: (fuelIds: List<Long>, expenseIds: List<Long>) -> Unit
) {
    var allDates by remember { mutableStateOf(false) }
    val (fuel, expenses) = remember(allDates, state.tripLinks, rawFuel, state.expenseLogs, trip) {
        linkableEntries(trip, state.tripLinks, rawFuel, state.expenseLogs, onlyWithinTripDates = !allDates)
    }
    var pickedFuel by remember { mutableStateOf(setOf<Long>()) }
    var pickedExp by remember { mutableStateOf(setOf<Long>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.trips_link_existing_entries)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = allDates, onCheckedChange = { allDates = it })
                    Text("  Include entries outside the trip dates", style = MaterialTheme.typography.bodySmall)
                }
                if (fuel.isEmpty() && expenses.isEmpty()) {
                    Text(stringResource(R.string.trips_no_unlinked_entries_found), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                fuel.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = f.id in pickedFuel, onCheckedChange = { pickedFuel = if (it) pickedFuel + f.id else pickedFuel - f.id })
                        Text("${if (f.isKwh) stringResource(R.string.trips_item_charge) else stringResource(R.string.trips_item_fuel)} ${formatDate(f.date, dateFormat)} \u2022 ${formatCurrency(f.totalCost, cur)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                expenses.forEach { e ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = e.id in pickedExp, onCheckedChange = { pickedExp = if (it) pickedExp + e.id else pickedExp - e.id })
                        Text("${e.category.label} ${formatDate(e.date, dateFormat)} \u2022 ${formatCurrency(e.cost, cur)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = pickedFuel.isNotEmpty() || pickedExp.isNotEmpty(), onClick = { onLink(pickedFuel.toList(), pickedExp.toList()) }) { Text(stringResource(R.string.trips_link)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}


/** A quick "ready to go?" list before a journey. Ticks are not saved: it is a prompt, not a record. */
@Composable
internal fun PreTripChecklistDialog(onDismiss: () -> Unit) {
    val electric = com.carcoststats.app.data.model.DisplayUnits.fuelType.isElectric
    val items = listOf(
        stringResource(if (electric) R.string.trips_check_battery else R.string.trips_check_fuel),
        stringResource(R.string.trips_check_tyres),
        stringResource(if (electric) R.string.trips_check_cable else R.string.trips_check_oil),
        stringResource(R.string.trips_check_lights),
        stringResource(R.string.trips_check_wipers),
        stringResource(R.string.trips_check_papers),
        stringResource(R.string.trips_check_toll),
        stringResource(R.string.trips_check_safety)
    )
    val checked = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.trips_pre_trip_checklist)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items.forEachIndexed { index, label ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = index in checked,
                            onCheckedChange = { on -> if (on) checked.add(index) else checked.remove(index) }
                        )
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(
                    if (checked.size == items.size) stringResource(R.string.trips_checklist_all_set) else stringResource(R.string.trips_checklist_progress, checked.size, items.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) } }
    )
}
