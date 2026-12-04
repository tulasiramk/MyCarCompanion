package com.carcoststats.app.ui.trips.components

import com.carcoststats.app.R
import androidx.compose.ui.res.stringResource

import com.carcoststats.app.ui.trips.dialogs.*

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


internal data class TripItemRow(val type: TripItemType, val id: Long, val date: String, val title: String, val amount: Double)

@Composable

internal fun dateRange(t: Trip, f: DateFormatOption): String =
    if (t.endDate.isBlank() || t.endDate == t.startDate) formatDate(t.startDate, f)
    else "${formatDate(t.startDate, f)} - ${formatDate(t.endDate, f)}"

@Composable
internal fun OverviewCard(summaries: List<TripSummary>, cur: String) {
    val o = remember(summaries) { tripOverview(summaries) }
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.trips_trip_history), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("${o.tripCount} trip(s) \u2022 ${formatCurrency(o.totalCost, cur)} in total", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text("Average per trip: ${formatCurrency(o.avgCostPerTrip, cur)}", style = MaterialTheme.typography.bodySmall)
            o.avgCostPerKm?.let {
                Text("Average cost per km: ${formatCurrencyDecimal(it, cur)} over ${formatKm(o.totalDistanceKm)}", style = MaterialTheme.typography.bodySmall)
            }
            if (o.totalCarpoolIncome > 0) {
                Text("Carpool earnings: ${formatCurrency(o.totalCarpoolIncome, cur)} (net cost ${formatCurrency((o.totalCost - o.totalCarpoolIncome).coerceAtLeast(0.0), cur)})", style = MaterialTheme.typography.bodySmall, color = TealSecondary)
            }
            if (o.yearlyTotals.size > 1) {
                Text(
                    o.yearlyTotals.joinToString("  \u2022  ") { (y, total) -> "$y: ${formatCurrency(total, cur)}" },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun RoutesCard(routes: List<RouteStat>, cur: String) {
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.trips_your_routes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            routes.take(5).forEach { r ->
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(r.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(formatCurrency(r.averageCost, cur) + " avg", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "${r.tripCount} trips" + (r.averageCostPerKm?.let { " \u2022 ${formatCurrencyDecimal(it, cur)}/km" } ?: ""),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun ComparisonCard(summaries: List<TripSummary>, cur: String) {
    val recent = summaries.take(8)
    val max = recent.maxOf { it.totalCost }.coerceAtLeast(1.0)
    val o = remember(summaries) { tripOverview(summaries) }
    FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.trips_compare_trips), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            recent.forEach { s ->
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.trip.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(
                            formatCurrency(s.totalCost, cur) + (s.costPerKm?.let { " \u2022 ${formatCurrencyDecimal(it, cur)}/km" } ?: ""),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Bar((s.totalCost / max).toFloat(), if (s == o.cheapestPerKm) TealSecondary else AmberAccent)
                }
            }
            o.cheapestPerKm?.let { Text("Lowest cost per km: ${it.trip.name} (${formatCurrencyDecimal(it.costPerKm ?: 0.0, cur)}/km)", style = MaterialTheme.typography.labelSmall, color = TealSecondary) }
            if (o.costliestPerKm != null && o.costliestPerKm != o.cheapestPerKm) {
                Text("Highest cost per km: ${o.costliestPerKm.trip.name} (${formatCurrencyDecimal(o.costliestPerKm.costPerKm ?: 0.0, cur)}/km)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Bars compare total cost (latest ${recent.size} trips). Teal marks the cheapest per km.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun Bar(fraction: Float, color: Color) {
    Box(modifier = Modifier.fillMaxWidth().height(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))) {
        Box(modifier = Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).height(8.dp).background(color, RoundedCornerShape(4.dp)))
    }
}

@Composable
internal fun TripDetail(
    summary: TripSummary,
    state: CarCostDataState,
    rawFuel: List<com.carcoststats.app.data.model.FuelLog>,
    cur: String,
    dateFormat: DateFormatOption,
    onBack: () -> Unit,
    onUpdateTrip: (Trip) -> Unit,
    onDeleteTrip: (Long) -> Unit,
    onAddExpense: (List<NewExpense>) -> Unit,
    onLinkItems: (Long, List<Long>, List<Long>) -> Unit,
    onUnlink: (TripItemType, Long) -> Unit,
    modifier: Modifier
) {
    val trip = summary.trip
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var addingExpense by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }

    val rows = remember(state.tripLinks, rawFuel, state.expenseLogs, trip.id) {
        val mine = state.tripLinks.filter { it.tripId == trip.id }
        val fuelById = rawFuel.associateBy { it.id }
        val expById = state.expenseLogs.associateBy { it.id }
        (mine.filter { it.type == TripItemType.FUEL }.mapNotNull { l ->
            fuelById[l.itemId]?.let { TripItemRow(TripItemType.FUEL, it.id, it.date, (if (it.isKwh) "Charge" else "Fuel") + if (it.station.isNotBlank()) " - ${it.station}" else "", it.totalCost) }
        } + mine.filter { it.type == TripItemType.EXPENSE }.mapNotNull { l ->
            expById[l.itemId]?.let { TripItemRow(TripItemType.EXPENSE, it.id, it.date, "${it.category.label}: ${it.title}".trimEnd(' ', ':'), it.cost) }
        }).sortedBy { it.date }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TextButton(onClick = onBack) { Text("\u2190 All trips") } }
        item {
            FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(trip.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    if (trip.routeLabel.isNotBlank()) {
                        Text(trip.routeLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(dateRange(trip, dateFormat) + if (summary.isOngoing) " \u2022 ongoing" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatCurrency(summary.totalCost, cur), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    Text(summary.distanceKm?.let { "Distance: ${formatKm(it)}" } ?: "Distance unknown - add start and end odometer", style = MaterialTheme.typography.bodySmall)
                    summary.costPerKm?.let { Text("Cost per km: ${formatCurrencyDecimal(it, cur)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
                    if (summary.hasCarpool) {
                        val riders = if (summary.carpoolRiders > 0) " from ${summary.carpoolRiders} rider(s)" else ""
                        Text("Carpool earned: ${formatCurrency(summary.carpoolIncome, cur)}$riders", style = MaterialTheme.typography.bodyMedium, color = TealSecondary, fontWeight = FontWeight.SemiBold)
                        Text("Your net cost: ${formatCurrency(summary.netCost, cur)}" + (summary.netCostPerKm?.let { " \u2022 ${formatCurrencyDecimal(it, cur)}/km" } ?: ""), style = MaterialTheme.typography.bodyMedium)
                        summary.carpoolRecoveredPercent?.let { Text("Carpooling covered ${it.toInt()}% of the trip's cost", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    summary.costPerDay?.let { Text("Cost per day: ${formatCurrency(it, cur)} over ${summary.durationDays} day(s)", style = MaterialTheme.typography.bodySmall) }
                    if (summary.fuelLiters > 0) Text("${com.carcoststats.app.data.model.DisplayUnits.fuelType.tabLabel}: ${formatQuantity(summary.fuelLiters)}", style = MaterialTheme.typography.bodySmall)
                    if (trip.notes.isNotBlank()) Text(trip.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            val parts = listOf(
                Triple(com.carcoststats.app.data.model.DisplayUnits.fuelType.tabLabel, summary.fuelCost, CategoryColors.Maintenance),
                Triple("Toll", summary.tollCost, CategoryColors.Toll),
                Triple("Parking", summary.parkingCost, CategoryColors.Parking),
                Triple("Food", summary.foodCost, CategoryColors.Food),
                Triple("Accommodation", summary.accommodationCost, CategoryColors.Accommodation),
                Triple("Other", summary.otherCost, CategoryColors.Other)
            ).filter { it.second > 0 }
            if (parts.isNotEmpty()) {
                FlatCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.trips_where_it_went), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        parts.forEach { (label, amount, color) ->
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(label, style = MaterialTheme.typography.bodySmall)
                                    Text("${formatCurrency(amount, cur)} (${(amount / summary.totalCost * 100).toInt()}%)", style = MaterialTheme.typography.bodySmall)
                                }
                                Bar((amount / summary.totalCost).toFloat(), color)
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { addingExpense = true }, modifier = Modifier.weight(1f)) { Text("Add expense") }
                OutlinedButton(onClick = { linking = true }, modifier = Modifier.weight(1f)) { Text("Link entries") }
            }
        }
        item { Text(stringResource(R.string.trips_entries_on_this_trip), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold) }
        if (rows.isEmpty()) {
            item {
                Text(
                    "Nothing attached yet. Add an expense, or link fuel and expense entries you already logged.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(rows, key = { "${it.type}${it.id}" }) { r ->
            FlatCard(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.bodyMedium)
                        Text("${formatDate(r.date, dateFormat)} \u2022 ${formatCurrency(r.amount, cur)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { onUnlink(r.type, r.id) }) { Text("Unlink") }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                OutlinedButton(onClick = { editing = true }, modifier = Modifier.weight(1f)) { Text("Edit trip") }
                OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.weight(1f)) { Text("Delete trip") }
            }
        }
    }

    if (editing) {
        TripFormDialog(
            title = stringResource(R.string.trips_edit_trip), initial = trip, defaultOdo = state.odometerKm, dateFormat = dateFormat,
            places = remember(state.trips) { recentPlaces(state.trips) },
            onDismiss = { editing = false },
            onSave = { onUpdateTrip(it.copy(id = trip.id, vehicleId = trip.vehicleId)); editing = false }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${trip.name}\"?") },
            text = { Text("The trip is removed. Its ${summary.itemCount} fuel and expense entries stay in your records and totals; they just stop being grouped as a trip.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDeleteTrip(trip.id) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
    if (addingExpense) {
        ExpenseEntryHost(
            state = state,
            dateFormat = dateFormat,
            defaultTripId = trip.id,
            lockedTripId = trip.id,
            onAdd = { onAddExpense(it); addingExpense = false },
            onDismiss = { addingExpense = false }
        )
    }
    if (linking) {
        LinkEntriesDialog(
            trip = trip, state = state, rawFuel = rawFuel, cur = cur, dateFormat = dateFormat,
            onDismiss = { linking = false },
            onLink = { f, e -> onLinkItems(trip.id, f, e); linking = false }
        )
    }
}

